package de.teamlapen.vampirism;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class Feeding {
    private static final DustParticleOptions BLOOD_DUST = new DustParticleOptions(new Vector3f(0.55f, 0f, 0.02f), 0.9f);
    private static final int PLAYER_STEP = 4;
    private static final int MOB_STEP = 10;
    private static final int XP_PER_BLOOD = 4;
    private static final float START_RATE = 1f;
    private static final float RATE_GROWTH = 1.07f;
    private static final float MAX_RATE = 24f;

    private Feeding() {
    }

    public static void start(ServerPlayer biter, int targetId) {
        VampireData data = biter.getData(ModRegistry.VAMPIRE);
        if (!data.vampire || biter.isSpectator() || data.isFeeding()) return;
        Entity entity = biter.level().getEntity(targetId);
        if (!(entity instanceof LivingEntity target) || !inReach(biter, target) || !canBite(biter, target)) return;
        data.feedTarget = target.getId();
        data.feedTicks = 0;
        data.drainRate = START_RATE;
        data.xpBuffer = 0;
        data.nextHeartbeat = 6;
        data.dirty = true;
        biter.level().playSound(null, biter.getX(), biter.getY(), biter.getZ(), ModRegistry.BITE_SOUND.get(), SoundSource.PLAYERS, 0.3f, 0.9f + biter.getRandom().nextFloat() * 0.1f);
        if (target instanceof ServerPlayer victim) {
            victim.displayClientMessage(Component.translatable("message.vampirism.being_drained", biter.getDisplayName()), true);
        }
        hold(biter, target);
    }

    public static void stop(ServerPlayer biter) {
        VampireData data = biter.getData(ModRegistry.VAMPIRE);
        if (!data.isFeeding()) return;
        data.feedTarget = -1;
        data.dirty = true;
    }

    public static void tick(ServerPlayer biter, VampireData data) {
        Entity entity = biter.level().getEntity(data.feedTarget);
        if (!(entity instanceof LivingEntity target) || !target.isAlive() || !inReach(biter, target) || !data.vampire || biter.isSpectator()) {
            stop(biter);
            return;
        }
        if (data.feedTicks >= data.nextHeartbeat) {
            float progress = target instanceof Player ? progress(data) : 0.3f;
            heartbeat(biter, target, progress);
            data.nextHeartbeat = data.feedTicks + Math.round(26 - 14 * progress);
        }
        if (data.feedTicks % 40 == 20) {
            biter.playNotifySound(SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.12f, 0.7f + biter.getRandom().nextFloat() * 0.1f);
        }
        if (data.feedTicks % 10 == 0) hold(biter, target);
        data.feedTicks++;
        if (target instanceof Player victim) {
            if (data.feedTicks % PLAYER_STEP == 0) drainPlayer(biter, data, victim);
        } else if (data.feedTicks % MOB_STEP == 0) {
            drainMob(biter, data, target);
        }
    }

    private static void drainPlayer(ServerPlayer biter, VampireData data, Player victim) {
        if (victim.isCreative() || victim.isSpectator()) {
            stop(biter);
            return;
        }
        int want = Math.max(1, (int) data.drainRate);
        int taken = Experience.drain(victim, want);
        if (taken <= 0) {
            biter.displayClientMessage(Component.translatable("message.vampirism.drained"), true);
            stop(biter);
            return;
        }
        data.drainRate = Math.min(MAX_RATE, data.drainRate * RATE_GROWTH);
        biter.giveExperiencePoints(taken);
        data.xpBuffer += taken;
        int bloodGained = data.xpBuffer / XP_PER_BLOOD;
        data.xpBuffer %= XP_PER_BLOOD;
        if (bloodGained > 0) gainBlood(biter, data, bloodGained, bloodGained * 0.8f);
        victim.causeFoodExhaustion(0.4f);
        flow(biter, victim, Math.min(12, 2 + taken / 2));
        if (data.feedTicks % (PLAYER_STEP * 3) == 0) {
            biter.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.05f, 0.5f + progress(data) * 0.8f);
        }
    }

    private static float progress(VampireData data) {
        return Math.max(0f, Math.min(1f, (data.drainRate - START_RATE) / (MAX_RATE - START_RATE)));
    }

    private static void heartbeat(ServerPlayer biter, LivingEntity target, float progress) {
        float pitch = 0.95f + progress * 0.2f;
        biter.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.35f, pitch);
        if (target instanceof ServerPlayer victim) {
            victim.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.35f, pitch);
        }
    }

    private static void drainMob(ServerPlayer biter, VampireData data, LivingEntity target) {
        int blood = mobBlood(target);
        if (blood <= 0) {
            stop(biter);
            return;
        }
        if (data.blood >= VampireData.MAX_BLOOD && !hasBottleSpace(biter)) {
            stop(biter);
            return;
        }
        target.setData(ModRegistry.MOB_BLOOD, blood - 1);
        int gained = target instanceof AgeableMob ageable && ageable.isBaby() && biter.getRandom().nextInt(3) != 0 ? 0 : 1;
        if (gained > 0) gainBlood(biter, data, gained, 0.5f);
        biter.giveExperiencePoints(1);
        target.setLastHurtByMob(biter);
        flow(biter, target, 3);
        if (blood - 1 <= 0) {
            target.hurt(biter.damageSources().playerAttack(biter), Float.MAX_VALUE);
            stop(biter);
        }
    }

    public static int mobBlood(LivingEntity target) {
        int blood = target.getData(ModRegistry.MOB_BLOOD);
        if (blood < 0) {
            blood = maxMobBlood(target);
            target.setData(ModRegistry.MOB_BLOOD, blood);
        }
        return blood;
    }

    public static int maxMobBlood(LivingEntity target) {
        ModRegistry.EntityBlood entry = target.getType().builtInRegistryHolder().getData(ModRegistry.ENTITY_BLOOD);
        if (entry != null) return entry.blood();
        if (target.getType().is(EntityTypeTags.UNDEAD) || target instanceof WitherBoss) return 0;
        if (!(target instanceof PathfinderMob)) return 0;
        return Math.max(1, Math.min(20, Math.round(target.getMaxHealth() / 2f)));
    }

    private static boolean canBite(ServerPlayer biter, LivingEntity target) {
        if (target == biter) return false;
        if (target instanceof Player victim) {
            if (victim.isCreative() || victim.isSpectator()) return false;
            if (!biter.server.isPvpAllowed() || !biter.canHarmPlayer(victim)) return false;
            if (Experience.total(victim) <= 0) {
                biter.displayClientMessage(Component.translatable("message.vampirism.drained"), true);
                return false;
            }
            return true;
        }
        return mobBlood(target) > 0;
    }

    private static boolean inReach(Player biter, LivingEntity target) {
        double reach = biter.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) + 1;
        return biter.distanceTo(target) <= reach;
    }

    private static void hold(Player biter, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 7, false, false));
        if (target instanceof Player victim) victim.getData(ModRegistry.VAMPIRE).heldTicks = 15;
        biter.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 4, false, false));
    }

    private static void flow(Player biter, LivingEntity source, int count) {
        if (!(biter.level() instanceof ServerLevel level)) return;
        Vec3 mouth = biter.getEyePosition().subtract(0, 0.15, 0);
        Vec3 from = source.position().add(0, source.getBbHeight() * 0.75, 0);
        Vec3 offset = from.subtract(mouth);
        for (int i = 0; i < count; i++) {
            double jitter = 0.25;
            level.sendParticles(ParticleTypes.ENCHANT, mouth.x, mouth.y, mouth.z, 0, offset.x + (level.random.nextDouble() - 0.5) * jitter, offset.y + (level.random.nextDouble() - 0.5) * jitter, offset.z + (level.random.nextDouble() - 0.5) * jitter, 1);
        }
        level.sendParticles(BLOOD_DUST, from.x, from.y, from.z, Math.max(1, count / 3), 0.15, 0.1, 0.15, 0);
    }

    private static void gainBlood(ServerPlayer biter, VampireData data, int amount, float saturation) {
        int spare = data.addBlood(amount, saturation);
        data.dirty = true;
        if (spare > 0) fillBottles(biter, spare);
    }

    private static boolean hasBottleSpace(Player player) {
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(Items.GLASS_BOTTLE)) return true;
            if (stack.is(ModRegistry.BLOOD_BOTTLE.get()) && BloodBottleItem.getBlood(stack) < BloodBottleItem.CAPACITY) return true;
        }
        return false;
    }

    private static void fillBottles(Player player, int amount) {
        for (ItemStack stack : player.getInventory().items) {
            if (amount <= 0) return;
            if (stack.is(ModRegistry.BLOOD_BOTTLE.get())) {
                int have = BloodBottleItem.getBlood(stack);
                int add = Math.min(amount, BloodBottleItem.CAPACITY - have);
                if (add > 0) {
                    stack.set(ModRegistry.BLOOD.get(), have + add);
                    amount -= add;
                }
            }
        }
        while (amount > 0) {
            int slot = -1;
            for (int i = 0; i < player.getInventory().items.size(); i++) {
                if (player.getInventory().items.get(i).is(Items.GLASS_BOTTLE)) {
                    slot = i;
                    break;
                }
            }
            if (slot < 0) return;
            int add = Math.min(amount, BloodBottleItem.CAPACITY);
            player.getInventory().items.get(slot).shrink(1);
            ItemStack filled = BloodBottleItem.filled(add);
            if (!player.getInventory().add(filled)) player.drop(filled, false);
            amount -= add;
        }
    }
}
