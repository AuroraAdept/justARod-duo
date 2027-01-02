package org.cneko.justarod.scale;

import net.minecraftforge.common.ForgeMod;
import java.nio.charset.StandardCharsets;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.JRAttributes;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.body.BodyWorld;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 玩家「萌态体型」(justarod:player.cute_scale) 统一物理控制器：
 * - 不修改头身比例（尊重前置模组自带体型模型），仅做丝滑缩放插值与符合直觉的物理曲线联动；
 * - 解决原版直接改 justarod:scale 时视角狂晃、速度过快/过慢、跳跃失衡、卡半砖、第三人称相机过远等痛点；
 * - 所有衍生修改均为瞬态修饰符（TRANSIENT），恢复 1.0 后自动完全卸载、零残留。
 */
public final class CuteScaleController {

    public static final float MIN_SCALE = 0.25f;
    public static final float MAX_SCALE = 4.0f;
    private static final double BODY_MIN_SCALE = 1.0;
    private static final double BODY_MAX_SCALE = 1.10;
    /** 体型 <= 此阈值时，可被粉白蛔虫娘捧起安放在胸口上 */
    public static final float CHEST_RIDE_MAX_SCALE = 0.65f;
    /** 骑在胸口上时若长大超过此阈值则自动温柔放回地面 */
    public static final float CHEST_RIDE_DISMOUNT_SCALE = 0.72f;

    private static final UUID MOD_SCALE = id("cute_scale_size");
    private static final UUID MOD_BODY_SCALE = id("inside_body_size");
    private static final UUID MOD_SPEED = id("cute_scale_speed");
    private static final UUID MOD_GRAVITY = id("cute_scale_gravity");
    private static final UUID MOD_STEP = id("cute_scale_step");
    private static final UUID MOD_BLOCK_REACH = id("cute_scale_block_reach");
    private static final UUID MOD_ENTITY_REACH = id("cute_scale_entity_reach");

    private static final Map<UUID, Float> SMOOTH_SCALE = new ConcurrentHashMap<>();
    private CuteScaleController() {
    }

    private static UUID id(String path) {
        return UUID.nameUUIDFromBytes((Justarod.MODID + ":" + path).getBytes(StandardCharsets.UTF_8));
    }

    public static float physicalScale(LivingEntity entity) {
        if (entity instanceof Player player) {
            if (player.getAttributes() == null) return 1;
            AttributeInstance attribute = player.getAttribute(JRAttributes.SCALE);
            return attribute == null ? 1 : (float) attribute.getValue();
        }
        return entity == null ? 1 : entity.getScale();
    }

    /** 读取玩家当前的萌态体型属性值（非玩家生物回退原版 scale） */
    public static float getCuteScale(LivingEntity entity) {
        if (entity == null) return 1.0f;
        if (entity instanceof Player) {
            AttributeInstance attr = entity.getAttribute(JRAttributes.PLAYER_CUTE_SCALE);
            if (attr != null) {
                return Mth.clamp((float) attr.getValue(), MIN_SCALE, MAX_SCALE);
            }
        }
        return physicalScale(entity);
    }

    /** 是否足够娇小，可以被蛔虫娘捧到胸口上 */
    public static boolean isSmallEnoughForChest(LivingEntity entity) {
        if (entity == null) return false;
        return getCuteScale(entity) <= CHEST_RIDE_MAX_SCALE || physicalScale(entity) <= CHEST_RIDE_MAX_SCALE;
    }

    /** 供客户端防抖混合器使用：当前实际生效的体型比例 */
    public static float getEffectiveClientScale(Player player) {
        return Mth.clamp(physicalScale(player), MIN_SCALE, MAX_SCALE);
    }

    public static float cameraDistanceScale(Player player) {
        return Mth.clamp((float) Math.pow(physicalScale(player), 0.72), 0.35f, 2.35f);
    }

    /** 服务端每 Tick 丝滑插值并同步联动全部物理修饰符 */
    public static void tickPlayer(Player player) {
        if (player.level().isClientSide) return;
        AttributeInstance cuteAttr = player.getAttribute(JRAttributes.PLAYER_CUTE_SCALE);
        if (cuteAttr == null) return;

        float target = Mth.clamp((float) cuteAttr.getValue(), MIN_SCALE, MAX_SCALE);
        float current = SMOOTH_SCALE.getOrDefault(player.getUUID(), target);

        // 丝滑过渡，避免单次注射生长/逆生长剂时眼高与碰撞箱瞬间跳变
        float diff = target - current;
        if (Math.abs(diff) <= 0.004f) {
            current = target;
        } else {
            float step = Mth.clamp(diff * 0.22f, -0.055f, 0.055f);
            if (Math.abs(step) < 0.004f) {
                step = Math.copySign(0.004f, diff);
            }
            current += step;
        }
        SMOOTH_SCALE.put(player.getUUID(), current);

        if (Math.abs(current - 1.0f) < 0.003f && Math.abs(target - 1.0f) < 0.003f) {
            SMOOTH_SCALE.remove(player.getUUID());
            current = 1.0f;
        }
        applyScale(player, current);
    }

