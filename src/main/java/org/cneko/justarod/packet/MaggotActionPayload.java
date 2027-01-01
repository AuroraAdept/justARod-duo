package org.cneko.justarod.packet;

import net.minecraft.network.FriendlyByteBuf;

public record MaggotActionPayload(int action, int entityId, int param) {
    public static final int ACTION_ATTACH_SLOT = 1;
    public static final int ACTION_DETACH_ONE = 2;
    public static final int ACTION_DETACH_ALL = 3;
    public static final int ACTION_OPEN_BAG = 4;
    public static final int ACTION_TOGGLE_SIT = 5;

    public static MaggotActionPayload read(FriendlyByteBuf buf) {
        return new MaggotActionPayload(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(action);
        buf.writeVarInt(entityId);
        buf.writeVarInt(param);
    }
}
