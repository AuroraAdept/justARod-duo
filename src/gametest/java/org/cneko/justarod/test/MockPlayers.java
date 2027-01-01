package org.cneko.justarod.test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** 原版 1.20.1 的辅助玩家始终视为创造模式。这里需要真实的物品消耗和玩家列表查询。 */
public final class MockPlayers {
    private MockPlayers() {}

    public static ServerPlayer survivalPlayer(GameTestHelper h, double x, double z) {
        ServerPlayer p = serverPlayerInLevel(h);
        for (int dx = 0; dx <= 8; dx++) {
            for (int dz = 0; dz <= 8; dz++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(dx, 1, dz)), Blocks.STONE.defaultBlockState());
            }
        }
        Vec3 pos = h.absoluteVec(new Vec3(x, 2, z));
        p.teleportTo(pos.x, pos.y, pos.z);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    /** 按 PlayerList 的顺序重建玩家。新实例仅用于检查状态，不把重复 UUID 加入世界。 */
    public static ServerPlayer restoredCopy(ServerPlayer original, boolean alive) {
        var player = new ServerPlayer(original.server, original.serverLevel(), original.getGameProfile());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        new ServerGamePacketListenerImpl(original.server, connection, player);
        player.restoreFrom(original, alive);
        player.setId(original.getId());
        player.initInventoryMenu();
        return player;
    }

    private static ServerPlayer serverPlayerInLevel(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        var id = UUID.randomUUID();
        var profile = new GameProfile(id, "jr_" + id.toString().substring(0, 8));
        var player = new ServerPlayer(server, level, profile);
        var connection = new Connection(PacketFlow.SERVERBOUND);
        // Forge 初始化连接时会访问 Netty channel，测试不需要联网。
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player);
        return player;
    }
}
