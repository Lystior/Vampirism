package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.VampirismMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

public record BitePayload(int entityId) implements CustomPacketPayload {
    public static final int STOP = -1;
    public static final Type<BitePayload> TYPE = new Type<>(VampirismMod.id("bite"));
    public static final StreamCodec<ByteBuf, BitePayload> CODEC = ByteBufCodecs.VAR_INT.map(BitePayload::new, BitePayload::entityId);

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
