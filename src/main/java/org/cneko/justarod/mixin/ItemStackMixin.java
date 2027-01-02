package org.cneko.justarod.mixin;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.config.RoleModules;
import org.cneko.justarod.item.ScaleCandyItem;
import org.cneko.justarod.roach.RoachFamilyController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 保留消耗前的物品快照，包括最后一份食物。实际消耗和容器返回仍交给物品。 */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    // Existing stacks keep their full NBT and can be moved between inventories.
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void justarod$gateUse(Level level, Player player, InteractionHand hand,
                                  CallbackInfoReturnable<InteractionResultHolder<ItemStack>> ci) {
        ItemStack stack = (ItemStack) (Object) this;
        if (RoleModules.disabled(stack)) ci.setReturnValue(InteractionResultHolder.fail(stack));
    }

    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void justarod$gatePlacement(UseOnContext context, CallbackInfoReturnable<InteractionResult> ci) {
        if (RoleModules.disabled((ItemStack) (Object) this)) ci.setReturnValue(InteractionResult.FAIL);
    }

    @Inject(method = "interactLivingEntity", at = @At("HEAD"), cancellable = true)
    private void justarod$gateInteraction(Player player, LivingEntity entity, InteractionHand hand,
                                          CallbackInfoReturnable<InteractionResult> ci) {
        if (RoleModules.disabled((ItemStack) (Object) this)) ci.setReturnValue(InteractionResult.FAIL);
    }

    @Redirect(method = "finishUsingItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/Item;finishUsingItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack justarod$finishUsing(Item item, ItemStack stack, Level level, LivingEntity user) {
        if (RoleModules.disabled(stack)) return stack;
        if (item instanceof ScaleCandyItem || level.isClientSide || !(user instanceof Player player)
                || (!JRConfig.ascarisEnabled() && !JRConfig.roachEnabled())) {
            return item.finishUsingItem(stack, level, user);
        }
        ItemStack snapshot = stack.copy();
        ItemStack result = item.finishUsingItem(stack, level, user);
        if (!snapshot.isEmpty()) {
            if (JRConfig.ascarisEnabled()) AscarisInfectionController.onFinishConsuming(player, snapshot);
            if (JRConfig.roachEnabled()) RoachFamilyController.onPlayerFinishedEating(player, snapshot);
        }
        return result;
    }
}
