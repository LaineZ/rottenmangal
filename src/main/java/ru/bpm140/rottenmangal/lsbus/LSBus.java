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

    public static final int MMIO_BASE = 0x10000000;
    public static final int MMIO_SIZE = 8;
    private static final MMIOData CTRL = new MMIOData(0x0, 1);
    private static final MMIOData BUS_STATUS = new MMIOData(0x1, 1);
    private static final MMIOData ADDRESS_SELECT = new MMIOData(0x2, 1);
    private static final MMIOData DATA_LENGTH = new MMIOData(0x3, 1);
    private static final MMIOData DATA_POINTER = new MMIOData(0x4, 4);

    public static final int CTRL_RESET = 0;
    public static final int CTRL_READ = 1;
    public static final int CTRL_WRITE = 2;
    public static final int CTRL_PRESENCE = 3;

    private final Map<Integer, LSDevice> devices = new ConcurrentHashMap<>();
    private final MemoryController memoryController;

    public LSBus(MemoryController memoryController) {
        super(MMIO_BASE, MMIO_SIZE, true);
        this.memoryController = memoryController;
    }

    private int busAddress() {
        return data[ADDRESS_SELECT.offset()];
    }

    private int dataLength() {
        return data[DATA_LENGTH.offset()];
    }

    private int dataPointer() {
        return data[DATA_POINTER.offset()];
    }

    private int status() {
        return data[BUS_STATUS.offset()];
    }

    private int ctrl() {
        return data[CTRL.offset()];
    }

    @Override
    public MemoryResult read(int addr, int width) {
        int offset = offset(addr);

        int value = 0;

        for (int i = 0; i < width; i++) {
            value |= (data[offset + i] & 0xFF) << (i * 8);
        }

        return new MemoryResult.Success(value);
    }

    @Override
    public MemoryResult write(int addr, int width, int value) {
        int offset = offset(addr);

        if (width != 1 && width != 2 && width != 4) {
            return new MemoryResult.Fault(CPUStatus.ExceptionCause.STORE_FAULT);
        }

        for (int i = 0; i < width; i++) {
            data[offset + i] = (byte) (value >>> (i * 8));
        }

        if (data[CTRL.offset()] != CTRL_RESET) {
            return execute();
        }

        return new MemoryResult.Success(value);
    }

    private MemoryResult execute() {
        switch (ctrl()) {
            case CTRL_RESET -> {
                reset();
                return new MemoryResult.Success(status());
            }
            case CTRL_READ -> {
                byte[] result = send(busAddress(), new byte[0], true);
                int length = dataLength() > 0 ? Math.min(result.length, dataLength()) : result.length;
                byte[] payload = new byte[length];
                System.arraycopy(result, 0, payload, 0, length);

                if (!memoryController.flatMemWrite(dataPointer(), payload)) {
                    setStatus(STATUS_MODE_ERROR);
                    clear();
                    return new MemoryResult.Fault(CPUStatus.ExceptionCause.STORE_FAULT);
                }
            }
            case CTRL_WRITE -> {
                byte[] payload = memoryController.flatMemRead(dataPointer(), dataLength());

                if (payload == null) {
                    setStatus(STATUS_MODE_ERROR);
                    clear();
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
                        clear();
                        return new MemoryResult.Fault(CPUStatus.ExceptionCause.STORE_FAULT);
                    }
                }
            }
            default -> {
                {
                    clear();
                    return new MemoryResult.Fault(CPUStatus.ExceptionCause.INCORRECT_BUS_CONTROL);
                }
            }
        }

        clear();
        return new MemoryResult.Success(status());
    }

    public void reset() {
        setStatus(STATUS_OK);
        for (LSDevice device : devices.values()) {
            device.reset();
        }
    }

    @Override
    public void clear() {
        super.clear();
        reset();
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

        int deviceStatus = device.status();
        if (deviceStatus == LSDevice.STATUS_BUSY) {
            setStatus(STATUS_BUSY);
            return new byte[0];
        }
        if (deviceStatus == LSDevice.STATUS_ERROR) {
            setStatus(STATUS_DEVICE_ERROR);
            return new byte[0];
        }

        byte[] result = device.handle(data, read);
        setStatus(device.status() == LSDevice.STATUS_ERROR ? STATUS_DEVICE_ERROR : STATUS_OK);
        return result;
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
}
