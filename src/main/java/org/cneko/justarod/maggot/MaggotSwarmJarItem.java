package org.cneko.justarod.maggot;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.JRNbtBridge;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * 蛆娘群收纳罐（批量活体管理工具，单罐最多收纳 32 只完整活体蛆娘）：
 * <ul>
 *   <li><b>右键单只活体蛆娘</b> → 精准收纳这一只进罐；</li>
 *   <li><b>对着空气右键 / 空罐右键方块</b> → 一键群吸 6 格内所有活体蛆娘（方便整缸搬家或清场）；</li>
 *   <li><b>有货右键地面</b> → 一次性倾倒罐内全部蛆娘；</li>
 *   <li><b>潜行 + 有货右键地面</b> → 精准放出 1 只。</li>
 * </ul>
 */
public class MaggotSwarmJarItem extends Item {

    public static final int MAX_CAPACITY = 32;
    public static final double SCOOP_RADIUS = 6.0;
    private static final String KEY_MAGGOTS = "Maggots";

    private static final DustParticleOptions PINK_SWIRL = new DustParticleOptions(Vec3.fromRGB24(0xFFA8CC).toVector3f(), 0.9f);
    private static final DustParticleOptions CYAN_SWIRL = new DustParticleOptions(Vec3.fromRGB24(0x74F2E8).toVector3f(), 0.85f);

    public MaggotSwarmJarItem(Properties properties) {
        super(properties);
    }

    // ===== 罐内数据读写。与碗相同，背包物品在捕获处掉落，不在便携存档中嵌套容器。 =====

    public static int getCount(ItemStack stack) {
        return readMaggotList(stack).size();
    }

    public static boolean isFull(ItemStack stack) {
        return getCount(stack) >= MAX_CAPACITY;
    }

    public static ListTag readMaggotList(ItemStack stack) {
        if (stack.isEmpty()) return new ListTag();
        CompoundTag root = JRNbtBridge.itemData(stack);
        return root.getList(KEY_MAGGOTS, Tag.TAG_COMPOUND);
    }

    private static void writeMaggotList(ItemStack stack, ListTag list) {
        CompoundTag root = JRNbtBridge.itemData(stack);
        if (list.isEmpty()) {
            root.remove(KEY_MAGGOTS);
        } else {
            root.put(KEY_MAGGOTS, list);
        }
        if (root.isEmpty()) {
            JRNbtBridge.setItemData(stack, null);
        } else {
            JRNbtBridge.setItemData(stack, root);
        }
    }

