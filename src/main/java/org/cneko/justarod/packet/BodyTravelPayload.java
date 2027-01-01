package org.cneko.justarod.packet;

import net.minecraft.network.FriendlyByteBuf;
import java.util.UUID;

public record BodyTravelPayload(UUID target, int route) {
    public static final int EXIT = 4;

    public static BodyTravelPayload read(FriendlyByteBuf buf) {
        return new BodyTravelPayload(buf.readUUID(), buf.readVarInt());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(target);
        buf.writeVarInt(route);
    }
}
