package org.cneko.justarod.maggot;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.config.JRConfig;

import java.util.ArrayList;
import java.util.List;

/** 按维度保存尚在冷却的生成点，避免重登、跨区块或收纳后立即刷新。 */
final class MaggotSpawnHistory extends SavedData {
    private record Spawn(Vec3 pos, long tick) {}
    private final List<Spawn> recent = new ArrayList<>();

    static MaggotSpawnHistory get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(MaggotSpawnHistory::load, MaggotSpawnHistory::new,
                "justarod_maggot_spawn_history");
    }

    private static MaggotSpawnHistory load(CompoundTag tag) {
        MaggotSpawnHistory history = new MaggotSpawnHistory();
        for (Tag value : tag.getList("recent", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) value;
            history.recent.add(new Spawn(new Vec3(entry.getDouble("x"), entry.getDouble("y"), entry.getDouble("z")),
                    entry.getLong("tick")));
        }
        return history;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag positions = new ListTag();
        for (Spawn spawn : recent) {
            CompoundTag entry = new CompoundTag();
            entry.putDouble("x", spawn.pos.x);
            entry.putDouble("y", spawn.pos.y);
            entry.putDouble("z", spawn.pos.z);
            entry.putLong("tick", spawn.tick);
            positions.add(entry);
        }
        tag.put("recent", positions);
        return tag;
    }

    boolean onCooldown(Vec3 pos, long now, int radius) {
        int cooldown = JRConfig.maggotSpawnCooldownTicks();
        if (recent.removeIf(spawn -> now - spawn.tick >= cooldown || now < spawn.tick)) setDirty();
        for (Spawn spawn : recent) {
            if (spawn.pos.distanceToSqr(pos) <= (double) radius * radius) return true;
        }
        return false;
    }

    void record(Vec3 pos, long tick) {
        if (JRConfig.maggotSpawnCooldownTicks() == 0) return;
        recent.add(new Spawn(pos, tick));
        setDirty();
    }
}
