package ru.bpm140.rottenmangal.lsbus;

import ru.bpm140.rottenmangal.CPUStatus;
import ru.bpm140.rottenmangal.MemoryController;
import ru.bpm140.rottenmangal.memory.MemoryReadable;
import ru.bpm140.rottenmangal.memory.MemoryRegion;
import ru.bpm140.rottenmangal.memory.MemoryResult;
import ru.bpm140.rottenmangal.memory.MemoryWritable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class LSBus extends MemoryRegion implements MemoryReadable, MemoryWritable {
    public static final int STATUS_OK = 0;
    public static final int STATUS_NO_DEVICE = 1;
    public static final int STATUS_BUSY = 2;
    public static final int STATUS_MODE_ERROR = 3;
    public static final int STATUS_DEVICE_ERROR = 4;
    public static final int STATUS_DEVICE_QUEUE_FULL = 5;

    public static final int MMIO_BASE = 0x10000000;
    public static final int MMIO_SIZE = 9;
    private static final MMIOData CTRL = new MMIOData(0x0, 1);
    private static final MMIOData BUS_STATUS = new MMIOData(0x1, 1);
    private static final MMIOData ADDRESS_SELECT = new MMIOData(0x2, 1);
    private static final MMIOData DATA_LENGTH = new MMIOData(0x3, 1);
    private static final MMIOData DATA_POINTER = new MMIOData(0x4, 4);
    private static final MMIOData READ_LENGTH    = new MMIOData(0x8, 1);

    public static final int CTRL_RESET_REGISTERS = 0;
    public static final int CTRL_RESET_DEVICES = 1;
    public static final int CTRL_READ = 2;
    public static final int CTRL_WRITE = 3;
    public static final int CTRL_PRESENCE = 4;

    private final Map<Integer, LSDevice> devices = new ConcurrentHashMap<>();
    private final MemoryController memoryController;

    public LSBus(MemoryController memoryController) {
        super(MMIO_BASE, MMIO_SIZE, true);
        this.memoryController = memoryController;
    }

    private int register(MMIOData register) {
        int value = 0;

        for (int i = 0; i < register.width(); i++) {
            value |= (data[register.offset() + i] & 0xFF) << (i * 8);
        }

        return value;
    }

    private int busAddress() {
        return register(ADDRESS_SELECT);
    }

    private int dataLength() {
        return register(DATA_LENGTH);
    }

    private int readLength() {
        return register(READ_LENGTH);
    }

    private int dataPointer() {
        return register(DATA_POINTER);
    }

    private int status() {
        return register(BUS_STATUS);
    }

    private int ctrl() {
        return register(CTRL);
    }

    private boolean validAccess(int addr, int width) {
        int offset = offset(addr);

        if (width != 1 && width != 2 && width != 4) {
            return false;
        }

        return offset >= 0 && offset + width <= getSize();
    }

    @Override
    public MemoryResult read(int addr, int width) {
        int offset = offset(addr);

        if (!validAccess(addr, width)) {
            return new MemoryResult.Fault(CPUStatus.ExceptionCause.LOAD_FAULT);
        }

        int value = 0;

        for (int i = 0; i < width; i++) {
            value |= (data[offset + i] & 0xFF) << (i * 8);
        }

        return new MemoryResult.Success(value);
    }

    @Override
    public MemoryResult write(int addr, int width, int value) {
        int offset = offset(addr);

        if (!validAccess(addr, width)) {
            return new MemoryResult.Fault(CPUStatus.ExceptionCause.STORE_FAULT);
        }

        for (int i = 0; i < width; i++) {
            data[offset + i] = (byte) (value >>> (i * 8));
        }

        if (offset == CTRL.offset() && width == CTRL.width()) {
            return execute();
        }

        return new MemoryResult.Success(value);
    }

    private MemoryResult execute() {
        switch (ctrl()) {
            case CTRL_RESET_REGISTERS -> clear();
            case CTRL_RESET_DEVICES -> reset();
            case CTRL_READ -> {
                byte[] result = send(busAddress(), new byte[0], true);
                int length = dataLength() > 0 ? Math.min(result.length, dataLength()) : result.length;
                byte[] payload = new byte[length];
                System.arraycopy(result, 0, payload, 0, length);
                setReadLength(length);
                if (!memoryController.flatMemWrite(dataPointer(), payload)) {
                    setStatus(STATUS_MODE_ERROR);
                    return new MemoryResult.Fault(CPUStatus.ExceptionCause.STORE_FAULT);
                }
            }
            case CTRL_WRITE -> {
                byte[] payload = memoryController.flatMemRead(dataPointer(), dataLength());

                if (payload == null) {
                    setStatus(STATUS_MODE_ERROR);
                    return new MemoryResult.Fault(CPUStatus.ExceptionCause.LOAD_FAULT);
                }

                send(busAddress(), payload, false);
            }
            case CTRL_PRESENCE -> {
                int typeId = presence(busAddress());

                if (status() == STATUS_OK) {
                    byte[] result = new byte[]{
                            (byte) typeId,
                            (byte) (typeId >> 8),
                            (byte) (typeId >> 16),
                            (byte) (typeId >> 24)
                    };

                    if (!memoryController.flatMemWrite(dataPointer(), result)) {
                        setStatus(STATUS_MODE_ERROR);
                        return new MemoryResult.Fault(CPUStatus.ExceptionCause.STORE_FAULT);
                    }
                }
            }
            default -> {
                clear();
                setStatus(STATUS_MODE_ERROR);
                return new MemoryResult.Fault(CPUStatus.ExceptionCause.INCORRECT_BUS_CONTROL);
            }
        }

        return new MemoryResult.Success(status());
    }

    public void reset() {
        super.clear();
        for (LSDevice device : devices.values()) {
            device.reset();
        }
    }

    public boolean attach(int address, LSDevice device) {
        return devices.putIfAbsent(address, device) == null;
    }

    public boolean detach(int address, LSDevice device) {
        return devices.remove(address, device);
    }

    public void detach(int address) {
        devices.remove(address);
    }

    public byte[] send(int address, byte[] data, boolean read) {
        LSDevice device = devices.get(address);

        if (device == null) {
            setStatus(STATUS_NO_DEVICE);
            return new byte[0];
        }

        byte[] value = device.handle(data, read);;
        int deviceStatus = device.status(read);
        if (deviceStatus == LSDevice.STATUS_BUSY) {
            setStatus(STATUS_BUSY);
        }

        if (deviceStatus == LSDevice.STATUS_ERROR) {
            setStatus(STATUS_DEVICE_ERROR);
        }

        if (deviceStatus == LSDevice.STATUS_QUEUE_FULL) {
            setStatus(STATUS_DEVICE_QUEUE_FULL);
        }

        return value;
    }

    public int presence(int address) {
        LSDevice device = devices.get(address);

        if (device == null) {
            setStatus(STATUS_NO_DEVICE);
            return 0;
        }

        setStatus(STATUS_OK);
        return device.typeId();
    }

    public void setStatus(int status) {
        this.data[BUS_STATUS.offset()] = (byte) (status & 0xFF);
    }

    public void setReadLength(int length) {
        this.data[READ_LENGTH.offset()] = (byte) (length & 0xFF);
    }
}
