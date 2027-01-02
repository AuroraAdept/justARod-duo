package org.cneko.justarod.client.roach;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import org.cneko.justarod.packet.CockroachVisualEventPayload;
import org.cneko.justarod.roach.CockroachEntity;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * 蟑螂娘客户端视觉状态机：管理绯缎跳脸震屏、开箱弹盖回落曲线以及箱缝微开角度覆盖。
 */
public final class CockroachClientState {

    private static final class BurstAnim {
        int ticks;
        final int maxTicks;
        final float peakOpenness;

        BurstAnim(int maxTicks, float peakOpenness) {
            this.ticks = maxTicks;
            this.maxTicks = Math.max(1, maxTicks);
            this.peakOpenness = peakOpenness;
        }
    }

    private static int jumpscareTicks = 0;
    private static int jumpscareMaxTicks = 24;
    private static long clientTickCounter = 0L;
    @Nullable
    private static Level activeLevel;

    private static float lapPillowFade = 0f;
    private static float prevLapPillowFade = 0f;
    private static boolean localWasLapPillow = false;
    private static int lapIntroLookTicks = 0;
    private static float cookieLapFade = 0f;
    private static float prevCookieLapFade = 0f;
    private static boolean localWasCookieLap = false;
    private static int cookieLapIntroLookTicks = 0;
    private static float yandereIntensity = 0f;
    private static float prevYandereIntensity = 0f;
    private static int yanderePulseTicks = 0;
    private static int yanderePulseMaxTicks = 24;
    private static int yanderePulseEntityId = -1;
    private static int yandereMeltTicks = 0;
    private static int yandereMeltMaxTicks = 28;
    private static int lockingEntityId = -1;
    private static int lockCameraEntityId = -1;
    private static int lockSpeechEntityId = -1;
    private static int pincerEntityId = -1;
    private static float yandereLockWeight = 0f;
    private static float prevYandereLockWeight = 0f;
    private static int yandereLockStruggles = 0;
    private static int yandereLockCalms = 0;
    private static final Map<BlockPos, BurstAnim> chestBursts = new HashMap<>();
    // 每个客户端 tick 只收集一次，避免箱子渲染时逐箱逐帧查询附近的实体。
    private static final Map<BlockPos, Boolean> occupiedChests = new HashMap<>();

    private CockroachClientState() {
    }

    public static void logout() {
        activeLevel = null;
        clientTickCounter = 0L;
        jumpscareTicks = lapIntroLookTicks = cookieLapIntroLookTicks = 0;
        jumpscareMaxTicks = yanderePulseMaxTicks = 24;
        yandereMeltMaxTicks = 28;
        localWasLapPillow = localWasCookieLap = false;
        lapPillowFade = prevLapPillowFade = cookieLapFade = prevCookieLapFade = 0f;
        yanderePulseTicks = yandereMeltTicks = 0;
        yanderePulseEntityId = lockingEntityId = lockCameraEntityId = -1;
        lockSpeechEntityId = pincerEntityId = -1;
        yandereIntensity = prevYandereIntensity = yandereLockWeight = prevYandereLockWeight = 0f;
        yandereLockStruggles = yandereLockCalms = 0;
        chestBursts.clear();
        occupiedChests.clear();
    }

    private static boolean bindWorld(Minecraft client) {
        Level level = client.player == null ? null : client.level;
        if (activeLevel != level) {
            logout();
            activeLevel = level;
        }
        return level != null;
    }

    public static void accept(CockroachVisualEventPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (!bindWorld(mc)) {
            return;
        }
        switch (p.eventType()) {
            case CockroachVisualEventPayload.EVENT_WING_JUMPSCARE -> {
                jumpscareMaxTicks = Math.max(12, p.param());
                jumpscareTicks = jumpscareMaxTicks;
            }
            case CockroachVisualEventPayload.EVENT_CHEST_BURST -> {
                BlockPos pos = new BlockPos(p.x(), p.y(), p.z()).immutable();
                int dur = Math.max(10, p.param());
                chestBursts.put(pos, new BurstAnim(dur, 0.85f));
                BlockState bs = mc.level.getBlockState(pos);
                if (bs.getBlock() instanceof ChestBlock && bs.hasProperty(ChestBlock.TYPE)
                        && bs.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                    BlockPos other = pos.relative(ChestBlock.getConnectedDirection(bs));
                    chestBursts.put(other, new BurstAnim(dur, 0.85f));
                }
            }
            case CockroachVisualEventPayload.EVENT_CHEST_SHIVER -> {
                BlockPos pos = new BlockPos(p.x(), p.y(), p.z()).immutable();
                int dur = Math.max(6, p.param());
                chestBursts.put(pos, new BurstAnim(dur, 0.22f));
            }
            case CockroachVisualEventPayload.EVENT_YANDERE_PULSE -> {
                yanderePulseMaxTicks = Math.max(10, p.param());
                yanderePulseTicks = yanderePulseMaxTicks;
                yanderePulseEntityId = p.entityId();
            }
            case CockroachVisualEventPayload.EVENT_YANDERE_MELT -> {
                yandereMeltMaxTicks = Math.max(14, p.param());
                yandereMeltTicks = yandereMeltMaxTicks;
                yanderePulseTicks = 0;
                yanderePulseEntityId = -1;
            }
        }
    }

