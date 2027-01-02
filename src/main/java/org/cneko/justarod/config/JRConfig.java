package org.cneko.justarod.config;

import java.nio.file.Path;

public class JRConfig {
    public static final String CONFIG_FILE = "config/justarod.json";

    public static final ConfigBuilder CONFIG_BUILDER = new ConfigBuilder(Path.of(CONFIG_FILE))
            .addBoolean("modules.ascaris", true, null,
                    "开启蛔虫娘、感染、寄宿和体内探访。关闭时保留存档，保存后重启生效。",
                    "Enable Ascaris, infection, hosting and body visits. Saved data is kept. Restart after saving.")
            .addBoolean("modules.maggot", true, null,
                    "开启蛆娘、孵化与厨具互动。关闭时保留存档，保存后重启生效。",
                    "Enable maggots, hatching and cookware. Saved data is kept. Restart after saving.")
            .addBoolean("modules.roach", true, null,
                    "开启曲奇与绯缎。与蛔虫娘同时开启时可联动。关闭时保留存档，保存后重启生效。",
                    "Enable Cookie and Ribbon. Enable Ascaris too for shared events. Saved data is kept. Restart after saving.")
            .addBoolean("inside_body.enabled", true, null,
                    "允许探访蛔虫娘的体内区域。关闭后，现有访客会自动返回。",
                    "Allow visits inside Ascaris. Disabling this returns current visitors.")
            .addBoolean("maggot.cooking", false, null,
                    "开启完整烹饪。泡澡和奶冻始终保留，木碗携带与厨具意外单独设置。更改后请重启游戏或服务器。",
                    "Enable full cooking. Baths and pudding remain available. Bowl carrying and accidents have separate settings. Restart after changing.")
            .addBoolean("maggot.live_bowl", true, null,
                    "允许用木碗携带蛆娘。关闭后仍可放出已装碗的蛆娘。", "Allow bowl carrying. Existing pets can still be released.")
            .addBoolean("maggot.cookware_accidents", true, null,
                    "启用安全的炼药锅脱逃、营火弹跳和自动泡澡。", "Enable safe cauldron escapes, campfire bounces and automatic baths.")
            .addBoolean("maggot.natural_spawn", true, null,
                    "允许野外和腐肉生成蛆娘，不影响手动孵化。", "Allow wild and rotten flesh spawns. Manual hatching is unaffected.")
            .addInt("maggot.spawn_radius", 64, null, "自然生成数量和冷却的检查半径（1～256 格）。", "Radius for wild spawns and cooldowns (1–256 blocks).")
            .addInt("maggot.spawn_limit", 2, null, "范围内未驯服、未命名的野生蛆娘生成上限（0～64）。", "Local cap on untamed, unnamed wild maggots (0–64).")
            .addInt("maggot.spawn_cooldown_minutes", 20, null, "同一区域自然生成间隔（0～1440 分钟）。", "Local wild spawn cooldown (0–1440 minutes).")
            .addInt("maggot.cling_limit", 2, null, "每位玩家同时贴身的蛆娘上限（0～4）。", "Maximum maggots clinging to each player (0–4).")
            .addBoolean("roach.natural_spawn", true, null, "允许蟑螂娘自然藏入附近的箱子。", "Allow cockroach sisters to appear naturally in nearby chests.")
            .addBoolean("roach.one_pair_per_home", true, null, "每个家自然生成的曲奇、绯缎各限一位，驯服后仍计数。", "Limit natural spawns to one Cookie and one Ribbon per home, including tamed residents.")
            .addInt("roach.home_radius", 64, null, "以首次生成的箱子为中心的水平半径（1～256 格）。", "Horizontal radius around the first occupied chest (1–256 blocks).")
            .addBoolean("ascaris.yandere", true, null,
                    "启用粉白蛔虫娘的病娇属性（执念值、吃醋驱赶、驱虫药黑化截停、病娇缠绕、床边凝视与暗瞳变脸）；关闭后仅保留软萌日常模式",
                    "Enable Ascaris-chan's yandere behaviors (obsession, jealousy, dewormer intercept, yandere wrap, bed watch and dark eyes); disable for pure cute mode");

