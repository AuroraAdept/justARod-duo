package org.cneko.justarod.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.roach.RoachInput;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class RoachPlayerMixin implements RoachInput.Holder {
    @Unique @Nullable private RoachInput.Sample justarod$roachInput;

    @Override
    public RoachInput.Sample justarod$getRoachInput() {
        return justarod$roachInput;
    }

    @Override
    public void justarod$setRoachInput(@Nullable RoachInput.Sample sample) {
        justarod$roachInput = sample;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void justarod$expireRoachInput(CallbackInfo ci) {
        if (justarod$roachInput != null && !justarod$roachInput.valid((Player) (Object) this)) {
            justarod$roachInput = null;
        }
    }

    // Keep Shift available for the struggle counter. Only suppress vanilla's automatic dismount.
    @Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
    private void justarod$keepSkyDropPassenger(CallbackInfoReturnable<Boolean> cir) {
        if (RoachInput.isAscending((Player) (Object) this)) cir.setReturnValue(false);
    }

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void justarod$preventSkyDropAttack(Entity target, CallbackInfo ci) {
        if (RoachInput.isAscending((Player) (Object) this)) ci.cancel();
    }
}
