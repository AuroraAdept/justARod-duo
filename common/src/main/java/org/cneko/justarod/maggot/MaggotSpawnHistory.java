package org.cneko.justarod.maggot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.config.JRConfig;

import java.util.ArrayList;
import java.util.List;

/** 按维度保存尚在冷却的生成点，避免重登、跨区块或收纳后立即刷新。 */
final class MaggotSpawnHistory extends SavedData {
    private record Spawn(Vec3 pos, long tick) {
        private static final Codec<Spawn> CODEC = RecordCodecBuilder.create(b -> b.group(
                Vec3.CODEC.fieldOf("pos").forGetter(Spawn::pos),
                Codec.LONG.fieldOf("tick").forGetter(Spawn::tick)
        ).apply(b, Spawn::new));
    }

    private static final SavedDataType<MaggotSpawnHistory> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_spawn_history"),
            () -> new MaggotSpawnHistory(List.of()),
            Spawn.CODEC.listOf().fieldOf("recent").xmap(MaggotSpawnHistory::new, h -> h.recent).codec(),
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final List<Spawn> recent;

    private MaggotSpawnHistory(List<Spawn> saved) {
        recent = new ArrayList<>(saved);
    }

    static MaggotSpawnHistory get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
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
