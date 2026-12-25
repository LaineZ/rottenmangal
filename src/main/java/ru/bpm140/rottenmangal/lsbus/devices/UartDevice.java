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
    public byte[] handle(byte[] value, boolean read) {
        if (read) {
            return new byte[] { (byte) (status() & 0xFF) };
        }

        int i = 0;

        while (i + 4 <= value.length) {
            int codepoint = (value[i] & 0xFF)
                    | ((value[i + 1] & 0xFF) << 8)
                    | ((value[i + 2] & 0xFF) << 16)
                    | ((value[i + 3] & 0xFF) << 24);
            i += 4;
            enqueue(codepoint);
        }

        while (i < value.length) {
            enqueue(value[i] & 0xFF);
            i++;
        }

        return value;
    }

    private void enqueue(int codepoint) {
        if (txCount.get() < TX_CAPACITY) {
            txQueue.add(codepoint);
            txCount.incrementAndGet();
        }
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
