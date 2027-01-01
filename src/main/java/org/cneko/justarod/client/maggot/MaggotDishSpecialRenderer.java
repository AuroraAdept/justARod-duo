package org.cneko.justarod.client.maggot;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.cneko.justarod.JRNbtBridge;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.maggot.MaggotEntity;

/** The original animated bowl and dish meshes use Forge's built-in item render path. */
public final class MaggotDishSpecialRenderer extends BlockEntityWithoutLevelRenderer {
    public static final IClientItemExtensions EXTENSIONS = new IClientItemExtensions() {
        private MaggotDishSpecialRenderer renderer;

        @Override
        public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (renderer == null) renderer = new MaggotDishSpecialRenderer();
            return renderer;
        }
    };

    private MaggotDishSpecialRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    private static final ResourceLocation TEX_ARTIFICIAL = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "textures/item/maggot_dish_artificial.png");
    private static final ResourceLocation TEX_WILD = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "textures/item/maggot_dish_wild.png");
    private static final ResourceLocation TEX_ROASTED = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "textures/item/maggot_dish_roasted.png");
    private static final ResourceLocation TEX_SASHIMI = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "textures/item/maggot_dish_sashimi.png");
    private static final ResourceLocation TEX_ONSEN = ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "textures/item/maggot_dish_onsen.png");

    public record Argument(int kind, boolean wild, int brothColor) {
    }

    private final MaggotDish3DModel model = new MaggotDish3DModel();


    public Argument extractArgument(ItemStack stack) {
        int kind = resolveKind(stack);
        CompoundTag tag = JRNbtBridge.itemData(stack);
        boolean wild;
        if (kind == MaggotDish3DModel.KIND_LIVE_BOWL) {
            wild = JRNbtBridge.getIntOr(tag, "Variant", MaggotEntity.VARIANT_ARTIFICIAL) == MaggotEntity.VARIANT_WILD;
        } else {
            wild = JRNbtBridge.getBooleanOr(tag, "Wild", false);
        }
        int brothColor = resolveBrothColor(kind, tag, wild);
        return new Argument(kind, wild, brothColor);
    }

    private static int resolveKind(ItemStack stack) {
        if (stack.is(JRItems.MAGGOT_SIMMER_SOUP)) return MaggotDish3DModel.KIND_SIMMER_SOUP;
        if (stack.is(JRItems.MAGGOT_SKILLET_ROAST)) return MaggotDish3DModel.KIND_SKILLET_ROAST;
        if (stack.is(JRItems.MAGGOT_LIVE_SASHIMI)) return MaggotDish3DModel.KIND_LIVE_SASHIMI;
        if (stack.is(JRItems.MAGGOT_ONSEN_PUDDING)) return MaggotDish3DModel.KIND_ONSEN_PUDDING;
        return MaggotDish3DModel.KIND_LIVE_BOWL;
    }

    private static int resolveBrothColor(int kind, CompoundTag tag, boolean wild) {
        if (kind == MaggotDish3DModel.KIND_ONSEN_PUDDING) {
            return 0xFFFFF3DC; // 温润牛奶蜂蜜奶冻色
        }
        if (kind != MaggotDish3DModel.KIND_SIMMER_SOUP) {
            return 0xFFFFFFFF;
        }
        String seasonings = JRNbtBridge.getStringOr(tag, "Seasonings", "");
        int flavor = JRNbtBridge.getIntOr(tag, "Flavor", MaggotEntity.FLAVOR_NONE);
        int stomach = JRNbtBridge.getIntOr(tag, "Stomach", MaggotEntity.STOMACH_EMPTY);
        if (seasonings.contains("rot") || stomach == MaggotEntity.STOMACH_ROT_GREEN) return 0xFF8AB852;
        if (flavor == MaggotEntity.FLAVOR_GLOW || seasonings.contains("glow")) return 0xFF70F0E0;
        if (flavor == MaggotEntity.FLAVOR_HONEY || seasonings.contains("honey") || seasonings.contains("gold")) return 0xFFF8C64E;
        if (seasonings.contains("milk")) return 0xFFFFF4E6;
        if (flavor == MaggotEntity.FLAVOR_CHORUS) return 0xFFC58BF2;
        return wild ? 0xFFD9C096 : 0xFFFFC2D4;
    }

    private static ResourceLocation resolveTexture(int kind, boolean wild) {
        return switch (kind) {
            case MaggotDish3DModel.KIND_SKILLET_ROAST -> TEX_ROASTED;
            case MaggotDish3DModel.KIND_LIVE_SASHIMI -> TEX_SASHIMI;
            case MaggotDish3DModel.KIND_ONSEN_PUDDING -> TEX_ONSEN;
            default -> wild ? TEX_WILD : TEX_ARTIFICIAL;
        };
    }

    private static void transform(PoseStack poses) {
        poses.translate(0.5, 0.14, 0.5);
        poses.scale(0.95f, -0.95f, -0.95f);
    }


    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poses,
                             MultiBufferSource buffers, int light, int overlay) {
        Argument arg = extractArgument(stack);
        Minecraft mc = Minecraft.getInstance();
        float time = mc.level == null ? System.currentTimeMillis() % 1200000L / 50f
                : mc.level.getGameTime() % 24000L + mc.getFrameTime();
        model.poseFor(arg.kind(), arg.wild(), time);
        var texture = resolveTexture(arg.kind(), arg.wild());
        var vertices = ItemRenderer.getFoilBufferDirect(buffers, RenderType.entityTranslucent(texture), false, stack.hasFoil());
        poses.pushPose();
        if (context.firstPerson()) {
            // The 1.20.1 hand renderer places custom items very close to the camera.
            poses.translate(0.5, 0.5, 0.5);
            poses.scale(0.6f, 0.6f, 0.6f);
            poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180));
            poses.translate(-0.5, -0.5, -0.5);
        }
        transform(poses);
        model.root.render(poses, vertices, light, overlay);
        if (arg.kind() == MaggotDish3DModel.KIND_SIMMER_SOUP || arg.kind() == MaggotDish3DModel.KIND_ONSEN_PUDDING) {
            int color = arg.brothColor();
            model.brothRoot.render(poses, vertices, light, overlay,
                    (color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1f);
        }
        poses.popPose();
    }
}
