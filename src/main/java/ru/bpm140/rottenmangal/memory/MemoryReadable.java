package ru.bpm140.rottenmangal.memory;

public interface MemoryReadable {
    MemoryResult read(int addr, int width);
}
