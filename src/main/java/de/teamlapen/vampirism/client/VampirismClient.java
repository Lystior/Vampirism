package de.teamlapen.vampirism.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import de.teamlapen.vampirism.BloodBottleItem;
import de.teamlapen.vampirism.Feeding;
import de.teamlapen.vampirism.ModRegistry;
import de.teamlapen.vampirism.VampireData;
import de.teamlapen.vampirism.VampirismMod;
import de.teamlapen.vampirism.network.BitePayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.multiplayer.PlayerInfo;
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
            } else if (event.getName().equals(VanillaGuiLayers.CROSSHAIR) && renderFangs(event.getGuiGraphics())) {
                event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void onFov(ComputeFovModifierEvent event) {
            if (ClientVampire.held) event.setNewFovModifier(1f);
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
        float alpha = ClientVampire.feeding ? 0.6f + 0.35f * (float) Math.sin(mc.gui.getGuiTicks() * 0.3f) : 0.9f;
        RenderSystem.enableBlend();
        graphics.setColor(0.85f, 0.05f, 0.08f, alpha);
        graphics.blitSprite(FANG, left, top, 16, 10);
        graphics.setColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
        return true;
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
