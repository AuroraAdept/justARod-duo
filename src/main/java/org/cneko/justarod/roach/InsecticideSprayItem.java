package org.cneko.justarod.roach;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.config.JRConfig;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 锥形喷雾能呛出箱内的蟑螂娘，并逐步提升她们的抗药性。 */
public class InsecticideSprayItem extends Item {
    private static final DustParticleOptions MIST = new DustParticleOptions(
            Vec3.fromRGB24(0xB8E05C).toVector3f(), 1.0f);

    public InsecticideSprayItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return new InteractionResultHolder<>(spray(level, player, hand, stack, List.of()), stack);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (!JRConfig.roachEnabled() || player == null || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        // 直接点中副箱或箱沿时，沿视线逐格采样可能错过另一半。将两边住客一并结算。
        List<CockroachEntity> residents = ChestRoachController.findRoachesInChest(level, context.getClickedPos());
        if (residents.isEmpty()) {
            return InteractionResult.PASS;
        }
        return spray(level, player, context.getHand(), stack, residents);
    }

    private InteractionResult spray(Level level, Player player, InteractionHand hand,
                                     ItemStack stack, List<CockroachEntity> residents) {
        if (!JRConfig.roachEnabled()) return InteractionResult.PASS;
        // Forge 在普通物品冷却检查前调用 onItemUseFirst，两条入口共用冷却。
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResult.FAIL;
        }
        level.playSound(player, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.9f, 1.65f);
        if (level instanceof ServerLevel sl) {
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle().normalize();
            AABB coneBox = player.getBoundingBox().expandTowards(look.scale(5.0)).inflate(1.8);
            Set<CockroachEntity> affected = new HashSet<>(residents);
            affected.addAll(sl.getEntitiesOfClass(CockroachEntity.class, coneBox,
                    roach -> roach.isAlive() && inCone(roach, eye, look)));

            // 同一只既在锥形范围内又藏在箱子里的蟑螂娘，每次喷雾只结算一次。
            for (int i = 1; i <= 4; i++) {
                Vec3 pt = eye.add(look.scale(i * 1.05));
                sl.sendParticles(MIST, pt.x, pt.y, pt.z, 8,
                        0.35 + i * 0.12, 0.28 + i * 0.08, 0.35 + i * 0.12, 0.02);
                BlockPos pos = BlockPos.containing(eye.add(look.scale(i)));
                if (sl.getBlockState(pos).getBlock() instanceof ChestBlock) {
                    affected.addAll(ChestRoachController.findRoachesInChest(sl, pos));
                }
            }
            for (CockroachEntity roach : affected) {
                roach.onSprayedByInsecticide(player);
            }
            for (Monster insect : sl.getEntitiesOfClass(Monster.class, coneBox,
                    mob -> (mob instanceof Silverfish || mob instanceof Endermite) && inCone(mob, eye, look))) {
                insect.hurt(sl.damageSources().magic(), 4.0f);
            }
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
        player.getCooldowns().addCooldown(this, 16);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean inCone(LivingEntity target, Vec3 eye, Vec3 look) {
        Vec3 offset = target.getBoundingBox().getCenter().subtract(eye);
        double distanceSqr = offset.lengthSqr();
        return distanceSqr <= 4.8 * 4.8 && (distanceSqr < 0.8 || offset.normalize().dot(look) >= 0.52);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.justarod.insecticide_spray.hint").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
