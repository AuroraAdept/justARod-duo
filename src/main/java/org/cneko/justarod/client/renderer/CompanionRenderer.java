package org.cneko.justarod.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * GeckoLib 4 shares a model across entities. Apply the procedural pose after its
 * animation controllers and undo only those adjustments before the next draw.
 */
public abstract class CompanionRenderer<T extends Entity & GeoAnimatable, S> extends GeoEntityRenderer<T> {
    private S state;

    protected CompanionRenderer(EntityRendererProvider.Context context, GeoModel<T> model) {
        super(context, model);
    }

    protected abstract S capture(T entity, float partialTick);
    protected abstract void adjustPose(S state, BoneSnapshots snapshots);
    protected abstract void transform(S state, PoseStack pose);

    @Override
    public void preRender(PoseStack pose, T entity, BakedGeoModel baked, MultiBufferSource buffers,
                          VertexConsumer vertices, boolean reRender, float partial, int light, int overlay,
                          float red, float green, float blue, float alpha) {
        super.preRender(pose, entity, baked, buffers, vertices, reRender, partial, light, overlay, red, green, blue, alpha);
        state = capture(entity, partial);
        if (!reRender) transform(state, pose);
    }

    @Override
    public void renderRecursively(PoseStack pose, T entity, GeoBone bone, RenderType type,
                                  MultiBufferSource buffers, VertexConsumer vertices, boolean reRender,
                                  float partial, int light, int overlay, float red, float green, float blue, float alpha) {
        if (bone.getParent() != null || state == null) {
            super.renderRecursively(pose, entity, bone, type, buffers, vertices, reRender, partial, light, overlay,
                    red, green, blue, alpha);
            return;
        }
        try (BoneSnapshots bones = new BoneSnapshots(getGeoModel())) {
            adjustPose(state, bones);
            super.renderRecursively(pose, entity, bone, type, buffers, vertices, reRender, partial, light, overlay,
                    red, green, blue, alpha);
        }
    }

    private record Transform(float x, float y, float z, float rx, float ry, float rz, float sx, float sy, float sz) {
        Transform(GeoBone b) {
            this(b.getPosX(), b.getPosY(), b.getPosZ(), b.getRotX(), b.getRotY(), b.getRotZ(),
                    b.getScaleX(), b.getScaleY(), b.getScaleZ());
        }

        void restore(GeoBone bone) {
            bone.updatePosition(x, y, z);
            bone.updateRotation(rx, ry, rz);
            bone.updateScale(sx, sy, sz);
        }
    }

    protected static final class BoneSnapshots implements AutoCloseable {
        private final GeoModel<?> model;
        private final Map<GeoBone, Transform> initial = new IdentityHashMap<>();

        private BoneSnapshots(GeoModel<?> model) {
            this.model = model;
        }

        public void ifPresent(String name, Consumer<GeoBone> action) {
            model.getBone(name).ifPresent(bone -> {
                initial.computeIfAbsent(bone, Transform::new);
                action.accept(bone);
            });
        }

        @Override
        public void close() {
            initial.forEach((bone, old) -> old.restore(bone));
        }
    }
}
