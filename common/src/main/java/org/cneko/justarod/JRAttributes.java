package org.cneko.justarod;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

public final class JRAttributes {
    public static final Holder<Attribute> PLAYER_CUTE_SCALE = Registry.registerForHolder(
            BuiltInRegistries.ATTRIBUTE, Identifier.fromNamespaceAndPath(Justarod.MODID, "player.cute_scale"),
            new RangedAttribute("attribute.name.player.cute_scale", 1.0, 0.25, 4.0).setSyncable(true));

    public static void init() {}
}
