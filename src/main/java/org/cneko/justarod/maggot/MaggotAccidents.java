package org.cneko.justarod.maggot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.JRNbtBridge;
import org.cneko.justarod.config.JRConfig;
import org.jetbrains.annotations.Nullable;

/** Safe environmental interactions are separate from intentional cooking, even with full cooking enabled. */
public final class MaggotAccidents {
    public static final int CLEAN = 0, CHARCOAL = 1, SOUL = 2;
    public static final int COOLDOWN = 20 * 30;
    public static final int TUMBLE_TICKS = 22;
    public static final int REACTION_TICKS = 48;
    private static final int BOIL_TICKS = MaggotCookingController.DEFAULT_SIMMER_DURATION;
    private final MaggotEntity pet;
    private int escapeAt;
    private int airborne;
    private int tumble;
    private int resting;
    private int returnTicks;
    private boolean campfire;
    private Vec3 direction = Vec3.ZERO;

    MaggotAccidents(MaggotEntity pet) {
        this.pet = pet;
    }

    /** Inverse CDF for one draw on entry: F(p) = p/0.40 or (p/0.80)^2, capped at one. */
    public static int escapeTick(boolean tamed, double draw) {
        double quantile = net.minecraft.util.Mth.clamp(draw, 0.0, 1.0);
        int limit = tamed ? BOIL_TICKS * 4 / 5 : BOIL_TICKS * 2 / 5;
        return Math.max(1, (int) Math.ceil(limit * (tamed ? Math.sqrt(quantile) : quantile)));
    }

    public static boolean litCampfire(BlockState state) {
        return (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) && state.getValue(CampfireBlock.LIT);
    }