    /** 在属性副本上预演玩家在体外的最终物理倍率，保留其他模组的修饰符。 */
    public static float projectedScale(Player player, double targetBase) {
        AttributeInstance cute = player.getAttribute(JRAttributes.PLAYER_CUTE_SCALE);
        AttributeInstance size = player.getAttribute(JRAttributes.SCALE);
        if (cute == null || size == null) return physicalScale(player);
        AttributeInstance nextCute = new AttributeInstance(cute.getAttribute(), ignored -> {});
        nextCute.replaceFrom(cute);
        nextCute.setBaseValue(Mth.clamp(targetBase, MIN_SCALE, MAX_SCALE));
        AttributeInstance nextSize = new AttributeInstance(size.getAttribute(), ignored -> {});
        nextSize.replaceFrom(size);
        nextSize.removeModifier(MOD_SCALE);
        nextSize.removeModifier(MOD_BODY_SCALE);
        float factor = (float) nextCute.getValue();
        if (Math.abs(factor - 1.0f) >= 0.003f) {
            nextSize.addTransientModifier(new AttributeModifier(MOD_SCALE, "JustARod scale",
                    factor - 1.0, AttributeModifier.Operation.MULTIPLY_BASE));
        }
        return (float) nextSize.getValue();
    }

    /** 即使玩家正趴着或潜行，长大时也要留够站起来的空间。变小始终允许。 */
    public static boolean hasSpaceAtScale(Player player, double target) {
        float current = physicalScale(player);
        float proposed = projectedScale(player, target);
        if (proposed <= current) return true;
        var standing = player.getDimensions(Pose.STANDING).scale(proposed / current);
        return player.level().noCollision(player, standing.makeBoundingBox(player.position()).deflate(1.0e-7));
    }

    /** 立即设置基础值并立刻对齐，确保体型糖校验空间后不会在过渡期间走进低矮通道。 */
    public static void setCuteScaleImmediate(Player player, double targetScale) {
        AttributeInstance cuteAttr = player.getAttribute(JRAttributes.PLAYER_CUTE_SCALE);
        if (cuteAttr == null) return;
        cuteAttr.setBaseValue(Mth.clamp(targetScale, MIN_SCALE, MAX_SCALE));
        float clamped = getCuteScale(player);
        SMOOTH_SCALE.put(player.getUUID(), clamped);
        if (Math.abs(clamped - 1.0f) < 0.003f) {
            SMOOTH_SCALE.remove(player.getUUID());
            clamped = 1.0f;
        }
        applyScale(player, clamped);
    }

    public static void refreshBodyScale(Player player) {
        applyScale(player, SMOOTH_SCALE.getOrDefault(player.getUUID(), getCuteScale(player)));
    }

    public static void restorePlayerScale(Player player) {
        // A replacement ServerPlayer keeps the UUID, but any old interpolation belongs to the previous entity.
        SMOOTH_SCALE.remove(player.getUUID());
        applyScale(player, getCuteScale(player));
    }

    public static void onPlayerRemoved(UUID uuid) {
        SMOOTH_SCALE.remove(uuid);
    }

    private static void applyScale(Player player, float scale) {
        float before = physicalScale(player);
        if (scale == 1.0f) {
            removeModifier(player, JRAttributes.SCALE, MOD_SCALE);
        } else {
            putTransient(player, JRAttributes.SCALE, MOD_SCALE, scale - 1.0,
                    AttributeModifier.Operation.MULTIPLY_BASE);
        }
        // Even after disabling visits, keep the temporary fit until the return teleport succeeds.
        boolean insideBody = player.isAlive() && player.level().dimension().equals(BodyWorld.DIMENSION);
        if (insideBody) {
            limitBodyScale(player);
            scale = physicalScale(player);
        } else {
            removeModifier(player, JRAttributes.SCALE, MOD_BODY_SCALE);
        }
        if (before != physicalScale(player)) player.refreshDimensions();
        if (Math.abs(scale - 1.0f) < 0.003f) {
            clearMovementModifiers(player);
        } else {
            applyDerivedModifiers(player, scale);
        }
    }

