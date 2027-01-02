package org.cneko.justarod.packet;

import net.minecraft.network.FriendlyByteBuf;

/** Server-to-client only. Never writes a joined server's settings to local disk. */
public record ModuleSettingsPayload(int modules, int cookware) {
    public static ModuleSettingsPayload read(FriendlyByteBuf buf) {
        return new ModuleSettingsPayload(buf.readUnsignedByte(), buf.readUnsignedByte());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeByte(modules);
        buf.writeByte(cookware);
    }
}
