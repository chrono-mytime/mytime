package com.mytime.block;

import net.minecraft.server.level.ServerPlayer;

/** Implemented by machines and ducts that can be picked up with a wrench. */
public interface Dismantlable {
    /** Suppresses normal drop/redistribution logic because the wrench handler already recovered the contents. */
    void markDismantled();

    /** Moves contained items/cards/upgrades into the player's inventory (overflow drops at the player). */
    default void recoverDismantleContents(ServerPlayer player) {
    }
}
