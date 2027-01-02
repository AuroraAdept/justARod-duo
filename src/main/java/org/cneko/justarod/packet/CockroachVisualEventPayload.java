package org.cneko.justarod.packet;

import net.minecraft.network.FriendlyByteBuf;

public record CockroachVisualEventPayload(int eventType, int entityId, int x, int y, int z, int param) {
    public static final int EVENT_WING_JUMPSCARE = 0;
    public static final int EVENT_CHEST_BURST = 1;
    public static final int EVENT_CHEST_SHIVER = 2;
    public static final int EVENT_YANDERE_PULSE = 3;
    public static final int EVENT_YANDERE_MELT = 4;

    public static CockroachVisualEventPayload read(FriendlyByteBuf buf) {
        return new CockroachVisualEventPayload(buf.readVarInt(), buf.readVarInt(),
                buf.readInt(), buf.readInt(), buf.readInt(), buf.readVarInt());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(eventType);
        buf.writeVarInt(entityId);
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        buf.writeVarInt(param);
    }
}
