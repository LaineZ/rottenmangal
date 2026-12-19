package ru.bpm140.rottenmangal.memory;

public abstract class MemoryRegion {
    public final int base;
    public final int size;
    byte[] data;

    public MemoryRegion(int base, int size) {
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
        if (this.data.length < data.length) {
            throw new IllegalArgumentException("Loaded array block is larger than this shit can handle...");
        }

        System.arraycopy(data, 0, this.data, 0, data.length);
    }

    /**
     * Gets a data from memory. For serialization purposes only
     * @return an array copy of the memory data
     */
    public byte[] getData() {
        return this.data.clone();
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
}
