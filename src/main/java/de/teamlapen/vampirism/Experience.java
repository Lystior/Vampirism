package de.teamlapen.vampirism;

import net.minecraft.world.entity.player.Player;

public final class Experience {
    private Experience() {
    }

    public static int pointsForLevel(int level) {
        if (level <= 16) return level * level + 6 * level;
        if (level <= 31) return (int) (2.5 * level * level - 40.5 * level + 360);
        return (int) (4.5 * level * level - 162.5 * level + 2220);
    }

    public static int total(Player player) {
        return pointsForLevel(player.experienceLevel) + Math.round(player.experienceProgress * player.getXpNeededForNextLevel());
    }

    public static int drain(Player player, int amount) {
        int remaining = Math.max(0, total(player) - amount);
        int taken = total(player) - remaining;
        int level = 0;
        while (pointsForLevel(level + 1) <= remaining) level++;
        player.experienceLevel = level;
        int into = remaining - pointsForLevel(level);
        player.experienceProgress = into / (float) player.getXpNeededForNextLevel();
        player.totalExperience = remaining;
        return taken;
    }
}
