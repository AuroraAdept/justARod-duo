package org.cneko.justarod.packet;

import net.minecraft.network.FriendlyByteBuf;

public record AscarisVisualEventPayload(int eventType, int entityId, int param, int value) {
    public static final int EVENT_HUNGER_NIBBLE = 0;
    public static final int EVENT_BELLY_RUMBLE = 1;
    public static final int EVENT_LOFFLER_COUGH = 2;
    public static final int EVENT_OBSTRUCTION_CRAMP = 3;
    public static final int EVENT_EXPULSION_START = 4;
    public static final int EVENT_EXPULSION_FINISH = 5;
    public static final int EVENT_WRAP_SYNC = 6;
    public static final int EVENT_YANDERE_TIGHTEN = 7;
    public static final int EVENT_HOST_SYNC = 8;
    public static final int EVENT_NEURAL_LINK = 9;
    public static final int EVENT_BODY_WARMTH = 10;
    public static final int EVENT_PHYSIOLOGY_SYNC = 11;

    public static AscarisVisualEventPayload read(FriendlyByteBuf buf) {
        return new AscarisVisualEventPayload(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(eventType);
        buf.writeVarInt(entityId);
        buf.writeVarInt(param);
        buf.writeVarInt(value);
    }
}
