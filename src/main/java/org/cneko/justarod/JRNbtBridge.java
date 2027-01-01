package org.cneko.justarod;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/** Namespaced data for the player and portable items. An absent key retains its gameplay default. */
public final class JRNbtBridge {
    private static final String DATA_KEY = "JustARodData";

    private JRNbtBridge() {}

    public static void store(CompoundTag data, CompoundTag out) {
        if (data == null || data.isEmpty()) out.remove(DATA_KEY);
        else out.put(DATA_KEY, data);
    }

    public static CompoundTag read(CompoundTag in) {
        return in.getCompound(DATA_KEY);
    }

    public static CompoundTag itemData(ItemStack stack) {
        CompoundTag tag = stack.getTagElement(DATA_KEY);
        return tag == null ? new CompoundTag() : tag.copy();
    }

    public static void setItemData(ItemStack stack, CompoundTag tag) {
        if (tag == null || tag.isEmpty()) stack.removeTagKey(DATA_KEY);
        else stack.addTagElement(DATA_KEY, tag);
    }

    public static int getIntOr(CompoundTag tag, String key, int fallback) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getInt(key) : fallback;
    }

    public static float getFloatOr(CompoundTag tag, String key, float fallback) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getFloat(key) : fallback;
    }

    public static double getDoubleOr(CompoundTag tag, String key, double fallback) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getDouble(key) : fallback;
    }

    public static long getLongOr(CompoundTag tag, String key, long fallback) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getLong(key) : fallback;
    }

    public static boolean getBooleanOr(CompoundTag tag, String key, boolean fallback) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getBoolean(key) : fallback;
    }

    public static String getStringOr(CompoundTag tag, String key, String fallback) {
        return tag.contains(key, Tag.TAG_STRING) ? tag.getString(key) : fallback;
    }
}
