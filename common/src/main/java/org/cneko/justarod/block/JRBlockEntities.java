package org.cneko.justarod.block;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.maggot.MaggotCookingPotBlockEntity;
import org.cneko.justarod.maggot.MaggotIncubatorBlockEntity;

public final class JRBlockEntities {
    public static final BlockEntityType<MaggotIncubatorBlockEntity> MAGGOT_INCUBATOR = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_incubator"),
            FabricBlockEntityTypeBuilder.create((pos, state) ->
                    new MaggotIncubatorBlockEntity(JRBlockEntities.MAGGOT_INCUBATOR, pos, state), JRBlocks.MAGGOT_INCUBATOR).build());
    public static final BlockEntityType<MaggotCookingPotBlockEntity> MAGGOT_COOKING_POT = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_cooking_pot"),
            FabricBlockEntityTypeBuilder.create((pos, state) ->
                    new MaggotCookingPotBlockEntity(JRBlockEntities.MAGGOT_COOKING_POT, pos, state), JRBlocks.MAGGOT_COOKING_POT).build());

    public static void init() {}
}
