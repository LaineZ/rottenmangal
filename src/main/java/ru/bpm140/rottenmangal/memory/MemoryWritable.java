package ru.bpm140.rottenmangal.memory;

public interface MemoryWritable {
    MemoryResult write(int addr, int width, int value);
}