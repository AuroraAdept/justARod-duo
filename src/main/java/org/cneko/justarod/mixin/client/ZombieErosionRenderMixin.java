package org.cneko.justarod.mixin.client;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import org.cneko.justarod.client.maggot.ZombieErosionAccess;
import org.cneko.justarod.maggot.MaggotEntity;
import org.cneko.justarod.config.JRConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * 提取正在被蛆娘啃食的僵尸侵蚀程度，并随血肉被啃净逐渐呈现惨白失血腐朽色调。
 */
@Mixin(LivingEntityRenderer.class)
public abstract class ZombieErosionRenderMixin {

    @Unique private float justarod$erosionTint;

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"))
    private void justarod$extractZombieErosion(LivingEntity entity, float yaw, float partialTick, PoseStack pose,
                                              MultiBufferSource buffer, int light, CallbackInfo ci) {
        justarod$erosionTint = 0;
        if (!(entity instanceof Zombie zombie && entity instanceof ZombieErosionAccess access) || !JRConfig.maggotEnabled()) return;
        List<MaggotEntity> maggots = zombie.level().getEntitiesOfClass(MaggotEntity.class,
                zombie.getBoundingBox().inflate(3.5),
                m -> m.isAlive() && m.isClinging() && m.getClingHostId() == zombie.getId());
        if (maggots.isEmpty()) {
            access.justarod$setErosion(0.0f);
            access.justarod$setMaggotCount(0);
            return;
        }
        float missingRatio = 1.0f - (zombie.getHealth() / Math.max(1.0f, zombie.getMaxHealth()));
        float erosion = Mth.clamp(Math.max(0.12f, missingRatio), 0.12f, 0.98f);
        justarod$erosionTint = erosion;
        access.justarod$setErosion(erosion);
        access.justarod$setMaggotCount(maggots.size());
    }

    @ModifyArg(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V"), index = 4)
    private float justarod$tintRed(float value) {
        return value * Mth.lerp(justarod$erosionTint, 1f, 168f / 255f);
    }

    @ModifyArg(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V"), index = 5)
    private float justarod$tintGreen(float value) {
        return value * Mth.lerp(justarod$erosionTint, 1f, 160f / 255f);
    }

    @ModifyArg(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V"), index = 6)
    private float justarod$tintBlue(float value) {
        return value * Mth.lerp(justarod$erosionTint, 1f, 152f / 255f);
    }
}
