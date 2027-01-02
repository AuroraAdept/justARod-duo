package org.cneko.justarod.mixin;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Checking for bait must not roll an unopened structure chest's loot or bypass player luck. */
@Mixin(RandomizableContainerBlockEntity.class)
public interface ContainerLootAccessor {
    @Accessor("lootTable")
    @Nullable ResourceLocation justarod$getLootTable();
}
