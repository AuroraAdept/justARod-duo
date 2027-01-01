package org.cneko.justarod.client.ascaris;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import org.cneko.justarod.client.renderer.CompanionRenderer;
import software.bernie.geckolib.model.GeoModel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.ascaris.AscarisPoseState;

/**
 * 粉白蛔虫娘 GeckoLib 4 渲染器（v53：83 骨含模组胸部物理 3 骨 / 1,177 方块精简几何 / 49 动画 / 3 套 UV 一致眼部贴图动态无缝切换）。
 */
public class AscarisRenderer extends CompanionRenderer<AscarisEntity, AscarisRenderer.State> {

    public static final class State {
        float visualScale = 1.0f;
        int eyeVariant = AscarisEntity.EYE_DEFAULT;
        boolean shiveringCritical = false;
        float shiverPhase = 0f;
        float bustBounceY = 0f;
        float bustSwayX = 0f;
        float bustStrideAlt = 0f;
    }

    public AscarisRenderer(EntityRendererProvider.Context context) {
        super(context, new AscarisModel());
        this.shadowRadius = 0.42f;
    }

    @Override
    public boolean shouldRender(AscarisEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getCameraEntity() == entity && mc.options.getCameraType().isFirstPerson()) {
            return false;
        }
        return super.shouldRender(entity, frustum, camX, camY, camZ);
    }

    @Override
    protected State capture(AscarisEntity animatable, float partialTick) {
        State state = new State();
        state.visualScale = animatable.getEffectiveScale();
        state.eyeVariant = animatable.getEyeVariant();
        state.shiveringCritical = animatable.getPoseState() == AscarisPoseState.COLLAPSE
                && animatable.getExpelledStage() == AscarisEntity.EXPELLED_ALBENDAZOLE_CRITICAL;
        state.shiverPhase = (animatable.tickCount + partialTick) * 1.9f;
        state.bustBounceY = animatable.getBustBounceY(partialTick);
        state.bustSwayX = animatable.getBustSwayX(partialTick);
        state.bustStrideAlt = animatable.getBustStrideAlt(partialTick);
        return state;
    }

    @Override
    protected void adjustPose(State state, BoneSnapshots snapshots) {
        float by = state.bustBounceY;
        float bx = state.bustSwayX;
        float alt = state.bustStrideAlt;

        if (Math.abs(by) > 0.001f || Math.abs(bx) > 0.001f) {
            snapshots.ifPresent("bust", snap -> {
                snap.setPosY(snap.getPosY() + by * 0.48f);
                snap.setPosX(snap.getPosX() + bx * 0.32f);
                snap.setRotX(snap.getRotX() + by * 0.24f);
                snap.setRotZ(snap.getRotZ() - bx * 0.14f);
                float sqY = Mth.clamp(1.0f - by * 0.055f, 0.92f, 1.08f);
                float sqZ = Mth.clamp(1.0f + by * 0.048f, 0.93f, 1.08f);
                snap.updateScale(snap.getScaleX(), snap.getScaleY() * sqY, snap.getScaleZ() * sqZ);
            });
        }
        if (Math.abs(alt) > 0.001f) {
            snapshots.ifPresent("bust_left", snap -> {
                snap.setPosY(snap.getPosY() + alt * 0.16f);
                snap.setRotX(snap.getRotX() + alt * 0.08f);
                snap.setRotZ(snap.getRotZ() + alt * 0.05f);
            });
            snapshots.ifPresent("bust_right", snap -> {
                snap.setPosY(snap.getPosY() - alt * 0.16f);
                snap.setRotX(snap.getRotX() - alt * 0.08f);
                snap.setRotZ(snap.getRotZ() + alt * 0.05f);
            });
        }
    }

    @Override
    protected void transform(State state, PoseStack pose) {
        float s = state.visualScale;
        if (Math.abs(s - 1.0f) > 0.005f) {
            pose.scale(s, s, s);
        }
        if (state.shiveringCritical) {
            float jitter = Mth.sin(state.shiverPhase) * 0.015f;
            pose.translate(jitter, 0f, -jitter * 0.6f);
        }
    }

    public static final class AscarisModel extends GeoModel<AscarisEntity> {
        private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "geo/entity/ascaris.geo.json");
        private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "animations/entity/ascaris.animation.json");
        private static final ResourceLocation TEXTURE_DEFAULT = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "textures/entity/ascaris.png");
        private static final ResourceLocation TEXTURE_YANDERE = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "textures/entity/ascaris_yandere.png");
        private static final ResourceLocation TEXTURE_YANDERE_HEART = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "textures/entity/ascaris_yandere_heart.png");

        @Override
        public ResourceLocation getModelResource(AscarisEntity entity) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(AscarisEntity entity) {
            int variant = entity.getEyeVariant();
            return switch (variant) {
                case AscarisEntity.EYE_YANDERE -> TEXTURE_YANDERE;
                case AscarisEntity.EYE_YANDERE_HEART -> TEXTURE_YANDERE_HEART;
                default -> TEXTURE_DEFAULT;
            };
        }

        @Override
        public ResourceLocation getAnimationResource(AscarisEntity animatable) {
            return ANIMATION;
        }
    }
}
