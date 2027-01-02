package org.cneko.justarod.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import org.cneko.justarod.JRAttributes;
import org.cneko.justarod.ascaris.AscarisHost;
import org.cneko.justarod.ascaris.PausedAscaris;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.roach.RoachFamilyController;
import org.cneko.justarod.scale.CuteScaleController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Unique private List<MobEffectInstance> justarod$endEffects;

    // PlayerSleepInBedEvent runs before the vanilla bed, distance and monster checks.
    @Inject(method = "startSleeping", at = @At("TAIL"))
    private void justarod$startSleeping(BlockPos bed, CallbackInfo ci) {
        if (JRConfig.roachEnabled()) RoachFamilyController.handlePlayerStartSleeping((ServerPlayer) (Object) this, bed);
    }

    @Inject(method = "restoreFrom", at = @At("HEAD"))
    private void justarod$copyFrom(ServerPlayer oldPlayer, boolean alive, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        // Preserve the immutable save snapshot on death and End return, before the alive check.
        ((PausedAscaris.Holder) player).justarod$setPausedAscaris(
                ((PausedAscaris.Holder) oldPlayer).justarod$getPausedAscaris());
        AscarisHost oldHost = (AscarisHost) oldPlayer;
        AscarisHost host = (AscarisHost) player;
        CompoundTag hosted = oldHost.getHostedAscarisNbt();
        if (hosted != null && !hosted.isEmpty()) {
            host.setHostedAscarisNbt(hosted.copy());
        }
        var oldScale = oldPlayer.getAttribute(JRAttributes.PLAYER_CUTE_SCALE);
        var newScale = player.getAttribute(JRAttributes.PLAYER_CUTE_SCALE);
        if (oldScale != null && newScale != null && Math.abs(oldScale.getBaseValue() - 1.0) > 0.001) {
            newScale.setBaseValue(oldScale.getBaseValue());
        }
        if (!alive) return;

        // In 1.20.1 returning through the End portal also creates a new ServerPlayer.
        host.setAscaris(oldHost.getAscaris());
        var expulsion = oldHost.getAscarisExpulsion();
        if (expulsion != null) host.setAscarisExpulsion(expulsion.resume());
        justarod$endEffects = new ArrayList<>(3);
        for (MobEffect type : List.of(JREffects.ASCARIS_INFECTION_EFFECT,
                JREffects.ASCARIS_PROTECTION_EFFECT, JREffects.WARM_BELLY_EFFECT)) {
            MobEffectInstance effect = oldPlayer.getEffect(type);
            if (effect != null) justarod$endEffects.add(new MobEffectInstance(effect));
        }
    }

    // Rebuild the transient hitbox before the first tick and vanilla's respawn clearance check.
    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void justarod$restoreSize(ServerPlayer oldPlayer, boolean alive, CallbackInfo ci) {
        CuteScaleController.restorePlayerScale((ServerPlayer) (Object) this);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void justarod$loadSize(CompoundTag data, CallbackInfo ci) {
        CuteScaleController.restorePlayerScale((ServerPlayer) (Object) this);
    }

    @Inject(method = "initInventoryMenu", at = @At("TAIL"))
    private void justarod$restoreEndEffects(CallbackInfo ci) {
        // PlayerList.respawn has now restored the entity ID and sent the respawn packet.
        if (justarod$endEffects == null) return;
        ServerPlayer player = (ServerPlayer) (Object) this;
        for (MobEffectInstance effect : justarod$endEffects) {
            if (!player.hasEffect(effect.getEffect())) player.addEffect(effect);
        }
        justarod$endEffects = null;
    }
}
