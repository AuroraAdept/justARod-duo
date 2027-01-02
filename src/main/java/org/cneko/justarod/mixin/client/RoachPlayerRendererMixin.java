package org.cneko.justarod.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.scale.CuteScaleController;
import org.cneko.justarod.config.JRConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
public abstract class RoachPlayerRendererMixin {
    @Inject(method = "getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;",
            at = @At("HEAD"), cancellable = true)
    private void justarod$lapOffset(AbstractClientPlayer player, float partialTick, CallbackInfoReturnable<Vec3> cir) {
        if (JRConfig.roachEnabled() && player.getVehicle() instanceof CockroachEntity roach
                && (roach.isLapPillowActive() || roach.isRestingOnOwnerLap())) {
            cir.setReturnValue(Vec3.ZERO);
        }
    }

    @Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V",
            at = @At("HEAD"), cancellable = true)
    private void justarod$lapRotations(AbstractClientPlayer player, PoseStack poses, float age, float bodyYaw,
                                       float partialTick, CallbackInfo ci) {
        if (!JRConfig.roachEnabled() || !(player.getVehicle() instanceof CockroachEntity roach)
                || (!roach.isLapPillowActive() && !roach.isRestingOnOwnerLap())) return;

        PlayerModel<?> model = ((PlayerRenderer) (Object) this).getModel();
        model.crouching = false;
        model.riding = false;
        model.attackTime = 0.0f;
        float yaw = Mth.rotLerp(partialTick, roach.yBodyRotO, roach.yBodyRot);
        float scale = CuteScaleController.physicalScale(player);
        if (roach.isLapPillowActive()) {
            // positionRider 将玩家锚定到绯缎膝下。这里在原版缩放之前只计算脚部偏移和倾角。
            double length = 1.42 * scale;
            double headY = 0.25 * roach.getEffectiveScale() + 0.24 * scale;
            double cos = Mth.clamp((headY - 0.14 * scale) / length, 0.05, 0.55);
            double angle = Math.acos(cos);
            poses.mulPose(Axis.YP.rotationDegrees(90.0f - yaw));
            poses.translate(0.0, headY - length * cos, length * Math.sin(angle));
            poses.mulPose(Axis.XP.rotation((float) -angle));
            poses.mulPose(Axis.YP.rotationDegrees(180.0f));
        } else {
            poses.translate(0.0, -0.55 * scale, 0.0);
            poses.mulPose(Axis.YP.rotationDegrees(180.0f - yaw));
        }
        ci.cancel();
    }
}
