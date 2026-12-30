package com.mytime.util;

import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/**
 * Per-face input/output configuration shared by every machine.
 *
 * <p>Each channel (energy / items / fluid) stores a 12-bit mask: 2 bits per face
 * (6 faces x 2 bits). Face order is {@link Direction#ordinal()} (down, up, north,
 * south, west, east). Modes follow the Mekanism side-config idea but are kept simple:
 * {@code NONE -> IN -> OUT -> BOTH}.</p>
 */
public final class SideConfig {
    public static final int CHANNEL_ENERGY = 0;
    public static final int CHANNEL_ITEM = 1;
    public static final int CHANNEL_FLUID = 2;
    public static final int CHANNEL_COUNT = 3;

    public static final int MODE_NONE = 0;
    public static final int MODE_IN = 1;
    public static final int MODE_OUT = 2;
    public static final int MODE_BOTH = 3;

    /** All six faces set to BOTH. */
    public static final int ALL_BOTH_MASK = 0xFFF;
    /** All six faces set to OUT (default for pure generators). */
    public static final int ALL_OUT_MASK = 0xAAA;
    /** All six faces set to NONE. */
    public static final int ALL_NONE_MASK = 0x000;

    /** Menu button ids used by the side-config panel: base + channel * 6 + face ordinal. */
    public static final int BUTTON_BASE = 1000;

    private SideConfig() {
    }

    public static int getMode(int mask, Direction side) {
        return (mask >> (side.ordinal() * 2)) & 3;
    }

    public static int withMode(int mask, Direction side, int mode) {
        int shift = side.ordinal() * 2;
        return (mask & ~(3 << shift)) | ((mode & 3) << shift);
    }

    public static int getMode(@Nullable Direction side, int mask) {
        return side == null ? MODE_BOTH : getMode(mask, side);
    }

    public static boolean canInput(int mode) {
        return mode == MODE_IN || mode == MODE_BOTH;
    }

    public static boolean canOutput(int mode) {
        return mode == MODE_OUT || mode == MODE_BOTH;
    }

    /** Cycles BOTH -> IN -> OUT -> NONE -> BOTH. */
    public static int cycle(int mode) {
        return switch (mode) {
            case MODE_BOTH -> MODE_IN;
            case MODE_IN -> MODE_OUT;
            case MODE_OUT -> MODE_NONE;
            default -> MODE_BOTH;
        };
    }

    public static int buttonId(int channel, Direction side) {
        return BUTTON_BASE + channel * 6 + side.ordinal();
    }

    public static boolean isSideButton(int buttonId) {
        return buttonId >= BUTTON_BASE && buttonId < BUTTON_BASE + CHANNEL_COUNT * 6;
    }

    public static int buttonChannel(int buttonId) {
        return (buttonId - BUTTON_BASE) / 6;
    }

    public static Direction buttonSide(int buttonId) {
        return Direction.from3DDataValue((buttonId - BUTTON_BASE) % 6);
    }
}