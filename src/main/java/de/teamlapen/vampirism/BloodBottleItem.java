package de.teamlapen.vampirism;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class BloodBottleItem extends Item {
    public static final int CAPACITY = 9;

    public BloodBottleItem(Properties properties) {
        super(properties);
    }

    public static ItemStack filled(int amount) {
        ItemStack stack = new ItemStack(ModRegistry.BLOOD_BOTTLE.get());
        stack.set(ModRegistry.BLOOD.get(), Math.max(1, Math.min(CAPACITY, amount)));
        return stack;
    }

    public static int getBlood(ItemStack stack) {
        return stack.getOrDefault(ModRegistry.BLOOD.get(), CAPACITY);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        VampireData data = player.getData(ModRegistry.VAMPIRE);
        if (!data.vampire || data.blood >= VampireData.MAX_BLOOD) {
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public @NotNull ItemStack finishUsingItem(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) return stack;
        VampireData data = player.getData(ModRegistry.VAMPIRE);
        if (!data.vampire) return stack;
        int inBottle = getBlood(stack);
        int wanted = Math.min(inBottle, VampireData.MAX_BLOOD - data.blood);
        if (wanted <= 0) return stack;
        data.addBlood(wanted, wanted * 0.6f);
        data.dirty = true;
        int left = inBottle - wanted;
        if (left > 0) {
            stack.set(ModRegistry.BLOOD.get(), left);
            return stack;
        }
        if (player.getAbilities().instabuild) return stack;
        return ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE));
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack, @NotNull LivingEntity entity) {
        return 24;
    }

    @Override
    public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public @NotNull net.minecraft.sounds.SoundEvent getDrinkingSound() {
        return SoundEvents.HONEY_DRINK;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        tooltip.add(Component.translatable("item.vampirism.blood_bottle.fill", getBlood(stack), CAPACITY).withStyle(net.minecraft.ChatFormatting.DARK_RED));
    }
}
