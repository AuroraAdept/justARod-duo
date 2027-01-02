package org.cneko.justarod.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.client.roach.CockroachClientState;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.scale.CuteScaleController;
import org.cneko.justarod.config.JRConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 姐妹俩的第一人称膝枕、锁怀视线牵引、心跳和开箱震屏。
 */
@Mixin(Camera.class)
public abstract class CockroachCameraMixin {

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    // 以 60 FPS 为原作的每帧插值基准，高帧率下也保留自由转头的余地。
    @Unique
    private static float justarod$roachLookWeight(Minecraft mc, float weight) {
        if (mc.isPaused()) {
            return 0f;
        }
        float frames = Mth.clamp(mc.getDeltaFrameTime() * 3.0f, 0f, 4f);
        return 1.0f - (float) Math.pow(1.0f - weight, frames);
    }

    @Unique
    private static Vec3 justarod$roachClearView(BlockGetter level, Entity player, Vec3 from, Vec3 to) {
        Vec3 shift = to.subtract(from);
        double distance = shift.length();
        if (distance < 0.0001) {
            return from;
        }
        // 两种视点都只在水平方向平移。连同中心检查近裁面四角，避免贴墙时从边缘穿过门框。
        Vec3 side = new Vec3(shift.z, 0, -shift.x).scale(0.08 / distance);
        double limit = distance;
        for (int i = 0; i < 5; i++) {
            Vec3 start = i == 0 ? from : from.add((i & 1) == 0 ? side : side.reverse())
                    .add(0, i <= 2 ? 0.08 : -0.08, 0);
            var hit = level.clip(new ClipContext(start, start.add(shift), ClipContext.Block.VISUAL,
                    ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.MISS) {
                limit = Math.min(limit, start.distanceTo(hit.getLocation()) - 0.12);
                if (limit <= 0.0) {
                    return from;
                }
            }
        }
        return limit < distance ? from.add(shift.scale(limit / distance)) : to;
    }

    @Inject(method = "setup", at = @At("TAIL"))
    private void justarod$cockroachJumpscareShake(BlockGetter level, Entity camEntity, boolean detached,
                                                boolean reverse, float pt, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (!JRConfig.roachEnabled() || mc.player == null || mc.level == null || camEntity != mc.player || detached) {
            return;
        }
        Camera self = (Camera) (Object) this;
        if (camEntity.getVehicle() instanceof CockroachEntity roach && roach.isLapPillowActive()) {
            float s = roach.getEffectiveScale();
            float playerScale = CuteScaleController.physicalScale(mc.player);
            float ribbonYaw = Mth.rotLerp(pt, roach.yBodyRotO, roach.yBodyRot);
            float yawRad = ribbonYaw * Mth.DEG_TO_RAD;
            double fwdX = -Math.sin(yawRad);
            double fwdZ = Math.cos(yawRad);
            double rx = Mth.lerp(pt, roach.xo, roach.getX());
            double ry = Mth.lerp(pt, roach.yo, roach.getY());
            double rz = Mth.lerp(pt, roach.zo, roach.getZ());
            float breath = Mth.sin((roach.tickCount + pt) * 0.08f);
            // 头枕在 0.33 处，绯缎的手腕恰好从此处上方掠过。沿膝盖方向让出袖口，
            // 以 lap_pillow 动作中双眼的平均位置（前 0.27、高 0.85）引导仰视。
            double eyeY = 0.25 * s + (0.24 + breath * 0.008) * playerScale;
            Vec3 anchor = new Vec3(rx + fwdX * 0.33 * s, ry + eyeY, rz + fwdZ * 0.33 * s);
            Vec3 at = justarod$roachClearView(level, camEntity, anchor,
                    anchor.add(fwdX * 0.51 * s, 0, fwdZ * 0.51 * s));
            setPosition(at);
            // 刚躺下时柔和引导视线仰望绯缎脸颊，随后完全把鼠标自由交给玩家
            if (CockroachClientState.isLapIntroActive()) {
                float targetYaw = ribbonYaw + 180.0f;
                float targetPitch = (float) -Math.toDegrees(Math.atan2(0.84 * s - eyeY,
                        anchor.distanceTo(at) + 0.06 * s));
                float pull = justarod$roachLookWeight(mc, 0.28f);
                float ny = Mth.rotLerp(pull, mc.player.getYRot(), targetYaw);
                float np = Mth.lerp(pull, mc.player.getXRot(), targetPitch);
                mc.player.setYRot(ny);
                mc.player.setXRot(np);
                setRotation(ny, Mth.clamp(np + breath * 0.65f, -89.5f, 89.5f));
            } else {
                setRotation(self.getYRot(), Mth.clamp(self.getXRot() + breath * 0.65f, -89.5f, 89.5f));
            }
            return;
        } else if (camEntity.getVehicle() instanceof CockroachEntity roach && roach.isRestingOnOwnerLap()) {
            float hostYaw = Mth.rotLerp(pt, roach.yBodyRotO, roach.yBodyRot);
            double rx = Mth.lerp(pt, roach.xo, roach.getX());
            double ry = Mth.lerp(pt, roach.yo, roach.getY());
            double rz = Mth.lerp(pt, roach.zo, roach.getZ());
            float breath = Mth.sin((roach.tickCount + pt) * 0.08f);
            double eyeY = (1.12 + breath * 0.008) * CuteScaleController.physicalScale(mc.player);
            setPosition(new Vec3(rx, ry + eyeY, rz));
            if (CockroachClientState.isCookieLapIntroActive()) {
                float pull = justarod$roachLookWeight(mc, 0.28f);
                float ny = Mth.rotLerp(pull, mc.player.getYRot(), hostYaw);
                float np = Mth.lerp(pull, mc.player.getXRot(), 46.0f);
                mc.player.setYRot(ny);
                mc.player.setXRot(np);
                setRotation(ny, Mth.clamp(np + breath * 0.45f, -89.5f, 89.5f));
            } else {
                setRotation(self.getYRot(), Mth.clamp(self.getXRot() + breath * 0.45f, -89.5f, 89.5f));
            }
            return;
        }
        // 病娇双翼锁怀 / 心跳脉冲：柔和牵引视角看向她的黑化笑脸（绝不锁死鼠标）+ 极轻心跳微震
        float yPulse = CockroachClientState.yanderePulse(pt);
        boolean yLock = CockroachClientState.isYandereLockActive();
        CockroachEntity heldBy = null;
        int lockId = CockroachClientState.lockCameraEntityId();
        if (!camEntity.isPassenger() && lockId >= 0 && mc.level.getEntity(lockId) instanceof CockroachEntity r && r.isAlive()) {
            heldBy = r;
            // 扑近时头部伸至身前约 0.60 倍体型，原版眼位会没入头发。保留近景并给双翼留边。
            Vec3 eye = self.getPosition();
            Vec3 toward = r.getPosition(pt).subtract(eye).multiply(1.0, 0.0, 1.0);
            double back = 1.08 * r.getEffectiveScale() - toward.horizontalDistance();
            if (back > 0.0) {
                float blend = CockroachClientState.yandereLockWeight(pt);
                if (yLock) {
                    blend = Math.min(1f, blend * 3f);
                } else {
                    // 安抚后的表情比收翼动作持续更久，随暖光一起退回玩家视点。
                    blend = Math.max(blend, CockroachClientState.yandereMelt(pt));
                }
                Vec3 to = eye.subtract(toward.normalize().scale(back * blend));
                setPosition(justarod$roachClearView(level, camEntity, eye, to));
            }
        }
        if (yLock || yPulse > 0.05f) {
            CockroachEntity focus = null;
            int pulseId = CockroachClientState.yanderePulseEntityId();
            if (yLock && heldBy != null && heldBy.isYandereLocking(mc.player)) {
                focus = heldBy;
            } else if (pulseId >= 0 && mc.level.getEntity(pulseId) instanceof CockroachEntity r && r.isAlive()) {
                focus = r;
            }
            if (focus != null) {
                // 绯缎的碰撞箱为过门限制在 1.95 格，锁怀时应瞄准模型眼高而非碰撞箱眼高。
                Vec3 target = yLock ? focus.getPosition(pt).add(0, 1.20 * focus.getEffectiveScale(), 0)
                        : focus.getEyePosition(pt);
                Vec3 delta = target.subtract(self.getPosition());
                double hd = delta.horizontalDistance();
                if (hd > 0.05) {
                    float tYaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0f;
                    double eyeDepth = yLock ? 0.5 * focus.getEffectiveScale() : 0;
                    float tPitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.max(0.15, hd - eyeDepth)));
                    float pull = justarod$roachLookWeight(mc, yLock ? 0.24f + 0.10f * yPulse : 0.12f * yPulse);
                    float ny = Mth.rotLerp(pull, mc.player.getYRot(), tYaw);
                    // 空格安抚时可能同时起跳。离地期间保留玩家俯仰，落地再引导视线，避免低头急甩。
                    float np = yLock && !camEntity.onGround() ? mc.player.getXRot()
                            : Mth.lerp(pull, mc.player.getXRot(), tPitch);
                    mc.player.setYRot(ny);
                    mc.player.setXRot(np);
                    float t = camEntity.tickCount + pt;
                    float shake = (yLock ? 0.65f + 2.6f * yPulse : 1.6f * yPulse) * mc.options.damageTiltStrength().get().floatValue();
                    setRotation(ny + Mth.sin(t * 2.8f) * shake,
                            Mth.clamp(np + Mth.cos(t * 3.2f) * shake * 0.75f, -89.5f, 89.5f));
                }
            }
        }
        float intensity = CockroachClientState.jumpscareIntensity(pt);
        if (intensity <= 0.01f) {
            return;
        }
        float t = camEntity.tickCount + pt;
        float amp = intensity * intensity * 3.8f * mc.options.damageTiltStrength().get().floatValue();
        float yawOff = Mth.sin(t * 2.9f) * amp;
        float pitchOff = Mth.cos(t * 3.5f) * amp * 0.78f;
        setRotation(self.getYRot() + yawOff, Mth.clamp(self.getXRot() + pitchOff, -89.5f, 89.5f));
    }
}
