package ru.bpm140.rottenmangal.memory;

import java.util.Arrays;

public abstract class MemoryRegion {
    public final int base;
    public final boolean clearOnReset;
    int size;
    public byte[] data;

    public MemoryRegion(int base, int size, boolean clearOnReset) {
        this.clearOnReset = clearOnReset;
        this.base = base;
        this.size = size;
        this.data = new byte[size];
    }

    public int getBase() {
        return base;
    }

    public int getSize() {
        return size;
    }

    /**
     * Loads a data from memory. Primarily for deserialization purposes
     */
    public void loadData(byte[] data) throws IllegalStateException {
        if (data.length > this.size) {
            throw new IllegalArgumentException("Loaded array block is larger than this shit can handle...");
        }

        this.clear();
        System.arraycopy(data, 0, this.data, 0, data.length);
    }

    public void clear() {
        Arrays.fill(this.data, 0, this.size, (byte) 0);
    }

    public void resize(int newSize) {
        if (newSize < 0) {
            throw new IllegalArgumentException("Negative size");
        }

        if (newSize == this.size && this.data.length == newSize) {
            return;
        }

        byte[] resized = new byte[newSize];
        System.arraycopy(this.data, 0, resized, 0, Math.min(this.size, newSize));
        this.data = resized;
        this.size = newSize;
    }

    /**
     * Gets a data from memory. For serialization purposes only
     * @return an array copy of the memory data
     */
    public byte[] getData() {
        return Arrays.copyOf(this.data, this.size);
    }

    public boolean contains(int addr) {
        return addr >= base && addr < base + size;
    }
    public int offset(int addr) {
        return addr - base;
    }

    /**
     * Forcefully write into the memory. For deserialization and state restore purposes only
     */
    public void flatMemWrite(int address, byte value) {
        var offset = this.offset(address);
        this.data[offset] = value;
    }

    public byte flatMemRead(int address) {
        var offset = this.offset(address);
        return this.data[offset];
    }
}
