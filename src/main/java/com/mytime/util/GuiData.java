package com.mytime.util;

/** Small helpers for pushing long values through vanilla int-based ContainerData slots. */
public final class GuiData {
    private GuiData() {
    }

    public static int low(long value) {
        return (int) (value & 0xFFFFFFFFL);
    }

    public static int high(long value) {
        return (int) (value >>> 32);
    }

    public static long join(int low, int high) {
        return (low & 0xFFFFFFFFL) | ((long) high << 32);
    }

    public static int clampInt(long value) {
        return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, value));
    }
}