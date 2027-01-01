package org.cneko.justarod.item.medical;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.packet.XRayScanScreenPayload;

import java.util.function.Consumer;

public final class AbdomenScannerItem extends Item {
    public AbdomenScannerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player user, InteractionHand hand) {
        return scan(user, user);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity entity, InteractionHand hand) {
        return entity instanceof Player target ? scan(user, target) : InteractionResult.PASS;
    }

    private InteractionResult scan(Player user, Player target) {
        if (user instanceof ServerPlayer viewer) {
            user.level().playSound(null, target.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(),
                    SoundSource.PLAYERS, 0.5f, 1.4f);
            ServerPlayNetworking.send(viewer, new XRayScanScreenPayload(target.getId()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> adder, TooltipFlag flag) {
        adder.accept(Component.translatable("item.justarod.abdomen_scanner.hint").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, display, adder, flag);
    }
}
