package org.cneko.justarod.test;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.searchtree.SearchRegistry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.client.JRKeyBindings;
import org.cneko.justarod.client.JustarodClient;
import org.cneko.justarod.client.gui.JRConfigScreen;
import org.cneko.justarod.client.maggot.MaggotClientState;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.packet.MaggotVisualEventPayload;
import org.cneko.justarod.packet.ModuleSettingsPayload;
import org.cneko.justarod.scale.CuteScaleController;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

final class ModuleClientGameTests {
    private static final List<Item> PLAYER_CANDIES = List.of(JRItems.SHRINK_CANDY, JRItems.GROW_CANDY, JRItems.RESET_CANDY);

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    /** Never install simulated multiplayer overrides while an integrated server shares the JVM. */
    static void checkTitleScreen(Minecraft mc) {
        check(mc.level == null && !mc.hasSingleplayerServer(), "Expected a disconnected client");
        check(JRConfig.moduleSettings() == 7, "The client fixture requires all three modules enabled");
        checkUnsavedChanges(mc);

        var tab = Objects.requireNonNull(BuiltInRegistries.CREATIVE_MODE_TAB.get(
                ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "item_group")));
        var params = new CreativeModeTab.ItemDisplayParameters(FeatureFlags.DEFAULT_FLAGS, false,
                RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        tab.buildContents(params);
        CreativeModeTabs.searchTab().buildContents(params);
        int local = JRConfig.cookwareSettings();
        checkContents(tab, 7, local);
        try {
            for (int mask = 0; mask < 8; ++mask) {
                // Include full cooking on a server, then disconnect from a server with all modules off.
                JustarodClient.receive(new ModuleSettingsPayload(mask, 7));
                checkContents(tab, mask, 7);
            }
            JustarodClient.receive(new ModuleSettingsPayload(2, 0));
            checkContents(tab, 2, 0);
            var eye = new MaggotVisualEventPayload(MaggotVisualEventPayload.EVENT_COMPOUND_EYE, -1, 2, 0);
            JustarodClient.receive(eye);
            check(MaggotClientState.activeEyeMode() == MaggotClientState.EYE_MODE_REAR, "Enabled eye mode was blocked");
            JustarodClient.receive(new ModuleSettingsPayload(0, 0));
            check(MaggotClientState.activeEyeMode() == MaggotClientState.EYE_MODE_OFF, "Old eye mode still active");
            JustarodClient.receive(eye);
            check(MaggotClientState.activeEyeMode() == MaggotClientState.EYE_MODE_OFF, "Disabled eye mode restarted");
            checkContents(tab, 0, 0);
        } finally {
            JustarodClient.clearServerSettings();
        }
        checkContents(tab, 7, local);
    }

    private static void checkUnsavedChanges(Minecraft mc) {
        var title = mc.screen;
        var screen = new JRConfigScreen(title);
        mc.setScreen(screen);
        screen.resize(mc, 320, 240);
        String prefix = "screen.justarod.config.";
        check(((Button) screen.children().get(0)).getMessage().getString().contains(
                Component.translatable(prefix + "group.modules").getString()), "Module group is not at the top");
        String on = Component.translatable(prefix + "button.true").getString();
        String off = Component.translatable(prefix + "button.false").getString();
        for (int i = 1; i <= 3; i++) {
            var button = (Button) screen.children().get(i);
            check(button.getMessage().getString().equals(on), "Default module switch " + i);
            int x = button.getX() + 3, y = button.getY() + 3;
            check(screen.mouseClicked(x, y, 0), "Unclickable module switch " + i);
            screen.mouseReleased(x, y, 0);
            check(button.getMessage().getString().equals(off), "Module button did not toggle " + i);
        }
        screen.resize(mc, 340, 250);
        for (int i = 1; i <= 3; i++) {
            check(((Button) screen.children().get(i)).getMessage().getString().equals(off),
                    "Resizing reverted the pending module selection");
        }
        check(JRConfig.moduleSettings() == 7, "Draft settings changed the running session");
        ((Button) screen.children().get(screen.children().size() - 2)).onPress();
        check(mc.screen == title, "Closing the settings did not return to the title screen");
        screen = new JRConfigScreen(title);
        mc.setScreen(screen);
        for (int i = 1; i <= 3; i++) {
            check(((Button) screen.children().get(i)).getMessage().getString().equals(on),
                    "Reopening the menu kept an unsaved module edit");
        }
        screen.onClose();
    }

