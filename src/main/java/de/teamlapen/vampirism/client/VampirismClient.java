package de.teamlapen.vampirism.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.teamlapen.vampirism.BloodBottleItem;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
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
            if (ClientVampire.vampire && event.getName().equals(VanillaGuiLayers.FOOD_LEVEL)) event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientVampire.reset();
            biteHeld = false;
        }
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
