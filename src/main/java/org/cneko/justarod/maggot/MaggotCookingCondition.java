package org.cneko.justarod.maggot;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.common.crafting.conditions.IConditionSerializer;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.config.JRConfig;

public record MaggotCookingCondition() implements ICondition {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "maggot_cooking");

    @Override public ResourceLocation getID() { return ID; }

    @Override public boolean test(IContext context) { return JRConfig.isMaggotCookingEnabled(); }

    public static void init() {
        CraftingHelper.register(new IConditionSerializer<MaggotCookingCondition>() {
            @Override public ResourceLocation getID() { return ID; }
            @Override public MaggotCookingCondition read(JsonObject json) { return new MaggotCookingCondition(); }
            @Override public void write(JsonObject json, MaggotCookingCondition value) {}
        });
    }
}
