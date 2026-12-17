package de.teamlapen.vampirism.client;

import de.teamlapen.vampirism.ModRegistry;
import de.teamlapen.vampirism.network.SyncVampirePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

public final class ClientVampire {
    public static boolean vampire;
    public static int blood = 20;
    public static float saturation;
    public static boolean feeding;
    public static int feedTarget = -1;
    public static boolean held;
    public static int feedTicks;
    private static SimpleSoundInstance feedingSound;

    private ClientVampire() {
    }

    public static void handle(SyncVampirePayload payload) {
        vampire = payload.vampire();
        blood = payload.blood();
        saturation = payload.saturation();
        feedTarget = payload.feedTarget();
        held = payload.held();
        boolean nowFeeding = feedTarget != -1;
        if (nowFeeding && !feeding) {
            feedTicks = 0;
            startSound();
        }
        if (!nowFeeding && feeding) stopSound();
        feeding = nowFeeding;
    }

    private static void startSound() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (feedingSound != null && mc.getSoundManager().isActive(feedingSound)) return;
        feedingSound = new SimpleSoundInstance(ModRegistry.FEEDING_SOUND.get().getLocation(), SoundSource.PLAYERS, 0.4f, 1f, mc.player.getRandom(), true, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        mc.getSoundManager().play(feedingSound);
    }

    private static void stopSound() {
        if (feedingSound != null) {
            Minecraft.getInstance().getSoundManager().stop(feedingSound);
            feedingSound = null;
        }
    }

    public static void reset() {
        stopSound();
        vampire = false;
        blood = 20;
        saturation = 0;
        feeding = false;
        feedTarget = -1;
        held = false;
    }
}
