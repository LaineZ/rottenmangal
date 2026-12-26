package ru.bpm140.rottenmangal.utils;

public class ByteOYobstvo {
    public static byte[] toLeBytes(int value) {
        return new byte[] {
                (byte) value,
                (byte) (value >>> 8),
                (byte) (value >>> 16),
                (byte) (value >>> 24)
        };
    }

    public static int fromLeBytes(byte[] bytes) {
        if (bytes.length < 1 || bytes.length > 4) {
            throw new IllegalArgumentException("Expected 1..4 bytes");
        }

        int result = 0;

        for (int i = 0; i < bytes.length; i++) {
            result |= (bytes[i] & 0xFF) << (i * 8);
        }

        return result;
    }


    public static byte[] toBeBytes(int value) {
        return new byte[] {
                (byte) (value >>> 24),
                (byte) (value >>> 16),
                (byte) (value >>> 8),
                (byte) value
        };
    }

    public static int fromBeBytes(byte[] bytes) {
        if (bytes.length < 1 || bytes.length > 4) {
            throw new IllegalArgumentException("Expected 1..4 bytes");
        }

        int result = 0;

        for (byte b : bytes) {
            result = (result << 8) | (b & 0xFF);
        }

        return result;
    }
}
