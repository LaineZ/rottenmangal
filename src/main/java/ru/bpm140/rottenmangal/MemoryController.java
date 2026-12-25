package ru.bpm140.rottenmangal;

import ru.bpm140.rottenmangal.memory.MemoryReadable;
import ru.bpm140.rottenmangal.memory.MemoryRegion;
import ru.bpm140.rottenmangal.memory.MemoryResult;
import ru.bpm140.rottenmangal.memory.MemoryWritable;

import java.util.ArrayList;
import java.util.List;

public class MemoryController {
    public List<MemoryRegion> memory = new ArrayList<>();

    public MemoryRegion findRegion(int addr) {
        for (MemoryRegion r : memory) {
            if (r.contains(addr)) return r;
        }
        return null;
    }

    void flatMemWrite(int addr, byte value) {
        MemoryRegion r = findRegion(addr);
        if (r == null) {
            return;
        }
        r.flatMemWrite(addr, value);
    }


    public boolean flatMemWrite(int addr, byte[] data) {
        for (int i = 0; i < data.length; i++) {
            if (findRegion(addr + i) == null) {
                return false;
            }
        }

        for (int i = 0; i < data.length; i++) {
            flatMemWrite(addr + i, data[i]);
        }

        return true;
    }

    public byte[] flatMemRead(int addr, int length) {
        byte[] result = new byte[length];

        for (int i = 0; i < length; i++) {
            MemoryRegion region = findRegion(addr + i);

            if (region == null) {
                return null;
            }

            result[i] = region.flatMemRead(addr + i);
        }

        return result;
    }

    public MemoryResult load(int addr, int width) {
        MemoryRegion r = findRegion(addr);
        if (r instanceof MemoryReadable) {
            return ((MemoryReadable) r).read(addr, width);
        } else {
            return new MemoryResult.Fault(CPUStatus.ExceptionCause.LOAD_FAULT);
        }
    }

    public void reset() {
        for (MemoryRegion region: memory) {
            if (region.clearOnReset) {
                region.clear();
            }
        }
    }

    public MemoryResult store(int addr, int width, int value) {
        MemoryRegion r = findRegion(addr);
        if (r instanceof MemoryWritable) {
            return ((MemoryWritable) r).write(addr, width, value);
        } else {
            return new MemoryResult.Fault(CPUStatus.ExceptionCause.STORE_FAULT);
        }
    }
}
