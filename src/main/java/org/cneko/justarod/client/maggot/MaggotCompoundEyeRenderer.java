package org.cneko.justarod.client.maggot;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.cneko.justarod.client.ascaris.AscarisClientState;
import org.cneko.justarod.config.JRConfig;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL30;

import java.io.IOException;

/** Capture the real level at each angle before the normal pass. Only the final composite touches the HUD viewport. */
public final class MaggotCompoundEyeRenderer {
    private static final ResourceLocation CHAIN = ResourceLocation.fromNamespaceAndPath("justarod", "shaders/post/companion.json");
    private static PostChain eyes, blur;
    private static PostPass blurH, blurV;
    private static int width, height;
    private static boolean panorama, failed;

    private static final int AUX_W = 320;
    private static final int AUX_H = 240;

    @Nullable
    private static TextureTarget auxLeft = null;
    @Nullable
    private static TextureTarget auxRight = null;
    @Nullable
    private static TextureTarget auxBack = null;

    private static boolean capturingAux = false;
    private static boolean auxReadyLeft = false;
    private static boolean auxReadyRight = false;
    private static boolean auxReadyBack = false;
    private static int frameCounter = 0;

    // 相机覆写状态（由 MaggotCompoundEyeCameraMixin 读取）
    private static float overrideYawOffset = 0f;
    private static boolean overridePitchLevel = false;
    private static float overridePitchScale = 1.0f;
    private static boolean overrideExact90HFov = false;
    private static float overrideFixedFov = 0f;
    private MaggotCompoundEyeRenderer() {
    }

    public static boolean isCapturingAux() {
        return capturingAux;
    }

    static boolean isCompoundVisionActive() {
        return JRConfig.maggotEnabled() && !failed && MaggotClientState.hasCompoundVision();
    }

    public static boolean isCameraOverrideActive() {
        return capturingAux || (isCompoundVisionActive() && MaggotClientState.isPanorama360());
    }

    public static boolean isFovOverrideActive() {
        return capturingAux || isCompoundVisionActive();
    }

    public static float yawOffset() {
        return capturingAux ? overrideYawOffset : 0f;
    }

    public static float resolvePitch(float basePitch) {
        if (capturingAux) {
            if (overridePitchLevel) return 0.0f;
            return Mth.clamp(basePitch * overridePitchScale, -16.0f, 16.0f);
        }
        // 真·360° 全景模式的主前视也保持水平地平线（或极轻倾角），保证前/左/右/后四张无缝衔接！
        if (isCameraOverrideActive()) {
            return 0.0f;
        }
        return basePitch;
    }

    public static float resolveFov(float vanillaFov) {
        Minecraft mc = Minecraft.getInstance();
        int winW = Math.max(1, mc.getWindow().getWidth());
        int winH = Math.max(1, mc.getWindow().getHeight());
        double aspect = (double) winW / (double) winH;

        if (capturingAux) {
            if (overrideExact90HFov) {
                // 精确水平 90° FOV 对应的垂直 FOV：2 * atan(tan(45°) / aspect)
                return Mth.clamp((float) Math.toDegrees(2.0 * Math.atan(1.0 / aspect)), 35.0f, 115.0f);
            }
            return overrideFixedFov > 1.0f ? overrideFixedFov : 92.0f;
        }
        if (isCompoundVisionActive()) {
            if (MaggotClientState.isPanorama360()) {
                return Mth.clamp((float) Math.toDegrees(2.0 * Math.atan(1.0 / aspect)), 35.0f, 115.0f);
            }
            // 模式 1：柔和广角前视，比人类视野更宽广但不拉伸眩晕
            return Math.min(106.0f, vanillaFov + 14.0f);
        }
        return vanillaFov;
    }

    public static void captureBeforeMainLevel(GameRenderer renderer, float partialTick, long finishTime) {
        Minecraft mc = Minecraft.getInstance();
        if (capturingAux || failed || mc.level == null || mc.player == null) return;
        if (!isCompoundVisionActive()) {
            auxReadyLeft = auxReadyRight = auxReadyBack = false;
            return;
        }
        RenderTarget main = mc.getMainRenderTarget();
        boolean mode360 = MaggotClientState.isPanorama360();
        if (mode360 != panorama) {
            if (eyes != null) eyes.close();
            eyes = null;
            auxReadyLeft = auxReadyRight = auxReadyBack = false;
            panorama = mode360;
        }
        if (auxLeft == null) {
            auxLeft = new TextureTarget(AUX_W, AUX_H, false, Minecraft.ON_OSX);
            auxRight = new TextureTarget(AUX_W, AUX_H, false, Minecraft.ON_OSX);
            auxBack = new TextureTarget(AUX_W, AUX_H, false, Minecraft.ON_OSX);
        }
        frameCounter++;
        capturingAux = true;
        try {
            if (mode360) {
                // 真·360° 全景模式：每帧同步更新 左(-90°) / 右(+90°) / 后(+180°)，转头无缝零延迟！
                captureSingleFace(renderer, main, partialTick, finishTime,
                        -90.0f, true, 0f, true, 90.0f, auxLeft);
                auxReadyLeft = true;
                captureSingleFace(renderer, main, partialTick, finishTime,
                        90.0f, true, 0f, true, 90.0f, auxRight);
                auxReadyRight = true;
                captureSingleFace(renderer, main, partialTick, finishTime,
                        180.0f, true, 0f, true, 90.0f, auxBack);
                auxReadyBack = true;
            } else {
                // 日常后视副眼模式：首次同时渲染左右两面，后续隔帧交替更新，极致流畅几乎不掉帧！
                boolean doLeft = !auxReadyLeft || (frameCounter % 2 == 0);
                boolean doRight = !auxReadyRight || (frameCounter % 2 == 1);
                if (doLeft) {
                    captureSingleFace(renderer, main, partialTick, finishTime,
                            -130.0f, false, 0.25f, false, 94.0f, auxLeft);
                    auxReadyLeft = true;
                }
                if (doRight) {
                    captureSingleFace(renderer, main, partialTick, finishTime,
                            130.0f, false, 0.25f, false, 94.0f, auxRight);
                    auxReadyRight = true;
                }
            }
        } finally {
            capturingAux = false;
            overrideYawOffset = 0;
            overridePitchLevel = overrideExact90HFov = false;
            overridePitchScale = 1;
            overrideFixedFov = 0;
            main.bindWrite(true);
            main.clear(Minecraft.ON_OSX);
            main.bindWrite(true);
        }
    }