    public static void tick(Minecraft client) {
        if (!bindWorld(client) || client.isPaused()) {
            return;
        }
        clientTickCounter++;
        prevLapPillowFade = lapPillowFade;
        boolean localLap = client.player.getVehicle() instanceof CockroachEntity r
                && r.isLapPillowActive();
        if (!localLap) {
            lapIntroLookTicks = 0;
        } else if (!localWasLapPillow) {
            lapIntroLookTicks = 12;
        } else if (lapIntroLookTicks > 0) {
            lapIntroLookTicks--;
        }
        localWasLapPillow = localLap;
        if (localLap) {
            lapPillowFade = Math.min(1.0f, lapPillowFade + 0.08f);
        } else {
            lapPillowFade = Math.max(0.0f, lapPillowFade - 0.12f);
        }
        prevCookieLapFade = cookieLapFade;
        boolean localCookieLap = client.player.getVehicle() instanceof CockroachEntity r
                && r.isRestingOnOwnerLap();
        if (!localCookieLap) {
            cookieLapIntroLookTicks = 0;
        } else if (!localWasCookieLap) {
            cookieLapIntroLookTicks = 12;
        } else if (cookieLapIntroLookTicks > 0) {
            cookieLapIntroLookTicks--;
        }
        localWasCookieLap = localCookieLap;
        if (localCookieLap) {
            cookieLapFade = Math.min(1.0f, cookieLapFade + 0.08f);
        } else {
            cookieLapFade = Math.max(0.0f, cookieLapFade - 0.12f);
        }
        prevYandereIntensity = yandereIntensity;
        if (yanderePulseTicks > 0) {
            yanderePulseTicks--;
            if (yanderePulseTicks == 0) {
                yanderePulseEntityId = -1;
            }
        }
        if (yandereMeltTicks > 0) {
            yandereMeltTicks--;
        }
        float targetYandere = 0f;
        int previousSpeaker = lockSpeechEntityId;
        int previousPincer = pincerEntityId;
        lockSpeechEntityId = pincerEntityId = -1;
        lockingEntityId = -1;
        yandereLockStruggles = yandereLockCalms = 0;
        occupiedChests.clear();
        AABB nearby = client.player.getBoundingBox().inflate(14.0);
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof CockroachEntity r) || !r.isAlive()) {
                continue;
            }
            BlockPos chest = r.getChestPos();
            if (r.isInChest() && chest != null) {
                occupiedChests.merge(chest, r.isChestPeeking(), Boolean::logicalOr);
            }
            if (!nearby.intersects(r.getBoundingBox()) || !r.isTame() || !r.isOwnedBy(client.player)) {
                continue;
            }
            // 夹击时玩家后方还有曲奇。解锁后留到近身台词结束，避免气泡突然切回世界坐标挡住视野。
            if (r.distanceToSqr(client.player) < 9.0) {
                if (r.isCookie() && (r.getYanderePincerTicks() > 0 || (r.getId() == previousPincer && r.isSpeaking()))) {
                    pincerEntityId = r.getId();
                }
                if (r.getId() == previousSpeaker && r.isSpeaking()) {
                    lockSpeechEntityId = r.getId();
                }
            }
            if (lockingEntityId >= 0) {
                continue;
            }
            if (r.isYandereLocking(client.player)) {
                lockingEntityId = r.getId();
                yandereLockStruggles = r.getYandereLockStruggles();
                yandereLockCalms = r.getYandereLockCalms();
                targetYandere = 1.0f;
                continue;
            }
            if (r.isBehindStaring() || (r.isCuddlingBed() && r.isBedYandereStaring())) {
                targetYandere = Math.max(targetYandere, 0.85f);
            }
            int skyStage = r.getYandereSkyDropStage();
            if (skyStage == CockroachEntity.SKY_DROP_ASCENDING || skyStage == CockroachEntity.SKY_DROP_DROPPED) {
                targetYandere = Math.max(targetYandere, 0.95f);
            }
            int j = r.getJealousy();
            if (j >= 35) {
                float d = (float) Math.sqrt(r.distanceToSqr(client.player));
                float distW = Mth.clamp((14.0f - d) / 10.0f, 0.2f, 1.0f);
                float jW = Mth.clamp((j - 30.0f) / 70.0f, 0.18f, 1.0f);
                targetYandere = Math.max(targetYandere, distW * jW * 0.90f);
            }
        }
        prevYandereLockWeight = yandereLockWeight;
        if (isYandereLockActive()) {
            lockCameraEntityId = lockingEntityId;
            lockSpeechEntityId = lockingEntityId;
            yandereLockWeight = Math.min(1.0f, yandereLockWeight + 0.14f);
        } else {
            yandereLockWeight = Math.max(0.0f, yandereLockWeight - 0.08f);
            if (prevYandereLockWeight <= 0f && yandereMeltTicks == 0) {
                lockCameraEntityId = -1;
            }
        }
        if (targetYandere > yandereIntensity) {
            yandereIntensity = Math.min(targetYandere, yandereIntensity + 0.08f);
        } else {
            yandereIntensity = Math.max(targetYandere, yandereIntensity - 0.05f);
        }
        if (jumpscareTicks > 0) {
            jumpscareTicks--;
        }
        if (!chestBursts.isEmpty()) {
            Iterator<Map.Entry<BlockPos, BurstAnim>> it = chestBursts.entrySet().iterator();
            while (it.hasNext()) {
                BurstAnim anim = it.next().getValue();
                anim.ticks--;
                if (anim.ticks <= 0) {
                    it.remove();
                }
            }
        }
    }

    public static float jumpscareIntensity(float partialTick) {
        if (jumpscareTicks <= 0) {
            return 0f;
        }
        float remaining = Math.max(0f, jumpscareTicks - partialTick);
        return Mth.clamp(remaining / Math.max(1f, jumpscareMaxTicks), 0f, 1f);
    }

    public static float lapPillowFade(float partialTick) {
        return Mth.lerp(partialTick, prevLapPillowFade, lapPillowFade);
    }

    public static boolean isLapIntroActive() {
        return lapIntroLookTicks > 0;
    }

    public static float cookieLapFade(float partialTick) {
        return Mth.lerp(partialTick, prevCookieLapFade, cookieLapFade);
    }

    public static boolean isCookieLapIntroActive() {
        return cookieLapIntroLookTicks > 0;
    }

    public static float yandereIntensity(float partialTick) {
        return Mth.lerp(partialTick, prevYandereIntensity, yandereIntensity);
    }

    public static float yanderePulse(float partialTick) {
        if (yanderePulseTicks <= 0) {
            return 0f;
        }
        return Mth.clamp(Math.max(0f, yanderePulseTicks - partialTick) / Math.max(1f, yanderePulseMaxTicks), 0f, 1f);
    }

    public static float yandereMelt(float partialTick) {
        if (yandereMeltTicks <= 0) {
            return 0f;
        }
        return Mth.clamp(Math.max(0f, yandereMeltTicks - partialTick) / Math.max(1f, yandereMeltMaxTicks), 0f, 1f);
    }

    public static boolean isYandereLockActive() {
        return lockingEntityId >= 0;
    }

    public static int lockingEntityId() {
        return lockingEntityId;
    }

    /** 松开后仅用于平滑退回原视点，按键输入始终使用 lockingEntityId。 */
    public static int lockCameraEntityId() {
        return lockCameraEntityId;
    }

    public static int lockSpeechEntityId() {
        return lockSpeechEntityId;
    }

    public static int pincerEntityId() {
        return pincerEntityId;
    }

    public static int yanderePulseEntityId() {
        return yanderePulseEntityId;
    }

    public static float yandereLockWeight(float partialTick) {
        return Mth.lerp(partialTick, prevYandereLockWeight, yandereLockWeight);
    }

    public static int yandereLockStruggles() {
        return yandereLockStruggles;
    }

    public static int yandereLockCalms() {
        return yandereLockCalms;
    }

    /**
     * 计算指定箱子此帧的盖子微开覆盖值；返回 {@code <= 0f} 表示不覆盖原版开合。
     */
    public static float getChestLidOpennessOverride(@Nullable Level level, BlockPos pos, float partialTick) {
        if (level == null || level != activeLevel) {
            return 0f;
        }
        float openness = 0f;
        BurstAnim burst = chestBursts.get(pos);
        if (burst != null) {
            float progress = 1.0f - Mth.clamp((burst.ticks - partialTick) / burst.maxTicks, 0f, 1f);
            // 前 18% 快速弹起，之后平滑带弹性回落
            float curve;
            if (progress < 0.18f) {
                curve = progress / 0.18f;
            } else {
                float decay = 1.0f - (progress - 0.18f) / 0.82f;
                curve = decay * decay;
            }
            openness = Math.max(openness, burst.peakOpenness * curve);
        }

        Boolean peeking = occupiedChests.get(pos);
        if (peeking != null) {
            if (peeking) {
                openness = Math.max(openness, 0.36f);
            } else {
                float t = clientTickCounter + partialTick;
                // 缝隙刚好露触角，带极轻呼吸/啃食抖动
                float jitter = Math.max(0f, Mth.sin(t * 0.21f + (pos.hashCode() & 1023) * 0.37f)) * 0.018f;
                openness = Math.max(openness, 0.085f + jitter);
            }
        }
        return openness;
    }
}
