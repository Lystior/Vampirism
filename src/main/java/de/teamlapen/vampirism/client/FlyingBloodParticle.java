package de.teamlapen.vampirism.client;

import de.teamlapen.vampirism.particle.FlyingBloodParticleOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class FlyingBloodParticle extends TextureSheetParticle {
    private static final int MAX_AGE = 60;
    private final Entity entity;

    public FlyingBloodParticle(ClientLevel level, double x, double y, double z, Entity entity, boolean direct) {
        super(level, x, y, z, 0, 0, 0);
        this.entity = entity;
        this.rCol = 0.95f;
        this.gCol = this.bCol = 0.05f;
        this.lifetime = direct ? MAX_AGE / 2 : MAX_AGE;
        if (direct) {
            this.xd = (level.random.nextDouble() - 0.5) / 5;
            this.yd = level.random.nextDouble() / 5;
            this.zd = (level.random.nextDouble() - 0.5) / 5;
        } else {
            this.xd = level.random.nextDouble() - 0.5;
            this.yd = level.random.nextDouble() + 0.2;
            this.zd = level.random.nextDouble() - 0.5;
        }
        this.setSprite(Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_PARTICLES).apply(ResourceLocation.withDefaultNamespace("critical_hit")));
    }

    @Override
    public @NotNull ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        double wayX = entity.getX() - this.x;
        double wayY = entity.getY() + entity.getEyeHeight() - this.y;
        double wayZ = entity.getZ() - this.z;
        int left = this.lifetime - this.age;
        if (left < this.lifetime / 2) {
            this.xd = wayX / left;
            this.yd = wayY / left;
            this.zd = wayZ / left;
        }
        this.move(this.xd, this.yd, this.zd);
        if (++this.age >= this.lifetime) this.remove();
    }

    public static class Provider implements ParticleProvider<FlyingBloodParticleOptions> {
        @Override
        public @Nullable Particle createParticle(@NotNull FlyingBloodParticleOptions options, @NotNull ClientLevel level, double x, double y, double z, double xs, double ys, double zs) {
            Entity e = level.getEntity(options.entity());
            return e == null ? null : new FlyingBloodParticle(level, x, y, z, e, options.direct());
        }
    }
}