    private static void checkContents(CreativeModeTab tab, int mask, int cookware) {
        check(JRConfig.moduleSettings() == mask && JRConfig.cookwareSettings() == cookware,
                "Server module or cookware settings not applied");
        for (var key : List.of(JRKeyBindings.STRUGGLE_KEY, JRKeyBindings.CRAWL_KEY, JRKeyBindings.BODY_EXIT_KEY,
                JRKeyBindings.CLING_KEY, JRKeyBindings.CANCEL_KEY)) {
            int bit = key == JRKeyBindings.CLING_KEY ? 2 : key == JRKeyBindings.CANCEL_KEY ? 3 : 1;
            check(key.getKeyConflictContext().conflicts(KeyConflictContext.IN_GAME) == ((mask & bit) != 0),
                    "Unexpected key binding " + key.getName() + " for module mask " + mask);
        }
        for (Item item : List.of(JRItems.SIZE_LOCK_CANDY, JRItems.MAGGOT_EGG,
                JRItems.AMBER_CHITIN_PLATE, JRItems.RESET_CANDY)) {
            int bit = item == JRItems.SIZE_LOCK_CANDY ? 1 : item == JRItems.MAGGOT_EGG ? 2
                    : item == JRItems.AMBER_CHITIN_PLATE ? 4 : 0;
            String text = Component.translatable("tooltip.justarod.module_paused").getString();
            boolean paused = new ItemStack(item).getTooltipLines(null, TooltipFlag.Default.NORMAL)
                    .stream().anyMatch(line -> line.getString().equals(text));
            check(paused == (bit != 0 && (mask & bit) == 0), "Wrong module tooltip for " + item);
        }
        Set<Item> expected = new HashSet<>(PLAYER_CANDIES);
        if ((mask & 1) != 0) {
            expected.addAll(List.of(JRItems.PAGODA_CANDY, JRItems.ALBENDAZOLE, JRItems.ASCARIS_BELL, JRItems.SIZE_LOCK_CANDY,
                    JRItems.ASCARIS_MOLT, JRItems.ASCARIS_EGG_CAPSULE, JRItems.ABDOMEN_SCANNER, JRItems.BODY_INFILTRATOR));
            for (var block : List.of(JRBlocks.ASCARIS_CUTICLE, JRBlocks.ASCARIS_MUSCLE, JRBlocks.ASCARIS_MUCOSA,
                    JRBlocks.ASCARIS_MUCOSA_STAIRS, JRBlocks.ASCARIS_NERVE_CORD, JRBlocks.ASCARIS_EXCRETORY_MEMBRANE,
                    JRBlocks.ASCARIS_INTESTINAL_MEMBRANE, JRBlocks.ASCARIS_PSEUDOCOELOM_MEMBRANE, JRBlocks.ASCARIS_UTERINE_WALL,
                    JRBlocks.ASCARIS_EGG_SAC, JRBlocks.ASCARIS_OVARY_TISSUE, JRBlocks.ASCARIS_CHYME_BLOCK,
                    JRBlocks.ASCARIS_MICROVILLI, JRBlocks.ASCARIS_WARM_CUSHION)) expected.add(block.asItem());
        }
        if ((mask & 2) != 0) {
            expected.addAll(List.of(JRItems.MAGGOT_EGG, JRItems.MAGGOT_NUTRIENT_GEL, JRItems.MAGGOT_SILK,
                    JRItems.MAGGOT_BEAUTY_BOW, JRItems.MAGGOT_SWARM_JAR, JRItems.MAGGOT_ONSEN_PUDDING,
                    JRBlocks.MAGGOT_INCUBATOR.asItem(), JRBlocks.MAGGOT_COOKING_POT.asItem()));
            if ((cookware & 1) != 0) expected.addAll(List.of(JRItems.MAGGOT_SIMMER_SOUP, JRItems.MAGGOT_SKILLET_ROAST,
                    JRItems.MAGGOT_LIVE_SASHIMI, JRBlocks.MAGGOT_FEAST_PLATTER.asItem()));
            if ((cookware & 2) != 0) expected.add(JRItems.LIVE_MAGGOT_BOWL);
        }
        if ((mask & 4) != 0) {
            expected.addAll(List.of(JRItems.INSECTICIDE_SPRAY, JRItems.AMBER_CHITIN_PLATE,
                    JRItems.BLUE_WHITE_SLIPPER, JRBlocks.ROACH_GLUE_TRAP.asItem()));
        }
        check(expected.contains(tab.getIconItem().getItem()), "Creative tab icon uses a disabled item");
        checkInventory("module tab", tab.getDisplayItems(), mask, expected);
        checkInventory("search tab", CreativeModeTabs.searchTab().getDisplayItems(), mask, expected);
        checkInventory("search index", Minecraft.getInstance().getSearchTree(SearchRegistry.CREATIVE_NAMES)
                .search(Justarod.MODID + ":"), mask, expected);
    }

