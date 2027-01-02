package org.cneko.justarod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.cneko.justarod.JRAttributes;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.scale.CuteScaleController;

import java.util.List;

/** The size is the saved player attribute itself, shared with commands and the existing scale controls. */
public final class ScaleCandyItem extends Item {
    private static final int SCALE_UNITS = 100_000;
    private final int step;

    public ScaleCandyItem(Properties props, int step) {
        super(props.food(new FoodProperties.Builder().nutrition(1).saturationMod(0.1f).alwaysEat().fast().build()));
        if (step < -1 || step > 1) throw new IllegalArgumentException("Invalid candy step " + step);
        this.step = step;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        String description = step == 0 ? "reset" : step < 0 ? "shrink" : "grow";
        tooltip.add(Component.translatable("item.justarod.scale_candy." + description).withStyle(ChatFormatting.AQUA));
        if (step != 0) {
            tooltip.add(Component.translatable("item.justarod.scale_candy.hint").withStyle(ChatFormatting.GRAY));
        }
        if (JRConfig.ascarisEnabled()) {
            tooltip.add(Component.translatable("item.justarod.scale_candy.feed").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    /** Shared with feeding. Keep non-tenth sizes such as 0.38 without accumulating float drift. */
    public float targetScale(double current, float min, float max) {
        return (float) nextScale(current, min, max);
    }

    private double nextScale(double current, float min, float max) {
        if (step == 0) return Mth.clamp(1.0f, min, max);
        long units = Math.round(Mth.clamp(current, min, max) * SCALE_UNITS);
        long next = units + step * (SCALE_UNITS / 10);
        return Mth.clamp((double) next / SCALE_UNITS, min, max);
    }

    private double target(Player player) {
        return nextScale(player.getAttributeBaseValue(JRAttributes.PLAYER_CUTE_SCALE),
                CuteScaleController.MIN_SCALE, CuteScaleController.MAX_SCALE);
    }

    private boolean canEat(Player player, double target) {
        if (!player.isAlive() || player.isSpectator()) return false;
        String reason;
        if (player.isPassenger() || player.level().dimension().equals(BodyWorld.DIMENSION)) {
            reason = "busy";
        } else if (player.getAttributeBaseValue(JRAttributes.PLAYER_CUTE_SCALE) == target) {
            reason = "same";
        } else if (!CuteScaleController.hasSpaceAtScale(player, target)) {
            reason = "blocked";
        } else {
            return true;
        }
        if (!player.level().isClientSide) {
            player.displayClientMessage(Component.translatable("message.justarod.scale_candy." + reason)
                    .withStyle(ChatFormatting.YELLOW), true);
        }
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!canEat(player, target(player))) return InteractionResultHolder.fail(stack);
        // Vanilla Player.canEat rejects creative players even with the alwaysEat food flag in 1.20.1.
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        // Eating takes 16 ticks. A rider may have mounted or moved under a ceiling in the meantime.
        if (level.isClientSide || stack.isEmpty() || !(user instanceof Player player)) return stack;
        double target = target(player);
        if (!canEat(player, target)) return stack;
        CuteScaleController.setCuteScaleImmediate(player, target);
        String label = target == (int) target ? Integer.toString((int) target) : Double.toString(target);
        player.displayClientMessage(Component.translatable("message.justarod.scale_candy.changed", label)
                .withStyle(ChatFormatting.AQUA), true);
        return super.finishUsingItem(stack, level, user);
    }
}
