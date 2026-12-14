package ru.bpm140.rottenmangal.interfaces;

@FunctionalInterface
public interface Device {
    int handle(int value, boolean read);

    default int typeId() {
        return 0;
    }
}
