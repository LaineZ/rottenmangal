package ru.bpm140.rottenmangal.lsbus;


public record MMIOData(int offset, int width) {
    static int base() {
        return 0x10000000;
    }

    int address() {
        return base() + offset;
    }
}