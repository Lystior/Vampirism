package de.teamlapen.vampirism;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.NotNull;

public class VampireData implements INBTSerializable<CompoundTag> {
    public static final int MAX_BLOOD = 20;

    public boolean vampire;
    public int blood = MAX_BLOOD;
    public float saturation = 5f;
    public float exhaustion;
    public int bloodTimer;

    public int feedTarget = -1;
    public int feedTicks;
    public float drainRate;
    public int xpBuffer;
    public int heldTicks;
    public int nextHeartbeat;

    public int lastSentBlood = -1;
    public float lastSentSaturation = -1;
    public boolean lastSentVampire;
    public boolean lastSentFeeding;
    public boolean lastSentHeld;
    public boolean dirty = true;

    public boolean isFeeding() {
        return feedTarget != -1;
    }

    public boolean isHeld() {
        return heldTicks > 0 || isFeeding();
    }

    public int addBlood(int amount, float saturationGain) {
        int add = Math.max(0, Math.min(amount, MAX_BLOOD - blood));
        blood += add;
        saturation = Math.min(saturation + saturationGain, blood);
        return amount - add;
    }

    public void addExhaustion(float amount) {
        exhaustion = Math.min(exhaustion + amount, 40f);
    }

    public void reset() {
        blood = MAX_BLOOD;
        saturation = 5f;
        exhaustion = 0;
        bloodTimer = 0;
        dirty = true;
    }

    @Override
    public @NotNull CompoundTag serializeNBT(HolderLookup.@NotNull Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("vampire", vampire);
        tag.putInt("blood", blood);
        tag.putFloat("saturation", saturation);
        tag.putFloat("exhaustion", exhaustion);
        tag.putInt("bloodTimer", bloodTimer);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, @NotNull CompoundTag tag) {
        vampire = tag.getBoolean("vampire");
        blood = tag.contains("blood") ? tag.getInt("blood") : MAX_BLOOD;
        saturation = tag.getFloat("saturation");
        exhaustion = tag.getFloat("exhaustion");
        bloodTimer = tag.getInt("bloodTimer");
        dirty = true;
    }
}
