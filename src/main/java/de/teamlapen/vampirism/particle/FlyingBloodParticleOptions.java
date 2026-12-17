package de.teamlapen.vampirism.particle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.teamlapen.vampirism.ModRegistry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.NotNull;

public record FlyingBloodParticleOptions(int entity, boolean direct) implements ParticleOptions {
    public static final MapCodec<FlyingBloodParticleOptions> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.fieldOf("entity").forGetter(FlyingBloodParticleOptions::entity),
            Codec.BOOL.fieldOf("direct").forGetter(FlyingBloodParticleOptions::direct)
    ).apply(i, FlyingBloodParticleOptions::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, FlyingBloodParticleOptions> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FlyingBloodParticleOptions::entity,
            ByteBufCodecs.BOOL, FlyingBloodParticleOptions::direct,
            FlyingBloodParticleOptions::new);

    @Override
    public @NotNull ParticleType<?> getType() {
        return ModRegistry.FLYING_BLOOD.get();
    }
}
