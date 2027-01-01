package org.cneko.justarod.packet;

import net.minecraft.network.FriendlyByteBuf;

public record AscarisActionPayload(int action, int entityId) {
    public static final int ACTION_STRUGGLE = 0;
    public static final int ACTION_RELEASE = 1;
    public static final int ACTION_CHEST_HOP = 2;
    public static final int ACTION_NEURAL_LOOK = 10;
    public static final int ACTION_NEURAL_MOVE = 11;
    public static final int ACTION_NEURAL_HOP = 12;
    public static final int ACTION_NEURAL_SIT = 13;
    public static final int ACTION_NEURAL_CRAWL = 14;
    public static final int ACTION_NEURAL_EXIT = 15;

    public static AscarisActionPayload read(FriendlyByteBuf buf) {
        return new AscarisActionPayload(buf.readVarInt(), buf.readVarInt());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(action);
        buf.writeVarInt(entityId);
    }
}
