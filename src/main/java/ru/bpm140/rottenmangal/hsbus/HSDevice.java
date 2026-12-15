package ru.bpm140.rottenmangal.hsbus;

@FunctionalInterface
public interface HSDevice {
    int read(int offset, int size);
    default void write(int offset, int value, int size) {
    }
}
