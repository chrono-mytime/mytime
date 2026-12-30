package com.mytime.util;

/** Saturating numeric helpers so huge upgrade multipliers never wrap into negative values. */
public final class SafeMath {
    /** Largest double strictly below 2^63; values at or above this saturate to Long.MAX_VALUE. */
    private static final double LONG_LIMIT = 9.223372036854775E18D;

    private SafeMath() {
    }

    public static long saturatingFloor(double value) {
        if (!(value > 0.0D)) {
            return 0L; // negative, zero or NaN
        }
        if (value >= LONG_LIMIT) {
            return Long.MAX_VALUE;
        }
        return (long) Math.floor(value);
    }

    public static long saturatingAdd(long a, long b) {
        if (b > 0 && a > Long.MAX_VALUE - b) {
            return Long.MAX_VALUE;
        }
        if (b < 0 && a < Long.MIN_VALUE - b) {
            return Long.MIN_VALUE;
        }
        return a + b;
    }

    /** Caps a raw generated FE/t double to [0, min(configLimit, Long.MAX_VALUE)]. */
    public static double capGenerationRate(double raw, long configLimit) {
        double limit = Math.min((double) Long.MAX_VALUE, (double) Math.max(0L, configLimit));
        if (!(raw > 0.0D)) {
            return 0.0D;
        }
        return Math.min(raw, limit);
    }
}
