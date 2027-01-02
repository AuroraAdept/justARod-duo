package org.cneko.justarod;

import org.cneko.justarod.client.JustarodClient;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.block.JRBlockEntities;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.config.ModuleRecipeCondition;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.maggot.MaggotCookingCondition;
import org.cneko.justarod.maggot.MaggotEntity;
import org.cneko.justarod.packet.JRPackets;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.sound.JRSounds;
import software.bernie.geckolib.GeckoLib;

@Mod(Justarod.MODID)
public final class Justarod {
    public static final String MODID = "justarod";

    public Justarod(FMLJavaModLoadingContext context) {
        JRConfig.load();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> JustarodClient.registerConfig(context));
        GeckoLib.initialize();
        var bus = context.getModEventBus();
        bus.addListener(this::register);
        bus.addListener(this::attributes);
        bus.addListener(this::spawnPlacements);
        bus.addListener(this::playerAttributes);
        JRPackets.init();
        MaggotCookingCondition.init();
        ModuleRecipeCondition.init();
    }

    private void register(RegisterEvent event) {
        event.register(ForgeRegistries.Keys.BLOCKS, JRBlocks::registerAll);
        event.register(ForgeRegistries.Keys.ITEMS, helper -> {
            JRBlocks.registerItems(helper);
            JRItems.registerAll(helper);
        });
        event.register(ForgeRegistries.Keys.BLOCK_ENTITY_TYPES, JRBlockEntities::registerAll);
        event.register(ForgeRegistries.Keys.MOB_EFFECTS, JREffects::registerAll);
        event.register(ForgeRegistries.Keys.ATTRIBUTES, JRAttributes::registerAll);
        event.register(ForgeRegistries.Keys.ENTITY_TYPES, JREntities::registerAll);
        event.register(ForgeRegistries.Keys.SOUND_EVENTS, JRSounds::registerAll);
        event.register(Registries.CREATIVE_MODE_TAB, JRItems::registerTab);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(JREntities.ASCARIS, AscarisEntity.createAscarisAttributes().build());
        event.put(JREntities.MAGGOT, MaggotEntity.createMaggotAttributes().build());
        event.put(JREntities.COCKROACH, CockroachEntity.createCockroachAttributes().build());
    }

    private void spawnPlacements(SpawnPlacementRegisterEvent event) {
        event.register(JREntities.MAGGOT, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> JRConfig.allowWildMaggots()
                        && Mob.checkMobSpawnRules(type, level, reason, pos, random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    private void playerAttributes(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, JRAttributes.PLAYER_CUTE_SCALE);
        event.add(EntityType.PLAYER, JRAttributes.SCALE);
    }
}
