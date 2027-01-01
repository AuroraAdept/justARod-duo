package org.cneko.justarod.packet;

import net.minecraft.network.FriendlyByteBuf;

public record XRayScanScreenPayload(int targetEntityId) {


    public static XRayScanScreenPayload read(FriendlyByteBuf buf) {
        return new XRayScanScreenPayload(buf.readVarInt());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(targetEntityId);
    }
}
