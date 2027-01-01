package org.cneko.justarod;

import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.registries.RegisterEvent;

public final class JRAttributes {
    public static final Attribute PLAYER_CUTE_SCALE =
            new RangedAttribute("attribute.name.player.cute_scale", 1.0, 0.25, 4.0).setSyncable(true);
    public static final Attribute SCALE =
            new RangedAttribute("attribute.name.justarod.scale", 1, 0.0625, 16).setSyncable(true);

    public static void registerAll(RegisterEvent.RegisterHelper<Attribute> helper) {
        helper.register("player.cute_scale", PLAYER_CUTE_SCALE);
        helper.register("scale", SCALE);
    }

    private JRAttributes() {}
}
