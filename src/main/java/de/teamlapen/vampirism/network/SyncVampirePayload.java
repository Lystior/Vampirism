package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.VampirismMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

public record SyncVampirePayload(boolean vampire, int blood, float saturation, int feedTarget, boolean held) implements CustomPacketPayload {
    public static final Type<SyncVampirePayload> TYPE = new Type<>(VampirismMod.id("sync_vampire"));
    public static final StreamCodec<ByteBuf, SyncVampirePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SyncVampirePayload::vampire,
            ByteBufCodecs.VAR_INT, SyncVampirePayload::blood,
            ByteBufCodecs.FLOAT, SyncVampirePayload::saturation,
            ByteBufCodecs.VAR_INT, SyncVampirePayload::feedTarget,
            ByteBufCodecs.BOOL, SyncVampirePayload::held,
            SyncVampirePayload::new);

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
