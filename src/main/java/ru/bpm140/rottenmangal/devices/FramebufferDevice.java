package ru.bpm140.rottenmangal.devices;

import ru.bpm140.rottenmangal.interfaces.Device;

public class FramebufferDevice implements Device {
    public final byte[] fb;
    private final int width;
    private final int height;
    private boolean dirty = false;

    public FramebufferDevice(int w, int h) {
        width = w;
        height = h;
        fb = new byte[width * height];
    }

    public int getWidth() {
        return width;
    }

    public  int getHeight() {
        return height;
    }

    public boolean isDirty() {
        return dirty;
    }

    public boolean consumeDirty() {
        boolean wasDirty = dirty;
        dirty = false;
        return wasDirty;
    }

    @Override
    public int handle(int value, boolean read) {
        int data = value;

        int x = (data & 0xFF);
        int y = ((data >> 8) & 0xFF);
        byte color = (byte) ((data >> 16) & 0xFF);

        var offset = y * getWidth() + x;

        if (!read) {
            fb[offset] = color;
            dirty = true;
        }

        return fb[offset] & 0xFF;
    }
}
