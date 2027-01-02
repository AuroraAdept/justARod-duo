package org.cneko.justarod.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.config.JRConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class RoachPlayerModelMixin {
    @Shadow protected EntityModel<?> model;

    // 在第三人称渲染中覆盖原版坐骑姿势，同时避开第一人称手臂单独调用的 setupAnim。
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",
                    shift = At.Shift.AFTER))
    private void justarod$poseOnLap(LivingEntity entity, float yaw, float partialTick, PoseStack poses,
                                    MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!JRConfig.roachEnabled() || !(model instanceof PlayerModel<?> player) || !(entity instanceof AbstractClientPlayer)
                || !(entity.getVehicle() instanceof CockroachEntity roach)) return;
        if (roach.isLapPillowActive()) {
            player.head.setRotation(0.0f, 0.0f, 0.10f);
            player.leftLeg.setRotation(0.28f, 0.0f, -0.08f);
            player.rightLeg.setRotation(0.14f, 0.0f, 0.08f);
            player.leftArm.setRotation(-0.35f, 0.0f, 0.24f);
            player.rightArm.setRotation(-0.28f, 0.0f, -0.22f);
        } else if (roach.isRestingOnOwnerLap()) {
            boolean petting = roach.getLapPetTicks() > 0;
            float stroke = Mth.sin((entity.tickCount + partialTick) * (petting ? 0.36f : 0.16f))
                    * (petting ? 0.14f : 0.06f);
            player.head.setRotation(0.42f, 0.0f, 0.0f);
            player.rightLeg.setRotation(-1.42f, 0.16f, 0.05f);
            player.leftLeg.setRotation(-1.42f, -0.16f, -0.05f);
            player.rightArm.setRotation(-0.78f + stroke, -0.22f, -0.08f);
            player.leftArm.setRotation(-0.35f, 0.0f, 0.18f);
        } else {
            return;
        }
        justarod$syncSkinLayers(player);
    }

    // 同一个模型会连续渲染多名玩家，原版不会逐帧重置头部的侧倾角。
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("TAIL"))
    private void justarod$resetLapPose(LivingEntity entity, float yaw, float partialTick, PoseStack poses,
                                       MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!JRConfig.roachEnabled() || !(model instanceof PlayerModel<?> player) || !(entity instanceof AbstractClientPlayer)
                || !(entity.getVehicle() instanceof CockroachEntity roach)
                || (!roach.isLapPillowActive() && !roach.isRestingOnOwnerLap())) return;
        player.head.resetPose();
        player.leftLeg.resetPose();
        player.rightLeg.resetPose();
        player.leftArm.resetPose();
        player.rightArm.resetPose();
        justarod$syncSkinLayers(player);
    }

    @Unique
    private static void justarod$syncSkinLayers(PlayerModel<?> player) {
        player.hat.copyFrom(player.head);
        player.leftSleeve.copyFrom(player.leftArm);
        player.rightSleeve.copyFrom(player.rightArm);
        player.leftPants.copyFrom(player.leftLeg);
        player.rightPants.copyFrom(player.rightLeg);
    }
}
