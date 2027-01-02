package org.cneko.justarod.maggot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.JRNbtBridge;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * 蛆娘恒温生态培养箱方块实体：
 * <ul>
 *   <li>放入「无菌粉白蛆卵」后进入恒温培育，默认 25 秒（500 ticks）完成孵化；</li>
 *   <li>投喂糖 / 甜浆果 / 蜂蜜瓶 / 粉白营养凝胶可大幅加速进度；</li>
 *   <li>孵化完成时自动生成一只干干净净、自带小铃铛、已向培育者驯服的人工粉白蛆娘！</li>
 * </ul>
 */
public class MaggotIncubatorBlockEntity extends BlockEntity {

    public static final int MAX_PROGRESS = 500;
    private static final DustParticleOptions PINK_DUST = new DustParticleOptions(Vec3.fromRGB24(0xFFA8CC).toVector3f(), 0.85f);

    private boolean hasEgg = false;
    private int progress = 0;
    private boolean contaminated = false;
    @Nullable
    private UUID ownerUuid = null;

    public MaggotIncubatorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public boolean hasEgg() {
        return hasEgg;
    }

    public int getProgress() {
        return progress;
    }

    public int getProgressPercent() {
        return Math.min(100, (progress * 100) / MAX_PROGRESS);
    }

    public boolean insertEgg(@Nullable Player player) {
        if (!JRConfig.maggotEnabled() || hasEgg) return false;
        this.hasEgg = true;
        this.progress = 0;
        this.contaminated = false;
        this.ownerUuid = player != null ? player.getUUID() : null;
        updateBlockState(true);
        sync();
        return true;
    }

    public boolean isContaminated() {
        return contaminated;
    }

    public void markContaminated() {
        if (!JRConfig.maggotEnabled()) return;
        this.contaminated = true;
        setChanged();
    }

    public boolean boostIncubation(int amount, @Nullable Player player) {
        if (!JRConfig.maggotEnabled() || !hasEgg) return false;
        if (player != null && this.ownerUuid == null) {
            this.ownerUuid = player.getUUID();
        }
        this.progress = Math.min(MAX_PROGRESS, this.progress + Math.max(1, amount));
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(PINK_DUST, worldPosition.getX() + 0.5, worldPosition.getY() + 0.55, worldPosition.getZ() + 0.5,
                    10, 0.28, 0.22, 0.28, 0.03);
            if (this.progress >= MAX_PROGRESS) {
                hatchNow(sl);
                return true;
            }
        }
        sync();
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MaggotIncubatorBlockEntity be) {
        if (!JRConfig.maggotEnabled() || !(level instanceof ServerLevel sl) || !be.hasEgg) return;
        be.progress++;
        if (be.progress % 20 == 0) {
            sl.sendParticles(PINK_DUST, pos.getX() + 0.5, pos.getY() + 0.52, pos.getZ() + 0.5,
                    3, 0.22, 0.16, 0.22, 0.01);
        }
        if (be.progress >= MAX_PROGRESS) {
            be.hatchNow(sl);
        } else if (be.progress % 40 == 0) {
            be.sync();
        } else {
            // Save every change even between the less frequent client updates.
            be.setChanged();
        }
    }

    public void hatchNow(ServerLevel level) {
        if (!JRConfig.maggotEnabled() || !hasEgg) return;
        boolean dirtyFlora = this.contaminated;
        this.hasEgg = false;
        this.progress = 0;
        this.contaminated = false;
        updateBlockState(false);

        MaggotEntity maggot = JREntities.MAGGOT.create(level);
        if (maggot != null) {
            maggot.configureAsArtificial();
            if (dirtyFlora) {
                maggot.setCleanliness(35);
            }
            maggot.setPos(worldPosition.getX() + 0.5, worldPosition.getY() + 1.05, worldPosition.getZ() + 0.5);
            Player owner = ownerUuid != null ? level.getPlayerByUUID(ownerUuid) : null;
            if (ownerUuid != null) {
                if (owner != null) {
                    maggot.tame(owner);
                } else {
                    // The breeder may be offline or in another dimension when the chunk ticks.
                    maggot.setTame(true);
                    maggot.setOwnerUUID(ownerUuid);
                }
                maggot.setTrust(100);
            }
            maggot.playTransientPose(MaggotPoseState.HAPPY, 60);
            level.addFreshEntity(maggot);
            level.playSound(null, worldPosition, JRSounds.MAGGOT_PURE_CHIME, SoundSource.BLOCKS, 0.8f, 1.32f);
            level.playSound(null, worldPosition, SoundEvents.CHICKEN_EGG, SoundSource.BLOCKS, 0.7f, 1.25f);
            level.sendParticles(PINK_DUST, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5,
                    20, 0.4, 0.35, 0.4, 0.04);
            level.sendParticles(ParticleTypes.HEART, worldPosition.getX() + 0.5, worldPosition.getY() + 1.35, worldPosition.getZ() + 0.5,
                    8, 0.35, 0.25, 0.35, 0.02);
            if (owner instanceof ServerPlayer sp) {
                sp.sendSystemMessage(Component.literal(dirtyFlora
                        ? "§e✦ 咔哒！由于培养箱被塞过腐肉，孵出的粉白蛆娘自带野生杂菌——请先用海绵消毒再做 MDT 医用清创哦！"
                        : "§d✦ 咔哒！恒温无菌培养箱里钻出了一只医用级粉白蛆娘~♡"));
            }
        }
        this.ownerUuid = null;
        sync();
    }

    private void updateBlockState(boolean incubating) {
        if (level == null) return;
        BlockState cur = level.getBlockState(worldPosition);
        if (cur.getBlock() instanceof MaggotIncubatorBlock && cur.getValue(MaggotIncubatorBlock.INCUBATING) != incubating) {
            level.setBlock(worldPosition, cur.setValue(MaggotIncubatorBlock.INCUBATING, incubating), Block.UPDATE_ALL);
        }
    }

    private void sync() {
        setChanged();
        if (level instanceof ServerLevel sl) {
            sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag out) {
        super.saveAdditional(out);
        out.putBoolean("HasEgg", hasEgg);
        out.putInt("Progress", progress);
        out.putBoolean("Contaminated", contaminated);
        if (ownerUuid != null) {
            out.putString("OwnerUuid", ownerUuid.toString());
        }
    }

    @Override
    public void load(CompoundTag in) {
        super.load(in);
        hasEgg = JRNbtBridge.getBooleanOr(in, "HasEgg", false);
        progress = Math.max(0, JRNbtBridge.getIntOr(in, "Progress", 0));
        contaminated = JRNbtBridge.getBooleanOr(in, "Contaminated", false);
        String uuidStr = JRNbtBridge.getStringOr(in, "OwnerUuid", "");
        if (!uuidStr.isEmpty()) {
            try {
                ownerUuid = UUID.fromString(uuidStr);
            } catch (IllegalArgumentException ignored) {
                ownerUuid = null;
            }
        } else {
            ownerUuid = null;
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
