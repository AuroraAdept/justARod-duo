package org.cneko.justarod.item.medical;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.cneko.justarod.config.JRConfig;

import java.util.List;

/** AscarisEntity handles feeding. This item is deliberately inedible for the player. */
public final class SizeLockCandyItem extends Item {
    public SizeLockCandyItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        if (JRConfig.ascarisEnabled()) {
            tooltip.add(Component.translatable("item.justarod.size_lock_candy.hint").withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("item.justarod.size_lock_candy.effect").withStyle(ChatFormatting.GRAY));
        }
    }
}
