package ru.bpm140.rottenmangal;

import ru.bpm140.rottenmangal.interfaces.HSDevice;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class HSBus {
    private final List<Window> windows = new CopyOnWriteArrayList<>();

    public boolean attach(int startAddress, int endAddress, HSDevice device) {
        if (device == null || Integer.compareUnsigned(startAddress, endAddress) > 0) {
            return false;
        }

        for (Window window : windows) {
            if (window.overlaps(startAddress, endAddress)) {
                return false;
            }
        }

        windows.add(new Window(startAddress, endAddress, device));
        return true;
    }

    public boolean detach(HSDevice device) {
        return windows.removeIf(window -> window.device == device);
    }

    public boolean detach(int startAddress) {
        return windows.removeIf(window -> window.startAddress == startAddress);
    }

    public boolean contains(int address) {
        return find(address) != null;
    }

    public Integer read(int address, int size) {
        Window window = find(address);
        if (window == null || !window.contains(address, size)) {
            return null;
        }

        return window.device.read(window.offset(address), size);
    }

    public boolean write(int address, int value, int size) {
        Window window = find(address);
        if (window == null || !window.contains(address, size)) {
            return false;
        }

        window.device.write(window.offset(address), value, size);
        return true;
    }

    private Window find(int address) {
        for (Window window : windows) {
            if (window.contains(address)) {
                return window;
            }
        }
        return null;
    }

    private record Window(int startAddress, int endAddress, HSDevice device) {
        private boolean contains(int address) {
                long addr = Integer.toUnsignedLong(address);
                return addr >= Integer.toUnsignedLong(startAddress)
                        && addr <= Integer.toUnsignedLong(endAddress);
            }

            private boolean contains(int address, int size) {
                if (size <= 0) {
                    return false;
                }

                long start = Integer.toUnsignedLong(address);
                long end = start + size - 1;
                return start >= Integer.toUnsignedLong(startAddress)
                        && end <= Integer.toUnsignedLong(endAddress);
            }

            private int offset(int address) {
                return (int) (Integer.toUnsignedLong(address) - Integer.toUnsignedLong(startAddress));
            }

            private boolean overlaps(int start, int end) {
                return Integer.compareUnsigned(start, endAddress) <= 0
                        && Integer.compareUnsigned(startAddress, end) <= 0;
            }
        }
}
