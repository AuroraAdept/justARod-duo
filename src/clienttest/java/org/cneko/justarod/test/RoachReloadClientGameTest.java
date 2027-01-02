package org.cneko.justarod.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.cneko.justarod.roach.ChestRoachController;
import org.cneko.justarod.roach.CockroachEntity;

import java.util.UUID;

/** Check real world SavedData and the player's RootVehicle across two integrated server restarts. */
final class RoachReloadClientGameTest {
    private static final BlockPos FIRST = new BlockPos(25, 80, 1);
    private static final BlockPos VISITED = new BlockPos(23, 80, 1);
    private static final BlockPos SPARE = new BlockPos(29, 80, 1);
    private record Pair(UUID cookie, UUID ribbon) {}

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    void runTest(ClientGameTestContext context, String name) {
        context.runOnServer(server -> {
            var level = server.overworld();
            for (BlockPos p : BlockPos.betweenClosed(21, 79, -5, 31, 84, 3)) {
                boolean wall = p.getY() == 79 || p.getY() == 84 || p.getX() == 21 || p.getX() == 31
                        || p.getZ() == -5 || p.getZ() == 3;
                level.setBlockAndUpdate(p, (wall ? Blocks.STONE : Blocks.AIR).defaultBlockState());
            }
        });
        context.waitTicks(12);
        var ids = context.computeOnServer(server -> {
            var level = server.overworld();
            var player = server.getPlayerList().getPlayers().get(0);
            var state = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
            level.setBlock(FIRST, state.setValue(ChestBlock.TYPE, ChestType.LEFT), 2);
            level.setBlock(FIRST.east(), state.setValue(ChestBlock.TYPE, ChestType.RIGHT), 2);
            check(ChestRoachController.tryNaturalSpawnNear(level, player, true, 5), "No natural double chest in dark room");
            var pair = ChestRoachController.findRoachesInChest(level, FIRST);
            var cookie = pair.stream().filter(CockroachEntity::isCookie).findFirst().orElseThrow();
            var ribbon = pair.stream().filter(CockroachEntity::isRibbon).findFirst().orElseThrow();
            for (var sister : pair) {
                sister.exitChest();
                sister.tame(player);
                sister.setTrust(100);
                sister.setOrderedToSit(true);
                sister.setPos(sister.isCookie() ? 24 : 26, 80, -2);
            }
            check(ribbon.startLapPillow(player), "Could not start Ribbon's lap scene");
            level.setBlockAndUpdate(VISITED, Blocks.CHEST.defaultBlockState());
            ChestRoachController.hideInChest(level, VISITED, CockroachEntity.VARIANT_COOKIE, false, null).discard();
            level.setBlockAndUpdate(SPARE, Blocks.CHEST.defaultBlockState());
            return new Pair(cookie.getUUID(), ribbon.getUUID());
        });
        context.waitTicks(8);
        var next = context.reopen(name);
        checkPassenger(next, ids.ribbon, true);
        next.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            var level = server.overworld();
            player.stopRiding();
            var cookie = (CockroachEntity) level.getEntity(ids.cookie);
            check(cookie != null && cookie.isOwnedBy(player) && cookie.startOwnerLapPillow(player),
                    "Cookie lost her owner or cannot start her lap scene after reload");
        });
        next.waitTicks(8);
        var last = next.reopen(name);
        checkPassenger(last, ids.cookie, false);
        last.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            ServerLevel level = server.overworld();
            player.stopRiding();
            level.getEntity(ids.ribbon).discard();
            check(ChestRoachController.tryNaturalSpawnNear(level, player, true, 6), "Death did not free a saved home slot");
            var replacements = ChestRoachController.findRoachesInChest(level, SPARE);
            check(replacements.size() == 1 && replacements.get(0).isRibbon(), "Missing Ribbon was not replaced exactly once");
            level.removeBlock(VISITED, false);
            level.setBlockAndUpdate(VISITED, Blocks.CHEST.defaultBlockState());
            check(!ChestRoachController.isChestOccupiedOrClaimed(level, VISITED, level.getBlockState(VISITED)),
                    "Replacing a chest should not inherit the removed chest's visitor marker");
        });
    }

    private void checkPassenger(ClientGameTestContext ctx, UUID id, boolean ribbon) {
        ctx.waitTicks(12);
        ctx.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            var level = server.overworld();
            check(player.getVehicle() instanceof CockroachEntity ride && id.equals(ride.getUUID())
                    && ride.isOwnedBy(player) && !ride.isFlying() && !ride.isCarryingPlayer()
                    && (ribbon ? ride.isLapPillowActive() : ride.isRestingOnOwnerLap()),
                    "Lost lap state on server after reload, ribbon=" + ribbon + " ride=" + player.getVehicle());
            check(ChestRoachController.isChestOccupiedOrClaimed(level, VISITED, level.getBlockState(VISITED)),
                    "An empty former chest forgot its visitor on restart");
            check(!ChestRoachController.tryNaturalSpawnNear(level, player, true, 6)
                    && ChestRoachController.findRoachesInChest(level, SPARE).isEmpty(),
                    "Changing worlds or unloading a passenger lost the resident count");
        });
        ctx.runOnClient(mc -> check(mc.player.getVehicle() instanceof CockroachEntity ride
                && id.equals(ride.getUUID()) && (ribbon ? ride.isLapPillowActive() : ride.isRestingOnOwnerLap()),
                "Client lost lap state after reload, ribbon=" + ribbon));
    }
}
