package ru.bpm140.rottenmangal;

import ru.bpm140.rottenmangal.interfaces.Device;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class Bus {
    public static final int STATUS_OK = 0;
    public static final int STATUS_NO_DEVICE = 1;
    public static final int STATUS_BUSY = 2;
    public static final int STATUS_MODE_ERROR = 3;
    public static final int STATUS_DEVICE_ERROR = 4;

    private final Map<Integer, Device> devices = new ConcurrentHashMap<>();
    private final AtomicInteger nextAddress = new AtomicInteger(1);
    private volatile int status = STATUS_OK;

    public boolean attach(int address, Device device) {
        return devices.putIfAbsent(address, device) == null;
    }

    public int attach(Device device) {
        int address;
        do {
            address = nextAddress.getAndIncrement();
        } while (devices.putIfAbsent(address, device) != null);
        return address;
    }

    public boolean detach(int address, Device device) {
        return devices.remove(address, device);
    }

    public void detach(int address) {
        devices.remove(address);
    }

    public int send(int address, int value, boolean read) {
        Device device = devices.get(address);

        if (device == null) {
            status = STATUS_NO_DEVICE;
            return 0;
        }

        int deviceStatus = device.status();
        if (deviceStatus == Device.STATUS_BUSY) {
            status = STATUS_BUSY;
            return 0;
        }
        if (deviceStatus == Device.STATUS_ERROR) {
            status = STATUS_DEVICE_ERROR;
            return 0;
        }

        int result = device.handle(value, read);
        status = device.status() == Device.STATUS_ERROR ? STATUS_DEVICE_ERROR : STATUS_OK;
        return result;
    }

    public int presence(int address) {
        Device device = devices.get(address);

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
