package org.cneko.justarod.packet;

import net.minecraft.network.FriendlyByteBuf;

public record MaggotVisualEventPayload(int eventType, int entityId, int param, int value) {
    public static final int EVENT_WOUND_DEBRIDE_PULSE = 0;
    public static final int EVENT_COMPOUND_EYE = 1;
    public static final int EVENT_REGURGITATE_SPLASH = 2;
    public static final int EVENT_TASTE_BITE = 3;
    public static final int EVENT_SWARM_CLING_SYNC = 4;
    public static final int EVENT_OPEN_CLING_MENU = 5;
    public static final int EVENT_COOKING_SETTING = 6;

    public static MaggotVisualEventPayload read(FriendlyByteBuf buf) {
        return new MaggotVisualEventPayload(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(eventType);
        buf.writeVarInt(entityId);
        buf.writeVarInt(param);
        buf.writeVarInt(value);
    }
}
