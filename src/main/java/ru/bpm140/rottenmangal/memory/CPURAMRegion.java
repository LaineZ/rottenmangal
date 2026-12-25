package ru.bpm140.rottenmangal.memory;

import ru.bpm140.rottenmangal.CPUStatus;

public class CPURAMRegion extends MemoryRegion implements MemoryReadable, MemoryWritable {
    public CPURAMRegion(int size, boolean clearOnReset) {
        super(0x80000000, size, clearOnReset);
    }

    @Override
    public MemoryResult read(int addr, int width) {
        int offset = offset(addr);

        if (width != 1 && width != 2 && width != 4) {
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

        if (width != 1 && width != 2 && width != 4) {
            return new MemoryResult.Fault(CPUStatus.ExceptionCause.STORE_FAULT);
        }

        for (int i = 0; i < width; i++) {
            data[offset + i] = (byte) (value >>> (i * 8));
        }

        return new MemoryResult.Success(value);
    }
}
