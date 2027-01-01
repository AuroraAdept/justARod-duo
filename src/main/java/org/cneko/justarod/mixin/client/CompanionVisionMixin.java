package org.cneko.justarod.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.cneko.justarod.client.maggot.MaggotClientState;
import org.cneko.justarod.client.maggot.MaggotCompoundEyeRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 只在世界渲染前后插入复眼采集与合成，不改玩家的图形设置或 HUD。 */
@Mixin(GameRenderer.class)
public abstract class CompanionVisionMixin {
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(FJLcom/mojang/blaze3d/vertex/PoseStack;)V"))
    private void justarod$captureCompoundAuxViews(float partialTick, long finishTime, boolean renderLevel, CallbackInfo ci) {
        MaggotCompoundEyeRenderer.captureBeforeMainLevel((GameRenderer) (Object) this, partialTick, finishTime);
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void justarod$compoundFov(Camera camera, float partialTick, boolean world, CallbackInfoReturnable<Double> cir) {
        if (world && MaggotCompoundEyeRenderer.isFovOverrideActive()) {
            cir.setReturnValue((double) MaggotCompoundEyeRenderer.resolveFov(cir.getReturnValue().floatValue()));
        }
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void justarod$hideHandDuringCompoundCapture(CallbackInfo ci) {
        if (MaggotCompoundEyeRenderer.isCapturingAux()
                || (MaggotClientState.hasCompoundVision() && MaggotClientState.isPanorama360())) {
            ci.cancel();
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;doEntityOutline()V", shift = At.Shift.AFTER))
    private void justarod$composite(float partialTick, long finishTime, boolean renderLevel, CallbackInfo ci) {
        MaggotCompoundEyeRenderer.applyCompositePostEffect(partialTick);
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void justarod$releaseTargets(CallbackInfo ci) {
        MaggotCompoundEyeRenderer.destroyTargets();
    }
}
