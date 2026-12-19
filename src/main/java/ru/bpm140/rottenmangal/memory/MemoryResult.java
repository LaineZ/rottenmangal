package ru.bpm140.rottenmangal.memory;

import ru.bpm140.rottenmangal.CPUStatus;

public sealed interface MemoryResult {
    record Success(int value) implements MemoryResult {
    }
    record Fault(CPUStatus.ExceptionCause cause) implements MemoryResult {
    }
}