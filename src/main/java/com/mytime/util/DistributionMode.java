package com.mytime.util;

import net.minecraft.network.chat.Component;

/** Output distribution modes for ducts, comparable to Pipez's distribution setting. */
public enum DistributionMode {
    RANDOM(0, "random"),
    NEAREST_FIRST(1, "nearest"),
    FARTHEST_FIRST(2, "farthest"),
    ROUND_ROBIN(3, "round_robin");

    public static final DistributionMode DEFAULT = ROUND_ROBIN;

    private final int id;
    private final String key;

    DistributionMode(int id, String key) {
        this.id = id;
        this.key = key;
    }

    public int id() {
        return id;
    }

    public String key() {
        return key;
    }

    public Component displayName() {
        return Component.translatable("gui.mytime.distribution." + key);
    }

    public static DistributionMode byId(int id) {
        for (DistributionMode mode : values()) {
            if (mode.id == id) {
                return mode;
            }
        }
        return DEFAULT;
    }

    public static DistributionMode byKey(String key) {
        if (key != null) {
            for (DistributionMode mode : values()) {
                if (mode.key.equals(key)) {
                    return mode;
                }
            }
        }
        return DEFAULT;
    }
}
