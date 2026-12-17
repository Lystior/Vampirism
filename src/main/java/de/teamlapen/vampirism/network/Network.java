package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.Feeding;
import de.teamlapen.vampirism.client.ClientVampire;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Network {
    private Network() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(SyncVampirePayload.TYPE, SyncVampirePayload.CODEC, (payload, context) -> context.enqueueWork(() -> ClientVampire.handle(payload)));
        registrar.playToServer(BitePayload.TYPE, BitePayload.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (payload.entityId() == BitePayload.STOP) {
                Feeding.stop(player);
            } else {
                Feeding.start(player, payload.entityId());
            }
        }));
    }
}