    private static void limitBodyScale(Player player) {
        AttributeInstance attribute = player.getAttribute(JRAttributes.SCALE);
        if (attribute == null) return;
        AttributeModifier current = attribute.getModifier(MOD_BODY_SCALE);
        double effective = attribute.getValue();
        if (current == null && effective >= BODY_MIN_SCALE && effective <= BODY_MAX_SCALE) return;

        // Match Minecraft's attribute order, excluding the temporary correction itself.
        double additive = attribute.getBaseValue();
        double baseMultiplier = 1.0;
        double totalMultiplier = 1.0;
        for (AttributeModifier modifier : attribute.getModifiers()) {
            if (modifier.getId().equals(MOD_BODY_SCALE)) continue;
            switch (modifier.getOperation()) {
                case ADDITION -> additive += modifier.getAmount();
                case MULTIPLY_BASE -> baseMultiplier += modifier.getAmount();
                case MULTIPLY_TOTAL -> totalMultiplier *= 1.0 + modifier.getAmount();
            }
        }
        double multiplier = baseMultiplier * totalMultiplier;
        double naturalScale = additive * multiplier;
        double boundedScale = Mth.clamp(naturalScale, BODY_MIN_SCALE, BODY_MAX_SCALE);
        double correction = (boundedScale - naturalScale) / multiplier;
        if (naturalScale == boundedScale || !Double.isFinite(correction)) {
            if (current != null) attribute.removeModifier(MOD_BODY_SCALE);
        } else if (current == null || Math.abs(current.getAmount() - correction) > 1.0e-9) {
            putTransient(player, JRAttributes.SCALE, MOD_BODY_SCALE, correction, AttributeModifier.Operation.ADDITION);
        }
    }

    private static void applyDerivedModifiers(Player player, float s) {
        // 2. 移动速度：亚线性曲线 s^0.42（缩小时轻快可控不乱窜，放大时沉稳不龟速）
        double speedFactor = Math.pow(s, 0.42) - 1.0;
        putTransient(player, Attributes.MOVEMENT_SPEED, MOD_SPEED, speedFactor, AttributeModifier.Operation.MULTIPLY_BASE);

        // 4. 重力微调：缩小时略微轻盈柔和（s^0.20）
        double gravFactor = Math.pow(s, 0.20) - 1.0;
        putTransient(player, ForgeMod.ENTITY_GRAVITY.get(), MOD_GRAVITY, gravFactor, AttributeModifier.Operation.MULTIPLY_BASE);

        // 5. 跨步高度：缩小时保底 0.52（丝滑走上台阶与半砖不卡脚），放大时最高 2.2（巨人一步跨整格）
        double desiredStep = (s < 1.0f)
                ? Math.max(0.52, 0.6 * Math.pow(s, 0.18))
                : Math.min(2.2, 0.6 * Math.pow(s, 0.85));
        putTransient(player, ForgeMod.STEP_HEIGHT_ADDITION.get(), MOD_STEP, desiredStep - 0.6, AttributeModifier.Operation.ADDITION);

        // 7. 方块/实体交互距离：柔和缩放 s^0.35（保留袖珍临场感又不至于摸不到箱子）
        double reachFactor = Math.pow(s, 0.35) - 1.0;
        putTransient(player, ForgeMod.BLOCK_REACH.get(), MOD_BLOCK_REACH, reachFactor, AttributeModifier.Operation.MULTIPLY_BASE);
        putTransient(player, ForgeMod.ENTITY_REACH.get(), MOD_ENTITY_REACH, reachFactor, AttributeModifier.Operation.MULTIPLY_BASE);

    }

    private static void clearMovementModifiers(Player player) {
        removeModifier(player, Attributes.MOVEMENT_SPEED, MOD_SPEED);
        removeModifier(player, ForgeMod.ENTITY_GRAVITY.get(), MOD_GRAVITY);
        removeModifier(player, ForgeMod.STEP_HEIGHT_ADDITION.get(), MOD_STEP);
        removeModifier(player, ForgeMod.BLOCK_REACH.get(), MOD_BLOCK_REACH);
        removeModifier(player, ForgeMod.ENTITY_REACH.get(), MOD_ENTITY_REACH);
    }

    private static void putTransient(Player player, Attribute attr, UUID modId,
                                     double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = player.getAttribute(attr);
        if (inst == null) return;
        AttributeModifier existing = inst.getModifier(modId);
        if (existing != null && Math.abs(existing.getAmount() - amount) < 0.0005 && existing.getOperation() == op) {
            return;
        }
        if (existing != null) inst.removeModifier(modId);
        inst.addTransientModifier(new AttributeModifier(modId, "JustARod scale", amount, op));
    }

    private static void removeModifier(Player player, Attribute attr, UUID modId) {
        AttributeInstance inst = player.getAttribute(attr);
        if (inst != null && inst.getModifier(modId) != null) {
            inst.removeModifier(modId);
        }
    }
}
