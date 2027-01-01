package org.cneko.justarod.item.medical;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.ascaris.AscarisInfectionController;

import java.util.function.Consumer;

public final class DewormerItem extends Item {
    private final int drug;

    public DewormerItem(Properties properties, int drug) {
        super(properties);
        this.drug = drug;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> adder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, adder, flag);
        adder.accept(Component.translatable(drug == AscarisInfectionController.DRUG_PAGODA
                ? "item.justarod.pagoda_candy.stage_two" : "item.justarod.albendazole.stage_two")
                .withStyle(ChatFormatting.GRAY));
        adder.accept(Component.translatable("item.justarod.dewormer.protection",
                AscarisInfectionController.protectionHours(drug)).withStyle(ChatFormatting.AQUA));
    }

    @Override
    public InteractionResult use(Level level, Player user, InteractionHand hand) {
        return administer(user.getItemInHand(hand), user, user);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player player)) return InteractionResult.PASS;
        return administer(stack, user, player);
    }

    private InteractionResult administer(ItemStack stack, Player user, Player target) {
        if (user.level().isClientSide()) return InteractionResult.SUCCESS;
        if (!AscarisInfectionController.administerDewormer(target, drug, user)) return InteractionResult.FAIL;
        if (!user.isCreative()) stack.shrink(1);
        return InteractionResult.SUCCESS;
    }
}
