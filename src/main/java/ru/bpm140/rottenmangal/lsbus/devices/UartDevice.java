package ru.bpm140.rottenmangal.lsbus.devices;

import ru.bpm140.rottenmangal.lsbus.LSDevice;
import ru.bpm140.rottenmangal.interfaces.UartListener;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

public class UartDevice implements LSDevice {
    public static final int BUS_TYPE = 2;
    public static final int STATUS_TX_READY = 1;
    private static final int TX_CAPACITY = 100;

    private final CopyOnWriteArrayList<UartListener> listeners = new CopyOnWriteArrayList<>();
    // use int for UTF-8 code point
    private final Queue<Integer> txQueue = new ConcurrentLinkedQueue<>();
    private final AtomicInteger txCount = new AtomicInteger();

    public void addListener(UartListener listener) {
        listeners.addIfAbsent(listener);
    }

    public void removeListener(UartListener listener) {
        listeners.remove(listener);
    }

    @Override
    public int typeId() {
        return BUS_TYPE;
    }

    @Override
    public int status() {
        return txCount.get() >= TX_CAPACITY ? STATUS_BUSY : STATUS_READY;
    }

    @Override
    public int handle(int value, boolean read) {
        if (read) {
            return STATUS_TX_READY;
        }

        if (txCount.get() < TX_CAPACITY) {
            txQueue.add(value);
            txCount.incrementAndGet();
        }

        return value;
    }

    public boolean flush() {
        boolean flushed = false;
        Integer c;

        while ((c = txQueue.poll()) != null) {
            txCount.decrementAndGet();
            flushed = true;

            for (UartListener listener : listeners) {
                listener.onUartData(c);
            }
        }

        return flushed;
    }

    public void clear() {
        txQueue.clear();
        txCount.set(0);
    }

    @Override
    public void reset() {
        clear();
    }
}
