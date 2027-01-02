package org.cneko.justarod.config;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.Justarod;

/** Ownership of registered content. Shared player scaling and its candies are always available. */
public final class RoleModules {
    private RoleModules() {}

    public static boolean disabled(ItemStack stack) {
        return JRConfig.moduleSettings() != JRConfig.ALL_MODULES && !stack.isEmpty()
                && disabled(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static boolean disabled(ResourceLocation id) {
        if (id == null || !Justarod.MODID.equals(id.getNamespace())) return false;
        String path = id.getPath();
        if (path.startsWith("ascaris") || path.equals("abdomen_scanner") || path.equals("body_infiltrator")
                || path.equals("size_lock_candy") || path.equals("pagoda_candy") || path.equals("albendazole")) return !JRConfig.ascarisEnabled();
        if (path.startsWith("maggot") || path.equals("live_maggot_bowl")) return !JRConfig.maggotEnabled();
        return switch (path) {
            case "cockroach", "thrown_slipper", "blue_white_slipper", "insecticide_spray",
                    "roach_glue_trap", "amber_chitin_plate" -> !JRConfig.roachEnabled();
            default -> false;
        };
    }

    public static boolean disabled(EntityType<?> type) {
        return JRConfig.moduleSettings() != JRConfig.ALL_MODULES && disabled(EntityType.getKey(type));
    }

    /** Test the serialized id before instantiating any entity, including its riders. */
    public static boolean disabledEntity(CompoundTag tag) {
        String id = tag.getString("id");
        return id.startsWith(Justarod.MODID + ":") && disabled(ResourceLocation.tryParse(id));
    }

    public static boolean containsDisabled(CompoundTag tag) {
        if (disabledEntity(tag)) return true;
        if (tag.contains("Passengers", Tag.TAG_LIST)) {
            for (Tag passenger : tag.getList("Passengers", Tag.TAG_COMPOUND)) {
                if (containsDisabled((CompoundTag) passenger)) return true;
            }
        }
        return false;
    }
}
