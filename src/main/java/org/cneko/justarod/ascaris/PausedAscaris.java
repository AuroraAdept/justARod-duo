package org.cneko.justarod.ascaris;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.cneko.justarod.JRNbtBridge;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.effect.JREffects;
import org.jetbrains.annotations.Nullable;

/**
 * A disabled module keeps its player data at the original save keys. Nothing is
 * synced or ticked while paused. A normal load after re-enabling resumes it.
 */
@Mod.EventBusSubscriber(modid = Justarod.MODID)
public final class PausedAscaris {
    public interface Holder {
        @Nullable PausedAscaris justarod$getPausedAscaris();
        void justarod$setPausedAscaris(@Nullable PausedAscaris snapshot);
    }

    private final CompoundTag host;
    private final ListTag effects;

    private PausedAscaris(CompoundTag host, ListTag effects) {
        this.host = host.copy();
        this.effects = effects;
    }

    private static boolean paused(MobEffect type) {
        // Warm Belly is shared with pudding and other maggot dishes.
        return !JRConfig.ascarisEnabled() && (type == JREffects.ASCARIS_INFECTION_EFFECT
                || type == JREffects.ASCARIS_PROTECTION_EFFECT
                || type == JREffects.WARM_BELLY_EFFECT && !JRConfig.maggotEnabled());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEffect(MobEffectEvent.Applicable event) {
        if (!event.getEntity().level().isClientSide && paused(event.getEffectInstance().getEffect())) {
            event.setResult(Event.Result.DENY);
        }
    }

    public static @Nullable PausedAscaris capture(Player player, CompoundTag host) {
        // LivingEntity loads effects directly into this map before login, without
        // firing Applicable. These effects have no attribute modifiers to remove.
        ListTag effects = new ListTag();
        var it = player.getActiveEffects().iterator();
        while (it.hasNext()) {
            MobEffectInstance effect = it.next();
            if (paused(effect.getEffect())) {
                effects.add(effect.save(new CompoundTag()));
                it.remove();
            }
        }
        return host.isEmpty() && effects.isEmpty() ? null : new PausedAscaris(host, effects);
    }

    public void save(CompoundTag output) {
        JRNbtBridge.store(host.copy(), output);
        if (effects.isEmpty()) return;
        ListTag active = output.getList("ActiveEffects", Tag.TAG_COMPOUND);
        for (Tag effect : effects) {
            if (!active.contains(effect)) active.add(effect.copy());
        }
        output.put("ActiveEffects", active);
    }
}
