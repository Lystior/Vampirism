package de.teamlapen.vampirism.client;

import de.teamlapen.vampirism.network.SyncVampirePayload;

public final class ClientVampire {
    public static boolean vampire;
    public static int blood = 20;
    public static float saturation;
    public static boolean feeding;
    public static boolean held;

    private ClientVampire() {
    }

    public static void handle(SyncVampirePayload payload) {
        vampire = payload.vampire();
        blood = payload.blood();
        saturation = payload.saturation();
        feeding = payload.feeding();
        held = payload.held();
    }

    public static void reset() {
        vampire = false;
        blood = 20;
        saturation = 0;
        feeding = false;
        held = false;
    }
}
