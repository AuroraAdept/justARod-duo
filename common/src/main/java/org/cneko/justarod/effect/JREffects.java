package org.cneko.justarod.effect;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import org.cneko.justarod.Justarod;

public final class JREffects {
    public static final Holder<MobEffect> ASCARIS_INFECTION_EFFECT =
            register("ascaris_infection", MobEffectCategory.HARMFUL, 0xFFB6C8);
    public static final Holder<MobEffect> WARM_BELLY_EFFECT =
            register("warm_belly", MobEffectCategory.BENEFICIAL, 0xFFB8A8);
    public static final Holder<MobEffect> ASCARIS_PROTECTION_EFFECT =
            register("ascaris_protection", MobEffectCategory.BENEFICIAL, 0x61DACA);

    private static Holder<MobEffect> register(String id, MobEffectCategory category, int color) {
        return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
                Identifier.fromNamespaceAndPath(Justarod.MODID, id), new MobEffect(category, color) {});
    }

    public static void init() {}
}
