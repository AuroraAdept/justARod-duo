package org.cneko.justarod.body;

import org.cneko.justarod.JRNbtBridge;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** One server-wide, persistent authority for region and visitor ownership. */
public final class BodyRegionData extends SavedData {
    public static final int REGION_X = 512;
    public static final int REGION_Z = 256;
    public static final int CELL = 1024;
    public static final String HOST_ASCARIS = "ascaris";
    // Morton coordinates use 15 bits per axis, staying well inside Minecraft's coordinate limit.
    public static final long CAPACITY = 1L << 30;
    @Override
    public CompoundTag save(CompoundTag tag) {
        return tag.merge(toTag());
    }

    private long nextSlot;
    private final Map<UUID, Long> owners = new HashMap<>();
    private final Map<UUID, Visit> visitors = new HashMap<>();
    private final Set<Long> initialized = new HashSet<>();
    private final Map<Long, AscarisPhysiologyState> physiologies = new HashMap<>();
    // A visitor can leave while the external companion is still asleep in an unloaded chunk.
    record HostStats(int obsession, int hunger) {}
    private final Map<Long, HostStats> returningStats = new HashMap<>();

    public static BodyRegionData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(BodyRegionData::fromTag, BodyRegionData::new, "justarod_body_regions");
    }

    public long regionFor(UUID owner) {
        Long current = owners.get(owner);
        if (current != null) return current;
        return allocate(owner);
    }

    public long reset(UUID owner) {
        Long former = owners.get(owner);
        long fresh = allocate(owner);
        if (former != null) {
            initialized.remove(former);
            physiologies.remove(former);
            returningStats.remove(former);
        }
        return fresh;
    }

    public AscarisPhysiologyState physiologyFor(long slot) {
        return physiologies.computeIfAbsent(slot, k -> {
            setDirty();
            return new AscarisPhysiologyState();
        });
    }

    public boolean hasPhysiology(long slot) {
        return physiologies.containsKey(slot);
    }

    public void markPhysiologyDirty() {
        setDirty();
    }

    private long allocate(UUID owner) {
        if (nextSlot >= CAPACITY) throw new IllegalStateException("Body region capacity exhausted");
        long slot = nextSlot++;
        owners.put(owner, slot);
        setDirty();
        return slot;
    }

    public Long currentRegion(UUID owner) {
        return owners.get(owner);
    }

    public Visit visit(UUID visitor) {
        return visitors.get(visitor);
    }

    public Map<UUID, Visit> visits() {
        return Map.copyOf(visitors);
    }

    public void putVisit(UUID visitor, Visit visit) {
        visitors.put(visitor, visit);
        setDirty();
    }

    public void removeVisit(UUID visitor) {
        if (visitors.remove(visitor) != null) setDirty();
    }

    void deferHostStats(Visit visit) {
        if (!visit.isAscaris() || !Long.valueOf(visit.slot()).equals(owners.get(visit.host()))) return;
        returningStats.put(visit.slot(), new HostStats(visit.hostObsession(), visit.hostHunger()));
        setDirty();
    }

    HostStats takeHostStats(UUID owner) {
        HostStats stats = returningStats.remove(owners.get(owner));
        if (stats != null) setDirty();
        return stats;
    }

    public boolean isInitialized(long slot) {
        return initialized.contains(slot);
    }

    public void markInitialized(long slot) {
        if (initialized.add(slot)) setDirty();
    }

    public static int centerX(long slot) {
        return centered(deinterleave(slot, 0)) * CELL;
    }

    public static int centerZ(long slot) {
        return centered(deinterleave(slot, 1)) * CELL;
    }

    public static boolean contains(long slot, double x, double z) {
        int cx = centerX(slot);
        int cz = centerZ(slot);
        return x >= cx - REGION_X / 2.0 && x < cx + REGION_X / 2.0
                && z >= cz - REGION_Z / 2.0 && z < cz + REGION_Z / 2.0;
    }

    private static int deinterleave(long slot, int shift) {
        int n = 0;
        for (int bit = 0; bit < 15; bit++) n |= ((slot >>> (bit * 2 + shift)) & 1L) << bit;
        return n;
    }

    private static int centered(int n) {
        return (n & 1) == 0 ? n / 2 : -(n + 1) / 2;
    }

    static BodyRegionData fromTag(CompoundTag tag) {
        BodyRegionData data = new BodyRegionData();
        data.nextSlot = Math.max(0, JRNbtBridge.getLongOr(tag, "next_slot", 0));
        Set<Long> used = new HashSet<>();
        for (var entry : tag.getList("owners", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            if (!(entry instanceof CompoundTag ownerTag)) continue;
            try {
                UUID uuid = UUID.fromString(JRNbtBridge.getStringOr(ownerTag, "uuid", ""));
                long slot = JRNbtBridge.getLongOr(ownerTag, "slot", -1);
                if (slot < 0 || slot >= CAPACITY || data.owners.containsKey(uuid)) continue;
                if (!used.add(slot)) continue;
                data.owners.put(uuid, slot);
                data.nextSlot = Math.max(data.nextSlot, slot + 1);
            } catch (IllegalArgumentException ignored) { }
        }
        for (var entry : tag.getList("visitors", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            if (!(entry instanceof CompoundTag visitTag)) continue;
            try {
                UUID uuid = UUID.fromString(JRNbtBridge.getStringOr(visitTag, "uuid", ""));
                UUID host = UUID.fromString(JRNbtBridge.getStringOr(visitTag, "host", ""));
                long slot = JRNbtBridge.getLongOr(visitTag, "slot", -1);
                if (slot < 0 || slot >= CAPACITY) continue;
                String hostKind = JRNbtBridge.getStringOr(visitTag, "host_kind", "");
                if (!HOST_ASCARIS.equals(hostKind)) continue;
                UUID hostEntity = host;
                String hostEntityStr = JRNbtBridge.getStringOr(visitTag, "host_entity", "");
                if (!hostEntityStr.isEmpty()) {
                    try { hostEntity = UUID.fromString(hostEntityStr); } catch (IllegalArgumentException ignored) { }
                }
                boolean yandereCling = JRNbtBridge.getBooleanOr(visitTag, "yandere_cling", false);
                int hostObsession = JRNbtBridge.getIntOr(visitTag, "host_obsession", yandereCling ? 80 : 15);
                int hostHunger = JRNbtBridge.getIntOr(visitTag, "host_hunger", 80);
                boolean hostOwned = JRNbtBridge.getBooleanOr(visitTag, "host_owned", yandereCling);
                data.visitors.put(uuid, new Visit(host, slot,
                        JRNbtBridge.getStringOr(visitTag, "origin", "minecraft:overworld"),
                        JRNbtBridge.getDoubleOr(visitTag, "x", 0), JRNbtBridge.getDoubleOr(visitTag, "y", 64),
                        JRNbtBridge.getDoubleOr(visitTag, "z", 0), JRNbtBridge.getFloatOr(visitTag, "yaw", 0),
                        JRNbtBridge.getFloatOr(visitTag, "pitch", 0), hostKind, hostEntity, yandereCling,
                        hostObsession, hostHunger, hostOwned));
            } catch (IllegalArgumentException ignored) { }
        }
        for (long slot : tag.getLongArray("initialized")) {
            if (slot >= 0 && slot < CAPACITY) data.initialized.add(slot);
        }
        for (var entry : tag.getList("returning_stats", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            if (!(entry instanceof CompoundTag stats)) continue;
            long slot = JRNbtBridge.getLongOr(stats, "slot", -1L);
            int obsession = JRNbtBridge.getIntOr(stats, "obsession", -1);
            int hunger = JRNbtBridge.getIntOr(stats, "hunger", -1);
            if (used.contains(slot) && obsession >= 0 && obsession <= 100 && hunger >= 0 && hunger <= 100) {
                data.returningStats.put(slot, new HostStats(obsession, hunger));
            }
        }
        for (var entry : tag.getList("physiologies", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            if (!(entry instanceof CompoundTag pt)) continue;
            long slot = JRNbtBridge.getLongOr(pt, "slot", -1L);
            if (slot < 0 || slot >= CAPACITY) continue;
            if (pt.contains("state", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                data.physiologies.put(slot, AscarisPhysiologyState.fromTag(pt.getCompound("state")));
            }
        }
        return data;
    }

    CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("next_slot", nextSlot);
        ListTag ownerList = new ListTag();
        owners.forEach((uuid, slot) -> {
            CompoundTag entry = new CompoundTag();
            entry.putString("uuid", uuid.toString());
            entry.putLong("slot", slot);
            ownerList.add(entry);
        });
        tag.put("owners", ownerList);
        ListTag visitorList = new ListTag();
        visitors.forEach((uuid, visit) -> {
            CompoundTag entry = new CompoundTag();
            entry.putString("uuid", uuid.toString());
            entry.putString("host", visit.host().toString());
            entry.putLong("slot", visit.slot());
            entry.putString("origin", visit.origin());
            entry.putDouble("x", visit.x());
            entry.putDouble("y", visit.y());
            entry.putDouble("z", visit.z());
            entry.putFloat("yaw", visit.yaw());
            entry.putFloat("pitch", visit.pitch());
            entry.putString("host_kind", visit.hostKind());
            entry.putString("host_entity", visit.hostEntityUuid().toString());
            entry.putBoolean("yandere_cling", visit.yandereCling());
            entry.putInt("host_obsession", visit.hostObsession());
            entry.putInt("host_hunger", visit.hostHunger());
            entry.putBoolean("host_owned", visit.hostOwnedByVisitor());
            visitorList.add(entry);
        });
        tag.put("visitors", visitorList);
        tag.putLongArray("initialized", initialized.stream().mapToLong(Long::longValue).toArray());
        if (!returningStats.isEmpty()) {
            ListTag statsList = new ListTag();
            returningStats.forEach((slot, stats) -> {
                CompoundTag entry = new CompoundTag();
                entry.putLong("slot", slot);
                entry.putInt("obsession", stats.obsession());
                entry.putInt("hunger", stats.hunger());
                statsList.add(entry);
            });
            tag.put("returning_stats", statsList);
        }
        ListTag physList = new ListTag();
        physiologies.forEach((slot, phys) -> {
            CompoundTag entry = new CompoundTag();
            entry.putLong("slot", slot);
            entry.put("state", phys.toTag());
            physList.add(entry);
        });
        tag.put("physiologies", physList);
        return tag;
    }

    public record Visit(UUID host, long slot, String origin,
                        double x, double y, double z, float yaw, float pitch,
                        String hostKind, UUID hostEntityUuid, boolean yandereCling,
                        int hostObsession, int hostHunger, boolean hostOwnedByVisitor) {
        public Visit(UUID host, long slot, String origin,
                     double x, double y, double z, float yaw, float pitch,
                     String hostKind, UUID hostEntityUuid) {
            this(host, slot, origin, x, y, z, yaw, pitch, hostKind, hostEntityUuid, false, 15, 80, false);
        }

        public Visit(UUID host, long slot, String origin,
                     double x, double y, double z, float yaw, float pitch,
                     String hostKind, UUID hostEntityUuid, boolean yandereCling) {
            this(host, slot, origin, x, y, z, yaw, pitch, hostKind, hostEntityUuid, yandereCling,
                    yandereCling ? 80 : 15, 80, yandereCling);
        }

        public boolean isAscaris() {
            return HOST_ASCARIS.equals(hostKind);
        }

        public Visit withHostStats(int newObsession, int newHunger) {
            int clampedObs = Math.max(0, Math.min(100, newObsession));
            int clampedHunger = Math.max(0, Math.min(100, newHunger));
            boolean cling = hostOwnedByVisitor && clampedObs >= 50;
            return new Visit(host, slot, origin, x, y, z, yaw, pitch,
                    hostKind, hostEntityUuid, cling, clampedObs, clampedHunger, hostOwnedByVisitor);
        }
    }
}