    public static boolean hotWater(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.WATER_CAULDRON) && MaggotCookingCompat.isHeatSource(level, pos.below());
    }

    boolean inFlight() { return airborne > 0; }
    boolean busy() { return airborne > 0 || tumble > 0 || resting > 0; }

    boolean detect(ServerLevel level) {
        if (!JRConfig.allowCookwareAccidents() || pet.isBeingCooked() || pet.isClinging()
                || pet.isDancing() || pet.getCookingEscapeCooldown() > 0 || busy()) return false;
        BlockPos feet = pet.blockPosition();
        if (touch(level, feet)) return true;
        return pet.getY() - feet.getY() < 0.09 && touch(level, feet.below());
    }

    private boolean touch(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        double height = pet.getY() - pos.getY();
        if (litCampfire(state)) {
            return height < 0.6 && start(level, pos, null);
        }
        if (!state.is(Blocks.WATER_CAULDRON) && !(state.getBlock() instanceof MaggotCookingPotBlock)) return false;
        if (state.getBlock() instanceof MaggotCookingPotBlock && height > 0.75) return false;
        double dx = pet.getX() - pos.getX() - 0.5, dz = pet.getZ() - pos.getZ() - 0.5;
        return dx * dx + dz * dz <= 0.32 && start(level, pos, null);
    }

    /** Also used for bowl releases. Invalid baths never fall through to a cooking recipe. */
    boolean start(ServerLevel level, BlockPos pos, @Nullable Player player) {
        if (pet.isBeingCooked() || pet.isClinging() || !pet.isAlive() || busy()) return false;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof MaggotCookingPotBlock) {
            return !pet.isWild() && pet.isTame()
                    && level.getBlockEntity(pos) instanceof MaggotCookingPotBlockEntity pot
                    && pot.getFinishedDish().isEmpty() && MaggotCookingCompat.isOnsenSeasoningCombo(pot.getSeasonings())
                    && MaggotCookingController.tryStartCooking(level, pet, pos, player);
        }
        if (!JRConfig.allowCookwareAccidents() || pet.getCookingEscapeCooldown() > 0) return false;
        if (litCampfire(state)) {
            pet.prepareForCookware();
            pet.setSoot(state.is(Blocks.SOUL_CAMPFIRE) ? SOUL : CHARCOAL);
            pet.setCleanliness(pet.getCleanliness() - 20);
            launch(level, pos, true);
            return true;
        }
        if (!hotWater(level, pos) || MaggotCookingController.findCookingMaggotAt(level, pos) != null) return false;

        pet.prepareForCookware();
        escapeAt = escapeTick(pet.isTame(), level.getRandom().nextDouble());
        pet.setCookModeInternal(MaggotEntity.COOK_MODE_ESCAPE);
        pet.setCookingPotPos(pos.immutable());
        pet.setCookingTicks(0);
        pet.setCookingDuration(BOIL_TICKS);
        pet.setCookProgressInternal(0);
        pet.setPoseState(MaggotPoseState.SIT);
        pet.setMoodState(MaggotEntity.MOOD_COOKING_STRUGGLE);
        pet.noPhysics = true;
        pet.setNoGravity(true);
        pet.setPos(pos.getX() + 0.5, pos.getY() + 0.36, pos.getZ() + 0.5);
        pet.setDeltaMovement(Vec3.ZERO);
        level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, 0.7f, 1.2f);
        if (player instanceof ServerPlayer sp) sp.displayClientMessage(Component.literal("§e水有点烫！空手右键可以把她抱出来。"), true);
        return true;
    }

    void tickCauldron(ServerLevel level) {
        BlockPos pos = pet.getCookingPotPos();
        if (pos == null) {
            pet.clearCookingRuntimeState();
            return;
        }
        pet.setPos(pos.getX() + 0.5, pos.getY() + 0.36, pos.getZ() + 0.5);
        int elapsed = pet.getCookingTicks() + 1;
        pet.setCookingTicks(elapsed);
        pet.setCookProgressInternal(elapsed * 100 / BOIL_TICKS);
        if (elapsed >= escapeAt || !JRConfig.allowCookwareAccidents() || !hotWater(level, pos)) {
            launch(level, pos, false);
            return;
        }
        if (elapsed % 5 == 0) {
            level.sendParticles(ParticleTypes.SPLASH, pet.getX(), pet.getY() + 0.6, pet.getZ(), 5, 0.22, 0.08, 0.22, 0.06);
            if (elapsed % 20 == 0) level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.NEUTRAL, 0.65f, 1.25f);
        }
    }

    void rescue(ServerLevel level, @Nullable Player helper) {
        BlockPos pos = pet.getCookingPotPos();
        pet.clearCookingRuntimeState();
        pet.setCookingEscapeCooldown(COOLDOWN);
        if (pos != null) {
            pet.setPos(pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5);
            if (helper != null) {
                Vec3 toward = helper.position().subtract(pet.position()).multiply(1, 0, 1).normalize();
                pet.setDeltaMovement(toward.scale(0.22).add(0, 0.23, 0));
                pet.hurtMarked = true;
            }
        }
        if (helper != null) pet.setTrust(Math.min(100, pet.getTrust() + 3));
        pet.playTransientPose(MaggotPoseState.HAPPY, 24);
        level.sendParticles(ParticleTypes.HEART, pet.getX(), pet.getY() + 0.8, pet.getZ(), 4, 0.25, 0.2, 0.25, 0.03);
    }

    private void launch(ServerLevel level, BlockPos pos, boolean fromFire) {
        pet.clearCookingRuntimeState();
        pet.setCookingEscapeCooldown(COOLDOWN);
        pet.clearFire();
        pet.fallDistance = 0;
        campfire = fromFire;
        airborne = 36;
        returnTicks = 0;
        pet.setPos(pos.getX() + 0.5, pos.getY() + (fromFire ? 0.46 : 1.03), pos.getZ() + 0.5);
        direction = landingDirection(level);
        if (direction.horizontalDistanceSqr() > 0) {
            float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
            pet.setYRot(yaw);
            pet.setYBodyRot(yaw);
            pet.setYHeadRot(yaw);
        }
        pet.setOnGround(false);
        pet.playTransientPose(MaggotPoseState.JUMP, airborne);
        pet.addTailImpulse(-0.85f);
        pet.setDeltaMovement(direction.scale(0.44).add(0, fromFire ? 0.54 : 0.46, 0));
        pet.hurtMarked = true;
        level.playSound(null, pos, fromFire ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.GENERIC_SPLASH,
                SoundSource.NEUTRAL, 0.65f, 1.35f);
        level.playSound(null, pos, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.8f, 1.4f);
        level.sendParticles(fromFire ? ParticleTypes.SMOKE : ParticleTypes.SPLASH, pet.getX(), pet.getY() + 0.4,
                pet.getZ(), 22, 0.3, 0.23, 0.3, 0.065);
    }

    // Try a clear arc toward the owner first. Shorten the jump in confined spaces.
    private Vec3 landingDirection(ServerLevel level) {
        Vec3 start = pet.position();
        double angle = level.getRandom().nextDouble() * 2 * Math.PI;
        if (pet.isTame() && pet.getOwner() instanceof Player owner && owner.level() == level) {
            angle = Math.atan2(owner.getZ() - start.z, owner.getX() - start.x);
        }
        for (int range = 4; range >= 1; range--) {
            for (int i = 0; i < 12; i++) {
                double a = angle + ((i + 1) / 2) * (i % 2 == 0 ? 1 : -1) * Math.PI / 6;
                Vec3 axis = new Vec3(Math.cos(a), 0, Math.sin(a));
                if (clearArc(level, start, axis, range)) return axis.scale(range / 4.0);
            }
        }
        return Vec3.ZERO;
    }

    private boolean clearArc(ServerLevel level, Vec3 start, Vec3 axis, int range) {
        var bounds = pet.getBoundingBox();
        for (int step = 1; step <= 8; step++) {
            double f = step / 8.0;
            Vec3 offset = axis.scale(range * f).add(0, 8.0 * f * (1 - f), 0);
            if (!level.noCollision(pet, bounds.move(offset))) return false;
        }
        // Check both the landing tile and the preceding tile, allowing for drag and different elevations.
        for (double distance : new double[]{range * 0.83, range}) {
            Vec3 point = start.add(axis.scale(distance));
            BlockPos floor = BlockPos.containing(point.x, start.y - 0.1, point.z);
            if (!level.hasChunkAt(floor) || !level.getWorldBorder().isWithinBounds(floor)) return false;
            // A cauldron set on a campfire can be two blocks above the surrounding floor.
            for (int drop = 0; drop < 2 && level.getBlockState(floor).isAir(); drop++) floor = floor.below();
            BlockState under = level.getBlockState(floor);
            if (!under.isSolidRender(level, floor) || under.is(Blocks.MAGMA_BLOCK) || !level.getFluidState(floor.above()).isEmpty()
                    || !level.getBlockState(floor.above()).isAir()
                    || !level.noCollision(pet, bounds.move(point.x - start.x, floor.getY() + 1 - start.y, point.z - start.z))) return false;
        }
        return true;
    }

    /** Animations only, without the offensive collision effects of the bowling attack. */
    boolean tickRecovery(ServerLevel level) {
        if (pet.isClinging() || pet.isBeingCooked() || pet.isOrderedToSit()) {
            airborne = tumble = resting = returnTicks = 0;
            return false;
        }
        if (pet.getSoot() != CLEAN && pet.tickCount % (busy() ? 3 : 24) == 0) {
            level.sendParticles(pet.getSoot() == SOUL ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.ASH,
                    pet.getX(), pet.getY() + 0.5, pet.getZ(), busy() ? 3 : 1, 0.24, 0.28, 0.24, 0.012);
        }
        if (airborne > 0) {
            pet.clearFire();
            pet.fallDistance = 0;
            if (!pet.onGround() && !pet.isInWater() && --airborne > 0) return true;
            airborne = 0;
            tumble = TUMBLE_TICKS;
            if (campfire) pet.startSootReaction();
            pet.playTransientPose(MaggotPoseState.ROLL, tumble);
            pet.addTailImpulse(0.7f);
            pet.setDeltaMovement(0, pet.getDeltaMovement().y, 0);
            level.playSound(null, pet.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.75f, 1.18f);
            return true;
        }
        if (tumble > 0) {
            if (--tumble != 0) return true;
            if (campfire) {
                resting = REACTION_TICKS;
                pet.playTransientPose(MaggotPoseState.SIT, resting);
                level.sendParticles(ParticleTypes.SMOKE, pet.getX(), pet.getY() + 0.4, pet.getZ(), 12, 0.28, 0.2, 0.28, 0.04);
                return true;
            }
            finishRecovery();
        }
        if (resting > 0) {
            if (resting == 12 && pet.getSoot() != CLEAN) {
                level.sendParticles(ParticleTypes.ASH, pet.getX(), pet.getY() + 0.55, pet.getZ(), 18, 0.4, 0.25, 0.4, 0.06);
                pet.addTailImpulse(0.6f);
            }
            if (--resting > 0) return true;
            finishRecovery();
        }
        if (returnTicks > 0) {
            returnTicks--;
            if (pet.isTame() && pet.getOwner() instanceof Player owner && owner.level() == level && owner.isAlive()) {
                if (pet.distanceToSqr(owner) <= 3.25 && pet.hasLineOfSight(owner)) {
                    returnTicks = 0;
                    int slot = MaggotEntity.findFirstFreeClingSlot(level, owner);
                    if (slot != MaggotEntity.CLING_NONE) pet.attachToHost(owner, slot);
                    else pet.playTransientPose(MaggotPoseState.SIT, 35);
                } else if (returnTicks % 10 == 0) {
                    pet.getNavigation().moveTo(owner, 1.3);
                }
            } else if (returnTicks == 99) {
                returnTicks = 0;
                Vec3 away = pet.position().add(direction.scale(4));
                pet.getNavigation().moveTo(away.x, away.y, away.z, 1.35);
            }
        }
        return false;
    }

    private void finishRecovery() {
        pet.playTransientPose(MaggotPoseState.GET_UP, 12);
        returnTicks = 100;
    }

    void save(CompoundTag out) {
        if (pet.getCookMode() == MaggotEntity.COOK_MODE_ESCAPE) out.putInt("MaggotEscapeAt", escapeAt);
        if (pet.getSoot() != CLEAN) out.putInt("MaggotSoot", pet.getSoot());
        if (pet.getCookingEscapeCooldown() > 0) out.putInt("MaggotCookCooldown", pet.getCookingEscapeCooldown());
    }

    void load(CompoundTag in) {
        if (pet.getCookMode() == MaggotEntity.COOK_MODE_ESCAPE) {
            escapeAt = net.minecraft.util.Mth.clamp(JRNbtBridge.getIntOr(in, "MaggotEscapeAt", 1), 1, escapeTick(pet.isTame(), 1));
        }
        pet.setSoot(JRNbtBridge.getIntOr(in, "MaggotSoot", CLEAN));
        pet.setCookingEscapeCooldown(JRNbtBridge.getIntOr(in, "MaggotCookCooldown", 0));
    }
}
