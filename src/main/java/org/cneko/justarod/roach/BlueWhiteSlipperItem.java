package org.cneko.justarod.roach;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.cneko.justarod.config.JRConfig;

import java.util.List;

/** 蓝白人字拖可以近战拍扁蟑螂娘，也能右键飞掷并捡回。 */
public class BlueWhiteSlipperItem extends Item {
    public BlueWhiteSlipperItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity target) {
        if (!JRConfig.roachEnabled()) return false;
        // 家人免疫主人的拖鞋伤害，原版此时不会调用 hurtEnemy，需单独触发玩闹反应。
        if (target instanceof CockroachEntity roach && roach.isAlive() && roach.isFamily() && roach.isOwnedBy(player)) {
            if (!player.level().isClientSide) {
                hurtEnemy(stack, roach, player);
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!JRConfig.roachEnabled()) return false;
        if (target instanceof CockroachEntity roach) {
            roach.onSlappedBySlipper(attacker instanceof Player p ? p : null);
        }
        stack.hurtAndBreak(1, attacker, entity -> entity.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!JRConfig.roachEnabled()) return InteractionResultHolder.pass(stack);
        if (level instanceof ServerLevel sl) {
            ThrownSlipperEntity projectile = new ThrownSlipperEntity(sl, player, stack);
            projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 1.35f, 1.0f);
            if (!sl.addFreshEntity(projectile)) {
                return InteractionResultHolder.fail(stack);
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        level.playSound(player, player.getX(), player.getY(), player.getZ(),
                SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 0.7f, 0.85f);
        player.getCooldowns().addCooldown(this, 12);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.justarod.blue_white_slipper.hint").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
