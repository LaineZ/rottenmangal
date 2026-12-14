package ru.bpm140.rottenmangal;

import ru.bpm140.rottenmangal.interfaces.Device;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class Bus {
    private final Map<Integer, Device> devices = new ConcurrentHashMap<>();
    private final AtomicInteger nextAddress = new AtomicInteger(1);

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
            return 0;
        }

        return device.handle(value, read);
    }

    public int presence(int address) {
        Device device = devices.get(address);
        return device == null ? 0 : device.typeId();
    }
}
