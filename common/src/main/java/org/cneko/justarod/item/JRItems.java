package org.cneko.justarod.item;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.item.medical.AbdomenScannerItem;
import org.cneko.justarod.item.medical.AscarisBellItem;
import org.cneko.justarod.item.medical.AscarisMoltItem;
import org.cneko.justarod.item.medical.DewormerItem;
import org.cneko.justarod.maggot.*;

public final class JRItems {
    public static final Item ABDOMEN_SCANNER = new AbdomenScannerItem(JRIds.itemProps("abdomen_scanner").stacksTo(1));
    public static final Item BODY_INFILTRATOR = new Item(JRIds.itemProps("body_infiltrator").stacksTo(1)) {
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context,
                                    net.minecraft.world.item.component.TooltipDisplay display,
                                    java.util.function.Consumer<Component> adder, net.minecraft.world.item.TooltipFlag flag) {
            adder.accept(Component.translatable("item.justarod.body_infiltrator.hint").withStyle(net.minecraft.ChatFormatting.GRAY));
            super.appendHoverText(stack, context, display, adder, flag);
        }
    };
    public static final Item PAGODA_CANDY = new DewormerItem(JRIds.itemProps("pagoda_candy").stacksTo(32), AscarisInfectionController.DRUG_PAGODA);
    public static final Item ALBENDAZOLE = new DewormerItem(JRIds.itemProps("albendazole").stacksTo(32), AscarisInfectionController.DRUG_ALBENDAZOLE);
    public static final Item ASCARIS_EGG_CAPSULE = new Item(JRIds.itemProps("ascaris_egg_capsule").stacksTo(16)
        .food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.1f).alwaysEdible().build())
        .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.2f).build()));
    public static final Item ASCARIS_MOLT = new AscarisMoltItem(JRIds.itemProps("ascaris_molt"));
    public static final Item ASCARIS_BELL = new AscarisBellItem(JRIds.itemProps("ascaris_bell").stacksTo(1));
    public static final Item MAGGOT_EGG = new MaggotEggItem(JRIds.itemProps("maggot_egg").stacksTo(16));
    public static final Item MAGGOT_NUTRIENT_GEL = new MaggotNutrientGelItem(JRIds.itemProps("maggot_nutrient_gel").stacksTo(32)
        .food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.8f).alwaysEdible().build())
        .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.1f).build()));
    public static final Item MAGGOT_SILK = new Item(JRIds.itemProps("maggot_silk").stacksTo(64));
    public static final Item MAGGOT_BEAUTY_BOW = new Item(JRIds.itemProps("maggot_beauty_bow").stacksTo(16));
    // ===== 活体蛆娘田园烹饪 & 农夫乐事软联动料理 =====
    public static final Item LIVE_MAGGOT_BOWL = new LiveMaggotBowlItem(JRIds.itemProps("live_maggot_bowl").stacksTo(1));
    public static final Item MAGGOT_SWARM_JAR = new MaggotSwarmJarItem(JRIds.itemProps("maggot_swarm_jar").stacksTo(1));
    public static final Item MAGGOT_SIMMER_SOUP = new MaggotDishItem(
        JRIds.itemProps("maggot_simmer_soup").stacksTo(16)
            .food(new FoodProperties.Builder().nutrition(10).saturationModifier(0.9f).alwaysEdible().build())
            .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.4f).build()),
        MaggotDishItem.METHOD_SIMMER,
        true
    );
    public static final Item MAGGOT_SKILLET_ROAST = new MaggotDishItem(
        JRIds.itemProps("maggot_skillet_roast").stacksTo(16)
            .food(new FoodProperties.Builder().nutrition(11).saturationModifier(0.95f).alwaysEdible().build())
            .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.3f).build()),
        MaggotDishItem.METHOD_SKILLET,
        false
    );
    public static final Item MAGGOT_LIVE_SASHIMI = new MaggotDishItem(
        JRIds.itemProps("maggot_live_sashimi").stacksTo(16)
            .food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.85f).alwaysEdible().build())
            .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.1f).build()),
        MaggotDishItem.METHOD_SASHIMI,
        true
    );
    public static final Item MAGGOT_ONSEN_PUDDING = new MaggotDishItem(
        JRIds.itemProps("maggot_onsen_pudding").stacksTo(16)
            .food(new FoodProperties.Builder().nutrition(12).saturationModifier(1.1f).alwaysEdible().build())
            .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.2f).build()),
        MaggotDishItem.METHOD_ONSEN,
        true
    );

    public static void init() {
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("abdomen_scanner"), ABDOMEN_SCANNER);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("pagoda_candy"), PAGODA_CANDY);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("albendazole"), ALBENDAZOLE);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("ascaris_egg_capsule"), ASCARIS_EGG_CAPSULE);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("ascaris_molt"), ASCARIS_MOLT);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("ascaris_bell"), ASCARIS_BELL);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("maggot_egg"), MAGGOT_EGG);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("maggot_nutrient_gel"), MAGGOT_NUTRIENT_GEL);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("maggot_silk"), MAGGOT_SILK);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("maggot_beauty_bow"), MAGGOT_BEAUTY_BOW);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("live_maggot_bowl"), LIVE_MAGGOT_BOWL);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("maggot_swarm_jar"), MAGGOT_SWARM_JAR);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("maggot_simmer_soup"), MAGGOT_SIMMER_SOUP);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("maggot_skillet_roast"), MAGGOT_SKILLET_ROAST);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("maggot_live_sashimi"), MAGGOT_LIVE_SASHIMI);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("maggot_onsen_pudding"), MAGGOT_ONSEN_PUDDING);
        Registry.register(BuiltInRegistries.ITEM, JRIds.itemKey("body_infiltrator"), BODY_INFILTRATOR);

        var tabKey = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.fromNamespaceAndPath(Justarod.MODID, "item_group"));
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, tabKey,
                FabricCreativeModeTab.builder()
                        .icon(() -> new ItemStack(ASCARIS_BELL))
                        .title(Component.translatable("itemGroup.justarod"))
                        .build());
        CreativeModeTabEvents.modifyOutputEvent(tabKey).register(entries -> {
            entries.accept(PAGODA_CANDY);
            entries.accept(ALBENDAZOLE);
            entries.accept(ASCARIS_EGG_CAPSULE);
            entries.accept(ASCARIS_MOLT);
            entries.accept(ASCARIS_BELL);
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
            entries.accept(JRBlocks.MAGGOT_INCUBATOR);
            entries.accept(JRBlocks.MAGGOT_COOKING_POT);
        });
    }
}
