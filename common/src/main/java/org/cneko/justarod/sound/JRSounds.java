package org.cneko.justarod.sound;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import org.cneko.justarod.Justarod;

/**
 * 本模组自己的音效事件。
 *
 * <p>26.x 里不需要（也没有）独立的 SoundEvent 注册表：{@code SoundEvent} 只是
 * 「id + 传播距离」的载体，客户端拿到 id 后去 {@code assets/justarod/sounds.json} 查文件。
 * 所以这里用 {@code createVariableRangeEvent} 构造，服务端播给客户端时只发 id。
 */
public final class JRSounds {
    public static final SoundEvent ASCARIS_SWALLOW =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_swallow"));

    // ===== 蛔虫感染 / 粉白蛔虫娘 =====
    public static final SoundEvent ASCARIS_BELL =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_bell"));
    public static final SoundEvent ASCARIS_RUMBLE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_rumble"));
    public static final SoundEvent ASCARIS_SLITHER =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_slither"));
    public static final SoundEvent ASCARIS_GIGGLE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_giggle"));
    public static final SoundEvent ASCARIS_HEARTBEAT =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_heartbeat"));

    // ===== 粉白蛔虫娘语气词语音（11 组 / 26 变体） =====
    public static final SoundEvent ASCARIS_VOICE_GREET =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_greet"));
    public static final SoundEvent ASCARIS_VOICE_HAPPY =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_happy"));
    public static final SoundEvent ASCARIS_VOICE_CURIOUS =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_curious"));
    public static final SoundEvent ASCARIS_VOICE_HOP =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_hop"));
    public static final SoundEvent ASCARIS_VOICE_SLEEPY =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_sleepy"));
    public static final SoundEvent ASCARIS_VOICE_HISS =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_hiss"));
    public static final SoundEvent ASCARIS_VOICE_HURT =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_hurt"));
    public static final SoundEvent ASCARIS_VOICE_WHIMPER =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_whimper"));
    public static final SoundEvent ASCARIS_VOICE_YANDERE_GIGGLE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_yandere_giggle"));
    public static final SoundEvent ASCARIS_VOICE_YANDERE_CLING =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_yandere_cling"));
    public static final SoundEvent ASCARIS_VOICE_JEALOUS =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_jealous"));

    // ===== 蛆娘专属听觉反差音效（湿润口钩刮擦 / 群聚蠕动 / 围蛹液化 / 温热反刍 / 纯真微铃） =====
    public static final SoundEvent MAGGOT_HOOK_SCRAPE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_hook_scrape"));
    public static final SoundEvent MAGGOT_SWARM_WRIGGLE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_swarm_wriggle"));
    public static final SoundEvent MAGGOT_PUPATION_LIQUEFY =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_pupation_liquefy"));
    public static final SoundEvent MAGGOT_REGURGITATE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_regurgitate"));
    public static final SoundEvent MAGGOT_PURE_CHIME =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_pure_chime"));

    public enum MaggotVoice {
        CURIOUS("curious"),
        FEED("feed"),
        CLIMB_HEAD("climb_head"),
        FALL("fall"),
        GET_UP("get_up");

        private final SoundEvent pink;
        private final SoundEvent gray;

        MaggotVoice(String action) {
            pink = SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_voice_pink_" + action));
            gray = SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_voice_gray_" + action));
        }

        public SoundEvent sound(boolean wild) {
            return wild ? gray : pink;
        }
    }
    private JRSounds() {
    }
}
