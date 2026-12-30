package com.mytime.block;

/** Implemented by machines that can be picked up with a wrench without dropping their contents. */
public interface Dismantlable {
    /** Suppresses normal drop/redistribution logic because the block entity data is stored in the item. */
    void markDismantled();
}
