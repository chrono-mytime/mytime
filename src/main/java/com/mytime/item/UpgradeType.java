package com.mytime.item;

public enum UpgradeType {
    /** +25% of the machine's base energy capacity per installed upgrade. */
    CAPACITY("capacity"),
    /** +25% total FE from fuel (fuel generators) or +25% wind/solar output (wind turbines, solar panels). */
    EFFICIENCY("efficiency"),
    /** +1 item per auto-I/O cycle and +1000 mB liquid fuel per cycle per installed upgrade. */
    IO("io"),
    /** Dedicated speed upgrade: each installed upgrade doubles machine speed. */
    SPEED("speed");

    private final String key;

    UpgradeType(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }
}