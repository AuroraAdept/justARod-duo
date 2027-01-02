package org.cneko.justarod.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.roach.RoachFamilyController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 保留消耗前的物品快照，包括最后一份食物。实际消耗和容器返回仍交给物品。 */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @Redirect(method = "finishUsingItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/Item;finishUsingItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack justarod$finishUsing(Item item, ItemStack stack, Level level, LivingEntity user) {
        if (level.isClientSide || !(user instanceof Player player)) return item.finishUsingItem(stack, level, user);
        ItemStack snapshot = stack.copy();
        ItemStack result = item.finishUsingItem(stack, level, user);
        if (!snapshot.isEmpty()) {
            AscarisInfectionController.onFinishConsuming(player, snapshot);
            RoachFamilyController.onPlayerFinishedEating(player, snapshot);
        }
        return result;
    }
}
