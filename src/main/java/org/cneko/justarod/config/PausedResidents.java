package org.cneko.justarod.config;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Keep suspended entities in their original chunk format. No placeholder entity,
 * forced chunk, registry change or second copy of the world is needed. An active
 * vehicle can continue moving while its inactive passenger is away.
 */
public final class PausedResidents {
    public interface Storage {
        void justarod$forgetResidents(long chunk);
    }

    private record Resident(CompoundTag data, UUID vehicle, int seat) {}
    private final List<Resident> residents = new ArrayList<>();

    /** Input is a private copy. Only the loaded view changes, never the I/O worker's NBT. */
    public void separate(CompoundTag chunk) {
        separate(chunk.getList("Entities", Tag.TAG_COMPOUND), null);
    }

    private void separate(ListTag list, UUID vehicle) {
        for (int i = 0, seat = 0; i < list.size(); seat++) {
            CompoundTag entity = list.getCompound(i);
            if (RoleModules.disabledEntity(entity)) {
                residents.add(new Resident(entity, vehicle, seat));
                list.remove(i);
                continue;
            }
            if (entity.contains("Passengers", Tag.TAG_LIST)) {
                ListTag riders = entity.getList("Passengers", Tag.TAG_COMPOUND);
                separate(riders, entity.hasUUID("UUID") ? entity.getUUID("UUID") : null);
                if (riders.isEmpty()) entity.remove("Passengers");
            }
            i++;
        }
    }

    /** Called for every autosave as well as the last save before unloading. */
    public void appendTo(CompoundTag chunk) {
        ListTag entities = chunk.getList("Entities", Tag.TAG_COMPOUND);
        for (Resident resident : residents) {
            CompoundTag rider = resident.data.copy();
            CompoundTag vehicle = resident.vehicle == null ? null : find(entities, resident.vehicle);
            if (vehicle == null) {
                // The former vehicle may have left the chunk. Resume here without a mount.
                entities.add(rider);
            } else {
                ListTag riders = vehicle.getList("Passengers", Tag.TAG_COMPOUND);
                riders.add(Math.min(resident.seat, riders.size()), rider);
                vehicle.put("Passengers", riders);
            }
        }
        chunk.put("Entities", entities);
    }

    private static CompoundTag find(ListTag entities, UUID id) {
        for (int i = 0; i < entities.size(); i++) {
            CompoundTag entity = entities.getCompound(i);
            if (entity.hasUUID("UUID") && id.equals(entity.getUUID("UUID"))) return entity;
            if (entity.contains("Passengers", Tag.TAG_LIST)) {
                CompoundTag passenger = find(entity.getList("Passengers", Tag.TAG_COMPOUND), id);
                if (passenger != null) return passenger;
            }
        }
        return null;
    }
}