    private static void checkInventory(String name, Collection<ItemStack> stacks, int mask, Set<Item> expected) {
        var actual = stacks.stream().map(ItemStack::getItem)
                .filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(Justarod.MODID))
                .collect(Collectors.toSet());
        if (!actual.equals(expected)) {
            var missing = new HashSet<>(expected);
            missing.removeAll(actual);
            actual.removeAll(expected);
            throw new AssertionError(name + " with mask " + mask + " is missing " + missing + " and leaked " + actual);
        }
    }

    static void checkCandy(ClientGameTestContext ctx) {
        int id = ctx.computeOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            player.setGameMode(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.getFoodData().setFoodLevel(20);
            var pet = server.overworld().getEntitiesOfClass(AscarisEntity.class, player.getBoundingBox().inflate(16),
                    a -> a.isOwnedBy(player)).stream().findFirst().orElseThrow();
            check(!pet.isSizeLocked(), "A new pet starts without a size lock");
            player.connection.teleport(pet.getX(), 80, pet.getZ() - 2.25, 0, 15);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.SIZE_LOCK_CANDY));
            return pet.getId();
        });
        await(ctx, "size lock candy", mc -> mc.gameMode.getPlayerMode() == GameType.SURVIVAL
                && mc.player.getMainHandItem().is(JRItems.SIZE_LOCK_CANDY) && mc.level.getEntity(id) instanceof AscarisEntity);
        ctx.runOnClient(mc -> {
            for (Item item : List.of(JRItems.SHRINK_CANDY, JRItems.GROW_CANDY, JRItems.RESET_CANDY, JRItems.SIZE_LOCK_CANDY)) {
                var model = mc.getItemRenderer().getModel(new ItemStack(item), mc.level, mc.player, 0);
                var missing = mc.getModelManager().getMissingModel();
                check(model != missing && model.getParticleIcon() != missing.getParticleIcon(), "Missing candy art " + item);
            }
            check(!mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND).consumesAction()
                    && !mc.player.isUsingItem(), "A player ate the companion-only candy");
            mc.gameMode.interact(mc.player, mc.level.getEntity(id), InteractionHand.MAIN_HAND);
        });
        await(ctx, "synchronized companion size lock", mc -> mc.player.getMainHandItem().isEmpty()
                && mc.level.getEntity(id) instanceof AscarisEntity pet && pet.isSizeLocked());
        float smaller = ctx.computeOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            var pet = (AscarisEntity) Objects.requireNonNull(server.overworld().getEntity(id));
            check(player.getMainHandItem().isEmpty() && pet.isSizeLocked(), "Server did not apply the companion size lock");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.SHRINK_CANDY));
            return pet.getVisualScale() - 0.1f;
        });
        await(ctx, "companion treat", mc -> mc.player.getMainHandItem().is(JRItems.SHRINK_CANDY));
        ctx.runOnClient(mc -> mc.gameMode.interact(mc.player, mc.level.getEntity(id), InteractionHand.MAIN_HAND));
        await(ctx, "manual resize with lock active", mc -> mc.player.getMainHandItem().isEmpty()
                && mc.level.getEntity(id) instanceof AscarisEntity pet && pet.isSizeLocked()
                && Math.abs(pet.getVisualScale() - smaller) < 0.001f);
        ctx.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            check(player.getMainHandItem().isEmpty() && server.overworld().getEntity(id) instanceof AscarisEntity pet
                    && pet.isSizeLocked() && Math.abs(pet.getVisualScale() - smaller) < 0.001f,
                    "Feeding should resize only the companion and retain her growth lock");
            checkSize(player, 1);
            player.connection.teleport(-4.5, 80, 3.5, 0, -45);
        });
        await(ctx, "survival in open space", mc -> mc.player.onGround()
                && mc.player.position().distanceToSqr(-4.5, 80, 3.5) < 0.01);
        eat(ctx, JRItems.GROW_CANDY, 1.1f);
        eat(ctx, JRItems.RESET_CANDY, 1);
        for (int tenths = 9; tenths >= 5; --tenths) eat(ctx, JRItems.SHRINK_CANDY, tenths / 10f);

        // End under a one-block ceiling. An unsafe return to normal must not consume the candy.
        var ceiling = ctx.computeOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            var roof = player.blockPosition().above();
            check(player.onGround() && player.level().isEmptyBlock(roof), "Expected a clear low-ceiling fixture");
            player.level().setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.RESET_CANDY));
            return roof;
        });
        await(ctx, "low ceiling", mc -> mc.player.getMainHandItem().is(JRItems.RESET_CANDY)
                && mc.level.getBlockState(ceiling).is(Blocks.STONE));
        ctx.runOnClient(mc -> check(!mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND).consumesAction()
                && !mc.player.isUsingItem(), "Reset started under a low ceiling"));
        ctx.waitTicks(4);
        ctx.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            check(player.getMainHandItem().is(JRItems.RESET_CANDY) && !player.isUsingItem(),
                    "Unsafe reset consumed the candy");
            checkSize(player, 0.5f);
        });
    }

    private static void eat(ClientGameTestContext ctx, Item item, float target) {
        ctx.runOnServer(server -> server.getPlayerList().getPlayers().get(0)
                .setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item)));
        await(ctx, "receiving " + item, mc -> mc.player.getMainHandItem().is(item));
        try {
            ctx.runOnClient(mc -> {
                mc.options.keyUse.setDown(true);
                check(mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND).consumesAction()
                        && mc.player.isUsingItem(), "Cannot eat " + item);
            });
            await(ctx, "finishing " + item, mc -> !mc.player.isUsingItem() && mc.player.getMainHandItem().isEmpty());
        } finally {
            ctx.runOnClient(mc -> mc.options.keyUse.setDown(false));
        }
        await(ctx, "applying " + item, mc -> Math.abs(CuteScaleController.physicalScale(mc.player) - target) < 0.001f
                && Math.abs(mc.player.getBbHeight() - 1.8f * target) < 0.01f);
        ctx.runOnClient(mc -> checkSize(mc.player, target));
        ctx.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            check(player.getMainHandItem().isEmpty(), "Server did not consume " + item);
            checkSize(player, target);
        });
    }

    private static void await(ClientGameTestContext ctx, String step, Predicate<Minecraft> ready) {
        for (int tick = 0; tick < 100; tick += 2) {
            if (ctx.computeOnClient(ready::test)) return;
            ctx.waitTicks(2);
        }
        throw new AssertionError("Timed out " + step + ", held item and scale " + ctx.computeOnClient(mc ->
                mc.player.getMainHandItem() + " " + CuteScaleController.physicalScale(mc.player)));
    }

    static void checkSize(Player player, float target) {
        check(Math.abs(CuteScaleController.getCuteScale(player) - target) < 0.001f
                && Math.abs(CuteScaleController.physicalScale(player) - target) < 0.001f
                && Math.abs(player.getBbHeight() - 1.8f * target) < 0.01f
                && Math.abs(player.getBbWidth() - 0.6f * target) < 0.01f
                && Math.abs(player.getEyeHeight() - 1.62f * target) < 0.01f,
                "Expected scale " + target + " on " + (player.level().isClientSide ? "client" : "server")
                        + ", got " + CuteScaleController.physicalScale(player) + " height " + player.getBbHeight()
                        + " width " + player.getBbWidth() + " eye " + player.getEyeHeight());
    }
}
