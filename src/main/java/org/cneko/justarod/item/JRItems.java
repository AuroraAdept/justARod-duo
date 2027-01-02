package org.cneko.justarod.item;

import net.minecraft.network.chat.Component;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.item.medical.AbdomenScannerItem;
import org.cneko.justarod.item.medical.AscarisBellItem;
import org.cneko.justarod.item.medical.AscarisMoltItem;
import org.cneko.justarod.item.medical.DewormerItem;
import org.cneko.justarod.item.medical.SizeLockCandyItem;
import org.cneko.justarod.maggot.*;
import org.cneko.justarod.roach.BlueWhiteSlipperItem;
import org.cneko.justarod.roach.InsecticideSprayItem;

public final class JRItems {
    public static final SizeLockCandyItem SIZE_LOCK_CANDY = new SizeLockCandyItem(JRIds.itemProps("size_lock_candy").stacksTo(16));
    public static final ScaleCandyItem SHRINK_CANDY = new ScaleCandyItem(JRIds.itemProps("shrink_candy").stacksTo(16), -1);
    public static final ScaleCandyItem GROW_CANDY = new ScaleCandyItem(JRIds.itemProps("grow_candy").stacksTo(16), 1);
    public static final ScaleCandyItem RESET_CANDY = new ScaleCandyItem(JRIds.itemProps("reset_candy").stacksTo(16), 0);
    public static final Item ABDOMEN_SCANNER = new AbdomenScannerItem(JRIds.itemProps("abdomen_scanner").stacksTo(1));
    public static final Item BODY_INFILTRATOR = new Item(JRIds.itemProps("body_infiltrator").stacksTo(1)) {
        @Override
        public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level, java.util.List<Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
            tooltip.add(Component.translatable("item.justarod.body_infiltrator.hint").withStyle(net.minecraft.ChatFormatting.GRAY));
            super.appendHoverText(stack, level, tooltip, flag);
        }
    };
    public static final Item PAGODA_CANDY = new DewormerItem(JRIds.itemProps("pagoda_candy").stacksTo(32), AscarisInfectionController.DRUG_PAGODA);
    public static final Item ALBENDAZOLE = new DewormerItem(JRIds.itemProps("albendazole").stacksTo(32), AscarisInfectionController.DRUG_ALBENDAZOLE);
    public static final Item ASCARIS_EGG_CAPSULE = new Item(JRIds.itemProps("ascaris_egg_capsule").stacksTo(16)
        .food(new FoodProperties.Builder().nutrition(1).saturationMod(0.1f).alwaysEat().build())) {
        @Override
        public int getUseDuration(ItemStack stack) { return 24; }
    };
    public static final Item ASCARIS_MOLT = new AscarisMoltItem(JRIds.itemProps("ascaris_molt"));
    public static final Item ASCARIS_BELL = new AscarisBellItem(JRIds.itemProps("ascaris_bell").stacksTo(1));
    public static final Item MAGGOT_EGG = new MaggotEggItem(JRIds.itemProps("maggot_egg").stacksTo(16));
    public static final Item MAGGOT_NUTRIENT_GEL = new MaggotNutrientGelItem(JRIds.itemProps("maggot_nutrient_gel").stacksTo(32)
        .food(new FoodProperties.Builder().nutrition(6).saturationMod(0.8f).alwaysEat().build()));
    public static final Item MAGGOT_SILK = new Item(JRIds.itemProps("maggot_silk").stacksTo(64));
    public static final Item MAGGOT_BEAUTY_BOW = new Item(JRIds.itemProps("maggot_beauty_bow").stacksTo(16));
    // ===== 活体蛆娘田园烹饪 & 农夫乐事软联动料理 =====
    public static final Item LIVE_MAGGOT_BOWL = new LiveMaggotBowlItem(JRIds.itemProps("live_maggot_bowl").stacksTo(1));
    public static final Item MAGGOT_SWARM_JAR = new MaggotSwarmJarItem(JRIds.itemProps("maggot_swarm_jar").stacksTo(1));
    public static final Item MAGGOT_SIMMER_SOUP = new MaggotDishItem(
        JRIds.itemProps("maggot_simmer_soup").stacksTo(16)
            .food(new FoodProperties.Builder().nutrition(10).saturationMod(0.9f).alwaysEat().build()),
        MaggotDishItem.METHOD_SIMMER,
        true
    );
    public static final Item MAGGOT_SKILLET_ROAST = new MaggotDishItem(
        JRIds.itemProps("maggot_skillet_roast").stacksTo(16)
            .food(new FoodProperties.Builder().nutrition(11).saturationMod(0.95f).alwaysEat().build()),
        MaggotDishItem.METHOD_SKILLET,
        false
    );
    public static final Item MAGGOT_LIVE_SASHIMI = new MaggotDishItem(
        JRIds.itemProps("maggot_live_sashimi").stacksTo(16)
            .food(new FoodProperties.Builder().nutrition(8).saturationMod(0.85f).alwaysEat().build()),
        MaggotDishItem.METHOD_SASHIMI,
        true
    );
    public static final Item MAGGOT_ONSEN_PUDDING = new MaggotDishItem(
        JRIds.itemProps("maggot_onsen_pudding").stacksTo(16)
            .food(new FoodProperties.Builder().nutrition(12).saturationMod(1.1f).alwaysEat().build()),
        MaggotDishItem.METHOD_ONSEN,
        true
    );

    public static final BlueWhiteSlipperItem BLUE_WHITE_SLIPPER = new BlueWhiteSlipperItem(JRIds.itemProps("blue_white_slipper").stacksTo(1).durability(64));
    public static final InsecticideSprayItem INSECTICIDE_SPRAY = new InsecticideSprayItem(JRIds.itemProps("insecticide_spray").stacksTo(1).durability(24));
    public static final Item AMBER_CHITIN_PLATE = new Item(JRIds.itemProps("amber_chitin_plate").stacksTo(64));

    public static void registerAll(RegisterEvent.RegisterHelper<Item> helper) {
        helper.register("abdomen_scanner", ABDOMEN_SCANNER);
        helper.register("pagoda_candy", PAGODA_CANDY);
        helper.register("albendazole", ALBENDAZOLE);
        helper.register("ascaris_egg_capsule", ASCARIS_EGG_CAPSULE);
        helper.register("ascaris_molt", ASCARIS_MOLT);
        helper.register("ascaris_bell", ASCARIS_BELL);
        helper.register("maggot_egg", MAGGOT_EGG);
        helper.register("maggot_nutrient_gel", MAGGOT_NUTRIENT_GEL);
        helper.register("maggot_silk", MAGGOT_SILK);
        helper.register("maggot_beauty_bow", MAGGOT_BEAUTY_BOW);
        helper.register("live_maggot_bowl", LIVE_MAGGOT_BOWL);
        helper.register("maggot_swarm_jar", MAGGOT_SWARM_JAR);
        helper.register("maggot_simmer_soup", MAGGOT_SIMMER_SOUP);
        helper.register("maggot_skillet_roast", MAGGOT_SKILLET_ROAST);
        helper.register("maggot_live_sashimi", MAGGOT_LIVE_SASHIMI);
        helper.register("maggot_onsen_pudding", MAGGOT_ONSEN_PUDDING);
        helper.register("body_infiltrator", BODY_INFILTRATOR);
        helper.register("blue_white_slipper", BLUE_WHITE_SLIPPER);
        helper.register("insecticide_spray", INSECTICIDE_SPRAY);
        helper.register("amber_chitin_plate", AMBER_CHITIN_PLATE);
        helper.register("size_lock_candy", SIZE_LOCK_CANDY);
        helper.register("shrink_candy", SHRINK_CANDY);
        helper.register("grow_candy", GROW_CANDY);
        helper.register("reset_candy", RESET_CANDY);
    }

    public static void registerTab(RegisterEvent.RegisterHelper<CreativeModeTab> helper) {
        helper.register("item_group", CreativeModeTab.builder()
                .icon(() -> new ItemStack(RESET_CANDY))
                .title(Component.translatable("itemGroup.justarod"))
                .displayItems((parameters, entries) -> {
            entries.accept(SHRINK_CANDY);
            entries.accept(GROW_CANDY);
            entries.accept(RESET_CANDY);
            if (JRConfig.ascarisEnabled()) {
                entries.accept(SIZE_LOCK_CANDY);
                entries.accept(PAGODA_CANDY);
                entries.accept(ALBENDAZOLE);
                entries.accept(ASCARIS_EGG_CAPSULE);
                entries.accept(ASCARIS_MOLT);
                entries.accept(ASCARIS_BELL);
                entries.accept(ABDOMEN_SCANNER);
                entries.accept(BODY_INFILTRATOR);
                entries.accept(JRBlocks.ASCARIS_CUTICLE);
                entries.accept(JRBlocks.ASCARIS_MUSCLE);
                entries.accept(JRBlocks.ASCARIS_MUCOSA);
                entries.accept(JRBlocks.ASCARIS_MUCOSA_STAIRS);
                entries.accept(JRBlocks.ASCARIS_NERVE_CORD);
                entries.accept(JRBlocks.ASCARIS_EXCRETORY_MEMBRANE);
                entries.accept(JRBlocks.ASCARIS_INTESTINAL_MEMBRANE);
                entries.accept(JRBlocks.ASCARIS_PSEUDOCOELOM_MEMBRANE);
                entries.accept(JRBlocks.ASCARIS_UTERINE_WALL);
                entries.accept(JRBlocks.ASCARIS_EGG_SAC);
                entries.accept(JRBlocks.ASCARIS_OVARY_TISSUE);
                entries.accept(JRBlocks.ASCARIS_CHYME_BLOCK);
                entries.accept(JRBlocks.ASCARIS_MICROVILLI);
                entries.accept(JRBlocks.ASCARIS_WARM_CUSHION);
            }
            if (JRConfig.maggotEnabled()) {
                entries.accept(MAGGOT_EGG);
                entries.accept(MAGGOT_NUTRIENT_GEL);
                entries.accept(MAGGOT_SILK);
                entries.accept(MAGGOT_BEAUTY_BOW);
                entries.accept(MAGGOT_SWARM_JAR);
                if (JRConfig.allowLiveBowl()) entries.accept(LIVE_MAGGOT_BOWL);
                if (JRConfig.isMaggotCookingEnabled()) {
                    entries.accept(MAGGOT_SIMMER_SOUP);
                    entries.accept(MAGGOT_SKILLET_ROAST);
                    entries.accept(MAGGOT_LIVE_SASHIMI);
                    entries.accept(JRBlocks.MAGGOT_FEAST_PLATTER);
                }
                entries.accept(MAGGOT_ONSEN_PUDDING);
                entries.accept(JRBlocks.MAGGOT_INCUBATOR);
                entries.accept(JRBlocks.MAGGOT_COOKING_POT);
            }
            if (JRConfig.roachEnabled()) {
                entries.accept(BLUE_WHITE_SLIPPER);
                entries.accept(INSECTICIDE_SPRAY);
                entries.accept(JRBlocks.ROACH_GLUE_TRAP);
                entries.accept(AMBER_CHITIN_PLATE);
            }
        }).build());
    }
}
