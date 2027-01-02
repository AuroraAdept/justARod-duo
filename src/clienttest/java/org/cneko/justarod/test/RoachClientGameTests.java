package org.cneko.justarod.test;

import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.client.roach.CockroachClientState;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.maggot.MaggotEntity;
import org.cneko.justarod.roach.ChestRoachController;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.roach.CockroachExpression;
import org.cneko.justarod.roach.RoachDialogue;
import org.cneko.justarod.roach.RoachInput;
import org.cneko.justarod.scale.CuteScaleController;
import org.cneko.justarod.sound.JRSounds;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Run on the reopened client world, away from the saved companions and their test fixtures. */
public final class RoachClientGameTests {
    private static final int X = 26;
    private static final int Y = 80;
    private static final BlockPos LEFT = new BlockPos(X - 1, Y, 0);
    private static final BlockPos RIGHT = LEFT.east();

    private record Sisters(int cookie, int ribbon) {}

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().get(0);
    }

    private static CockroachEntity roach(Level level, int id) {
        if (level.getEntity(id) instanceof CockroachEntity roach) return roach;
        throw new AssertionError("Missing roach " + id + " in " + level);
    }

    /** Bound failures at each input transition and report which action stopped propagating. */
    private static void await(ClientGameTestContext ctx, String action, Predicate<Minecraft> ready) {
        for (int tick = 0; tick < 100; tick += 2) {
            if (ctx.computeOnClient(ready::test)) return;
            ctx.waitTicks(2);
        }
        throw new AssertionError("Timed out waiting for " + action + ", screen " + ctx.computeOnClient(mc -> mc.screen));
    }

    public void runTest(ClientGameTestContext ctx) {
        boolean hidden = ctx.computeOnClient(mc -> mc.options.hideGui);
        CameraType camera = ctx.computeOnClient(mc -> mc.options.getCameraType());
        // Pause the previous save/reload fixture's followers before teleporting to the photo area.
        var followers = ctx.computeOnServer(server -> {
            var owner = player(server);
            var pets = server.overworld().getEntitiesOfClass(MaggotEntity.class, owner.getBoundingBox().inflate(24),
                    pet -> pet.isOwnedBy(owner) && !pet.isOrderedToSit());
            pets.forEach(pet -> pet.setOrderedToSit(true));
            return pets.stream().map(MaggotEntity::getId).toList();
        });
        try {
            ctx.runOnClient(mc -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui = true;
                mc.gui.getChat().clearMessages(false);
            });
            Sisters ids = prepare(ctx);
            checkDoubleChest(ctx, ids);
            checkPortraits(ctx, ids);
            ctx.runOnClient(mc -> mc.options.hideGui = false);
            checkLap(ctx, ids, true);
            checkLap(ctx, ids, false);
            checkFlight(ctx, ids);
            checkLock(ctx, ids);
            checkSkyDrop(ctx, ids);
            ctx.runOnServer(server -> {
                roach(server.overworld(), ids.cookie).discard();
                roach(server.overworld(), ids.ribbon).discard();
                var owner = player(server);
                owner.removeAllEffects();
                owner.getInventory().clearContent();
                owner.setGameMode(GameType.CREATIVE);
                owner.setDeltaMovement(Vec3.ZERO);
                owner.resetFallDistance();
                owner.connection.teleport(X, Y, -2, 0, 16);
            });
            await(ctx, "grounded player for reload", mc -> !mc.player.isPassenger() && mc.player.onGround()
                    && mc.player.position().distanceToSqr(X, Y, -2) < 0.01);
        } finally {
            ctx.runOnClient(mc -> {
                mc.options.keyJump.setDown(false);
                mc.options.keyShift.setDown(false);
                mc.options.keyUp.setDown(false);
                mc.options.setCameraType(camera);
                mc.options.hideGui = hidden;
            });
            ctx.runOnServer(server -> followers.forEach(id -> {
                if (server.overworld().getEntity(id) instanceof MaggotEntity pet) pet.setOrderedToSit(false);
            }));
        }
    }

    private static Sisters prepare(ClientGameTestContext ctx) {
        ctx.runOnServer(server -> {
            var level = server.overworld();
            var owner = player(server);
            owner.stopRiding();
            owner.setGameMode(GameType.CREATIVE);
            owner.getAbilities().flying = false;
            owner.onUpdateAbilities();
            owner.removeAllEffects();
            CuteScaleController.setCuteScaleImmediate(owner, 1);
            owner.getInventory().clearContent();
            level.setDayTime(4500);
            for (int x = -13; x < 13; ++x) {
                for (int z = -8; z <= 8; ++z) {
                    var floor = x >= -5 && x < 5 && Math.abs(z) <= 5 ? Blocks.BIRCH_PLANKS : Blocks.GRASS_BLOCK;
                    level.setBlockAndUpdate(new BlockPos(X + x, Y - 1, z), floor.defaultBlockState());
                }
                level.setBlockAndUpdate(new BlockPos(X + x, Y, 6), Blocks.CHERRY_LEAVES.defaultBlockState()
                        .setValue(LeavesBlock.PERSISTENT, true));
            }
            var chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
            level.setBlock(LEFT, chest.setValue(ChestBlock.TYPE, ChestType.LEFT), 2);
            level.setBlock(RIGHT, chest.setValue(ChestBlock.TYPE, ChestType.RIGHT), 2);
            owner.connection.teleport(X, Y, -1.95, 0, 23);
        });
        ctx.waitFor(mc -> mc.player != null && mc.level != null && mc.screen == null
                && Math.abs(mc.player.getX() - X) < 0.05 && Math.abs(CuteScaleController.physicalScale(mc.player) - 1) < 0.01
                && mc.level.getBlockState(LEFT).is(Blocks.CHEST) && mc.level.getBlockState(RIGHT).is(Blocks.CHEST));
        ctx.runOnClient(mc -> {
            for (Item item : new Item[]{JRItems.BLUE_WHITE_SLIPPER, JRItems.INSECTICIDE_SPRAY,
                    JRItems.AMBER_CHITIN_PLATE, JRBlocks.ROACH_GLUE_TRAP.asItem()}) {
                var model = mc.getItemRenderer().getModel(new ItemStack(item), mc.level, mc.player, 0);
                check(item != Items.AIR && model != mc.getModelManager().getMissingModel()
                        && model.getParticleIcon() != mc.getModelManager().getMissingModel().getParticleIcon(),
                        "Missing model or texture for " + item);
            }
        });
        Sisters ids = ctx.computeOnServer(server -> {
            var level = server.overworld();
            CockroachEntity cookie = ChestRoachController.hideInChest(level, LEFT, CockroachEntity.VARIANT_COOKIE, false, null);
            CockroachEntity ribbon = ChestRoachController.hideInChest(level, RIGHT, CockroachEntity.VARIANT_RIBBON, false, null);
            check(cookie != null && ribbon != null, "Double chest did not accept two residents");
            return new Sisters(cookie.getId(), ribbon.getId());
        });
        await(ctx, "both residents and chest lid overrides", mc ->
                mc.level.getEntity(ids.cookie) instanceof CockroachEntity c && c.isCookie() && c.isInChest()
                        && mc.level.getEntity(ids.ribbon) instanceof CockroachEntity r && r.isRibbon() && r.isInChest()
                        && CockroachClientState.getChestLidOpennessOverride(mc.level, LEFT, 1) > 0
                        && CockroachClientState.getChestLidOpennessOverride(mc.level, RIGHT, 1) > 0);
        return ids;
    }

    private static void equip(ClientGameTestContext ctx, Item item) {
        ctx.runOnServer(server -> {
            var owner = player(server);
            owner.setItemInHand(InteractionHand.MAIN_HAND, item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item));
            owner.containerMenu.broadcastChanges();
        });
        await(ctx, "main hand " + item, mc -> mc.player.getMainHandItem().getItem() == item);
    }

    private static void checkDoubleChest(ClientGameTestContext ctx, Sisters ids) {
        ctx.runOnClient(mc -> check(ChestRoachController.findRoachesInChest(mc.level, RIGHT).size() == 2
                && ChestRoachController.findRoachesInChest(mc.level, LEFT).size() == 2, "Only one chest half was visible"));
        ctx.waitTicks(8);
        ctx.takeScreenshot("roach-double-chest");
        equip(ctx, Items.COOKIE);
        ctx.runOnClient(mc -> {
            mc.player.setXRot(11);
            mc.options.keyShift.setDown(true);
        });
        ctx.waitTicks(5);
        // Click the opposite half. Both sides should serve Cookie first, leaving Ribbon undisturbed.
        for (int id : new int[]{ids.cookie, ids.ribbon}) {
            for (int feed = 1; feed <= 3; feed++) {
                int trust = Math.min(100, 20 + feed * 35);
                ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(RIGHT).add(0, 0, -0.4375), Direction.NORTH, RIGHT, false)));
                await(ctx, "chest treat " + id + " trust " + trust, mc -> mc.screen == null
                        && roach(mc.level, id).getTrust() == trust
                        && (trust < 100 ? roach(mc.level, id).isChestPeeking() : roach(mc.level, id).isOwnedBy(mc.player)));
                if (id == ids.cookie && feed == 1) {
                    await(ctx, "Cookie peeking through the left lid",
                            mc -> CockroachClientState.getChestLidOpennessOverride(mc.level, LEFT, 1) > 0.3f);
                    ctx.runOnClient(mc -> check(roach(mc.level, ids.ribbon).getTrust() == 20
                            && !roach(mc.level, ids.ribbon).isChestPeeking(), "Feeding disturbed the wrong sister"));
                    // Let the foreground hearts disappear while Cookie is still peeking.
                    ctx.waitTicks(21);
                    ctx.takeScreenshot("roach-cookie-peek");
                }
            }
        }
        ctx.runOnClient(mc -> mc.options.keyShift.setDown(false));
        equip(ctx, Items.AIR);
    }

    private static void place(CockroachEntity actor, double x, double z) {
        actor.setNoAi(true);
        actor.setOrderedToSit(false);
        actor.setInSittingPose(false);
        actor.clearExpressionOverride();
        actor.clearSpeech();
        actor.setJealousy(0);
        actor.moveTo(X + x, Y, z, 180, 0);
        actor.setYHeadRot(180);
        actor.setYBodyRot(180);
        actor.setDeltaMovement(Vec3.ZERO);
    }

    private static void checkPortraits(ClientGameTestContext ctx, Sisters ids) {
        // Listen on the client side of the integrated connection, even when OpenAL has no output device.
        Set<ResourceLocation> received = new HashSet<>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getLevel().isClientSide() && event.getSource() == SoundSource.VOICE && event.getSound() != null) {
                received.add(event.getSound().value().getLocation());
            }
        };
        ctx.runOnClient(mc -> MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false,
                PlayLevelSoundEvent.AtPosition.class, listener));
        try {
            stagePortraits(ctx, ids);
            await(ctx, "both tame voice packets", mc -> received.contains(JRSounds.ROACH_LINE_COOKIE_TAME.getLocation())
                    && received.contains(JRSounds.ROACH_LINE_RIBBON_TAME.getLocation()));
        } finally {
            ctx.runOnClient(mc -> MinecraftForge.EVENT_BUS.unregister(listener));
        }
    }

    private static void stagePortraits(ClientGameTestContext ctx, Sisters ids) {
        ctx.runOnServer(server -> {
            var level = server.overworld();
            var c = roach(level, ids.cookie);
            var r = roach(level, ids.ribbon);
            check(c.isOwnedBy(player(server)) && r.isOwnedBy(player(server)) && !c.isInChest() && !r.isInChest(),
                    "Taming did not release both sisters");
            level.removeBlock(LEFT, false);
            level.removeBlock(RIGHT, false);
            player(server).connection.teleport(X, Y, -3.65, 0, 4);
            place(c, 1.75, 0);
            place(r, -1.75, 0);
            c.setExpressionOverride(CockroachExpression.BLUSH, 120);
            r.setExpressionOverride(CockroachExpression.TEARY, 120);
            c.say(RoachDialogue.TAME_SUCCESS_COOKIE[0], 120);
            r.say(RoachDialogue.TAME_SUCCESS_RIBBON[0], 120);
        });
        await(ctx, "two simultaneous dialogue bubbles and face overrides", mc ->
                portraitReady(mc, ids.cookie, CockroachExpression.BLUSH, RoachDialogue.TAME_SUCCESS_COOKIE[0])
                        && portraitReady(mc, ids.ribbon, CockroachExpression.TEARY, RoachDialogue.TAME_SUCCESS_RIBBON[0]));
        ctx.waitTicks(14);
        ctx.takeScreenshot("roach-sisters-dialogue");
        ctx.runOnServer(server -> {
            player(server).connection.teleport(X, Y, -2.28, 0, 8);
            place(roach(server.overworld(), ids.cookie), 0.72, 0);
            place(roach(server.overworld(), ids.ribbon), -0.72, 0);
        });
        ctx.waitTicks(12);
        ctx.takeScreenshot("roach-sisters");
    }

    private static boolean portraitReady(Minecraft mc, int id, CockroachExpression expression, String line) {
        var actor = roach(mc.level, id);
        if (!actor.isSpeaking() || !line.equals(actor.getSpeechText()) || actor.resolveActiveExpression() != expression) {
            return false;
        }
        var texture = mc.getEntityRenderDispatcher().getRenderer(actor).getTextureLocation(actor);
        String prefix = actor.isCookie() ? "roach_cookie" : "roach_ribbon";
        check(texture.equals(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "textures/entity/" + prefix + expression.textureSuffix() + ".png"))
                && mc.getResourceManager().getResource(texture).isPresent(), "Wrong face texture " + texture);
        var voice = RoachDialogue.voiceFor(line);
        check(voice != null, "Missing voiced line " + line);
        var event = mc.getSoundManager().getSoundEvent(voice.getLocation());
        check(event != null && event.getWeight() > 0, "Missing sound for " + voice.getLocation());
        return true;
    }

    private static void interact(ClientGameTestContext ctx, int id, Item item) {
        equip(ctx, item);
        ctx.runOnClient(mc -> mc.gameMode.interact(mc.player, roach(mc.level, id), InteractionHand.MAIN_HAND));
    }

    private static void jump(ClientGameTestContext ctx, int ticks) {
        ctx.runOnClient(mc -> mc.options.keyJump.setDown(true));
        ctx.waitTicks(ticks);
        ctx.runOnClient(mc -> mc.options.keyJump.setDown(false));
    }

    private static void dismount(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> mc.options.keyShift.setDown(true));
        ctx.waitTicks(4);
        ctx.runOnClient(mc -> mc.options.keyShift.setDown(false));
        await(ctx, "Shift dismount", mc -> !mc.player.isPassenger());
        ctx.waitTicks(6);
        ctx.runOnServer(server -> check(!player(server).isPassenger(), "Client-only dismount"));
    }

    private static void thirdPerson(ClientGameTestContext ctx, float yaw, String screenshot) {
        var looking = ctx.computeOnClient(mc -> mc.player.getRotationVector());
        ctx.runOnClient(mc -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            mc.options.hideGui = true;
            mc.player.setXRot(-17);
            mc.player.setYRot(yaw);
        });
        ctx.waitTicks(5);
        ctx.takeScreenshot(screenshot);
        ctx.runOnClient(mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
            mc.player.setXRot(looking.x);
            mc.player.setYRot(looking.y);
        });
    }

    private static void checkLap(ClientGameTestContext ctx, Sisters ids, boolean cookie) {
        int id = cookie ? ids.cookie : ids.ribbon;
        ctx.runOnServer(server -> {
            player(server).setGameMode(GameType.SURVIVAL);
            player(server).connection.teleport(X, Y, -1.6, 0, 15);
            place(roach(server.overworld(), cookie ? ids.ribbon : ids.cookie), -5, -4);
            place(roach(server.overworld(), id), 0, 0);
        });
        ctx.waitTicks(6);
        interact(ctx, id, Items.WHITE_WOOL);
        await(ctx, "lap camera for " + id, mc -> mc.player.getVehicle() == roach(mc.level, id)
                && (cookie ? roach(mc.level, id).isRestingOnOwnerLap() && CockroachClientState.cookieLapFade(1) > 0.95f
                           : roach(mc.level, id).isLapPillowActive() && CockroachClientState.lapPillowFade(1) > 0.95f));
        ctx.runOnClient(mc -> {
            float pitch = mc.gameRenderer.getMainCamera().getXRot();
            check(cookie ? pitch > 15 : pitch < -15, "Lap view did not turn towards the sister, pitch " + pitch);
            check(mc.player.getMainHandItem().is(Items.WHITE_WOOL), "Lap interaction consumed wool");
            mc.getToasts().clear();
        });
        equip(ctx, Items.AIR);
        int affection = ctx.computeOnServer(server -> roach(server.overworld(), id).getAffection());
        jump(ctx, 4);
        await(ctx, "Space during lap for " + id, mc -> roach(mc.level, id).getAffection() >= affection + 4
                && (!cookie || roach(mc.level, id).getLapPetTicks() > 0));
        ctx.waitTicks(17);
        ctx.takeScreenshot(cookie ? "roach-cookie-lap" : "roach-ribbon-lap");
        thirdPerson(ctx, cookie ? -24 : 140, cookie ? "roach-cookie-lap-pose" : "roach-ribbon-lap-pose");
        dismount(ctx);
    }

    private static void checkFlight(ClientGameTestContext ctx, Sisters ids) {
        ctx.runOnServer(server -> {
            var ribbon = roach(server.overworld(), ids.ribbon);
            place(ribbon, 0, 0);
            player(server).connection.teleport(X, Y, -1.6, 0, 12);
        });
        ctx.waitTicks(5);
        interact(ctx, ids.ribbon, JRItems.AMBER_CHITIN_PLATE);
        await(ctx, "Ribbon carrying the player", mc -> roach(mc.level, ids.ribbon).isCarryingPlayer());
        ctx.runOnServer(server -> roach(server.overworld(), ids.ribbon).setNoAi(false));
        ctx.runOnClient(mc -> {
            mc.options.keyUp.setDown(true);
            mc.options.keyJump.setDown(true);
        });
        ctx.waitTicks(6);
        ctx.runOnClient(mc -> mc.options.keyUp.setDown(false));
        ctx.waitTicks(8);
        ctx.runOnClient(mc -> mc.options.keyJump.setDown(false));
        await(ctx, "powered ascent and gliding", mc -> roach(mc.level, ids.ribbon).getY() > Y + 1.5
                && roach(mc.level, ids.ribbon).getZ() > 1 && roach(mc.level, ids.ribbon).isCarryGliding());
        thirdPerson(ctx, 0, "roach-ribbon-glide");
        dismount(ctx);
    }

    private static void checkLock(ClientGameTestContext ctx, Sisters ids) {
        ctx.runOnServer(server -> {
            var owner = player(server);
            owner.removeAllEffects();
            owner.connection.teleport(X, Y, -2.35, 0, 10);
            owner.setDeltaMovement(Vec3.ZERO);
            owner.resetFallDistance();
            var ribbon = roach(server.overworld(), ids.ribbon);
            place(ribbon, 0, 0);
            place(roach(server.overworld(), ids.cookie), 3, -1);
            // Only prepare the relationship. A real left click must trigger the family reversal.
            ribbon.setAffection(100);
            ribbon.setJealousy(80);
        });
        equip(ctx, JRItems.BLUE_WHITE_SLIPPER);
        await(ctx, "family slipper interaction", mc -> roach(mc.level, ids.ribbon).isFamily()
                && mc.player.distanceToSqr(roach(mc.level, ids.ribbon)) < 6.25);
        ctx.runOnClient(mc -> mc.gameMode.attack(mc.player, roach(mc.level, ids.ribbon)));
        await(ctx, "lock HUD", mc -> CockroachClientState.isYandereLockActive()
                && roach(mc.level, ids.ribbon).isYandereLocking(mc.player)
                && roach(mc.level, ids.cookie).getYanderePincerTicks() > 0);
        equip(ctx, Items.AIR);
        ctx.waitTicks(12);
        ctx.takeScreenshot("roach-ribbon-lock");
        ctx.waitTicks(20);
        ctx.takeScreenshot("roach-ribbon-lock-steady");
        checkCameraObstruction(ctx);
        jump(ctx, 4);
        await(ctx, "first calming input", mc -> CockroachClientState.yandereLockCalms() == 1
                && roach(mc.level, ids.ribbon).getYandereLockCalms() == 1);
        ctx.waitTicks(16);
        ctx.takeScreenshot("roach-ribbon-lock-calming");
        thirdPerson(ctx, 75, "roach-sisters-lock-pose");
        jump(ctx, 4);
        await(ctx, "second calming input and release", mc -> !CockroachClientState.isYandereLockActive()
                && !roach(mc.level, ids.ribbon).isYandereLocking() && roach(mc.level, ids.ribbon).getJealousy() <= 20
                && roach(mc.level, ids.cookie).getYanderePincerTicks() == 0 && CockroachClientState.yandereMelt(1) > 0);
        ctx.runOnServer(server -> check(!roach(server.overworld(), ids.ribbon).isYandereLocking()
                && roach(server.overworld(), ids.ribbon).getJealousy() <= 20, "Lock remained active on server"));
        ctx.waitTicks(14);
        ctx.takeScreenshot("roach-ribbon-released");
    }

    private static void checkCameraObstruction(ClientGameTestContext ctx) {
        BlockPos wall = new BlockPos(X, Y + 1, -4);
        ctx.runOnServer(server -> {
            server.overworld().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            server.overworld().setBlockAndUpdate(wall.west(), Blocks.STONE.defaultBlockState());
        });
        await(ctx, "wall behind player", mc -> mc.level.getBlockState(wall).is(Blocks.STONE)
                && mc.level.getBlockState(wall.west()).is(Blocks.STONE));
        ctx.waitTicks(3);
        ctx.runOnClient(mc -> check(mc.gameRenderer.getMainCamera().getPosition().z > -3,
                "Wing lock camera clipped through a solid wall"));
        ctx.runOnServer(server -> {
            server.overworld().removeBlock(wall, false);
            server.overworld().removeBlock(wall.west(), false);
        });
    }

    private static void checkSkyDrop(ClientGameTestContext ctx, Sisters ids) {
        var serverTrace = new ConcurrentLinkedQueue<String>();
        var clientTrace = new ConcurrentLinkedQueue<String>();
        Consumer<TickEvent.PlayerTickEvent> listener = event -> {
            var p = event.player;
            if (event.phase != TickEvent.Phase.END || !(p.level().getEntity(ids.ribbon) instanceof CockroachEntity r)) return;
            if (r.isYandereSkyDropAscending() && r.getY() < Y + 20) return;
            var trace = event.side.isClient() ? clientTrace : serverTrace;
            if (trace.size() >= 20) trace.poll();
            trace.add(String.format(Locale.ROOT,
                    "%s t=%d player=(%.2f,%.2f,%.2f) vy=%.2f floor=%s fall=%.2f slow=%s hp=%.1f shift=%s input=%s " +
                    "vehicle=%d ribbon=%d (%.2f,%.2f,%.2f) vy=%.2f floor=%s phase=%d carry=%s rescue=%s aftermath=%s",
                    event.side, p.level().getGameTime(), p.getX(), p.getY(), p.getZ(), p.getDeltaMovement().y,
                    p.onGround(), p.fallDistance, p.hasEffect(MobEffects.SLOW_FALLING), p.getHealth(), p.isShiftKeyDown(),
                    event.side.isClient() ? Minecraft.getInstance().options.keyShift.isDown() : RoachInput.get(p).shift(),
                    p.getVehicle() == null ? -1 : p.getVehicle().getId(), r.getId(), r.getX(), r.getY(), r.getZ(),
                    r.getDeltaMovement().y, r.onGround(), r.getYandereSkyDropStage(), r.isCarryingPlayer(),
                    r.isRescueSprinting(), r.isRescueAftermath()));
        };
        ctx.runOnClient(mc -> MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false,
                TickEvent.PlayerTickEvent.class, listener));
        try {
            runSkyDrop(ctx, ids);
        } catch (RuntimeException | AssertionError failure) {
            var log = com.mojang.logging.LogUtils.getLogger();
            serverTrace.forEach(line -> log.error("Sky drop {}", line));
            clientTrace.forEach(line -> log.error("Sky drop {}", line));
            throw failure;
        } finally {
            ctx.runOnClient(mc -> MinecraftForge.EVENT_BUS.unregister(listener));
        }
    }

    private static void runSkyDrop(ClientGameTestContext ctx, Sisters ids) {
        equip(ctx, JRItems.INSECTICIDE_SPRAY);
        ctx.runOnServer(server -> {
            var owner = player(server);
            owner.removeAllEffects();
            owner.connection.teleport(X, Y, -2, 0, -25);
            owner.setDeltaMovement(Vec3.ZERO);
            place(roach(server.overworld(), ids.cookie), 5, 4);
            place(roach(server.overworld(), ids.ribbon), 0, 0);
        });
        ctx.waitTicks(5);
        float health = ctx.computeOnServer(server -> {
            var ribbon = roach(server.overworld(), ids.ribbon);
            ribbon.setNoAi(false);
            var owner = player(server);
            check(ribbon.startYandereSkyDrop(server.overworld(), owner), "Could not launch sky drop");
            return owner.getHealth();
        });
        await(ctx, "spiral ascent", mc -> mc.player.getVehicle() == roach(mc.level, ids.ribbon)
                && roach(mc.level, ids.ribbon).isYandereSkyDropAscending() && mc.player.getY() > Y + 2.5);
        ctx.runOnClient(mc -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            mc.player.setXRot(-32);
            mc.player.setYRot(16);
            mc.options.keyShift.setDown(true);
            KeyMapping.click(mc.options.keyUse.getKey());
        });
        ctx.waitTicks(2);
        ctx.runOnClient(mc -> {
            check(!mc.player.getCooldowns().isOnCooldown(JRItems.INSECTICIDE_SPRAY),
                    "Client did not suppress the use key during ascent");
            // Bypass the input hook to exercise server-side packet rejection separately.
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        });
        ctx.waitTicks(3);
        ctx.runOnServer(server -> {
            var owner = player(server);
            check(RoachInput.get(owner).shift() && owner.getVehicle() == roach(server.overworld(), ids.ribbon),
                    "Shift did not reach Ribbon or triggered vanilla dismount during ascent");
            check(owner.getMainHandItem().is(JRItems.INSECTICIDE_SPRAY) && !owner.getMainHandItem().isDamaged(),
                    "Item use was allowed during ascent");
        });
        ctx.takeScreenshot("roach-sky-ascent");
        ctx.runOnClient(mc -> mc.options.keyShift.setDown(false));
        // The first press above counts once. The other 15 edges should release us below the 34-block peak.
        for (int edge = 2; edge <= 16; ++edge) {
            ctx.waitTicks(2);
            ctx.runOnClient(mc -> {
                check(mc.player.getVehicle() == roach(mc.level, ids.ribbon)
                        && roach(mc.level, ids.ribbon).isYandereSkyDropAscending(), "Sky drop released before 16 presses");
                mc.options.keyShift.setDown(true);
            });
            ctx.waitTicks(2);
            ctx.runOnClient(mc -> mc.options.keyShift.setDown(false));
        }
        await(ctx, "early sky drop and released Shift", mc -> !mc.player.isPassenger()
                && !mc.options.keyShift.isDown() && !mc.player.isShiftKeyDown()
                && roach(mc.level, ids.ribbon).getYandereSkyDropStage() == CockroachEntity.SKY_DROP_DROPPED);
        ctx.waitTicks(2);
        ctx.runOnServer(server -> {
            var owner = player(server);
            var ribbon = roach(server.overworld(), ids.ribbon);
            double height = ribbon.getY() - Y;
            check(height > 6.5 && height < 33.5, "Struggles did not cause an early release, height " + height);
            check(!owner.isPassenger() && ribbon.getYandereSkyDropStage() == CockroachEntity.SKY_DROP_DROPPED
                    && !owner.isShiftKeyDown() && !RoachInput.get(owner).shift(), "Server retained Shift after sky drop");
        });
        ctx.takeScreenshot("roach-sky-fall");
        await(ctx, "midair catch", mc -> mc.player.getVehicle() == roach(mc.level, ids.ribbon)
                && !roach(mc.level, ids.ribbon).isYandereSkyDropping() && roach(mc.level, ids.ribbon).isCarryingPlayer());
        ctx.runOnServer(server -> {
            var owner = player(server);
            check(owner.getY() > Y + 1 && owner.getHealth() >= health && owner.getVehicle() == roach(server.overworld(), ids.ribbon),
                    "Ribbon did not catch the player safely above the platform");
        });
        ctx.waitTicks(5);
        ctx.takeScreenshot("roach-sky-catch");
        dismount(ctx);
        await(ctx, "apology after dismount", mc -> roach(mc.level, ids.ribbon).isRescueAftermath()
                && RoachDialogue.YANDERE_SKY_DROP_SORRY_RIBBON[0].equals(roach(mc.level, ids.ribbon).getSpeechText()));
        ctx.runOnClient(mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.player.setXRot(-80);
        });
        ctx.waitTicks(3);
        ctx.runOnClient(mc -> KeyMapping.click(mc.options.keyUse.getKey()));
        await(ctx, "normal item use after dismount", mc -> mc.player.getMainHandItem().getDamageValue() == 1);
        ctx.runOnServer(server -> check(player(server).getMainHandItem().getDamageValue() == 1,
                "Server continued blocking item use after the sky drop"));
    }
}
