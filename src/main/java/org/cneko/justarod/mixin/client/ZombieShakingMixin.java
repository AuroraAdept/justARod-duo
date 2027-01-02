package org.cneko.justarod.mixin.client;

import net.minecraft.client.renderer.entity.AbstractZombieRenderer;
import net.minecraft.world.entity.monster.Zombie;
import org.cneko.justarod.client.maggot.ZombieErosionAccess;
import org.cneko.justarod.config.JRConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractZombieRenderer.class)
public abstract class ZombieShakingMixin {

    @Inject(method = "isShaking(Lnet/minecraft/world/entity/monster/Zombie;)Z", at = @At("HEAD"), cancellable = true)
    private void justarod$shakeWhenEaten(Zombie state, CallbackInfoReturnable<Boolean> cir) {
        if (JRConfig.maggotEnabled() && state instanceof ZombieErosionAccess access && access.justarod$getErosion() > 0.0f) {
            cir.setReturnValue(true);
        }
    }
}
