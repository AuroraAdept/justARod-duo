package org.cneko.justarod.block;

import net.minecraftforge.registries.RegisterEvent;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.maggot.MaggotCookingPotBlockEntity;
import org.cneko.justarod.maggot.MaggotIncubatorBlockEntity;

public final class JRBlockEntities {
    public static final BlockEntityType<MaggotIncubatorBlockEntity> MAGGOT_INCUBATOR =
            BlockEntityType.Builder.of((pos, state) ->
                    new MaggotIncubatorBlockEntity(JRBlockEntities.MAGGOT_INCUBATOR, pos, state), JRBlocks.MAGGOT_INCUBATOR).build(null);
    public static final BlockEntityType<MaggotCookingPotBlockEntity> MAGGOT_COOKING_POT =
            BlockEntityType.Builder.of((pos, state) ->
                    new MaggotCookingPotBlockEntity(JRBlockEntities.MAGGOT_COOKING_POT, pos, state), JRBlocks.MAGGOT_COOKING_POT).build(null);

    public static void registerAll(RegisterEvent.RegisterHelper<BlockEntityType<?>> helper) {
        helper.register("maggot_incubator", MAGGOT_INCUBATOR);
        helper.register("maggot_cooking_pot", MAGGOT_COOKING_POT);
    }
}
