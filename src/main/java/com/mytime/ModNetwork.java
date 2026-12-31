package com.mytime;

import com.mytime.menu.FilterCardMenu;
import com.mytime.network.FilterTagPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class ModNetwork {
    private ModNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(FilterTagPayload.TYPE, FilterTagPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player
                            && player.containerMenu instanceof FilterCardMenu menu) {
                        menu.addTagFromClient(player, payload.tag());
                    }
                }));
    }
}
