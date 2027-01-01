package org.cneko.justarod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

import static org.cneko.justarod.Justarod.MODID;

public final class JRIds {
    private JRIds() {
    }

    public static ResourceKey<Block> blockKey(String path) {
        return ResourceKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(MODID, path));
    }

    public static ResourceKey<Item> itemKey(String path) {
        return ResourceKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(MODID, path));
    }

    public static BlockBehaviour.Properties blockProps(String path) {
        return BlockBehaviour.Properties.of();
    }

    public static Item.Properties itemProps(String path) {
        return new Item.Properties();
    }
}