    // 配方和创造栏在加载时构建，统一在重启后应用开关。联机只临时覆盖显示，不写玩家的本地设置。
    private static final int ASCARIS = 1;
    private static final int MAGGOT = 2;
    private static final int ROACH = 4;
    public static final int ALL_MODULES = ASCARIS | MAGGOT | ROACH;
    private static int localModules = ALL_MODULES;
    private static volatile Integer serverModules;
    private static final int COOKING = 1;
    private static final int BOWL = 2;
    private static final int ACCIDENTS = 4;
    private static int localCookware;
    private static volatile Integer serverCookware;

    /** 初始化配置文件（缺失的键会被补全），在模组初始化时调用 */
    public static void load() {
        CONFIG_BUILDER.build();
        // Snapshot once. Live edits must not change how loaded chunks or players are saved.
        localModules = (getBoolean("modules.ascaris") ? ASCARIS : 0)
                | (getBoolean("modules.maggot") ? MAGGOT : 0)
                | (getBoolean("modules.roach") ? ROACH : 0);
        localCookware = (getBoolean("maggot.cooking") ? COOKING : 0)
                | (getBoolean("maggot.live_bowl") ? BOWL : 0)
                | (getBoolean("maggot.cookware_accidents") ? ACCIDENTS : 0);
    }

    public static void save() {
        CONFIG_BUILDER.save();
    }

    private static boolean getBoolean(String key) {
        Object value = CONFIG_BUILDER.getExist(key).value;
        return value instanceof Boolean b ? b : (Boolean) CONFIG_BUILDER.get(key).value;
    }

    private static int getInt(String key, int min, int max) {
        Object value = CONFIG_BUILDER.getExist(key).value;
        Number number = value instanceof Number n ? n : (Number) CONFIG_BUILDER.get(key).value;
        return (int) net.minecraft.util.Mth.clamp(number.longValue(), min, max);
    }

    public static int moduleSettings() {
        Integer override = serverModules;
        return override == null ? localModules : override;
    }

    public static void setServerModuleOverride(Integer modules) {
        serverModules = modules == null ? null : modules & ALL_MODULES;
    }

    public static boolean ascarisEnabled() { return (moduleSettings() & ASCARIS) != 0; }
    public static boolean maggotEnabled() { return (moduleSettings() & MAGGOT) != 0; }
    public static boolean roachEnabled() { return (moduleSettings() & ROACH) != 0; }

    public static int cookwareSettings() {
        Integer override = serverCookware;
        return override != null ? override : localCookware;
    }

    public static void setServerCookwareOverride(Integer value) {
        serverCookware = value;
    }

    public static boolean isMaggotCookingEnabled() { return maggotEnabled() && (cookwareSettings() & COOKING) != 0; }
    public static boolean allowLiveBowl() { return maggotEnabled() && (cookwareSettings() & BOWL) != 0; }
    public static boolean allowCookwareAccidents() { return maggotEnabled() && (cookwareSettings() & ACCIDENTS) != 0; }
    public static boolean allowWildMaggots() { return maggotEnabled() && getBoolean("maggot.natural_spawn"); }
    public static int maggotSpawnRadius() { return getInt("maggot.spawn_radius", 1, 256); }
    public static int maggotSpawnLimit() { return getInt("maggot.spawn_limit", 0, 64); }
    public static int maggotSpawnCooldownTicks() { return getInt("maggot.spawn_cooldown_minutes", 0, 1440) * 60 * 20; }
    public static int maggotClingLimit() { return getInt("maggot.cling_limit", 0, 4); }
    public static boolean allowWildRoaches() { return roachEnabled() && getBoolean("roach.natural_spawn"); }
    public static boolean oneRoachPairPerHome() { return getBoolean("roach.one_pair_per_home"); }
    public static int roachHomeRadius() { return getInt("roach.home_radius", 1, 256); }
    public static boolean isAscarisYandereEnabled() { return ascarisEnabled() && getBoolean("ascaris.yandere"); }
    public static boolean isInsideBodyEnabled() { return ascarisEnabled() && getBoolean("inside_body.enabled"); }
}
