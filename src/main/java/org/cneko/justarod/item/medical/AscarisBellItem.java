package org.cneko.justarod.item.medical;

import net.minecraft.world.InteractionResultHolder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import net.minecraft.world.level.Level;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.ascaris.AscarisHostController;
import org.cneko.justarod.ascaris.AscarisPoseState;
import org.cneko.justarod.sound.JRSounds;
import org.cneko.justarod.config.JRConfig;

import java.util.function.Consumer;

public final class AscarisBellItem extends Item {
    public AscarisBellItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level world, Player user, InteractionHand hand) {
        if (!JRConfig.ascarisEnabled()) return InteractionResultHolder.pass(user.getItemInHand(hand));
        if (!(world instanceof ServerLevel level) || !(user instanceof ServerPlayer player)) return new InteractionResultHolder<>(InteractionResult.SUCCESS, user.getItemInHand(hand));
        player.getCooldowns().addCooldown(this, 20);
        boolean hosted = AscarisHostController.hasHostedAscaris(player);
        if (player.isShiftKeyDown() && hosted) {
            AscarisHostController.summonFromHostBody(player, false, false);
            return new InteractionResultHolder<>(InteractionResult.SUCCESS, user.getItemInHand(hand));
        }
        level.playSound(null, player.blockPosition(), JRSounds.ASCARIS_BELL, SoundSource.PLAYERS, 0.9f, 1.15f);
        var nearby = level.getEntitiesOfClass(AscarisEntity.class, player.getBoundingBox().inflate(64.0),
                a -> a.isAlive() && a.isTame() && a.isOwnedBy(player));
        if (nearby.isEmpty()) {
            if (hosted) AscarisHostController.summonFromHostBody(player, false, false);
            else player.displayClientMessage(Component.literal("§7叮铃~ 附近 64 格内没有回应你的粉白蛔虫娘。"), true);
            return new InteractionResultHolder<>(InteractionResult.SUCCESS, user.getItemInHand(hand));
        }

        var drops = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(9.0),
                drop -> drop.isAlive() && !drop.getItem().isEmpty() && !AscarisEntity.isDewormer(drop.getItem()));
        boolean fetched = false;
        for (AscarisEntity a : nearby) {
            if (a.getPoseState() == AscarisPoseState.TAIL_WRAP) a.releaseTailWrap(false);
            a.setOrderedToSit(false);
            if (a.isDormantDowned() || a.distanceToSqr(player) > 100.0) {
                a.teleportTo(player.getX() + 1.1, player.getY(), player.getZ() + 1.1);
            }
            if (a.isDormantDowned()) {
                a.setHealth(Math.max(a.getHealth(), 6.0f));
                a.wakeFromDormant(level, "bell");
            }
            if (!fetched && !drops.isEmpty()) fetched = a.tryFetchNearbyItem(level, drops.get(0));
            a.playTransientPose(AscarisPoseState.WAVE, 56);
            level.sendParticles(ParticleTypes.HEART, a.getX(), a.getY() + 1.2, a.getZ(), 5, 0.3, 0.2, 0.3, 0.02);
        }
        nearby.get(0).playVoice(JRSounds.ASCARIS_VOICE_GREET, 0.9f, 36, true);
        if (!fetched) player.displayClientMessage(Component.literal("§d叮铃~ 召回了 " + nearby.size() + " 只粉白蛔虫娘！"), true);
        return new InteractionResultHolder<>(InteractionResult.SUCCESS, user.getItemInHand(hand));
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level, java.util.List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.justarod.ascaris_bell.hint_air").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.justarod.ascaris_bell.hint_entity").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
