package org.cneko.justarod.sound;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import org.cneko.justarod.Justarod;

import net.minecraftforge.registries.RegisterEvent;

public final class JRSounds {
    private static final java.util.List<SoundEvent> EVENTS = new java.util.ArrayList<>();

    private static SoundEvent create(ResourceLocation id) {
        SoundEvent sound = SoundEvent.createVariableRangeEvent(id);
        EVENTS.add(sound);
        return sound;
    }

    public static void registerAll(RegisterEvent.RegisterHelper<SoundEvent> helper) {
        MaggotVoice.values();
        for (SoundEvent sound : EVENTS) helper.register(sound.getLocation(), sound);
    }

    public static final SoundEvent ASCARIS_SWALLOW =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_swallow"));

    // ===== 蛔虫感染 / 粉白蛔虫娘 =====
    public static final SoundEvent ASCARIS_BELL =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_bell"));
    public static final SoundEvent ASCARIS_RUMBLE =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_rumble"));
    public static final SoundEvent ASCARIS_SLITHER =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_slither"));
    public static final SoundEvent ASCARIS_GIGGLE =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_giggle"));
    public static final SoundEvent ASCARIS_HEARTBEAT =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_heartbeat"));

    // ===== 粉白蛔虫娘语气词语音（11 组 / 26 变体） =====
    public static final SoundEvent ASCARIS_VOICE_GREET =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_greet"));
    public static final SoundEvent ASCARIS_VOICE_HAPPY =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_happy"));
    public static final SoundEvent ASCARIS_VOICE_CURIOUS =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_curious"));
    public static final SoundEvent ASCARIS_VOICE_HOP =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_hop"));
    public static final SoundEvent ASCARIS_VOICE_SLEEPY =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_sleepy"));
    public static final SoundEvent ASCARIS_VOICE_HISS =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_hiss"));
    public static final SoundEvent ASCARIS_VOICE_HURT =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_hurt"));
    public static final SoundEvent ASCARIS_VOICE_WHIMPER =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_whimper"));
    public static final SoundEvent ASCARIS_VOICE_YANDERE_GIGGLE =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_yandere_giggle"));
    public static final SoundEvent ASCARIS_VOICE_YANDERE_CLING =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_yandere_cling"));
    public static final SoundEvent ASCARIS_VOICE_JEALOUS =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_jealous"));

    // ===== 蛆娘专属听觉反差音效（湿润口钩刮擦 / 群聚蠕动 / 围蛹液化 / 温热反刍 / 纯真微铃） =====
    public static final SoundEvent MAGGOT_HOOK_SCRAPE =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "maggot_hook_scrape"));
    public static final SoundEvent MAGGOT_SWARM_WRIGGLE =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "maggot_swarm_wriggle"));
    public static final SoundEvent MAGGOT_PUPATION_LIQUEFY =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "maggot_pupation_liquefy"));
    public static final SoundEvent MAGGOT_REGURGITATE =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "maggot_regurgitate"));
    public static final SoundEvent MAGGOT_PURE_CHIME =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "maggot_pure_chime"));

    // ===== 蟑螂娘精选配音：6 类极简短语气词 + 21 条高光固定台词一对一原声 =====
    public static final SoundEvent ROACH_COOKIE_GIGGLE =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_cookie_giggle"));
    public static final SoundEvent ROACH_COOKIE_HMPH =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_cookie_hmph"));
    public static final SoundEvent ROACH_COOKIE_STARTLE =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_cookie_startle"));
    public static final SoundEvent ROACH_RIBBON_HMPH =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_ribbon_hmph"));
    public static final SoundEvent ROACH_RIBBON_SHY =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_ribbon_shy"));
    public static final SoundEvent ROACH_RIBBON_STARTLE =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_ribbon_startle"));

    public static final SoundEvent ROACH_LINE_COOKIE_TAME =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_cookie_tame"));
    public static final SoundEvent ROACH_LINE_COOKIE_FAMILY =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_cookie_family"));
    public static final SoundEvent ROACH_LINE_COOKIE_RESCUE_AFTER =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_cookie_rescue_after"));
    public static final SoundEvent ROACH_LINE_COOKIE_LAP_START =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_cookie_lap_start"));
    public static final SoundEvent ROACH_LINE_COOKIE_YANDERE_CHEST =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_cookie_yandere_chest"));
    public static final SoundEvent ROACH_LINE_COOKIE_SPRAY_IMMUNE =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_cookie_spray_immune"));
    public static final SoundEvent ROACH_LINE_COOKIE_CROSSOVER =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_cookie_crossover"));

    public static final SoundEvent ROACH_LINE_RIBBON_TAME =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_tame"));
    public static final SoundEvent ROACH_LINE_RIBBON_FAMILY =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_family"));
    public static final SoundEvent ROACH_LINE_RIBBON_RESCUE_SPRINT =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_rescue_sprint"));
    public static final SoundEvent ROACH_LINE_RIBBON_RESCUE_LAVA =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_rescue_lava"));
    public static final SoundEvent ROACH_LINE_RIBBON_RESCUE_AFTER =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_rescue_after"));
    public static final SoundEvent ROACH_LINE_RIBBON_RESCUE_COMFORT =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_rescue_comfort"));
    public static final SoundEvent ROACH_LINE_RIBBON_LAP_START =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_lap_start"));
    public static final SoundEvent ROACH_LINE_RIBBON_YANDERE_LOCK =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_yandere_lock"));
    public static final SoundEvent ROACH_LINE_RIBBON_YANDERE_MELT =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_yandere_melt"));
    public static final SoundEvent ROACH_LINE_RIBBON_SPRAY_IMMUNE =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_spray_immune"));
    public static final SoundEvent ROACH_LINE_RIBBON_CROSSOVER =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_crossover"));
    public static final SoundEvent ROACH_LINE_RIBBON_SKY_DROP_LIFT =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_sky_drop_lift"));
    public static final SoundEvent ROACH_LINE_RIBBON_SKY_DROP_CATCH =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_sky_drop_catch"));
    public static final SoundEvent ROACH_LINE_RIBBON_SKY_DROP_SORRY =
            create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_sky_drop_sorry"));

    public enum MaggotVoice {
        CURIOUS("curious"),
        FEED("feed"),
        CLIMB_HEAD("climb_head"),
        FALL("fall"),
        GET_UP("get_up");

        private final SoundEvent pink;
        private final SoundEvent gray;

        MaggotVoice(String action) {
            pink = create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "maggot_voice_pink_" + action));
            gray = create(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "maggot_voice_gray_" + action));
        }

        public SoundEvent sound(boolean wild) {
            return wild ? gray : pink;
        }
    }
    private JRSounds() {
    }
}
