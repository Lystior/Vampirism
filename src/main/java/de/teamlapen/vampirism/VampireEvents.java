package de.teamlapen.vampirism;

import de.teamlapen.vampirism.network.SyncVampirePayload;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class VampireEvents {
    private static final ResourceLocation HEALTH_ID = VampirismMod.id("vampire_health");
    private static final ResourceLocation DAMAGE_ID = VampirismMod.id("vampire_damage");
    private static final double BONUS_HEALTH = 4;
    private static final double BONUS_DAMAGE = 1;

    private VampireEvents() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        VampireCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        VampireData data = player.getData(ModRegistry.VAMPIRE);
        applyModifiers(player, data.vampire);
        if (data.heldTicks > 0) data.heldTicks--;
        if (data.vampire) {
            tickBlood(player, data);
            if (data.isFeeding()) Feeding.tick(player, data);
        } else if (data.isFeeding()) {
            Feeding.stop(player);
        }
        sync(player, data, false);
    }

    @SubscribeEvent
    public static void onUseStart(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ItemStack stack = event.getItem();
        if (stack.is(ModRegistry.BLOOD_BOTTLE.get())) return;
        FoodProperties food = stack.getFoodProperties(player);
        if (food == null) return;
        VampireData data = player.getData(ModRegistry.VAMPIRE);
        if (data.vampire && data.blood >= VampireData.MAX_BLOOD && !food.canAlwaysEat()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack stack = event.getItem();
        if (stack.is(ModRegistry.BLOOD_BOTTLE.get())) return;
        FoodProperties food = stack.getFoodProperties(player);
        if (food == null) return;
        VampireData data = player.getData(ModRegistry.VAMPIRE);
        if (!data.vampire) return;
        data.addBlood(food.nutrition(), food.saturation());
        data.dirty = true;
        player.getFoodData().setFoodLevel(10);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player, player.getData(ModRegistry.VAMPIRE), true);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        VampireData data = player.getData(ModRegistry.VAMPIRE);
        if (!event.isEndConquered()) data.reset();
        data.feedTarget = -1;
        sync(player, data, true);
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        VampireData data = player.getData(ModRegistry.VAMPIRE);
        if (data.isFeeding()) Feeding.stop(player);
        sync(player, data, true);
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity entity) || entity.level().isClientSide || entity instanceof Player) return;
        if (entity.tickCount % 40 != 8 || !entity.hasData(ModRegistry.MOB_BLOOD)) return;
        int blood = entity.getData(ModRegistry.MOB_BLOOD);
        int max = Feeding.maxMobBlood(entity);
        if (blood < 0 || blood >= max) return;
        if (blood < max * 0.5f) {
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 41));
            entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 41, 1));
        }
        if (entity.getRandom().nextInt(6) == 0) entity.setData(ModRegistry.MOB_BLOOD, blood + 1);
    }

    public static void setVampire(ServerPlayer player, boolean vampire) {
        VampireData data = player.getData(ModRegistry.VAMPIRE);
        if (data.vampire == vampire) return;
        if (data.isFeeding()) Feeding.stop(player);
        data.vampire = vampire;
        data.reset();
        applyModifiers(player, vampire);
        if (vampire) {
            player.setHealth(player.getMaxHealth());
        } else {
            FoodData food = player.getFoodData();
            food.setFoodLevel(20);
            food.setSaturation(5f);
        }
        sync(player, data, true);
    }

    private static void tickBlood(ServerPlayer player, VampireData data) {
        FoodData food = player.getFoodData();
        data.addExhaustion(food.getExhaustionLevel());
        food.setExhaustion(0);
        food.setFoodLevel(data.blood > 6 ? 10 : 6);
        Difficulty difficulty = player.level().getDifficulty();
        if (data.exhaustion > 4f) {
            data.exhaustion -= 4f;
            if (data.saturation > 0) {
                data.saturation = Math.max(data.saturation - 1f, 0f);
            } else if (difficulty != Difficulty.PEACEFUL) {
                data.blood = Math.max(data.blood - 1, 0);
            }
            data.dirty = true;
        }
        if (difficulty == Difficulty.PEACEFUL && data.blood < VampireData.MAX_BLOOD && player.tickCount % 20 == 0) {
            data.blood++;
            data.dirty = true;
        }
        boolean regen = player.level().getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION);
        if (regen && data.saturation > 0 && player.isHurt() && data.blood >= VampireData.MAX_BLOOD) {
            if (++data.bloodTimer >= 10) {
                float f = Math.min(data.saturation, 6f);
                player.heal(f / 6f);
                data.addExhaustion(f);
                data.bloodTimer = 0;
            }
        } else if (regen && data.blood >= 12 && player.isHurt()) {
            if (++data.bloodTimer >= 50) {
                player.heal(1f);
                data.addExhaustion(5f);
                data.bloodTimer = 0;
            }
        } else if (regen && data.blood > 0 && player.isHurt()) {
            if (++data.bloodTimer >= 160) {
                player.heal(1f);
                data.addExhaustion(3f);
                data.bloodTimer = 0;
            }
        } else if (data.blood <= 0 && !player.isCreative() && !player.isSpectator()) {
            if (++data.bloodTimer >= 80) {
                if (player.getHealth() > 10f || difficulty == Difficulty.HARD || player.getHealth() > 1f && difficulty == Difficulty.NORMAL) {
                    player.hurt(player.damageSources().starve(), 1f);
                }
                data.bloodTimer = 0;
            }
        } else {
            data.bloodTimer = 0;
        }
    }

    private static void applyModifiers(Player player, boolean vampire) {
        boolean changed = setModifier(player, Attributes.MAX_HEALTH, HEALTH_ID, BONUS_HEALTH, vampire);
        setModifier(player, Attributes.ATTACK_DAMAGE, DAMAGE_ID, BONUS_DAMAGE, vampire);
        if (changed && player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    private static boolean setModifier(Player player, Holder<Attribute> attribute, ResourceLocation id, double amount, boolean present) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null || instance.hasModifier(id) == present) return false;
        if (present) {
            instance.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
        } else {
            instance.removeModifier(id);
        }
        return true;
    }

    private static void sync(ServerPlayer player, VampireData data, boolean force) {
        boolean feeding = data.isFeeding();
        boolean held = data.isHeld();
        if (!force && !data.dirty && data.blood == data.lastSentBlood && data.vampire == data.lastSentVampire && feeding == data.lastSentFeeding && held == data.lastSentHeld && Math.abs(data.saturation - data.lastSentSaturation) < 0.01f) return;
        data.dirty = false;
        data.lastSentBlood = data.blood;
        data.lastSentSaturation = data.saturation;
        data.lastSentVampire = data.vampire;
        data.lastSentFeeding = feeding;
        data.lastSentHeld = held;
        PacketDistributor.sendToPlayer(player, new SyncVampirePayload(data.vampire, data.blood, data.saturation, data.feedTarget, held));
    }
}
