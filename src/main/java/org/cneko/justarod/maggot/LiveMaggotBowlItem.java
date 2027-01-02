package org.cneko.justarod.maggot;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.cneko.justarod.JRNbtBridge;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/** 单只携带。普通地面释放，水锅洗澡，热锅和营火走安全互动。 */
public class LiveMaggotBowlItem extends Item {
    @Override
    public void initializeClient(Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(org.cneko.justarod.client.maggot.MaggotDishSpecialRenderer.EXTENSIONS);
    }

    public LiveMaggotBowlItem(Properties properties) {
        super(properties);
    }

    public static ItemStack captureFrom(MaggotEntity maggot) {
        ItemStack stack = new ItemStack(JRItems.LIVE_MAGGOT_BOWL);
        JRNbtBridge.setItemData(stack, MaggotSwarmJarItem.serializeMaggot(maggot));
        return stack;
    }

    @Nullable
    public static MaggotEntity spawnFromBowl(ServerLevel level, ItemStack stack, double x, double y, double z,
                                             @Nullable Player fallbackOwner) {
        CompoundTag tag = JRNbtBridge.itemData(stack);
        return MaggotSwarmJarItem.spawnFromTag(level, tag, x, y, z, fallbackOwner);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        // Disabling new captures alone must still allow pets in old bowls to return.
        if (!JRConfig.maggotEnabled()) return InteractionResult.FAIL;
        Level level = ctx.getLevel();
        BlockPos clicked = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;

        var state = level.getBlockState(clicked);
        if (state.is(Blocks.WATER_CAULDRON) || MaggotAccidents.litCampfire(state)
                || state.getBlock() instanceof MaggotCookingPotBlock) {
            if (level instanceof ServerLevel server) releaseAtCookware(ctx, server, player, clicked);
            return InteractionResult.SUCCESS;
        }

        MaggotCookingCompat.CookwareKind kind = MaggotCookingCompat.getActiveCookware(level, clicked);
        if (JRConfig.isMaggotCookingEnabled() && kind.isValid()) {
            if (!level.isClientSide && level instanceof ServerLevel sl) {
                if (MaggotCookingController.findCookingMaggotAt(sl, clicked) != null) {
                    if (player instanceof ServerPlayer sp) {
                        sp.displayClientMessage(Component.literal("§e这口厨具里已经有一只正在发抖挣扎的蛆娘啦！"), true);
                    }
                    return InteractionResult.SUCCESS;
                }
                MaggotEntity maggot = spawnFromBowl(sl, ctx.getItemInHand(),
                        clicked.getX() + 0.5, clicked.getY() + kind.entityOffsetY, clicked.getZ() + 0.5, player);
                if (maggot != null) {
                    if (MaggotCookingController.tryStartCooking(sl, maggot, clicked, player)) {
                        consumeAndReturnBowl(ctx, player);
                    } else {
                        maggot.discard();
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }

        // 未加热的炖锅 / 炼药锅给出贴心提示
        MaggotCookingCompat.CookwareKind unheated = MaggotCookingCompat.identifyCookware(level.getBlockState(clicked));
        if (unheated.isValid() && unheated.requiresHeatBelow) {
            if (!level.isClientSide && player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.literal("§e请在普通地面放出蛆娘。"), true);
            }
            return InteractionResult.SUCCESS;
        }

        // 普通地面：把活体蛆娘放出来
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            BlockPos spawnPos = clicked.relative(ctx.getClickedFace());
            MaggotEntity maggot = spawnFromBowl(sl, ctx.getItemInHand(),
                    spawnPos.getX() + 0.5, spawnPos.getY() + 0.05, spawnPos.getZ() + 0.5, player);
            if (maggot != null) {
                maggot.playTransientPose(MaggotPoseState.GET_UP, 26);
                sl.playSound(null, spawnPos, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.7f, 1.35f);
                sl.playSound(null, spawnPos, JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.5f, 1.3f);
                consumeAndReturnBowl(ctx, player);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void releaseAtCookware(UseOnContext ctx, ServerLevel level, Player player, BlockPos pos) {
        var state = level.getBlockState(pos);
        boolean bath = state.getBlock() instanceof MaggotCookingPotBlock;
        boolean cold = state.is(Blocks.WATER_CAULDRON) && !MaggotAccidents.hotWater(level, pos);
        if (!bath && !cold && !JRConfig.allowCookwareAccidents()) {
            if (player instanceof ServerPlayer sp) sp.displayClientMessage(Component.literal("§e厨具意外已关闭，请在普通地面放出她。"), true);
            return;
        }
        if (MaggotCookingController.findCookingMaggotAt(level, pos) != null) {
            if (player instanceof ServerPlayer sp) sp.displayClientMessage(Component.literal("§e锅里已经有一只蛆娘了。"), true);
            return;
        }
        MaggotEntity pet = spawnFromBowl(level, ctx.getItemInHand(),
                pos.getX() + 0.5, pos.getY() + 1.02, pos.getZ() + 0.5, player);
        if (pet == null) return;
        if (cold ? pet.washInCauldron(level, pos) : pet.accidents.start(level, pos, player)) {
            consumeAndReturnBowl(ctx, player);
        } else {
            pet.discard();
            if (player instanceof ServerPlayer sp) sp.displayClientMessage(Component.literal(bath
                    ? "§e请先加热炖锅，加入牛奶和甜食，再带已驯服的粉白蛆娘来泡澡。"
                    : "§e她还没缓过来，先在普通地面放她出来吧。"), true);
        }
    }

    private static void consumeAndReturnBowl(UseOnContext ctx, Player player) {
        if (!player.getAbilities().instabuild) {
            ctx.getItemInHand().shrink(1);
            ItemStack emptyBowl = new ItemStack(Items.BOWL);
            if (!player.getInventory().add(emptyBowl)) {
                player.drop(emptyBowl, false);
            }
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        CompoundTag tag = JRNbtBridge.itemData(stack);
        String petName = JRNbtBridge.getStringOr(tag, "PetName", "");
        boolean wild = JRNbtBridge.getIntOr(tag, "Variant", MaggotEntity.VARIANT_ARTIFICIAL) == MaggotEntity.VARIANT_WILD;
        if (!petName.isEmpty()) {
            return Component.literal("活体碗装「" + petName + "」");
        }
        return wild ? Component.literal("活体碗装野生灰白蛆娘") : super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = JRNbtBridge.itemData(stack);
        boolean wild = JRNbtBridge.getIntOr(tag, "Variant", MaggotEntity.VARIANT_ARTIFICIAL) == MaggotEntity.VARIANT_WILD;
        int clean = JRNbtBridge.getIntOr(tag, "Cleanliness", wild ? 20 : 100);
        tooltip.add(Component.literal("§7" + (wild ? "灰白蛆娘" : "粉白蛆娘")
                + (JRNbtBridge.getBooleanOr(tag, "Tamed", false) ? "（已驯服）" : "（未驯服）") + "  清洁度 " + clean + "%"));
        tooltip.add(Component.literal("§d右键地面放出她，右键冷水炼药锅洗澡。"));
        if (JRNbtBridge.getIntOr(tag, "Soot", MaggotAccidents.CLEAN) != MaggotAccidents.CLEAN) {
            tooltip.add(Component.literal("§7蹭了一身灰，也可以用海绵或水桶洗掉。"));
        }
        if (JRConfig.allowCookwareAccidents()) {
            tooltip.add(Component.literal("§e小心热水和营火，她会自己跳出来！"));
        }
    }
}
