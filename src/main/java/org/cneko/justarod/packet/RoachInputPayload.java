package org.cneko.justarod.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.cneko.justarod.roach.RoachInput;

/** The sender is supplied by Forge. The entity ID only identifies the interaction. */
public record RoachInputPayload(int entityId, RoachInput input) {
    public static RoachInputPayload read(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        int keys = buf.readUnsignedByte();
        return new RoachInputPayload(id, new RoachInput((keys & 1) != 0, (keys & 2) != 0,
                (keys & 4) != 0, (keys & 8) != 0, (keys & 16) != 0, (keys & 32) != 0, (keys & 64) != 0));
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeByte((input.forward() ? 1 : 0) | (input.backward() ? 2 : 0)
                | (input.left() ? 4 : 0) | (input.right() ? 8 : 0)
                | (input.jump() ? 16 : 0) | (input.shift() ? 32 : 0) | (input.sprint() ? 64 : 0));
    }

    public static void handle(ServerPlayer sender, RoachInputPayload packet) {
        RoachInput.receive(sender, packet.entityId, packet.input);
    }
}
