package org.cneko.justarod.roach;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;

/** 命中后掉落原拖鞋，创造模式投出的拖鞋不生成掉落物。 */
public class ThrownSlipperEntity extends ThrowableItemProjectile {
    private boolean creativeThrow;

    public ThrownSlipperEntity(EntityType<? extends ThrowableItemProjectile> type, Level level) {
        super(type, level);
    }

    public ThrownSlipperEntity(Level level, LivingEntity owner, ItemStack stack) {
        super(JREntities.THROWN_SLIPPER, owner, level);
        setItem(stack);
        creativeThrow = owner instanceof Player player && player.getAbilities().instabuild;
    }

    @Override
    protected Item getDefaultItem() {
        return JRItems.BLUE_WHITE_SLIPPER;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("CreativeThrow", creativeThrow);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        creativeThrow = tag.getBoolean("CreativeThrow");
    }

    @Override
    public void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(level() instanceof ServerLevel sl) || isRemoved()) {
            return;
        }
        Entity target = result.getEntity();
        Entity owner = getOwner();
        if (target instanceof CockroachEntity roach) {
            roach.onSlappedBySlipper(owner instanceof Player player ? player : null);
        } else if (target instanceof LivingEntity living && target != owner) {
            living.hurt(damageSources().thrown(this, owner), 2.0f);
            Vec3 knock = getDeltaMovement().normalize();
            living.push(knock.x * 0.45, 0.22, knock.z * 0.45);
            sl.playSound(null, living.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 0.9f, 1.15f);
        }
        dropRecoverableSlipper(sl, target.getX(), target.getY() + 0.35, target.getZ());
        discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!(level() instanceof ServerLevel sl) || isRemoved()) {
            return;
        }
        sl.playSound(null, blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 0.65f, 1.25f);
        Vec3 hit = result.getLocation();
        dropRecoverableSlipper(sl, hit.x, hit.y + 0.15, hit.z);
        discard();
    }

    private void dropRecoverableSlipper(ServerLevel sl, double x, double y, double z) {
        if (creativeThrow) {
            return;
        }
        ItemStack dropped = getItem().copy();
        if (dropped.isDamageableItem()) {
            dropped.setDamageValue(dropped.getDamageValue() + 1);
            if (dropped.getDamageValue() >= dropped.getMaxDamage()) {
                return;
            }
        }
        ItemEntity itemEntity = new ItemEntity(sl, x, y, z, dropped);
        itemEntity.setDefaultPickUpDelay();
        sl.addFreshEntity(itemEntity);
    }
}
