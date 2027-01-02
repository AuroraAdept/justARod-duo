package org.cneko.justarod.item.medical;

import net.minecraft.world.InteractionResultHolder;
import org.cneko.justarod.packet.JRPackets;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import net.minecraft.world.level.Level;
import org.cneko.justarod.packet.XRayScanScreenPayload;
import org.cneko.justarod.config.JRConfig;

import java.util.function.Consumer;

public final class AbdomenScannerItem extends Item {
    public AbdomenScannerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        return new InteractionResultHolder<>(scan(user, user), user.getItemInHand(hand));
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity entity, InteractionHand hand) {
        return entity instanceof Player target ? scan(user, target) : InteractionResult.PASS;
    }

    private InteractionResult scan(Player user, Player target) {
        if (!JRConfig.ascarisEnabled()) return InteractionResult.PASS;
        if (user instanceof ServerPlayer viewer) {
            user.level().playSound(null, target.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(),
                    SoundSource.PLAYERS, 0.5f, 1.4f);
            JRPackets.send(viewer, new XRayScanScreenPayload(target.getId()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level, java.util.List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.justarod.abdomen_scanner.hint").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
