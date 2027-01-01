package org.cneko.justarod.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraftforge.registries.RegisterEvent;

public final class JREffects {
    public static final MobEffect ASCARIS_INFECTION_EFFECT = new MobEffect(MobEffectCategory.HARMFUL, 0xFFB6C8) {};
    public static final MobEffect WARM_BELLY_EFFECT = new MobEffect(MobEffectCategory.BENEFICIAL, 0xFFB8A8) {};
    public static final MobEffect ASCARIS_PROTECTION_EFFECT = new MobEffect(MobEffectCategory.BENEFICIAL, 0x61DACA) {};

    public static void registerAll(RegisterEvent.RegisterHelper<MobEffect> helper) {
        helper.register("ascaris_infection", ASCARIS_INFECTION_EFFECT);
        helper.register("warm_belly", WARM_BELLY_EFFECT);
        helper.register("ascaris_protection", ASCARIS_PROTECTION_EFFECT);
    }

    private JREffects() {}
}
