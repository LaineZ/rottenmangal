package ru.bpm140.rottenmangal.lsbus;

import ru.bpm140.rottenmangal.CPUStatus;
import ru.bpm140.rottenmangal.memory.MemoryReadable;
import ru.bpm140.rottenmangal.memory.MemoryRegion;
import ru.bpm140.rottenmangal.memory.MemoryResult;
import ru.bpm140.rottenmangal.memory.MemoryWritable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class LSBus extends MemoryRegion implements MemoryReadable, MemoryWritable {
    public static final int STATUS_OK = 0;
    public static final int STATUS_NO_DEVICE = 1;
    public static final int STATUS_BUSY = 2;
    public static final int STATUS_MODE_ERROR = 3;
    public static final int STATUS_DEVICE_ERROR = 4;

    public static final int MMIO_BASE = 0x10000000;
    public static final int MMIO_SIZE = 8;
    public static final int CTRL = MMIO_BASE + 0x00;
    public static final int STATUS_REG = MMIO_BASE + 0x01;
    public static final int ADDRESS_SELECT = MMIO_BASE + 0x02;
    public static final int DATA = MMIO_BASE + 0x04;

    private final Map<Integer, LSDevice> devices = new ConcurrentHashMap<>();
    private final AtomicInteger nextAddress = new AtomicInteger(1);
    private volatile int status = STATUS_OK;
    private boolean busPending = false;
    private boolean busRead = false;
    private boolean busPresence = false;
    private int busAddress = 0;
    private int busValue = 0;

    public LSBus() {
        super(MMIO_BASE, MMIO_SIZE);
    }

    @Override
    public MemoryResult read(int addr, int width) {
        if (addr == STATUS_REG) {
            return new MemoryResult.Success(status);
        }

        if (addr == DATA && width == 4) {
            if (!busPending) {
                status = STATUS_MODE_ERROR;
                return new MemoryResult.Fault(CPUStatus.ExceptionCause.UNINITIALIZED_BUS_CONTROL);
            }

            if (busPresence) {
                int value = presence(busAddress);
                resetTransaction();
                return new MemoryResult.Success(value);
            }

            if (!busRead) {
                status = STATUS_MODE_ERROR;
                return new MemoryResult.Fault(CPUStatus.ExceptionCause.BUS_CONTROL_READ_ON_WRITE);
            }

            int value = send(busAddress, 0, true);
            resetTransaction();
            return new MemoryResult.Success(value);
        }

        return new MemoryResult.Fault(CPUStatus.ExceptionCause.LOAD_FAULT);
    }

    @Override
    public MemoryResult write(int addr, int width, int value) {
        if (addr == CTRL && width == 1) {
            if (value == 0) {
                resetTransaction();
                status = STATUS_OK;
            }

            if (value == 0x1 || value == 0x2) {
                busPending = true;
                busRead = value == 0x1;
                busPresence = false;
                busValue = 0;
            }

            if (value == 0x4) {
                busPending = true;
                busRead = true;
                busPresence = true;
                busValue = 0;
            }

            if (value == 0x3 && busPending && !busPresence) {
                busValue = send(busAddress, busValue, busRead);
                resetTransaction();
            } else if (value == 0x3) {
                status = STATUS_MODE_ERROR;
            }

            return new MemoryResult.Success(value);
        }

        if (addr == STATUS_REG && width == 1) {
            status = STATUS_MODE_ERROR;
            return new MemoryResult.Fault(CPUStatus.ExceptionCause.STORE_FAULT);
        }

        if (addr == ADDRESS_SELECT && width == 1) {
            if (busPending) {
                busAddress = value;
                return new MemoryResult.Success(value);
            }

            status = STATUS_MODE_ERROR;
            return new MemoryResult.Fault(CPUStatus.ExceptionCause.UNINITIALIZED_BUS_CONTROL);
        }

        if (addr == DATA && width == 4) {
            if (!busPending) {
                status = STATUS_MODE_ERROR;
                return new MemoryResult.Fault(CPUStatus.ExceptionCause.UNINITIALIZED_BUS_CONTROL);
            }

            if (busPresence) {
                status = STATUS_MODE_ERROR;
                return new MemoryResult.Fault(CPUStatus.ExceptionCause.BUS_CONTROL_WRITE_ON_READ);
            }

            if (busRead) {
                status = STATUS_MODE_ERROR;
                return new MemoryResult.Fault(CPUStatus.ExceptionCause.BUS_CONTROL_WRITE_ON_READ);
            }

            send(busAddress, value, false);
            resetTransaction();
            return new MemoryResult.Success(value);
        }

        return new MemoryResult.Fault(CPUStatus.ExceptionCause.STORE_FAULT);
    }

    public void reset() {
        resetTransaction();
        status = STATUS_OK;
    }

    private void resetTransaction() {
        busPending = false;
        busRead = false;
        busPresence = false;
        busAddress = 0;
        busValue = 0;
    }

    public boolean attach(int address, LSDevice device) {
        return devices.putIfAbsent(address, device) == null;
    }

    public int attach(LSDevice device) {
        int address;
        do {
            address = nextAddress.getAndIncrement();
        } while (devices.putIfAbsent(address, device) != null);
        return address;
    }

    public boolean detach(int address, LSDevice device) {
        return devices.remove(address, device);
    }

    public void detach(int address) {
        devices.remove(address);
    }

    public int send(int address, int value, boolean read) {
        LSDevice device = devices.get(address);

        if (device == null) {
            status = STATUS_NO_DEVICE;
            return 0;
        }

        int deviceStatus = device.status();
        if (deviceStatus == LSDevice.STATUS_BUSY) {
            status = STATUS_BUSY;
            return 0;
        }
        if (deviceStatus == LSDevice.STATUS_ERROR) {
            status = STATUS_DEVICE_ERROR;
            return 0;
        }

        int result = device.handle(value, read);
        status = device.status() == LSDevice.STATUS_ERROR ? STATUS_DEVICE_ERROR : STATUS_OK;
        return result;
    }

    public int presence(int address) {
        LSDevice device = devices.get(address);

        if (device == null) {
            status = STATUS_NO_DEVICE;
            return 0;
        }

        status = STATUS_OK;
        return device.typeId();
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status & 0xFF;
    }
}
