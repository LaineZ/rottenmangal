package ru.bpm140.rottenmangal.lsbus;

@FunctionalInterface
public interface LSDevice {
    int STATUS_READY = 0;
    int STATUS_BUSY = 1;
    int STATUS_ERROR = 2;

    byte[] handle(byte[] value, boolean read);

    default int typeId() {
        return 0;
    }

    default int status() {
        return STATUS_READY;
    }

    default void reset() {}
}
