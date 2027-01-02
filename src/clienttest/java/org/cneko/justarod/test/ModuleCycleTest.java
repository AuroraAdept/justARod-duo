package org.cneko.justarod.test;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.body.BodyRegionData;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.maggot.MaggotEntity;
import org.cneko.justarod.maggot.MaggotIncubatorBlockEntity;
import org.cneko.justarod.roach.ChestRoachController;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.scale.CuteScaleController;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Objects;

/** Each stage is a new JVM with its own actual startup config. No production class references this fixture. */
final class ModuleCycleTest {
    private static final File STATE = new File("cycle-fixture.dat");
    private static final List<String> STAGES = List.of("seed", "off", "maggot", "restore", "exit", "verify");
    private static final int[] MASKS = {7, 0, 2, 7, 6, 7};
    private static final BlockPos CHEST = new BlockPos(4, 80, 4);
    private static final BlockPos INCUBATOR = new BlockPos(5, 80, 4);
    private static final String VEHICLES = "justarod:paused_vehicles";

    private static void check(boolean condition, String detail) {
        if (!condition) throw new AssertionError("Module cycle " + detail);
    }

    static String lastWorld(String stage) throws IOException {
        CompoundTag tag = NbtIo.readCompressed(STATE);
        String name = tag.getString("world");
        check(name.matches("justarod-test-[0-9a-f-]{36}") && STAGES.indexOf(stage) > 0
                && tag.getString("stage").equals(STAGES.get(STAGES.indexOf(stage) - 1)), "wrong stage or test world");
        return name;
    }

    static void run(ClientGameTestContext ctx, String name, String stage) throws IOException {
        check(JRConfig.moduleSettings() == MASKS[STAGES.indexOf(stage)], "wrong config for " + stage);
        CompoundTag saved = stage.equals("seed") ? new CompoundTag() : NbtIo.readCompressed(STATE);
        saved.putString("world", name);
        if (stage.equals("seed")) {
            ctx.runOnServer(server -> seed(server, saved));
            ctx.waitTicks(10);
            ctx.runOnServer(server -> check(player(server).getVehicle() instanceof CockroachEntity, "lost rider on setup"));
        } else {
            ctx.waitTicks(35);
            ctx.runOnServer(server -> verify(server, stage, saved));
            if (stage.equals("off")) {
                ctx.waitTicks(35);
                ctx.runOnServer(server -> {
                    check(incubator(server).getProgress() == saved.getInt("paused"), "incubator ticked while off");
                    server.saveEverything(false, true, true);
                    server.saveEverything(false, true, true);
                });
            }
            if (stage.equals("restore")) {
                ctx.runOnServer(server -> {
                    var p = player(server);
                    p.stopRiding();
                    var pet = (AscarisEntity) server.overworld().getEntity(saved.getUUID("host"));
                    p.connection.teleport(0.5, 80, 0.5, 0, 0);
                    check(BodyWorld.enterAscaris(p, pet, BodyWorld.MOUTH, false), "enter saved host");
                    saved.putLong("region", BodyRegionData.get(server).currentRegion(pet.getBodyRegionOwnerUuid()));
                    saved.putUUID("regionOwner", pet.getBodyRegionOwnerUuid());
                });
                ctx.waitFor(mc -> mc.level != null && BodyWorld.DIMENSION.equals(mc.level.dimension()));
                ctx.waitTicks(10);
            }
        }
        saved.putString("stage", stage);
        NbtIo.writeCompressed(saved, STATE);
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().get(0);
    }

    private static MaggotIncubatorBlockEntity incubator(MinecraftServer server) {
        return (MaggotIncubatorBlockEntity) Objects.requireNonNull(server.overworld().getBlockEntity(INCUBATOR));
    }