    /** 碗和收纳罐使用相同的单只存档，旧存档缺少的字段按原有默认值处理。 */
    public static CompoundTag serializeMaggot(MaggotEntity m) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Variant", m.getVariant());
        m.saveFeedingState(tag, true);
        tag.putInt("Cleanliness", m.getCleanliness());
        tag.putInt("Hunger", m.getHunger());
        tag.putInt("Trust", m.getTrust());
        tag.putFloat("VisualScale", m.getVisualScale());
        tag.putFloat("Health", m.getHealth());
        tag.putInt("Soot", m.getSoot());
        tag.putInt("CookCooldown", m.getCookingEscapeCooldown());
        tag.putBoolean("Tamed", m.isTame());
        if (m.getOwnerUUID() != null) {
            tag.putString("OwnerUuid", m.getOwnerUUID().toString());
        }
        if (m.hasCustomName() && m.getCustomName() != null) {
            tag.putString("PetName", m.getCustomName().getString());
        }
        return tag;
    }

    @Nullable
    public static MaggotEntity spawnFromTag(ServerLevel level, CompoundTag tag, double x, double y, double z,
                                            @Nullable Player fallbackOwner) {
        if (!JRConfig.maggotEnabled()) return null;
        MaggotEntity maggot = JREntities.MAGGOT.create(level);
        if (maggot == null) return null;
        int variant = JRNbtBridge.getIntOr(tag, "Variant", MaggotEntity.VARIANT_ARTIFICIAL);
        if (variant == MaggotEntity.VARIANT_WILD) {
            maggot.configureAsWild();
        } else {
            maggot.configureAsArtificial();
        }
        maggot.loadFeedingState(tag, true);
        maggot.setCleanliness(JRNbtBridge.getIntOr(tag, "Cleanliness", variant == MaggotEntity.VARIANT_WILD ? 20 : 100));
        maggot.setHunger(JRNbtBridge.getIntOr(tag, "Hunger", 75));
        maggot.setTrust(JRNbtBridge.getIntOr(tag, "Trust", 40));
        maggot.setVisualScale(JRNbtBridge.getFloatOr(tag, "VisualScale", 1.0f));
        maggot.setSoot(JRNbtBridge.getIntOr(tag, "Soot", MaggotAccidents.CLEAN));
        maggot.setCookingEscapeCooldown(JRNbtBridge.getIntOr(tag, "CookCooldown", 0));
        if (JRNbtBridge.getBooleanOr(tag, "Tamed", false)) {
            // A valid owner must not change when a different player releases the pet while the owner is offline.
            try {
                maggot.setOwnerUUID(UUID.fromString(JRNbtBridge.getStringOr(tag, "OwnerUuid", "")));
                maggot.setTame(true);
            } catch (IllegalArgumentException ignored) {
                if (fallbackOwner != null) maggot.tame(fallbackOwner);
            }
        }
        String petName = JRNbtBridge.getStringOr(tag, "PetName", "");
        if (!petName.isEmpty()) {
            maggot.setCustomName(Component.literal(petName));
        }
        maggot.setHealth(net.minecraft.util.Mth.clamp(JRNbtBridge.getFloatOr(tag, "Health", maggot.getMaxHealth()), 0.01f, maggot.getMaxHealth()));
        maggot.setPos(x, y, z);
        return level.addFreshEntity(maggot) ? maggot : null;
    }

    // ===== 批量收纳与批量释放核心方法 =====

    /** 收纳单只活体蛆娘（右键点击实体时调用）。 */
    public static InteractionResult captureSingle(ServerLevel level, ItemStack jar, MaggotEntity maggot, Player player) {
        if (!JRConfig.maggotEnabled() || !maggot.isAlive() || maggot.isDancing() || maggot.isClinging() || maggot.isBeingCooked()) {
            return InteractionResult.PASS;
        }
        ListTag list = readMaggotList(jar);
        if (list.size() >= MAX_CAPACITY) {
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.literal("§e蛆娘群收纳罐已经装满啦（" + MAX_CAPACITY + "/" + MAX_CAPACITY + "）！"), true);
            }
            return InteractionResult.SUCCESS;
        }
        list.add(serializeMaggot(maggot));
        writeMaggotList(jar, list);
        Vec3 mp = maggot.position();
        MaggotCookingController.dropBackpackSafely(level, maggot, maggot.blockPosition());
        maggot.discard();
        level.sendParticles(PINK_SWIRL, mp.x, mp.y + 0.35, mp.z, 8, 0.2, 0.2, 0.2, 0.03);
        level.playSound(null, mp.x, mp.y, mp.z, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.7f, 1.3f);
        if (player instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.literal("§d✦ 咻！已收纳 1 只蛆娘进罐（当前 §e" + list.size() + "/" + MAX_CAPACITY + "§d）~"), true);
        }
        return InteractionResult.SUCCESS;
    }

    /** 一键群吸指定中心点 6 格范围内的所有活体蛆娘（直到罐满）。 */
    public static int scoopNearby(ServerLevel level, ItemStack jar, Vec3 center, @Nullable Player player) {
        if (!JRConfig.maggotEnabled()) return 0;
        ListTag list = readMaggotList(jar);
        int space = MAX_CAPACITY - list.size();
        if (space <= 0) {
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.literal("§e蛆娘群收纳罐已满（" + MAX_CAPACITY + "/" + MAX_CAPACITY + "），无法继续收纳！"), true);
            }
            return 0;
        }

        AABB box = new AABB(center, center).inflate(SCOOP_RADIUS);
        List<MaggotEntity> candidates = level.getEntitiesOfClass(MaggotEntity.class, box,
                m -> m.isAlive() && !m.isDancing() && !m.isClinging() && !m.isBeingCooked());
        candidates.sort(Comparator.comparingDouble(m -> m.distanceToSqr(center)));

        int scooped = 0;
        for (MaggotEntity m : candidates) {
            if (scooped >= space) break;
            list.add(serializeMaggot(m));
            Vec3 mp = m.position();
            level.sendParticles(PINK_SWIRL, mp.x, mp.y + 0.35, mp.z, 5, 0.18, 0.18, 0.18, 0.03);
            MaggotCookingController.dropBackpackSafely(level, m, m.blockPosition());
            m.discard();
            scooped++;
        }

        if (scooped > 0) {
            writeMaggotList(jar, list);
            level.playSound(null, center.x, center.y, center.z, JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.PLAYERS, 0.85f, 1.25f);
            level.sendParticles(CYAN_SWIRL, center.x, center.y + 0.6, center.z, 14, 0.5, 0.3, 0.5, 0.04);
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.literal(
                        "§d✦ 嗖嗖嗖！一键收纳了 §a" + scooped + " §d只蛆娘（罐内共 §e" + list.size() + "/" + MAX_CAPACITY + "§d）！"), true);
            }
        } else if (player instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.literal("§7周围 " + (int) SCOOP_RADIUS + " 格内没有可收纳的活体蛆娘哦~"), true);
        }
        return scooped;
    }

    /** 释放罐内蛆娘（releaseAll=true 一次性全倒出，false 精准放出 1 只）。 */
    public static int releaseFromJar(ServerLevel level, ItemStack jar, double x, double y, double z,
                                     @Nullable Player player, boolean releaseAll) {
        if (!JRConfig.maggotEnabled()) return 0;
        ListTag list = readMaggotList(jar);
        if (list.isEmpty()) return 0;

        int toRelease = releaseAll ? list.size() : 1;
        int released = 0;
        for (int i = 0; i < toRelease && !list.isEmpty(); i++) {
            int lastIdx = list.size() - 1;
            CompoundTag tag = list.getCompound(lastIdx);
            if (tag == null) break;

            double angle = (Math.PI * 2.0 * i) / Math.max(1, toRelease);
            double spread = toRelease == 1 ? 0.0 : 0.45;
            double sx = x + Math.cos(angle) * spread;
            double sz = z + Math.sin(angle) * spread;
            MaggotEntity m = spawnFromTag(level, tag, sx, y, sz, player);
            if (m == null) break;
            list.remove(lastIdx);
            m.playTransientPose(MaggotPoseState.HAPPY, 30);
            released++;
        }

        writeMaggotList(jar, list);
        if (released > 0) {
            level.playSound(null, x, y, z, JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.BLOCKS, 0.85f, 1.05f);
            level.sendParticles(PINK_SWIRL, x, y + 0.35, z, Math.min(24, 6 + released * 2), 0.4, 0.25, 0.4, 0.04);
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.literal(
                        "§d✦ 扑通！已将 §a" + released + " §d只蛆娘放了出来（罐内剩余 §e" + list.size() + "/" + MAX_CAPACITY + "§d）~"), true);
            }
        }
        return released;
    }

    // ===== 右键交互 =====

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!JRConfig.maggotEnabled()) return InteractionResultHolder.fail(stack);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            scoopNearby(sl, stack, player.position(), player);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!JRConfig.maggotEnabled()) return InteractionResult.FAIL;
        Level level = ctx.getLevel();
        BlockPos clicked = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        ItemStack stack = ctx.getItemInHand();

        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;

        if (getCount(stack) == 0) {
            Vec3 center = Vec3.atCenterOf(clicked);
            scoopNearby(sl, stack, center, player);
            return InteractionResult.SUCCESS;
        }

        // 2. 罐子有货 -> 默认倾倒全部，潜行精准放 1 只
        boolean releaseAll = !player.isShiftKeyDown();

        BlockPos placePos = clicked.relative(ctx.getClickedFace());
        releaseFromJar(sl, stack, placePos.getX() + 0.5, placePos.getY() + 0.1, placePos.getZ() + 0.5,
                player, releaseAll);
        return InteractionResult.SUCCESS;
    }

    // ===== 物品进度条与 Tooltip =====

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getCount(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int c = getCount(stack);
        if (c <= 0) return 0;
        return Math.max(1, Math.min(13, (int) Math.round((c * 13.0) / MAX_CAPACITY)));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        int c = getCount(stack);
        if (c >= MAX_CAPACITY) return 0x66FFDD;
        if (c >= MAX_CAPACITY / 2) return 0xFF9AD2;
        return 0xFFD2A8;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        ListTag list = readMaggotList(stack);
        int total = list.size();
        int wild = 0;
        int glow = 0;
        for (int i = 0; i < total; i++) {
            CompoundTag t = list.getCompound(i);
            if (t == null) continue;
            if (JRNbtBridge.getIntOr(t, "Variant", MaggotEntity.VARIANT_ARTIFICIAL) == MaggotEntity.VARIANT_WILD) wild++;
            if (JRNbtBridge.getIntOr(t, "Flavor", MaggotEntity.FLAVOR_NONE) == MaggotEntity.FLAVOR_GLOW) glow++;
        }
        int art = total - wild;
        tooltip.add(Component.translatable("tooltip.justarod.maggot_swarm_jar.count",
                total, MAX_CAPACITY, art, wild, glow).withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.justarod.maggot_swarm_jar.scoop")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.justarod.maggot_swarm_jar.release")
                .withStyle(ChatFormatting.GRAY));
    }
}
