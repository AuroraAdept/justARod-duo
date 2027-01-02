package org.cneko.justarod.mixin.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.AbstractZombieModel;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.util.Mth;
import org.cneko.justarod.client.maggot.ZombieErosionAccess;
import org.cneko.justarod.config.JRConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 僵尸被蛆娘群啃食时的肉眼可见渐进侵蚀：表皮剥落、肢体萎缩成骨、左臂/右臂/单腿逐段消失、身躯佝偻塌陷。
 */
@Mixin(AbstractZombieModel.class)
public abstract class ZombieErosionModelMixin {
    @Unique private boolean justarod$erosionApplied;

    // 模型在同一帧会被不同僵尸复用。先清除上一只的偏移、缩放和隐藏状态。
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/monster/Monster;FFFFF)V", at = @At("HEAD"))
    private void justarod$resetErosion(CallbackInfo ci) {
        // A renderer may outlive the previous world. Undo our last pose once, even if the new server disabled it.
        if (!justarod$erosionApplied) return;
        justarod$erosionApplied = false;
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        for (var part : java.util.List.of(model.head, model.hat, model.body, model.leftArm, model.rightArm,
                model.leftLeg, model.rightLeg)) {
            part.resetPose();
            part.xScale = part.yScale = part.zScale = 1.0F;
            part.skipDraw = false;
        }
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/monster/Monster;FFFFF)V", at = @At("TAIL"))
    private void justarod$erodeZombieLimbs(Monster state, float swing, float amount, float ageInTicks,
                                           float yaw, float pitch, CallbackInfo ci) {
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        if (!JRConfig.maggotEnabled() || !(state instanceof ZombieErosionAccess access)) return;
        float erosion = access.justarod$getErosion();
        if (erosion <= 0.0f) return;
        justarod$erosionApplied = true;

        float jitter = Mth.sin(ageInTicks * 1.35f) * 0.10f * erosion;

        // 1. 躯干横向肉量一圈圈瘪下去并痛苦佝偻
        model.body.xScale = Mth.lerp(erosion, 1.0f, 0.34f);
        model.body.zScale = Mth.lerp(erosion, 1.0f, 0.40f);
        model.body.xRot += 0.28f * erosion;

        // 2. 表皮/头皮外层率先被撕掉
        if (erosion >= 0.15f) {
            model.hat.skipDraw = true;
        }

        // 3. 左臂先萎缩成细骨 -> 中度侵蚀直接啃掉
        if (erosion >= 0.45f) {
            model.leftArm.skipDraw = true;
        } else if (erosion >= 0.20f) {
            float armThin = Mth.lerp((erosion - 0.20f) / 0.25f, 0.92f, 0.28f);
            model.leftArm.xScale = armThin;
            model.leftArm.zScale = armThin;
            model.leftArm.zRot -= 0.22f + jitter;
        }

        // 4. 头部缩瘪、歪斜剧烈抽搐
        if (erosion >= 0.50f) {
            float headP = (erosion - 0.50f) / 0.50f;
            model.head.xScale = Mth.lerp(headP, 1.0f, 0.56f);
            model.head.zScale = Mth.lerp(headP, 1.0f, 0.56f);
            model.head.yScale = Mth.lerp(headP, 1.0f, 0.68f);
            model.head.zRot += 0.36f * erosion + jitter;
            model.head.xRot += 0.18f * erosion;
        }

        // 5. 右臂萎缩 -> 高度侵蚀彻底消失
        if (erosion >= 0.68f) {
            model.rightArm.skipDraw = true;
        } else {
            float rArmThin = Mth.lerp(erosion / 0.68f, 1.0f, 0.32f);
            model.rightArm.xScale = rArmThin;
            model.rightArm.zScale = rArmThin;
            model.rightArm.zRot += 0.18f * erosion - jitter;
        }

        // 6. 双腿干瘪 -> 濒死时左腿啃没，只剩竹竿右腿苦苦支撑
        if (erosion >= 0.82f) {
            model.leftLeg.skipDraw = true;
            model.rightLeg.xScale = 0.34f;
            model.rightLeg.zScale = 0.34f;
        } else {
            float legThin = Mth.lerp(erosion / 0.82f, 1.0f, 0.38f);
            model.leftLeg.xScale = legThin;
            model.leftLeg.zScale = legThin;
            model.rightLeg.xScale = legThin;
            model.rightLeg.zScale = legThin;
        }

        // 7. 血肉消融导致整体微微下沉塌陷
        float sink = erosion * 2.2f;
        model.head.y += sink;
        model.body.y += sink * 0.7f;
        model.rightArm.y += sink * 0.7f;
        model.leftArm.y += sink * 0.7f;
    }
}
