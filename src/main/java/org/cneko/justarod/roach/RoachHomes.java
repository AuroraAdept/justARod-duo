package org.cneko.justarod.roach;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A natural resident keeps her original home when she leaves her chest, is tamed, or
 * travels with her owner. Storing all dimensions together lets a death anywhere free
 * the right slot without loading the original chunk or even the original dimension.
 */
public final class RoachHomes extends SavedData {
    private record Resident(ResourceLocation dimension, BlockPos origin, boolean ribbon) {}

    private final Map<UUID, Resident> residents = new HashMap<>();
    // Both ends of a vanilla dimension change run in one server tick. Portals and
    // teleport commands perform the source removal and destination join in opposite orders.
    private int transferTick = -1;
    private final Map<UUID, Boolean> transferEvents = new HashMap<>();

    public static RoachHomes get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                RoachHomes::load, RoachHomes::new, "justarod_roach_homes");
    }

    private static RoachHomes load(CompoundTag tag) {
        RoachHomes homes = new RoachHomes();
        for (Tag element : tag.getList("residents", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            ResourceLocation dim = ResourceLocation.tryParse(entry.getString("dimension"));
            if (dim == null || !entry.hasUUID("id") || !entry.contains("home", Tag.TAG_LONG)
                    || !entry.contains("ribbon", Tag.TAG_BYTE)) continue;
            homes.residents.put(entry.getUUID("id"), new Resident(dim, BlockPos.of(entry.getLong("home")),
                    entry.getBoolean("ribbon")));
        }
        return homes;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag entries = new ListTag();
        residents.forEach((id, resident) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", id);
            entry.putString("dimension", resident.dimension.toString());
            entry.putLong("home", resident.origin.asLong());
            entry.putBoolean("ribbon", resident.ribbon);
            entries.add(entry);
        });
        tag.put("residents", entries);
        return tag;
    }

    void record(ServerLevel level, BlockPos origin, CockroachEntity resident) {
        residents.put(resident.getUUID(), new Resident(level.dimension().location(), origin.immutable(), resident.isRibbon()));
        setDirty();
    }

    /** A denied join alone must never free a slot belonging to an unloaded or still present entity. */
    public void transferEvent(UUID id, int tick, boolean rejectedJoin) {
        if (!residents.containsKey(id)) return;
        if (tick != transferTick) {
            transferEvents.clear();
            transferTick = tick;
        }
        Boolean previous = transferEvents.put(id, rejectedJoin);
        if (previous != null && previous != rejectedJoin) release(id);
    }

    public void release(UUID id) {
        if (residents.remove(id) != null) setDirty();
    }

    /** One snapshot per player's spawn attempt, not one world scan for every chest. */
    Scan nearby(ServerLevel level, BlockPos player, int range, int radius) {
        if (radius <= 0) return new Scan(List.of(), 0);
        int reach = range + radius + 1; // the other half of a double chest can be one block farther
        var dimension = level.dimension().location();
        return new Scan(residents.values().stream().filter(r -> r.dimension.equals(dimension)
                && Math.abs(r.origin.getX() - player.getX()) <= reach
                && Math.abs(r.origin.getZ() - player.getZ()) <= reach).toList(), radius);
    }

    record Family(BlockPos origin, boolean cookie, boolean ribbon) {
        boolean full() { return cookie && ribbon; }
        boolean empty() { return !cookie && !ribbon; }
    }

    record Scan(List<Resident> nearby, int radius) {
        Family at(BlockPos pos, @Nullable BlockPos other) {
            BlockPos origin = pos;
            long best = Long.MAX_VALUE;
            boolean cookie = false, ribbon = false;
            for (Resident resident : nearby) {
                long distance = distanceSquared(pos, resident.origin);
                if (other != null) distance = Math.min(distance, distanceSquared(other, resident.origin));
                if (distance > (long) radius * radius) continue;
                // In overlapping homes respect both limits. Keep the nearest original
                // anchor instead of sliding the home with each replacement.
                if (distance < best || (distance == best && resident.origin.asLong() < origin.asLong())) {
                    best = distance;
                    origin = resident.origin;
                }
                if (resident.ribbon) ribbon = true;
                else cookie = true;
                if (cookie && ribbon) break;
            }
            return new Family(origin, cookie, ribbon);
        }

        private static long distanceSquared(BlockPos a, BlockPos b) {
            long dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
            return dx * dx + dz * dz;
        }
    }
}
