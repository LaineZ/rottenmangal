package ru.bpm140.rottenmangal.interfaces;

@FunctionalInterface
public interface UartListener {
    void onUartData(int data);
}