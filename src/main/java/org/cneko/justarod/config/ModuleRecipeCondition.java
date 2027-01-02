package org.cneko.justarod.config;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.common.crafting.conditions.IConditionSerializer;
import org.cneko.justarod.Justarod;

import java.util.function.BooleanSupplier;

/** Keep registry entries for saved items, but skip disabled recipes during datapack loading. */
public enum ModuleRecipeCondition implements ICondition {
    ASCARIS("ascaris_enabled", JRConfig::ascarisEnabled),
    MAGGOT("maggot_enabled", JRConfig::maggotEnabled),
    ROACH("roach_enabled", JRConfig::roachEnabled);

    private final ResourceLocation id;
    private final BooleanSupplier enabled;

    ModuleRecipeCondition(String path, BooleanSupplier enabled) {
        this.id = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, path);
        this.enabled = enabled;
    }

    @Override public ResourceLocation getID() { return id; }
    @Override public boolean test(IContext context) { return enabled.getAsBoolean(); }

    public static void init() {
        for (ModuleRecipeCondition condition : values()) {
            CraftingHelper.register(new Serializer(condition));
        }
    }

    private record Serializer(ModuleRecipeCondition condition) implements IConditionSerializer<ModuleRecipeCondition> {
        @Override public ResourceLocation getID() { return condition.getID(); }
        @Override public ModuleRecipeCondition read(JsonObject json) { return condition; }
        @Override public void write(JsonObject json, ModuleRecipeCondition value) {}
    }
}
