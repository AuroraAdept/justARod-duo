package org.cneko.justarod.client.roach;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.client.renderer.CompanionRenderer;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.roach.CockroachExpression;
import org.cneko.justarod.roach.CockroachPoseState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;

import java.util.List;

/** 曲奇与绯缎共用的 GeckoLib 4 渲染器。 */
public class CockroachRenderer extends CompanionRenderer<CockroachEntity, CockroachRenderer.State> {
    public static final class State {
        boolean ribbon;
        boolean inChest;
        boolean chestPeek;
        boolean flying;
        boolean gliding;
        boolean carrying;
        boolean lapPillow;
        boolean restingOnLap;
        boolean yandereLocking;
        boolean yanderePouncing;
        boolean behindStaring;
        int lapPetTicks;
        float bodyYaw;
        boolean rescueSprinting;
        boolean rescueAftermath;
        boolean hasEmote;
        boolean squashed;
        boolean trapped;
        boolean cuddlingBed;
        boolean bickering;
        Direction chestFacing;
        CockroachPoseState poseState;
        float visualScale;
        float animPhase;
        float retractFactor;
        boolean moving;
    }

    public CockroachRenderer(EntityRendererProvider.Context context) {
        super(context, new CockroachModel());
        this.shadowRadius = 0.34f;
    }

    @Override
    public void render(CockroachEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        if (entity.isInChest()) {
            BlockPos chest = entity.getChestPos();
            if (chest != null) {
                light = LevelRenderer.getLightColor(entity.level(), chest.relative(entity.getChestFacing()));
            }
        }
        super.render(entity, yaw, partialTick, pose, buffers, light);
        // 等 GeckoLib 恢复模型矩阵，避免气泡跟着角色缩放、横卧或翻转。
        if (entity.isSpeaking() && entityRenderDispatcher.camera != null
                && !usesSpeechHud(entity, Minecraft.getInstance())
                && entityRenderDispatcher.distanceToSqr(entity) <= 26.0 * 26.0) {
            renderSpeechBubble(pose, buffers, entity, partialTick, null, false);
        }
    }

