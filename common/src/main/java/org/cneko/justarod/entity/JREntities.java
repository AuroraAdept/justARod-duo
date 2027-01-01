package org.cneko.justarod.entity;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import static org.cneko.justarod.Justarod.MODID;

public final class JREntities {
    // ===== 粉白蛔虫娘 =====
    public static final Identifier ASCARIS_ID = Identifier.fromNamespaceAndPath(MODID, "ascaris");
    public static final ResourceKey<EntityType<?>> ASCARIS_KEY = ResourceKey.create(Registries.ENTITY_TYPE, ASCARIS_ID);
    public static final EntityType<org.cneko.justarod.ascaris.AscarisEntity> ASCARIS = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ASCARIS_ID,
            EntityType.Builder.of(org.cneko.justarod.ascaris.AscarisEntity::new, MobCategory.CREATURE)
                    .sized(0.55f, 1.43f)
                    .eyeHeight(1.12f)
                    .build(ASCARIS_KEY)
    );

    // ===== 粉白体腔免疫小细胞（体内维度自由漂浮的共生免疫活体） =====
    public static final Identifier ASCARIS_COELOMOCYTE_ID = Identifier.fromNamespaceAndPath(MODID, "ascaris_coelomocyte");
    public static final ResourceKey<EntityType<?>> ASCARIS_COELOMOCYTE_KEY = ResourceKey.create(Registries.ENTITY_TYPE, ASCARIS_COELOMOCYTE_ID);
    public static final EntityType<org.cneko.justarod.body.AscarisCoelomocyteEntity> ASCARIS_COELOMOCYTE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ASCARIS_COELOMOCYTE_ID,
            EntityType.Builder.<org.cneko.justarod.body.AscarisCoelomocyteEntity>of(org.cneko.justarod.body.AscarisCoelomocyteEntity::new, MobCategory.AMBIENT)
                    .sized(0.58f, 0.58f)
                    .clientTrackingRange(6)
                    .updateInterval(2)
                    .build(ASCARIS_COELOMOCYTE_KEY)
    );

    // ===== 粉白/野生蛆娘（人工培育 × 野外流浪双形态） =====
    public static final Identifier MAGGOT_ID = Identifier.fromNamespaceAndPath(MODID, "maggot");
    public static final ResourceKey<EntityType<?>> MAGGOT_KEY = ResourceKey.create(Registries.ENTITY_TYPE, MAGGOT_ID);
    public static final EntityType<org.cneko.justarod.maggot.MaggotEntity> MAGGOT = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            MAGGOT_ID,
            EntityType.Builder.of(org.cneko.justarod.maggot.MaggotEntity::new, MobCategory.CREATURE)
                    .sized(0.56f, 1.09f)
                    .eyeHeight(0.84f)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build(MAGGOT_KEY)
    );

    public static void init() {
        // 粉白蛔虫娘（主要经由感染排出与体内维度获得，不在主世界野外自然刷怪）
        FabricDefaultAttributeRegistry.register(ASCARIS, org.cneko.justarod.ascaris.AscarisEntity.createAscarisAttributes());
        // 蛆娘（野外沼泽/红树林沼泽/黑森林会自然刷新野生灰白蛆娘）
        FabricDefaultAttributeRegistry.register(MAGGOT, org.cneko.justarod.maggot.MaggotEntity.createMaggotAttributes());
        BiomeModifications.addSpawn(
                BiomeSelectors.includeByKey(
                        net.minecraft.world.level.biome.Biomes.SWAMP,
                        net.minecraft.world.level.biome.Biomes.MANGROVE_SWAMP,
                        net.minecraft.world.level.biome.Biomes.DARK_FOREST),
                MobCategory.CREATURE, MAGGOT, 1, 1, 1);
    }
}
