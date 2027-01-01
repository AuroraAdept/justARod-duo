package org.cneko.justarod.maggot;

import net.minecraft.server.level.ServerLevel;

/** GameTest 重跑会复用同一世界。只在同步断言期间临时隔离该维度的冷却记录。 */
public final class SpawnHistoryFixture {
    private static final String KEY = "justarod_maggot_spawn_history";

    private SpawnHistoryFixture() {}

    public static void runIsolated(ServerLevel level, Runnable checks) {
        var storage = level.getDataStorage();
        var original = MaggotSpawnHistory.get(level);
        boolean dirty = original.isDirty();
        var temporary = new MaggotSpawnHistory();
        storage.set(KEY, temporary);
        try {
            if (MaggotSpawnHistory.get(level) != temporary) {
                throw new IllegalStateException("Maggot spawn history key changed");
            }
            checks.run();
        } finally {
            storage.set(KEY, original);
            original.setDirty(dirty);
        }
    }
}