    @Override
    protected State capture(CockroachEntity animatable, float partialTick) {
        State state = new State();
        state.ribbon = animatable.isRibbon();
        state.inChest = animatable.isInChest();
        state.chestPeek = animatable.isChestPeeking();
        state.flying = animatable.isFlying();
        state.gliding = animatable.isGliding();
        state.carrying = animatable.isCarryingPlayer();
        state.lapPillow = animatable.isLapPillowActive();
        state.restingOnLap = animatable.isRestingOnOwnerLap();
        state.yandereLocking = animatable.isYandereLocking();
        state.yanderePouncing = animatable.getYanderePounceTicks() > 0;
        state.behindStaring = animatable.isBehindStaring();
        state.lapPetTicks = animatable.getLapPetTicks();
        state.bodyYaw = Mth.rotLerp(partialTick, animatable.yBodyRotO, animatable.yBodyRot);
        state.rescueSprinting = animatable.isRescueSprinting();
        state.rescueAftermath = animatable.isRescueAftermath();
        state.hasEmote = animatable.hasActiveEmote();
        state.squashed = animatable.isSquashed();
        state.trapped = animatable.isTrapped();
        state.cuddlingBed = animatable.isCuddlingBed();
        state.bickering = animatable.getBickerTicks() > 0;
        state.chestFacing = animatable.getChestFacing();
        state.poseState = animatable.getPoseState();
        state.visualScale = animatable.getEffectiveScale();
        state.animPhase = animatable.tickCount + partialTick;
        state.moving = animatable.getDeltaMovement().horizontalDistanceSqr() > 0.0005;
        this.shadowRadius = state.inChest ? 0.0f : 0.34f * Mth.clamp(state.visualScale, 0.5f, 1.5f);

        if (state.inChest && !state.chestPeek) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                double dist = mc.player.position().distanceTo(animatable.position());
                float proximity = Mth.clamp((float) ((3.8 - dist) / 2.2), 0f, 1f);
                // 玩家直视箱子时更警觉，间隔性探出试探
                Vec3 toChest = animatable.position().add(0, 0.65, 0).subtract(mc.player.getEyePosition()).normalize();
                float stare = Mth.clamp((float) mc.player.getLookAngle().dot(toChest), 0f, 1f);
                float cycle = 0.5f + 0.5f * Mth.sin(state.animPhase * 0.09f + animatable.getId());
                float shy = proximity * (0.45f + 0.55f * stare);
                state.retractFactor = Mth.clamp(shy * (0.45f + 0.55f * cycle), 0f, 1f);
            }
        }
        return state;
    }

    @Override
    public void renderCubesOfBone(PoseStack pose, GeoBone bone, VertexConsumer vertices, int light, int overlay,
                                  float red, float green, float blue, float alpha) {
        // GeckoLib 4 复用同一套骨骼。只过滤本次绘制的立方体，不改隐藏标记，
        // 让触角始终能继承 body 和 head 的变换，也不会影响下一只姐妹。
        CockroachEntity entity = getAnimatable();
        if (entity.isInChest()) {
            boolean visible = switch (bone.getName()) {
                case "antenna_L", "antenna_R" -> true;
                case "head", "eyelids" -> entity.isChestPeeking();
                default -> false;
            };
            if (!visible) return;
        } else if (bone.getName().equals("eyelids")) {
            // 保留惊慌、病娇、晕眩表情的特殊眼神。
            switch (entity.resolveActiveExpression()) {
                case PANIC, YANDERE, DIZZY -> { return; }
            }
        }
        super.renderCubesOfBone(pose, bone, vertices, light, overlay, red, green, blue, alpha);
    }

    @Override
    protected void adjustPose(State state, BoneSnapshots snapshots) {
        float t = state.animPhase;
        if (state.inChest) {
            if (state.chestPeek) {
                // 蹲姿喂食：保留 head 和 eyelids 可见，小幅歪头微笑探出箱缝
                snapshots.ifPresent("head", snap -> {
                    snap.setRotX(snap.getRotX() - 0.14f);
                    snap.setRotZ(snap.getRotZ() + Mth.sin(t * 0.16f) * 0.10f);
                });
                snapshots.ifPresent("antenna_L", snap -> {
                    snap.setRotX(snap.getRotX() + Mth.sin(t * 0.32f) * 0.10f);
                    snap.setRotZ(snap.getRotZ() + Mth.cos(t * 0.25f) * 0.08f);
                });
                snapshots.ifPresent("antenna_R", snap -> {
                    snap.setRotX(snap.getRotX() + Mth.sin(t * 0.32f + 1.1f) * 0.10f);
                    snap.setRotZ(snap.getRotZ() - Mth.cos(t * 0.27f) * 0.08f);
                });
            } else {
                // 箱缝仅露触角
                // head 略微后仰 (+0.65 rad) 把触角根部藏进暗箱内部，再将左右触角向前摆出 (±1.10 rad) 越过 Y=0.625 的箱口上沿探出缝外
                snapshots.ifPresent("head", snap -> {
                    snap.setRotX(snap.getRotX() + 0.65f);
                });
                float alert = 1.0f + state.retractFactor * 1.6f;
                snapshots.ifPresent("antenna_L", snap -> {
                    snap.setRotX(snap.getRotX() + 0.30f + Mth.sin(t * 0.28f * alert) * 0.10f);
                    snap.setRotY(snap.getRotY() + 1.10f + Mth.cos(t * 0.19f) * 0.12f);
                });
                snapshots.ifPresent("antenna_R", snap -> {
                    snap.setRotX(snap.getRotX() + 0.30f + Mth.sin(t * 0.31f * alert + 1.4f) * 0.10f);
                    snap.setRotY(snap.getRotY() - 1.10f - Mth.cos(t * 0.21f + 0.8f) * 0.12f);
                });
            }
            return;
        }

        // 箱外正常待机/行走状态：轻度触角雷达轻晃 + 曲奇包惯性摆动（不覆盖 v9/病娇已编排好的动作）
        if (!state.hasEmote && !state.flying && !state.gliding && !state.carrying && !state.lapPillow
                && !state.restingOnLap && !state.yandereLocking && !state.yanderePouncing && !state.behindStaring
                && !state.rescueSprinting && !state.rescueAftermath && !state.trapped
                && !state.cuddlingBed && !state.squashed && state.poseState == CockroachPoseState.NORMAL) {
            snapshots.ifPresent("antenna_L", snap -> {
                snap.setRotX(snap.getRotX() + Mth.sin(t * 0.18f) * 0.06f);
                snap.setRotZ(snap.getRotZ() + Mth.cos(t * 0.14f) * 0.05f);
            });
            snapshots.ifPresent("antenna_R", snap -> {
                snap.setRotX(snap.getRotX() + Mth.sin(t * 0.19f + 0.9f) * 0.06f);
                snap.setRotZ(snap.getRotZ() - Mth.cos(t * 0.15f + 0.7f) * 0.05f);
            });
        }

        if (!state.ribbon && state.moving && !state.hasEmote && !state.cuddlingBed) {
            snapshots.ifPresent("cookie", snap -> {
                snap.setRotZ(snap.getRotZ() + Mth.sin(t * 0.55f) * 0.12f);
                snap.setRotX(snap.getRotX() + Mth.cos(t * 0.55f) * 0.08f);
            });
        }

        // 曲奇反向膝枕骨骼精调：横卧放松仰望主人，被摸头时幸福蹭手扭头与触角轻颤
        if (state.restingOnLap) {
            float breath = Mth.sin(t * 0.11f);
            float petWave = state.lapPetTicks > 0 ? Mth.sin(t * 0.52f) : 0f;
            float antFast = state.lapPetTicks > 0 ? Mth.sin(t * 0.70f) * 0.14f : Mth.sin(t * 0.22f) * 0.05f;
            snapshots.ifPresent("leg_L", snap -> {
                snap.setRotX(snap.getRotX() - 0.18f + breath * 0.02f);
                snap.setRotZ(snap.getRotZ() - 0.06f);
            });
            snapshots.ifPresent("leg_R", snap -> {
                snap.setRotX(snap.getRotX() - 0.28f - breath * 0.02f);
                snap.setRotZ(snap.getRotZ() + 0.06f);
            });
            snapshots.ifPresent("arm_L", snap -> {
                snap.setRotX(snap.getRotX() - 0.42f);
                snap.setRotZ(snap.getRotZ() + 0.20f);
            });
            snapshots.ifPresent("arm_R", snap -> {
                snap.setRotX(snap.getRotX() - 0.46f);
                snap.setRotZ(snap.getRotZ() - 0.20f);
            });
            snapshots.ifPresent("head", snap -> {
                snap.setRotX(snap.getRotX() - 0.10f + breath * 0.02f);
                snap.setRotY(snap.getRotY() + 0.22f + petWave * 0.10f);
                snap.setRotZ(snap.getRotZ() - 0.18f + petWave * 0.08f);
            });
            snapshots.ifPresent("antenna_L", snap -> snap.setRotX(snap.getRotX() + antFast));
            snapshots.ifPresent("antenna_R", snap -> snap.setRotX(snap.getRotX() - antFast));
        }

        // 病娇扑锁 / 挣扎收紧瞬间：在专属 yandere_pounce 动作之上叠加高频窒息颤抖！
        if (state.yanderePouncing) {
            float shiver = Mth.sin(t * 2.6f) * 0.045f;
            float nod = Mth.cos(t * 2.9f) * 0.035f;
            snapshots.ifPresent("body", snap -> snap.setRotZ(snap.getRotZ() + shiver));
            snapshots.ifPresent("head", snap -> {
                snap.setRotX(snap.getRotX() + nod);
                snap.setRotZ(snap.getRotZ() - shiver * 1.15f);
            });
        }

        // 绝境救援全速俯冲前倾姿态
        if (state.rescueSprinting) {
            snapshots.ifPresent("body", snap -> snap.setRotX(snap.getRotX() + 0.24f));
        }

        // 绝境救援落地后怕发抖与低头喘气
        if (state.rescueAftermath) {
            float shiver = Mth.sin(t * 1.4f) * 0.035f;
            float pant = Mth.sin(t * 0.45f) * 0.04f;
            snapshots.ifPresent("body", snap -> snap.setRotZ(snap.getRotZ() + shiver));
            snapshots.ifPresent("head", snap -> snap.setRotX(snap.getRotX() + 0.14f + pant));
            snapshots.ifPresent("antenna_L", snap -> snap.setRotX(snap.getRotX() + 0.20f));
            snapshots.ifPresent("antenna_R", snap -> snap.setRotX(snap.getRotX() + 0.20f));
        }

        // 钻被窝刚上床那 3 秒拌嘴：在 cuddle_sleep 动画基础上叠加轻微转头与触角抖动
        if (state.cuddlingBed && state.bickering) {
            float argue = Mth.sin(t * 0.85f);
            snapshots.ifPresent("head", snap -> snap.setRotY(snap.getRotY() + argue * 0.16f));
            snapshots.ifPresent("antenna_L", snap -> snap.setRotX(snap.getRotX() + argue * 0.12f));
            snapshots.ifPresent("antenna_R", snap -> snap.setRotX(snap.getRotX() - argue * 0.12f));
        }

        // 强光闪光弹 / 杀虫喷雾：翻肚皮抽搐装死
        if (state.poseState == CockroachPoseState.PLAY_DEAD || state.poseState == CockroachPoseState.STUNNED_FLASH) {
            float twitch = Math.max(0f, Mth.sin(t * 0.35f) - 0.75f) * 0.28f;
            snapshots.ifPresent("leg_L", snap -> snap.setRotX(snap.getRotX() + 0.55f + twitch));
            snapshots.ifPresent("leg_R", snap -> snap.setRotX(snap.getRotX() + 0.55f - twitch));
            snapshots.ifPresent("arm_L", snap -> snap.setRotZ(snap.getRotZ() - 0.5f));
            snapshots.ifPresent("arm_R", snap -> snap.setRotZ(snap.getRotZ() + 0.5f));
        }
    }

    @Override
    protected void transform(State state, PoseStack pose) {
        if (state.inChest) {
            // 触角根部藏在暗箱内侧，尖端越过箱体上沿 (Y=0.625) 从微开箱口探出；蹲姿喂食时头部位于箱口正上方探头
            float pushOut = state.chestPeek ? 0.10f : (0.34f - state.retractFactor * 0.16f);
            float baseDropY = state.ribbon ? -0.84f : -0.58f;
            float dy = baseDropY + (state.chestPeek ? 0.32f : 0.0f);
            pose.translate(
                    state.chestFacing.getStepX() * pushOut,
                    dy,
                    state.chestFacing.getStepZ() * pushOut
            );
        }

        // 藏箱状态保持 1.0 缩放以对齐箱缝露触角位置，箱外恢复角色真实体型（绯缎 1.50x）
        float s = state.inChest ? 1.0f : state.visualScale;
        if (!state.inChest && state.restingOnLap) {
            float yawRad = state.bodyYaw * Mth.DEG_TO_RAD;
            float fwdX = -Mth.sin(yawRad);
            float fwdZ = Mth.cos(yawRad);
            float leftX = Mth.cos(yawRad);
            float leftZ = Mth.sin(yawRad);
            pose.translate(fwdX * 0.42f + leftX * 0.84f * s, 0.12f, fwdZ * 0.42f + leftZ * 0.84f * s);
            pose.mulPose(Axis.YP.rotationDegrees(-state.bodyYaw));
            pose.mulPose(Axis.ZP.rotationDegrees(76.0f));
            pose.mulPose(Axis.YP.rotationDegrees(-80.0f - (180.0f - state.bodyYaw)));
            if (Math.abs(s - 1.0f) > 0.005f) {
                pose.scale(s, s, s);
            }
            return;
        }
        if (Math.abs(s - 1.0f) > 0.005f) {
            pose.scale(s, s, s);
        }

        if (!state.inChest && state.squashed) {
            float breathe = 0.16f + 0.025f * Mth.sin(state.animPhase * 0.48f);
            pose.scale(1.85f, breathe, 1.85f);
        } else if (!state.inChest && (state.poseState == CockroachPoseState.PLAY_DEAD || state.poseState == CockroachPoseState.STUNNED_FLASH)) {
            float wobble = Mth.sin(state.animPhase * 0.42f) * 4.0f;
            pose.translate(0.0f, 0.28f, 0.0f);
            pose.mulPose(Axis.XP.rotationDegrees(-88.0f + wobble));
        }
    }

    // 第一人称时镜头和姐妹会重合。只把与本机玩家互动的姐妹转到 HUD，
    // 其他玩家、旁观视角和第三人称仍然看到原来的世界气泡。
    private static boolean localFirstPerson(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.getCameraEntity() == mc.player
                && mc.options.getCameraType().isFirstPerson();
    }

    @Nullable
    private static CockroachEntity hudSpeaker(Minecraft mc, boolean ribbon) {
        // 解锁后直接切换到膝枕时，同一侧优先保留当前正在互动的那只。
        if (mc.player.getVehicle() instanceof CockroachEntity mount && mount.isRibbon() == ribbon) {
            return mount.isSpeaking() ? mount : null;
        }
        int id = ribbon ? CockroachClientState.lockSpeechEntityId() : CockroachClientState.pincerEntityId();
        return id >= 0 && mc.level.getEntity(id) instanceof CockroachEntity speaker && speaker.isSpeaking() ? speaker : null;
    }

    private static boolean usesSpeechHud(CockroachEntity entity, Minecraft mc) {
        return localFirstPerson(mc) && entity == hudSpeaker(mc, entity.isRibbon());
    }

    static void renderFirstPersonSpeech(GuiGraphics gui, Minecraft mc, float partialTick) {
        if (!localFirstPerson(mc)) return;
        CockroachEntity ribbon = hudSpeaker(mc, true);
        CockroachEntity cookie = hudSpeaker(mc, false);
        if (ribbon == null && cookie == null) return;
        if (ribbon != null) renderSpeechBubble(gui.pose(), gui.bufferSource(), ribbon, partialTick, gui, cookie != null);
        if (cookie != null) renderSpeechBubble(gui.pose(), gui.bufferSource(), cookie, partialTick, gui, ribbon != null);
        gui.flush();
    }

    private static void positionWorldBubble(PoseStack poseStack, CockroachEntity entity, float partialTick) {
        float anchorX = 0f;
        float anchorZ = 0f;
        float anchorY;
        float scale = entity.getEffectiveScale();
        Entity passenger = entity.getFirstPassenger();
        Entity pincerOwner = entity.getYanderePincerTicks() > 0 ? entity.getOwner() : null;
        float passengerHeight = passenger == null ? 0f : passenger.getBbHeight();
        if (entity.isInChest()) {
            anchorY = 1.24f;
            anchorX = entity.getChestFacing().getStepX() * 0.16f;
            anchorZ = entity.getChestFacing().getStepZ() * 0.16f;
        } else if (entity.isSquashed()) {
            anchorY = 0.65f;
        } else if (entity.isRestingOnOwnerLap()) {
            float yawRad = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot) * Mth.DEG_TO_RAD;
            anchorX = -Mth.sin(yawRad) * 0.36f;
            anchorZ = Mth.cos(yawRad) * 0.36f;
            // 曲奇侧躺时，气泡需高过坐在她身后的玩家。
            anchorY = Math.max(0.90f * scale, 0.76f * passengerHeight) + 0.32f;
        } else if (entity.isLapPillowActive()) {
            anchorY = Math.max(1.32f * scale, 0.25f * scale + 0.32f * passengerHeight) + 0.25f;
        } else if (entity.isYandereLocking()) {
            Entity target = entity.level().getEntity(entity.getYandereLockTargetId());
            anchorY = Math.max(1.72f * scale, target == null ? 0f : target.getBbHeight()) + 0.28f;
        } else if (pincerOwner != null) {
            // 保留两层高度，避免曲奇的三行台词顶到绯缎的气泡。
            anchorY = Math.max(1.48f * scale, 0.86f * pincerOwner.getBbHeight()) + 0.24f;
        } else if (entity.isCuddlingBed()) {
            anchorY = Math.max(0.85f, entity.getVisualHeight() - 0.10f) + (entity.isRibbon() ? 0.22f : 0.0f);
        } else if (entity.isOrderedToSit() || entity.isRescueAftermath()) {
            anchorY = Math.max(0.85f, entity.getVisualHeight() - 0.10f);
        } else if (entity.isCarryingPlayer()) {
            // carry_fly 关键帧将根骨骼再抬高约 0.30 格，头顶最高到模型原点上方 1.97 格。
            anchorY = Math.max(1.98f * scale, 0.35f * scale + passengerHeight) + 0.28f;
        } else if (entity.isYandereSkyDropping()) {
            // 放手和俯冲阶段，伸展的翼尖高过头部。
            anchorY = 2.72f * scale + 0.32f;
        } else {
            anchorY = entity.getVisualHeight() + 0.34f;
        }
        anchorY += Mth.sin((entity.tickCount + partialTick) * 0.10f) * 0.025f;
        poseStack.translate(anchorX, anchorY, anchorZ);
        var orientation = Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation();
        poseStack.mulPose(orientation);
        if (pincerOwner != null) {
            // 曲奇在主人身后，向镜头中她所在的一侧让开玩家和绯缎的脸。
            Vec3 delta = entity.getPosition(partialTick).subtract(pincerOwner.getPosition(partialTick));
            float lateral = orientation.transformInverse(delta.toVector3f()).x;
            if (Math.abs(lateral) < 0.05f) lateral = 0f;
            poseStack.translate(Math.copySign(Math.max(0f, 2.35f - Math.abs(lateral)), lateral), 0f, 0f);
        }
    }

    private static void renderSpeechBubble(PoseStack poseStack, MultiBufferSource buffers,
                                           CockroachEntity entity, float partialTick, @Nullable GuiGraphics gui,
                                           boolean paired) {
        Font font = Minecraft.getInstance().font;
        boolean ribbon = entity.isRibbon();
        String speech = entity.getSpeechText();
        // 锁怀的红字换成亮珊瑚色，保留原台词和语音匹配所用的字符串。
        Component lineText = (gui != null || entity.isYandereLocking() || entity.isYandereSkyDropping()) && speech.startsWith("§c")
                ? Component.literal(speech.substring(2)).withStyle(style -> style.withColor(0xFF9CA5))
                : Component.literal(speech);
        List<FormattedCharSequence> lines = font.split(lineText, 132);
        // Keep a trailing quote or single glyph attached to the end of the sentence.
        if (lines.size() > 1 && font.width(lines.get(lines.size() - 1)) <= 12 && !speech.contains("\n")) {
            var balanced = font.split(lineText, 120);
            if (balanced.size() == lines.size()) lines = balanced;
        }
        if (lines.isEmpty()) {
            return;
        }

        float remaining = Math.max(0f, entity.getSpeechTicks() - partialTick);
        float maxTicks = Math.max(1f, entity.getSpeechMaxTicks());
        float elapsed = Math.max(0f, maxTicks - remaining);
        float fadeIn = Mth.clamp(elapsed / 4.0f, 0f, 1f);
        float fadeOut = Mth.clamp(remaining / 12.0f, 0f, 1f);
        float alpha = Math.min(fadeIn, fadeOut);
        if (alpha <= 0.04f) {
            return;
        }
        float pop = elapsed < 4.0f
                ? (0.82f + 0.22f * Mth.sin(fadeIn * Mth.HALF_PI))
                : (elapsed < 7.0f ? Mth.lerp((elapsed - 4.0f) / 3.0f, 1.04f, 1.0f) : 1.0f);

        int maxW = 0;
        for (FormattedCharSequence line : lines) {
            int w = font.width(line);
            if (w > maxW) maxW = w;
        }

        int padX = 6;
        int padY = 4;
        int lineH = 10;
        int tailH = 4;
        float boxW = maxW + padX * 2;
        float boxH = lines.size() * lineH + padY * 2 - 1;
        float left = -boxW * 0.5f;
        float right = boxW * 0.5f;
        float bottom = -tailH;
        float top = bottom - boxH;

        int fillR = ribbon ? 44 : 46;
        int fillG = ribbon ? 18 : 32;
        int fillB = ribbon ? 28 : 24;
        int fillA = Mth.clamp((int) (212 * alpha), 0, 255);

        int borderR = ribbon ? 229 : 245;
        int borderG = ribbon ? 107 : 193;
        int borderB = ribbon ? 138 : 108;
        int borderA = Mth.clamp((int) (235 * alpha), 0, 255);

        poseStack.pushPose();
        if (gui == null) {
            positionWorldBubble(poseStack, entity, partialTick);
            float scale = 0.021f * pop;
            // 1.20.1 使用原版名牌坐标系，Z 正方向在文字背后。
            poseStack.scale(-scale, -scale, scale);
        } else {
            // 限制对话框最多占屏宽的六成、屏高的四分之一。F1 隐藏时由 HUD 层统一跳过。
            float available = (paired ? 0.46f : 0.60f) * gui.guiWidth();
            float fit = Math.min(available / (boxW + 2), 0.25f * gui.guiHeight() / (boxH + tailH + 2));
            float scale = Math.min(pop, fit);
            float offset = paired ? Math.min(81f, gui.guiWidth() * 0.245f) * (ribbon ? 1 : -1) : 0f;
            // 光晕写入了 Z=0 的深度。整块气泡（含文字背后的底板）都要在光晕之前。
            poseStack.translate(gui.guiWidth() * 0.5f + offset, gui.guiHeight() * 0.07f - top * scale, 2f);
            poseStack.scale(scale, scale, -scale);
        }
        Matrix4f pose = poseStack.last().pose();
        VertexConsumer vc = buffers.getBuffer(RenderType.textBackground());
        // 主背景填充
        emitQuad(vc, pose, left, top, right, bottom, 0.04f, fillR, fillG, fillB, fillA);
        // 1px 角色主题边框（曲奇暖金 / 绯缎玫红）
        emitQuad(vc, pose, left - 1f, top - 1f, right + 1f, top, 0.03f, borderR, borderG, borderB, borderA);
        emitQuad(vc, pose, left - 1f, bottom, right + 1f, bottom + 1f, 0.03f, borderR, borderG, borderB, borderA);
        emitQuad(vc, pose, left - 1f, top, left, bottom, 0.03f, borderR, borderG, borderB, borderA);
        emitQuad(vc, pose, right, top, right + 1f, bottom, 0.03f, borderR, borderG, borderB, borderA);
        // 底部居中小三角尾巴
        emitVertex(vc, pose, -3.5f, bottom + 0.5f, 0.035f, borderR, borderG, borderB, borderA);
        emitVertex(vc, pose, -0.6f, 0.0f, 0.035f, borderR, borderG, borderB, borderA);
        emitVertex(vc, pose, 0.6f, 0.0f, 0.035f, borderR, borderG, borderB, borderA);
        emitVertex(vc, pose, 3.5f, bottom + 0.5f, 0.035f, borderR, borderG, borderB, borderA);

        int textAlpha = Mth.clamp((int) (255 * alpha), 10, 255);
        int textColor = (textAlpha << 24) | 0xFFFFFF;
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence line = lines.get(i);
            float lx = -font.width(line) * 0.5f;
            float ly = top + padY + i * lineH;
            font.drawInBatch(line, lx, ly, textColor, false, pose, buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        }
        poseStack.popPose();
    }

    private static void emitQuad(VertexConsumer vc, Matrix4f pose, float x0, float y0, float x1, float y1, float z,
                                 int r, int g, int b, int a) {
        emitVertex(vc, pose, x0, y0, z, r, g, b, a);
        emitVertex(vc, pose, x0, y1, z, r, g, b, a);
        emitVertex(vc, pose, x1, y1, z, r, g, b, a);
        emitVertex(vc, pose, x1, y0, z, r, g, b, a);
    }

    private static void emitVertex(VertexConsumer vc, Matrix4f pose, float x, float y, float z,
                                   int r, int g, int b, int a) {
        vc.vertex(pose, x, y, z).color(r, g, b, a).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }

    public static final class CockroachModel extends GeoModel<CockroachEntity> {
        private static final ResourceLocation MODEL_COOKIE = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "geo/entity/roach_cookie.geo.json");
        private static final ResourceLocation MODEL_RIBBON = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "geo/entity/roach_ribbon.geo.json");
        private static final ResourceLocation ANIM_COOKIE = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "animations/entity/roach_cookie.animation.json");
        private static final ResourceLocation ANIM_RIBBON = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "animations/entity/roach_ribbon.animation.json");
        private static final ResourceLocation[] TEX_COOKIE = buildTextures("roach_cookie");
        private static final ResourceLocation[] TEX_RIBBON = buildTextures("roach_ribbon");

        private static ResourceLocation[] buildTextures(String prefix) {
            CockroachExpression[] all = CockroachExpression.values();
            ResourceLocation[] arr = new ResourceLocation[all.length];
            for (CockroachExpression expr : all) {
                arr[expr.id()] = ResourceLocation.fromNamespaceAndPath(
                        Justarod.MODID, "textures/entity/" + prefix + expr.textureSuffix() + ".png");
            }
            return arr;
        }

        @Override
        public ResourceLocation getModelResource(CockroachEntity entity) {
            return entity.isRibbon() ? MODEL_RIBBON : MODEL_COOKIE;
        }

        @Override
        public ResourceLocation getTextureResource(CockroachEntity entity) {
            int index = entity.resolveActiveExpression().id();
            return entity.isRibbon() ? TEX_RIBBON[index] : TEX_COOKIE[index];
        }

        @Override
        public ResourceLocation getAnimationResource(CockroachEntity entity) {
            return entity.isRibbon() ? ANIM_RIBBON : ANIM_COOKIE;
        }
    }
}
