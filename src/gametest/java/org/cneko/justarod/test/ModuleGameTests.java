package org.cneko.justarod.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerRecipeBook;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.chunk.storage.IOWorker;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import org.cneko.justarod.JRNbtBridge;
import org.cneko.justarod.ascaris.AscarisHost;
import org.cneko.justarod.ascaris.AscarisHostController;
import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.maggot.MaggotCookingPotBlockEntity;
import org.cneko.justarod.maggot.MaggotEcologyController;
import org.cneko.justarod.maggot.MaggotIncubatorBlockEntity;
import org.cneko.justarod.maggot.MaggotSwarmJarItem;
import org.cneko.justarod.roach.ChestRoachController;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.roach.RoachFamilyController;
import org.cneko.justarod.roach.RoachGlueTrapBlock;
import org.cneko.justarod.scale.CuteScaleController;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Launch one real server per combination. Never mutate the running server's configuration in these tests. */
@GameTestHolder("justarod")
@PrefixGameTestTemplate(false)
public final class ModuleGameTests {
    private static final int MASK = Integer.getInteger("justarod.test.modules", -1);
    private static final boolean ASCARIS = (MASK & 1) != 0;
    private static final boolean MAGGOT = (MASK & 2) != 0;
    private static final boolean ROACH = (MASK & 4) != 0;
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    }

    @GameTest(template = "test_empty")
    public void startupMaskControlsCommandsAndDependentFeatures(GameTestHelper h) {
        h.assertTrue(MASK >= 0 && MASK <= 7 && JRConfig.moduleSettings() == MASK, "Unexpected startup mask " + MASK);
        h.assertTrue(JRConfig.ascarisEnabled() == ASCARIS && JRConfig.maggotEnabled() == MAGGOT
                && JRConfig.roachEnabled() == ROACH, "Module bits must operate independently");
        h.assertTrue(JRConfig.isInsideBodyEnabled() == ASCARIS && JRConfig.isAscarisYandereEnabled() == ASCARIS,
                "Ascaris subfeatures must follow the master switch");
        h.assertTrue(JRConfig.allowWildMaggots() == MAGGOT && JRConfig.allowLiveBowl() == MAGGOT
                && JRConfig.allowCookwareAccidents() == MAGGOT && !JRConfig.isMaggotCookingEnabled(),
                "Maggot features must respect both master switch and cooking default");
        h.assertTrue(JRConfig.allowWildRoaches() == ROACH, "Chest spawning must require the sisters");
        var root = h.getLevel().getServer().getCommands().getDispatcher().getRoot();
        var roach = root.getChild("roach");
        h.assertTrue((root.getChild("ascaris") != null) == ASCARIS && (root.getChild("maggot") != null) == MAGGOT
                && (roach != null) == ROACH, "Only commands of active modules should be registered");
        h.assertTrue((roach != null && roach.getChild("crossover") != null) == (ROACH && ASCARIS),
                "The crossover demonstration needs both modules");
        h.succeed();
    }

    @GameTest(template = "test_empty")
    public void creativeSearchAndRecipesKeepIndependentCandies(GameTestHelper h) {
        var level = h.getLevel();
        CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), false, level.registryAccess());
        checkItems(h, ASCARIS, true, "abdomen_scanner", "albendazole", "pagoda_candy", "ascaris_bell",
                "ascaris_egg_capsule", "body_infiltrator", "size_lock_candy");
        checkItems(h, ASCARIS, false, "ascaris_molt", "ascaris_cuticle", "ascaris_muscle", "ascaris_mucosa",
                "ascaris_mucosa_stairs", "ascaris_nerve_cord", "ascaris_excretory_membrane",
                "ascaris_intestinal_membrane", "ascaris_pseudocoelom_membrane", "ascaris_uterine_wall",
                "ascaris_egg_sac", "ascaris_ovary_tissue", "ascaris_chyme_block", "ascaris_microvilli", "ascaris_warm_cushion");
        checkItems(h, MAGGOT, true, "maggot_beauty_bow", "maggot_cooking_pot", "maggot_incubator", "maggot_swarm_jar");
        checkItems(h, MAGGOT, false, "maggot_egg", "maggot_nutrient_gel", "maggot_silk", "live_maggot_bowl", "maggot_onsen_pudding");
        checkItems(h, false, true, "maggot_feast_platter");
        checkItems(h, false, false, "maggot_simmer_soup", "maggot_skillet_roast", "maggot_live_sashimi");
        checkItems(h, ROACH, true, "blue_white_slipper", "insecticide_spray", "roach_glue_trap");
        checkItems(h, ROACH, false, "amber_chitin_plate");
        checkItems(h, true, true, "shrink_candy", "grow_candy", "reset_candy");
        h.assertTrue(!new ItemStack(JRItems.SIZE_LOCK_CANDY).isEdible(), "Players cannot eat the Ascaris growth lock");
        h.succeed();
    }

    private static void checkItems(GameTestHelper h, boolean visible, boolean craftable, String... names) {
        var recipes = h.getLevel().getServer().getRecipeManager();
        for (String name : names) {
            var id = ResourceLocation.fromNamespaceAndPath("justarod", name);
            h.assertTrue(ForgeRegistries.ITEMS.containsKey(id), "Removing a registry entry would damage existing saves: " + id);
            var stack = new ItemStack(ForgeRegistries.ITEMS.getValue(id));
            h.assertTrue(CreativeModeTabs.searchTab().contains(stack) == visible, "Wrong creative visibility for " + id);
            if (craftable) h.assertTrue(recipes.byKey(id).isPresent() == visible, "Wrong recipe availability for " + id);
        }
    }

    @GameTest(template = "test_empty")
    public void disabledRecipesKeepUnlockAndHighlightAcrossPlayerCopy(GameTestHelper h) {
        var manager = h.getLevel().getServer().getRecipeManager();
        var original = new ServerRecipeBook().toNbt();
        var ids = new ListTag();
        for (String name : List.of("pagoda_candy", "size_lock_candy", "maggot_incubator", "maggot_feast_platter",
                "roach_glue_trap", "reset_candy")) {
            ids.add(StringTag.valueOf("justarod:" + name));
        }
        original.put("recipes", ids.copy());
        original.put("toBeDisplayed", ids.copy());
        var input = original.copy();
        var book = new ServerRecipeBook();
        book.fromNbt(input, manager);
        h.assertTrue(original.equals(input), "Recipe loading must not mutate the player's NBT");
        var restored = new ServerRecipeBook();
        restored.copyOverData(book);
        var saved = restored.toNbt();
        for (Tag tag : ids) {
            var id = ResourceLocation.parse(tag.getAsString());
            boolean enabled = manager.byKey(id).isPresent();
            h.assertTrue(book.contains(id) == enabled && restored.contains(id) == enabled,
                    "A disabled recipe must stay out of the active recipe book: " + id);
            for (String field : List.of("recipes", "toBeDisplayed")) {
                h.assertTrue(Collections.frequency(saved.getList(field, Tag.TAG_STRING), tag) == 1,
                        "Player replacement lost or duplicated " + field + " for " + id);
            }
        }
        h.succeed();
    }

    @GameTest(template = "test_empty")
    public void oldBlockStacksAndSharedPlayerCandyCanCoexist(GameTestHelper h) {
        var player = MockPlayers.survivalPlayer(h, 4.5, 4.5);
        checkPlacement(h, player, JRBlocks.ASCARIS_CUTICLE, 2, ASCARIS);
        checkPlacement(h, player, JRBlocks.MAGGOT_INCUBATOR, 4, MAGGOT);
        checkPlacement(h, player, JRBlocks.ROACH_GLUE_TRAP, 6, ROACH);
        var shrink = new ItemStack(JRItems.SHRINK_CANDY, 2);
        player.setItemInHand(HAND, shrink);
        shrink.finishUsingItem(h.getLevel(), player);
        h.assertTrue(shrink.getCount() == 1 && Math.abs(CuteScaleController.getCuteScale(player) - 0.9f) < 0.001f,
                "Shared candy must work even with all three companion modules disabled");
        var reset = new ItemStack(JRItems.RESET_CANDY);
        player.setItemInHand(HAND, reset);
        reset.finishUsingItem(h.getLevel(), player);
        h.assertTrue(reset.isEmpty() && Math.abs(CuteScaleController.getCuteScale(player) - 1.0f) < 0.001f,
                "The player must always be able to restore normal size");
        h.succeed();
    }

    private static void checkPlacement(GameTestHelper h, ServerPlayer player, Block block, int x, boolean enabled) {
        var pos = h.absolutePos(new BlockPos(x, 1, 2));
        var stack = new ItemStack(block, 2);
        player.setItemInHand(HAND, stack);
        stack.useOn(new UseOnContext(player, HAND, hit(pos)));
        h.assertTrue(h.getLevel().getBlockState(pos.above()).is(block) == enabled
                        && stack.getCount() == (enabled ? 1 : 2),
                "Placement must respect the switch without deleting existing stacks: " + block);
    }

    @GameTest(template = "test_empty")
    public void freshEntityJoinsCannotBypassDisabledModules(GameTestHelper h) {
        checkSpawn(h, JREntities.ASCARIS, ASCARIS);
        checkSpawn(h, JREntities.ASCARIS_COELOMOCYTE, ASCARIS);
        checkSpawn(h, JREntities.MAGGOT, MAGGOT);
        checkSpawn(h, JREntities.COCKROACH, ROACH);
        checkSpawn(h, JREntities.THROWN_SLIPPER, ROACH);
        checkSpawn(h, EntityType.PIG, true);
        h.succeed();
    }

    private static void checkSpawn(GameTestHelper h, EntityType<?> type, boolean enabled) {
        var level = h.getLevel();
        Entity entity = type.create(level);
        h.assertTrue(entity != null, "Entity types must stay registered " + type);
        entity.setPos(h.absoluteVec(new Vec3(4.5, 2, 4.5)));
        try {
            boolean joined = level.addFreshEntity(entity);
            h.assertTrue(joined == enabled && (level.getEntity(entity.getUUID()) != null) == enabled,
                    "Unexpected join result for " + type);
        } finally {
            entity.discard();
        }
    }

    /** Separate region directory, never a directory from the user's world. */
    private static final class TestIO extends IOWorker {
        TestIO(Path path) { super(path, true, "justarod-module-test"); }
    }

    private record DiskCase(ChunkPos pos, CompoundTag resident, UUID other, boolean riding, boolean enabled) {}

    @GameTest(template = "test_empty")
    public void dormantResidentsSurviveRealRegionWritesAndReopening(GameTestHelper h) throws IOException {
        var level = h.getLevel();
        var path = Files.createTempDirectory("justarod-residents-");
        try {
            var cases = new ArrayList<DiskCase>();
            try (var io = new TestIO(path)) {
                seedChunks(h, io, cases, JREntities.ASCARIS, ASCARIS);
                seedChunks(h, io, cases, JREntities.MAGGOT, MAGGOT);
                seedChunks(h, io, cases, JREntities.COCKROACH, ROACH);
                io.synchronize(true).join();
            }

            // Reopen from disk twice. Each opening must also survive multiple autosaves.
            for (int round = 1; round <= 2; round++) {
                try (var store = new EntityStorage(level, path, level.getServer().getFixerUpper(), true, Runnable::run)) {
                    for (var test : cases) {
                        var chunk = store.loadEntities(test.pos).orTimeout(10, TimeUnit.SECONDS).join();
                        var live = chunk.getEntities().toList();
                        UUID id = test.resident.getUUID("UUID");
                        h.assertTrue(live.size() == (test.enabled ? 1 : 0) + (test.other == null ? 0 : 1)
                                && live.stream().anyMatch(e -> e.getUUID().equals(id)) == test.enabled,
                                "Wrong active view of entity chunk " + test.pos);
                        if (test.other != null) {
                            var other = live.stream().filter(e -> e.getUUID().equals(test.other)).findFirst().orElseThrow();
                            h.assertTrue(other.getPassengers().size() == (test.riding && test.enabled ? 1 : 0),
                                    "Disabled passengers must leave their vehicle available " + test.pos);
                            h.assertTrue(other.getPersistentData().getInt("Round") == round - 1, "Vanilla entity state was lost");
                            other.getPersistentData().putInt("Round", round);
                        }
                        store.storeEntities(chunk);
                        store.storeEntities(chunk);
                    }
                    store.flush(true);
                }
                try (var io = new TestIO(path)) {
                    for (var test : cases) {
                        var data = io.loadAsync(test.pos).join();
                        h.assertTrue(data.isPresent(), "Last dormant resident was erased " + test.pos);
                        var roots = data.orElseThrow().getList("Entities", Tag.TAG_COMPOUND);
                        h.assertTrue(roots.size() == (test.other != null && !test.riding ? 2 : 1),
                                "Missing or duplicate roots after save " + test.pos);
                        var pets = test.riding ? roots.getCompound(0).getList("Passengers", Tag.TAG_COMPOUND) : roots;
                        if (test.riding) h.assertTrue(pets.size() == 1, "Passenger must have exactly one saved seat");
                        var stored = pets.stream().map(CompoundTag.class::cast)
                                .filter(e -> e.getUUID("UUID").equals(test.resident.getUUID("UUID"))).findFirst();
                        h.assertTrue(stored.isPresent() && (test.enabled || test.resident.equals(stored.get())),
                                "Dormant entity lost its UUID, original NBT or passenger seat " + test.pos);
                    }
                }
            }
        } finally {
            try (var entries = Files.newDirectoryStream(path)) {
                for (Path file : entries) Files.delete(file);
            }
            Files.delete(path);
        }
        h.succeed();
    }

    private static void seedChunks(GameTestHelper h, TestIO io, List<DiskCase> cases, EntityType<?> type, boolean enabled) {
        // The resident is alone, next to an ordinary pig, then a boat passenger.
        for (int scene = 0; scene < 3; scene++) {
            var pos = new ChunkPos(cases.size() + 2, -3);
            var resident = diskEntity(h, type, pos);
            // An unknown field deliberately cannot survive a load/save by the live entity class.
            resident.putString("JustARodTest", "opaque-" + resident.getUUID("UUID"));
            var roots = new ListTag();
            var other = scene == 0 ? null : diskEntity(h, scene == 1 ? EntityType.PIG : EntityType.BOAT, pos);
            if (other != null) roots.add(other);
            if (scene == 2) {
                var riders = new ListTag();
                riders.add(resident.copy());
                other.put("Passengers", riders);
            } else {
                roots.add(resident.copy());
            }
            var root = NbtUtils.addCurrentDataVersion(new CompoundTag());
            root.putIntArray("Position", new int[]{pos.x, pos.z});
            root.put("Entities", roots);
            cases.add(new DiskCase(pos, resident, other == null ? null : other.getUUID("UUID"), scene == 2, enabled));
            io.store(pos, root).join();
        }
    }

    private static CompoundTag diskEntity(GameTestHelper h, EntityType<?> type, ChunkPos pos) {
        var entity = type.create(h.getLevel());
        entity.setPos(pos.getMiddleBlockX() + 0.5, 80, pos.getMiddleBlockZ() + 0.5);
        var tag = new CompoundTag();
        h.assertTrue(entity.save(tag), "Cannot serialize fixture " + type);
        return tag;
    }

    @GameTest(template = "test_empty")
    public void savedPlayerDataSurvivesDisabledInfectionTicksAndRespawn(GameTestHelper h) {
        var player = MockPlayers.survivalPlayer(h, 4.5, 4.5);
        var host = (AscarisHost) player;
        var old = player.saveWithoutId(new CompoundTag());
        var data = new CompoundTag();
        int progress = AscarisInfectionController.STAGE_3_TICKS + 371;
        var dose = new AscarisInfectionController.ExpulsionTask(AscarisInfectionController.DRUG_PAGODA, 3, 17, true);
        data.putInt("Ascaris", progress);
        data.put("Expulsion", dose.save());
        JRNbtBridge.store(data.copy(), old);
        var effects = new ListTag();
        effects.add(new MobEffectInstance(JREffects.ASCARIS_INFECTION_EFFECT, 213, 2).save(new CompoundTag()));
        effects.add(new MobEffectInstance(JREffects.ASCARIS_PROTECTION_EFFECT, 71_923).save(new CompoundTag()));
        effects.add(new MobEffectInstance(JREffects.WARM_BELLY_EFFECT, 391).save(new CompoundTag()));
        effects.add(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 711).save(new CompoundTag()));
        old.put("ActiveEffects", effects);
        player.load(old);
        h.assertTrue(host.getAscaris() == (ASCARIS ? progress : 0)
                && (ASCARIS ? dose.equals(host.getAscarisExpulsion()) : host.getAscarisExpulsion() == null),
                "Infection and the unfinished dose must resume together or both stay paused");
        h.assertTrue(player.hasEffect(JREffects.ASCARIS_INFECTION_EFFECT) == ASCARIS
                && player.hasEffect(JREffects.ASCARIS_PROTECTION_EFFECT) == ASCARIS
                && player.hasEffect(JREffects.WARM_BELLY_EFFECT) == (ASCARIS || MAGGOT)
                && player.hasEffect(MobEffects.MOVEMENT_SPEED), "Only disabled effects may be paused");
        if (!ASCARIS) {
            AscarisInfectionController.tickPlayer(player);
            AscarisInfectionController.cureCleanly(player);
            h.assertTrue(!player.addEffect(new MobEffectInstance(JREffects.ASCARIS_PROTECTION_EFFECT, 20)),
                    "Adding an effect directly cannot replace paused protection");
        }
        checkInfectionSave(h, player, data);
        if (!ASCARIS) {
            for (boolean alive : new boolean[]{true, false}) {
                checkInfectionSave(h, MockPlayers.restoredCopy(player, alive), data);
            }
        }
        h.succeed();
    }

    private static void checkInfectionSave(GameTestHelper h, ServerPlayer player, CompoundTag expected) {
        var saved = player.saveWithoutId(new CompoundTag());
        h.assertTrue(JRNbtBridge.read(saved).equals(expected), "Do not rewrite infection progress or dose during save");
        checkEffect(h, saved, JREffects.ASCARIS_INFECTION_EFFECT, 213, 2);
        checkEffect(h, saved, JREffects.ASCARIS_PROTECTION_EFFECT, 71_923, 0);
        if (!ASCARIS && !MAGGOT) checkEffect(h, saved, JREffects.WARM_BELLY_EFFECT, 391, 0);
    }

    private static void checkEffect(GameTestHelper h, CompoundTag save, MobEffect effect, int ticks, int amplifier) {
        int count = 0;
        for (Tag tag : save.getList("ActiveEffects", Tag.TAG_COMPOUND)) {
            var value = MobEffectInstance.load((CompoundTag) tag);
            if (value == null || value.getEffect() != effect) continue;
            h.assertTrue(value.getDuration() == ticks && value.getAmplifier() == amplifier, "Saved effect changed " + effect);
            count++;
        }
        h.assertTrue(count == 1, "Saved effect missing or duplicated " + effect);
    }

    @GameTest(template = "test_empty")
    public void infectionCureAndWarmBellyObserveTheirOwnSwitches(GameTestHelper h) {
        var player = MockPlayers.survivalPlayer(h, 4.5, 4.5);
        player.addEffect(new MobEffectInstance(JREffects.WARM_BELLY_EFFECT, 200));
        player.getFoodData().setFoodLevel(10);
        player.tickCount = 160;
        AscarisInfectionController.tickPlayer(player);
        h.assertTrue(player.getFoodData().getFoodLevel() == (ASCARIS || MAGGOT ? 11 : 10),
                "Warm Belly is shared, but it must never grant double food");
        var host = (AscarisHost) player;
        var capsule = new ItemStack(JRItems.ASCARIS_EGG_CAPSULE);
        capsule.finishUsingItem(h.getLevel(), player);
        h.assertTrue(capsule.isEmpty() == ASCARIS && host.getAscaris() == (ASCARIS ? 1 : 0),
                "A saved capsule may be consumed and cause infection only when enabled");
        AscarisInfectionController.setStageForCommand(player, 2);
        h.assertTrue(host.getAscaris() == (ASCARIS ? AscarisInfectionController.STAGE_2_TICKS : 0),
                "A forced stage change cannot bypass the master switch");
        var candy = new ItemStack(JRItems.PAGODA_CANDY, 2);
        player.setItemInHand(HAND, candy);
        JRItems.PAGODA_CANDY.use(h.getLevel(), player, HAND);
        h.assertTrue(candy.getCount() == (ASCARIS ? 1 : 2) && host.getAscaris() == 0 && host.getAscarisExpulsion() == null
                && player.hasEffect(JREffects.ASCARIS_PROTECTION_EFFECT) == ASCARIS,
                "Existing medicine must clear stage II only when enabled and leave no pending expulsion");
        h.succeed();
    }

    @GameTest(template = "test_empty")
    public void storedResidentAndCrossoverRequireBothModules(GameTestHelper h) {
        var player = MockPlayers.survivalPlayer(h, 4.5, 4.5);
        var resident = new CompoundTag();
        resident.putUUID("Owner", player.getUUID());
        resident.putString("BodyRegionUuid", UUID.randomUUID().toString());
        resident.putInt("Affection", 87);
        resident.putFloat("Health", 6.5f);
        var data = new CompoundTag();
        data.put("HostedAscaris", resident);
        var incoming = player.saveWithoutId(new CompoundTag());
        JRNbtBridge.store(data.copy(), incoming);
        player.load(incoming);
        h.assertTrue(AscarisHostController.hasHostedAscaris(player) == ASCARIS, "Dormant resident must be hidden");
        var level = h.getLevel();
        var chest = player.blockPosition().south(2);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        var cookie = ChestRoachController.hideInChest(level, chest, CockroachEntity.VARIANT_COOKIE, true, player);
        h.assertTrue((cookie != null) == ROACH && level.getBlockEntity(chest).getPersistentData()
                .getBoolean("justarod:roach_occupied") == ROACH, "A disabled summon must not mark a chest");
        if (cookie != null) {
            cookie.exitChest();
            cookie.setJealousy(0);
        }
        int expected = ASCARIS && ROACH ? 1 : 0;
        h.assertTrue(RoachFamilyController.tryAscarisCrossover(player, false) == expected,
                "A hosted companion can trigger the natural scene only if both modules are active");
        h.assertTrue(RoachFamilyController.tryAscarisCrossover(player, true) == expected,
                "Force may skip cooldown but not a disabled module");
        if (cookie != null) {
            h.assertTrue(cookie.getJealousy() == 40 * expected, "Disabled crossover must not affect jealousy");
            cookie.discard();
        }
        for (var copy : List.of(player, MockPlayers.restoredCopy(player, false))) {
            var saved = copy.saveWithoutId(new CompoundTag());
            h.assertTrue(JRNbtBridge.read(saved).equals(data), "Saving or respawning must preserve the complete resident");
        }
        h.succeed();
    }

    @GameTest(template = "test_empty")
    public void oldTrapAndToolsActOnlyWhenSistersAreEnabled(GameTestHelper h) {
        var player = MockPlayers.survivalPlayer(h, 4.5, 4.5);
        var level = h.getLevel();
        var pos = player.blockPosition().east(2);
        level.setBlockAndUpdate(pos, JRBlocks.ROACH_GLUE_TRAP.defaultBlockState());
        var sugar = new ItemStack(Items.SUGAR, 2);
        player.setItemInHand(HAND, sugar);
        level.getBlockState(pos).use(level, player, HAND, hit(pos));
        h.assertTrue(level.getBlockState(pos).getValue(RoachGlueTrapBlock.BAITED) == ROACH
                && sugar.getCount() == (ROACH ? 1 : 2), "An inactive glue trap cannot accept bait");
        for (var item : List.of(JRItems.INSECTICIDE_SPRAY, JRItems.BLUE_WHITE_SLIPPER)) {
            var stack = new ItemStack(item);
            player.setItemInHand(HAND, stack);
            item.use(level, player, HAND);
            h.assertTrue(player.getCooldowns().isOnCooldown(item) == ROACH
                    && (stack.isEmpty() || stack.isDamaged()) == ROACH, "Inactive tool changed durability or cooldown: " + item);
        }
        h.succeed();
    }

    @GameTest(template = "test_empty")
    public void wildAndManualMaggotHatchingRespectMasterSwitch(GameTestHelper h) {
        var player = MockPlayers.survivalPlayer(h, 4.5, 4.5);
        var level = h.getLevel();
        var meat = new ItemEntity(level, player.getX(), player.getY(), player.getZ(), new ItemStack(Items.ROTTEN_FLESH, 3));
        var wild = MaggotEcologyController.spawnWildFromRotten(level, meat);
        h.assertTrue((wild != null) == MAGGOT && meat.getItem().getCount() == (MAGGOT ? 1 : 3),
                "Only a successful, enabled wild spawn may consume rotten flesh");
        if (wild != null) wild.discard();
        player.setShiftKeyDown(true);
        player.setPose(Pose.CROUCHING);
        var egg = new ItemStack(JRItems.MAGGOT_EGG, 2);
        player.setItemInHand(HAND, egg);
        var context = new UseOnContext(player, HAND, hit(player.blockPosition().east(2).below()));
        JRItems.MAGGOT_EGG.useOn(context);
        h.assertTrue(egg.getCount() == (MAGGOT ? 1 : 2), "Only the enabled module may hatch an egg on the ground");
        h.succeed();
    }

    @GameTest(template = "test_empty")
    public void existingIncubatorAndPotKeepProgressAndContents(GameTestHelper h) {
        var player = MockPlayers.survivalPlayer(h, 4.5, 4.5);
        var level = h.getLevel();
        var pos = player.blockPosition().east(2);
        level.setBlockAndUpdate(pos, JRBlocks.MAGGOT_INCUBATOR.defaultBlockState());
        var incubator = (MaggotIncubatorBlockEntity) level.getBlockEntity(pos);
        var egg = new CompoundTag();
        egg.putBoolean("HasEgg", true);
        egg.putInt("Progress", MaggotIncubatorBlockEntity.MAX_PROGRESS - 1);
        egg.putBoolean("Contaminated", true);
        egg.putString("OwnerUuid", player.getUUID().toString());
        incubator.load(egg);
        var before = incubator.saveWithoutMetadata();
        MaggotIncubatorBlockEntity.serverTick(level, pos, level.getBlockState(pos), incubator);
        if (MAGGOT) {
            h.assertTrue(!incubator.hasEgg() && incubator.getProgress() == 0, "Active incubation must resume");
        } else {
            player.setItemInHand(HAND, new ItemStack(Items.SUGAR));
            level.getBlockState(pos).use(level, player, HAND, hit(pos));
            incubator.hatchNow(level);
            h.assertTrue(before.equals(incubator.saveWithoutMetadata()) && player.getItemInHand(HAND).is(Items.SUGAR),
                    "A paused incubator must preserve breeder, egg, contamination, progress and sugar");
        }

        var other = player.blockPosition().west(2);
        level.setBlockAndUpdate(other, JRBlocks.MAGGOT_COOKING_POT.defaultBlockState());
        var pot = (MaggotCookingPotBlockEntity) level.getBlockEntity(other);
        var dish = new CompoundTag();
        dish.putString("Seasonings", "milk,honey");
        dish.put("FinishedDish", new ItemStack(JRItems.MAGGOT_ONSEN_PUDDING).save(new CompoundTag()));
        pot.load(dish);
        var contents = pot.saveWithoutMetadata();
        MaggotCookingPotBlockEntity.serverTick(level, other, level.getBlockState(other), pot);
        player.setItemInHand(HAND, ItemStack.EMPTY);
        level.getBlockState(other).use(level, player, HAND, hit(other));
        h.assertTrue(pot.getFinishedDish().isEmpty() == MAGGOT && (MAGGOT || contents.equals(pot.saveWithoutMetadata())),
                "A saved pudding should be retrievable only after re-enabling the module");
        h.succeed();
    }

    @GameTest(template = "test_empty")
    public void existingBowlAndJarDoNotLoseSleepingPets(GameTestHelper h) {
        var player = MockPlayers.survivalPlayer(h, 4.5, 4.5);
        var level = h.getLevel();
        var pet = new CompoundTag();
        pet.putString("PetName", "Sugar");
        pet.putBoolean("Tamed", true);
        pet.putString("OwnerUuid", player.getUUID().toString());
        pet.putInt("Trust", 92);
        var jar = new ItemStack(JRItems.MAGGOT_SWARM_JAR);
        var pets = new ListTag();
        pets.add(pet.copy());
        var jarData = new CompoundTag();
        jarData.put("Maggots", pets);
        JRNbtBridge.setItemData(jar, jarData.copy());
        int released = MaggotSwarmJarItem.releaseFromJar(level, jar, player.getX(), player.getY(), player.getZ(), player, true);
        h.assertTrue(released == (MAGGOT ? 1 : 0) && MaggotSwarmJarItem.getCount(jar) == 1 - released
                && (MAGGOT || JRNbtBridge.itemData(jar).equals(jarData)), "Releasing a dormant jar must leave every tag intact");
        var bowl = new ItemStack(JRItems.LIVE_MAGGOT_BOWL);
        JRNbtBridge.setItemData(bowl, pet.copy());
        player.setItemInHand(HAND, bowl);
        JRItems.LIVE_MAGGOT_BOWL.useOn(new UseOnContext(player, HAND, hit(player.blockPosition().east(2).below())));
        h.assertTrue(bowl.isEmpty() == MAGGOT && (MAGGOT || JRNbtBridge.itemData(bowl).equals(pet)),
                "A disabled bowl must preserve the pet and owner without returning an empty bowl");
        h.succeed();
    }
}