    private static void captureSingleFace(GameRenderer renderer, RenderTarget main, float partialTick, long finishTime,
                                          float yawOffsetDeg, boolean levelPitch, float pitchScale,
                                          boolean exact90HFov, float fixedFov, TextureTarget dest) {
        overrideYawOffset = yawOffsetDeg;
        overridePitchLevel = levelPitch;
        overridePitchScale = pitchScale;
        overrideExact90HFov = exact90HFov;
        overrideFixedFov = fixedFov;

        main.clear(Minecraft.ON_OSX);
        main.bindWrite(true);
        renderer.renderLevel(partialTick, finishTime, new PoseStack());
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, dest.frameBufferId);
        GL30.glBlitFramebuffer(0, 0, main.viewWidth, main.viewHeight, 0, 0, dest.viewWidth, dest.viewHeight,
                GL30.GL_COLOR_BUFFER_BIT, GL30.GL_LINEAR);
        main.bindWrite(true);
    }

    private static void aux(PostPass pass, String name, TextureTarget target) {
        pass.addAuxAsset(name, target::getColorTextureId, target.width, target.height);
    }

    public static void applyCompositePostEffect(float partialTick) {
        if (capturingAux || failed) return;
        float amount = Math.max(JRConfig.ascarisEnabled() ? AscarisClientState.blur() : 0f,
                JRConfig.maggotEnabled() ? MaggotClientState.blur() : 0f);
        boolean compound = isCompoundVisionActive() && auxReadyLeft && auxReadyRight
                && (!panorama || auxReadyBack);
        if (amount <= 0 && !compound) return;
        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = mc.getMainRenderTarget();
        try {
            if (width != main.width || height != main.height) {
                width = main.width;
                height = main.height;
                if (blur != null) blur.resize(width, height);
                if (eyes != null) eyes.resize(width, height);
            }
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            if (compound) {
                if (eyes == null) {
                    eyes = new PostChain(mc.getTextureManager(), mc.getResourceManager(), main, CHAIN);
                    RenderTarget swap = eyes.getTempTarget("swap");
                    PostPass pass = eyes.addPass("justarod:maggot_compound_eye" + (panorama ? "_360" : ""), main, swap);
                    aux(pass, panorama ? "LeftSampler" : "RearLeftSampler", auxLeft);
                    aux(pass, panorama ? "RightSampler" : "RearRightSampler", auxRight);
                    if (panorama) aux(pass, "BackSampler", auxBack);
                    eyes.addPass("blit", swap, main);
                    eyes.resize(width, height);
                }
                eyes.process(partialTick);
            }
            if (amount > 0) {
                if (blur == null) {
                    blur = new PostChain(mc.getTextureManager(), mc.getResourceManager(), main, CHAIN);
                    RenderTarget swap = blur.getTempTarget("swap");
                    blurH = blur.addPass("blur", main, swap);
                    blurV = blur.addPass("blur", swap, main);
                    blurH.getEffect().safeGetUniform("BlurDir").set(1f, 0f);
                    blurV.getEffect().safeGetUniform("BlurDir").set(0f, 1f);
                    blur.resize(width, height);
                }
                float radius = Math.max(1, Math.round(10 * amount));
                blurH.getEffect().safeGetUniform("Radius").set(radius);
                blurV.getEffect().safeGetUniform("Radius").set(radius);
                blur.process(partialTick);
            }
        } catch (IOException | RuntimeException ex) {
            LogUtils.getLogger().error("Unable to load JustARod post effects", ex);
            destroyTargets();
            failed = true;
        } finally {
            main.bindWrite(true);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
        }
    }

    public static void destroyTargets() {
        if (eyes != null) eyes.close();
        if (blur != null) blur.close();
        eyes = blur = null;
        blurH = blurV = null;
        failed = false;
        if (auxLeft != null) { auxLeft.destroyBuffers(); auxLeft = null; }
        if (auxRight != null) { auxRight.destroyBuffers(); auxRight = null; }
        if (auxBack != null) { auxBack.destroyBuffers(); auxBack = null; }
        auxReadyLeft = false;
        auxReadyRight = false;
        auxReadyBack = false;
    }
}
