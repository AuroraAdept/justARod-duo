package org.cneko.justarod.item.medical;

import net.minecraft.world.InteractionResultHolder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import net.minecraft.world.level.Level;
import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.config.JRConfig;

public final class DewormerItem extends Item {
    private final int drug;

    public DewormerItem(Properties properties, int drug) {
        super(properties);
        this.drug = drug;
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level, java.util.List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        if (!JRConfig.ascarisEnabled()) return;
        tooltip.add(Component.translatable(drug == AscarisInfectionController.DRUG_PAGODA
                ? "item.justarod.pagoda_candy.stage_two" : "item.justarod.albendazole.stage_two")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.justarod.dewormer.protection",
                AscarisInfectionController.protectionHours(drug)).withStyle(ChatFormatting.AQUA));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        return new InteractionResultHolder<>(administer(user.getItemInHand(hand), user, user), user.getItemInHand(hand));
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player player)) return InteractionResult.PASS;
        return administer(stack, user, player);
    }

    private InteractionResult administer(ItemStack stack, Player user, Player target) {
        if (!JRConfig.ascarisEnabled()) return InteractionResult.FAIL;
        if (user.level().isClientSide) return InteractionResult.SUCCESS;
        if (!AscarisInfectionController.administerDewormer(target, drug, user)) return InteractionResult.FAIL;
        if (!user.isCreative()) stack.shrink(1);
        return InteractionResult.SUCCESS;
    }
}