    private static void seed(MinecraftServer server, CompoundTag saved) {
        ServerPlayer p = player(server);
        var level = server.overworld();
        for (BlockPos pos : BlockPos.betweenClosed(-8, 79, -8, 9, 79, 9)) {
            level.setBlockAndUpdate(pos, Blocks.CHERRY_PLANKS.defaultBlockState());
        }
        p.connection.teleport(0.5, 80, 0.5, 0, 0);
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        var host = Objects.requireNonNull(JREntities.ASCARIS.create(level));
        host.setPos(0.5, 80, 2.5);
        host.tame(p);
        host.setNoAi(true);
        host.setVisualScale(0.88f);
        check(level.addFreshEntity(host), "host placement");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.SIZE_LOCK_CANDY));
        p.interactOn(host, InteractionHand.MAIN_HAND);
        check(host.isSizeLocked(), "lock initial companion");
        saved.putUUID("host", host.getUUID());
        var maggot = Objects.requireNonNull(JREntities.MAGGOT.create(level));
        maggot.setPos(-3.5, 80, 0.5);
        maggot.setNoAi(true);
        maggot.tame(p);
        maggot.setCustomName(Component.literal("Saved pet"));
        maggot.getBackpack().setItem(3, new ItemStack(Items.DIAMOND, 7));
        check(level.addFreshEntity(maggot), "maggot placement");
        saved.putUUID("pet", maggot.getUUID());
        level.setBlockAndUpdate(INCUBATOR, JRBlocks.MAGGOT_INCUBATOR.defaultBlockState());
        check(incubator(server).insertEgg(p) && incubator(server).boostIncubation(25, p), "incubator setup");
        level.setBlockAndUpdate(CHEST, Blocks.CHEST.defaultBlockState());
        var cookie = ChestRoachController.hideInChest(level, CHEST, CockroachEntity.VARIANT_COOKIE, true, p);
        saved.putUUID("chest", Objects.requireNonNull(cookie).getUUID());
        var ribbon = Objects.requireNonNull(JREntities.COCKROACH.create(level));
        ribbon.configureAsRibbon();
        ribbon.setPos(1.5, 80, 0.5);
        ribbon.tame(p);
        ribbon.setTrust(100);
        ribbon.setOrderedToSit(true);
        check(level.addFreshEntity(ribbon), "ribbon placement");
        saved.putUUID("rider", ribbon.getUUID());
        p.getInventory().setItem(3, new ItemStack(JRItems.SIZE_LOCK_CANDY, 5));
        p.getInventory().setItem(4, new ItemStack(JRItems.MAGGOT_EGG, 6));
        p.getInventory().setItem(5, new ItemStack(JRItems.AMBER_CHITIN_PLATE, 7));
        p.addEffect(new MobEffectInstance(JREffects.ASCARIS_PROTECTION_EFFECT, 72000, 0, false, false, true));
        CuteScaleController.setCuteScaleImmediate(p, 0.6);
        check(ribbon.startLapPillow(p), "rider setup");
    }

    private static void verify(MinecraftServer server, String stage, CompoundTag saved) {
        ServerPlayer p = player(server);
        var level = server.overworld();
        check(p.serverLevel() == level && !p.isSpectator() && !p.isInWall() && p.isAlive(), "unsafe login " + stage);
        check(Math.abs(CuteScaleController.physicalScale(p) - 0.6) < 0.001, "player size " + stage);
        var bag = p.getInventory();
        check(bag.getItem(3).is(JRItems.SIZE_LOCK_CANDY) && bag.getItem(3).getCount() == 5
                && bag.getItem(4).is(JRItems.MAGGOT_EGG) && bag.getItem(4).getCount() == 6
                && bag.getItem(5).is(JRItems.AMBER_CHITIN_PLATE) && bag.getItem(5).getCount() == 7, "inventory " + stage);
        var maggot = (MaggotEntity) level.getEntity(saved.getUUID("pet"));
        var host = (AscarisEntity) level.getEntity(saved.getUUID("host"));
        var cookie = (CockroachEntity) level.getEntity(saved.getUUID("chest"));
        var ribbon = (CockroachEntity) level.getEntity(saved.getUUID("rider"));
        check((maggot != null) == JRConfig.maggotEnabled(), "maggot availability " + stage);
        check((host != null) == JRConfig.ascarisEnabled(), "host availability " + stage);
        check((cookie != null) == JRConfig.roachEnabled(), "chest availability " + stage);
        check((ribbon != null) == JRConfig.roachEnabled(), "rider availability " + stage);
        check(p.hasEffect(JREffects.ASCARIS_PROTECTION_EFFECT) == JRConfig.ascarisEnabled(), "protection " + stage);
        if (host != null) check(host.isOwnedBy(p) && host.isSizeLocked()
                && Math.abs(host.getVisualScale() - 0.88) < 0.001, "size lock " + stage);
        if (maggot != null) check(maggot.isOwnedBy(p) && maggot.countBackpackItem(Items.DIAMOND) == 7
                && maggot.getName().getString().equals("Saved pet"), "pet backpack " + stage);
        if (cookie != null) check(cookie.isOwnedBy(p) && cookie.isCookie()
                && CHEST.equals(cookie.getChestPos()), "chest resident " + stage);
        if (ribbon != null) check(ribbon.isOwnedBy(p) && ribbon.isRibbon(), "rider " + stage);
        boolean pausedVehicle = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).contains(VEHICLES);
        check(pausedVehicle == !JRConfig.roachEnabled(), "vehicle queue " + stage);
        check(Objects.requireNonNull(level.getBlockEntity(CHEST)).getPersistentData().getBoolean("justarod:roach_occupied"),
                "lost chest marker");
        if (stage.equals("off")) {
            check(!p.isPassenger() && incubator(server).hasEgg() && incubator(server).getProgress() >= 25, "paused state");
            saved.putInt("paused", incubator(server).getProgress());
        }
        if (stage.equals("maggot")) check(incubator(server).getProgress() > saved.getInt("paused"), "resume incubator");
        if (stage.equals("exit") || stage.equals("verify")) {
            var data = BodyRegionData.get(server);
            check(data.visit(p.getUUID()) == null && !p.hasEffect(JREffects.WARM_BELLY_EFFECT), "disabled body visit");
            check(Long.valueOf(saved.getLong("region")).equals(data.currentRegion(saved.getUUID("regionOwner")))
                    && data.isInitialized(saved.getLong("region")), "lost body region");
        }
    }
}
