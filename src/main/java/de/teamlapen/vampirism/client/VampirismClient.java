package de.teamlapen.vampirism.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import de.teamlapen.vampirism.BloodBottleItem;
import de.teamlapen.vampirism.Feeding;
import de.teamlapen.vampirism.VampireData;
import de.teamlapen.vampirism.VampirismMod;
import de.teamlapen.vampirism.network.BitePayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import de.teamlapen.vampirism.ModRegistry;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class VampirismClient {
    public static final KeyMapping BITE = new KeyMapping("keys.vampirism.suck", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "keys.vampirism.category");
    private static final ResourceLocation BLOOD_LAYER = VampirismMod.id("blood_bar");
    private static final ResourceLocation BACKGROUND = VampirismMod.id("blood_bar/background");
    private static final ResourceLocation QUARTER = VampirismMod.id("blood_bar/quarter");
    private static final ResourceLocation HALF = VampirismMod.id("blood_bar/half");
    private static final ResourceLocation THREE_QUARTER = VampirismMod.id("blood_bar/three_quarter");
    private static final ResourceLocation FULL = VampirismMod.id("blood_bar/full");
    private static final ResourceLocation FANG = VampirismMod.id("fang/fang");
    private static final ResourceLocation PROGRESS_BACKGROUND = VampirismMod.id("fang/progress_background");
    private static final ResourceLocation PROGRESS_FOREGROUND = VampirismMod.id("fang/progress_foreground");
    private static boolean biteHeld;

    private VampirismClient() {
    }

    @EventBusSubscriber(modid = VampirismMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> ItemProperties.register(ModRegistry.BLOOD_BOTTLE.get(), VampirismMod.id("blood"), (stack, level, entity, seed) -> BloodBottleItem.getBlood(stack) / (float) BloodBottleItem.CAPACITY));
        }

        @SubscribeEvent
        public static void onParticles(RegisterParticleProvidersEvent event) {
            event.registerSpecial(ModRegistry.FLYING_BLOOD.get(), new FlyingBloodParticle.Provider());
        }

        @SubscribeEvent
        public static void onKeys(RegisterKeyMappingsEvent event) {
            event.register(BITE);
        }

        @SubscribeEvent
        public static void onGuiLayers(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.FOOD_LEVEL, BLOOD_LAYER, VampirismClient::renderBloodBar);
        }
    }

    @EventBusSubscriber(modid = VampirismMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static final class GameEvents {
        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.getConnection() == null) {
                biteHeld = false;
                return;
            }
            if (ClientVampire.feeding) {
                if (ClientVampire.feedTicks % 20 == 0) spawnBiteParticles(mc);
                ClientVampire.feedTicks++;
            }
            boolean down = BITE.isDown() && mc.screen == null;
            if (down && !biteHeld) {
                biteHeld = true;
                if (ClientVampire.vampire && mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity target) {
                    PacketDistributor.sendToServer(new BitePayload(target.getId()));
                }
            } else if (!down && biteHeld) {
                biteHeld = false;
                PacketDistributor.sendToServer(new BitePayload(BitePayload.STOP));
            }
        }

        @SubscribeEvent
        public static void onRenderLayer(RenderGuiLayerEvent.Pre event) {
            if (!ClientVampire.vampire) return;
            if (event.getName().equals(VanillaGuiLayers.FOOD_LEVEL)) {
                event.setCanceled(true);
            } else if (event.getName().equals(VanillaGuiLayers.CROSSHAIR)) {
                renderFeedProgress(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
                if (renderFangs(event.getGuiGraphics())) event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void onFov(ComputeFovModifierEvent event) {
            if (ClientVampire.held) event.setNewFovModifier(1f + (event.getNewFovModifier() - 1f) * 0.4f);
        }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientVampire.reset();
            biteHeld = false;
        }
    }

    private static boolean renderFangs(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator() || !mc.options.getCameraType().isFirstPerson()) return false;
        if (!(mc.hitResult instanceof EntityHitResult hit) || !canBite(mc, hit.getEntity())) return false;
        int left = graphics.guiWidth() / 2 - 8;
        int top = graphics.guiHeight() / 2 - 4;
        RenderSystem.enableBlend();
        graphics.setColor(1f, 1f, 1f, 0.7f);
        graphics.blitSprite(FANG, left, top, 16, 10);
        RenderSystem.setShaderColor(1f, 0f, 0f, 0.8f);
        graphics.blitSprite(FANG, 16, 10, 0, 0, left, top, 16, 10);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
        return true;
    }

    private static void renderFeedProgress(GuiGraphics graphics, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientVampire.feeding || mc.player == null || mc.player.isSpectator() || !mc.options.getCameraType().isFirstPerson()) return;
        float progress = ((ClientVampire.feedTicks % 20) + partialTick) / 20f;
        int x = graphics.guiWidth() / 2 - 8;
        int y = graphics.guiHeight() / 2 - 7 + 16;
        int l = (int) (progress * 14.0F) + 2;
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        graphics.blitSprite(PROGRESS_BACKGROUND, x, y, 16, 2);
        graphics.blitSprite(PROGRESS_FOREGROUND, 16, 2, 0, 0, x, y, l, 2);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void spawnBiteParticles(Minecraft mc) {
        Player player = mc.player;
        Entity entity = mc.level.getEntity(ClientVampire.feedTarget);
        if (entity != null) {
            double dx = player.getX() - entity.getX(), dy = player.getY() - entity.getY(), dz = player.getZ() - entity.getZ();
            double x = entity.getX(), y = entity.getY(), z = entity.getZ();
            for (int i = 0; i < 10; i++) {
                mc.level.addParticle(ParticleTypes.CRIT, x, y, z, dx, dy, dz);
                x = entity.getX() + mc.level.random.nextGaussian();
                y = entity.getY() + mc.level.random.nextGaussian();
                z = entity.getZ() + mc.level.random.nextGaussian();
            }
        }
        for (int j = 0; j < 16; ++j) {
            Vec3 v = new Vec3((player.getRandom().nextFloat() - 0.5D) * 0.1D, Math.random() * 0.1D + 0.1D, 0.0D);
            v = v.xRot(-player.getXRot() * (float) Math.PI / 180F).yRot(-player.getYRot() * (float) Math.PI / 180F);
            double d0 = -player.getRandom().nextFloat() * 0.6D - 0.3D;
            Vec3 p = new Vec3((player.getRandom().nextFloat() - 0.5D) * 0.3D, d0, 0.6D);
            p = p.xRot(-player.getXRot() * (float) Math.PI / 180F).yRot(-player.getYRot() * (float) Math.PI / 180F);
            p = p.add(player.getX(), player.getY() + player.getEyeHeight(), player.getZ());
            mc.level.addParticle(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.APPLE)), p.x, p.y, p.z, v.x, v.y + 0.05D, v.z);
        }
    }

    private static boolean canBite(Minecraft mc, Entity entity) {
        if (!(entity instanceof LivingEntity target) || !target.isAlive() || target.isInvisible() || target == mc.player) return false;
        if (target instanceof Player other) {
            if (mc.getConnection() == null) return false;
            PlayerInfo info = mc.getConnection().getPlayerInfo(other.getUUID());
            return info != null && info.getGameMode() != GameType.CREATIVE && info.getGameMode() != GameType.SPECTATOR;
        }
        return Feeding.maxMobBlood(target) > 0;
    }

    private static void renderBloodBar(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientVampire.vampire || mc.player == null || mc.options.hideGui || mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return;
        if (mc.player.getVehicle() instanceof LivingEntity) return;
        int left = graphics.guiWidth() / 2 + 91;
        int top = graphics.guiHeight() - mc.gui.rightHeight;
        mc.gui.rightHeight += 10;
        int blood = Math.min(ClientVampire.blood, VampireData.MAX_BLOOD);
        int ticks = mc.gui.getGuiTicks();
        for (int i = 0; i < 10; ++i) {
            int idx = i * 2 + 1;
            int x = left - i * 8 - 9;
            int y = top;
            if (ClientVampire.saturation <= 0 && blood <= 4 && ticks % (blood * 3 + 1) == 0) {
                y += mc.player.getRandom().nextInt(3) - 1;
            }
            graphics.blitSprite(BACKGROUND, x, y, 9, 9);
            if (idx < blood) {
                graphics.blitSprite(FULL, x, y, 9, 9);
            } else if (idx == blood) {
                graphics.blitSprite(HALF, x, y, 9, 9);
            }
        }
    }
}
