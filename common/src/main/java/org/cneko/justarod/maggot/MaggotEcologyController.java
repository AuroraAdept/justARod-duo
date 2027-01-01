package org.cneko.justarod.maggot;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

public final class MaggotEcologyController {
    private static final DustParticleOptions MUD_DUST = new DustParticleOptions(0x9A8468, 0.85f);
    private static final float ROTTEN_SPAWN_CHANCE = 0.01f;

    private MaggotEcologyController() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(MaggotEcologyController::onServerTick);
        ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
            if (dead instanceof ServerPlayer owner && owner.level() instanceof ServerLevel level) {
                for (MaggotEntity pet : level.getEntitiesOfClass(MaggotEntity.class, owner.getBoundingBox().inflate(40),
                        m -> m.isAlive() && m.isTame() && m.isOwnedBy(owner) && !m.isOrderedToSit())) {
                    pet.beginOwnerDeathVigil(owner.blockPosition());
                }
            }
        });
    }

    /** 野外刷新和腐肉共用以候选位置为中心的限制，手动孵化、放出宠物不走此入口。 */
    public static boolean canSpawnWild(ServerLevel level, Vec3 pos) {
        if (!JRConfig.allowWildMaggots()) return false;
        int limit = JRConfig.maggotSpawnLimit();
        int radius = JRConfig.maggotSpawnRadius();
        if (limit == 0 || MaggotSpawnHistory.get(level).onCooldown(pos, level.getGameTime(), radius)) return false;
        AABB area = new AABB(pos, pos).inflate(radius);
        return level.getEntitiesOfClass(MaggotEntity.class, area,
                m -> m.isAlive() && m.isWild() && !m.isTame() && !m.hasCustomName()
                        && m.distanceToSqr(pos) <= (double) radius * radius).size() < limit;
    }

    static void recordWildSpawn(ServerLevel level, Vec3 pos) {
        MaggotSpawnHistory.get(level).record(pos, level.getGameTime());
    }

    private static void onServerTick(MinecraftServer server) {
        if (server.getTickCount() % 100 != 0 || !JRConfig.allowWildMaggots() || JRConfig.maggotSpawnLimit() == 0) return;
        // 多个玩家站在同一处时，同一堆腐肉仍然每 5 秒仅判定一次。
        Set<ItemEntity> checked = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator() || !(player.level() instanceof ServerLevel level)) continue;
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(18),
                    it -> it.isAlive() && it.getAge() >= 240 && it.getItem().is(Items.ROTTEN_FLESH) && it.getItem().getCount() >= 2)) {
                if (!checked.add(item)) continue;
                BlockPos pos = item.blockPosition();
                var below = level.getBlockState(pos.below());
                if (!level.getBlockState(pos).is(Blocks.COMPOSTER) && !below.is(Blocks.COMPOSTER)
                        && !below.is(Blocks.MUD) && !below.is(Blocks.PODZOL) && !below.is(Blocks.COARSE_DIRT)) continue;
                if (level.getRandom().nextFloat() < ROTTEN_SPAWN_CHANCE && spawnWildFromRotten(level, item) != null) break;
            }
        }
    }

    @Nullable
    public static MaggotEntity spawnWildFromRotten(ServerLevel level, ItemEntity item) {
        Vec3 pos = item.position().add(0, 0.1, 0);
        if (!item.isAlive() || !item.getItem().is(Items.ROTTEN_FLESH) || item.getItem().getCount() < 2
                || !canSpawnWild(level, pos)) return null;
        MaggotEntity wild = JREntities.MAGGOT.create(level, EntitySpawnReason.NATURAL);
        if (wild == null) return null;
        wild.configureAsWild();
        wild.setStomachContent(MaggotEntity.STOMACH_ROT_GREEN, 260);
        wild.setPos(pos);
        wild.playTransientPose(MaggotPoseState.GET_UP, 32);
        if (!level.addFreshEntity(wild)) return null;

        recordWildSpawn(level, pos);
        var remaining = item.getItem().copy();
        remaining.shrink(2);
        if (remaining.isEmpty()) item.discard();
        else item.setItem(remaining);
        level.playSound(null, wild.blockPosition(), JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.NEUTRAL, 0.85f, 1.1f);
        level.sendParticles(MUD_DUST, pos.x, pos.y + 0.4, pos.z, 14, 0.45, 0.25, 0.45, 0.03);
        return wild;
    }
}
