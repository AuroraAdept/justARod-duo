package org.cneko.justarod.entity;

import net.minecraftforge.registries.RegisterEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import static org.cneko.justarod.Justarod.MODID;

public final class JREntities {
    // ===== 粉白蛔虫娘 =====
    public static final ResourceLocation ASCARIS_ID = ResourceLocation.fromNamespaceAndPath(MODID, "ascaris");
    public static final ResourceKey<EntityType<?>> ASCARIS_KEY = ResourceKey.create(Registries.ENTITY_TYPE, ASCARIS_ID);
    public static final EntityType<org.cneko.justarod.ascaris.AscarisEntity> ASCARIS =
            EntityType.Builder.of(org.cneko.justarod.ascaris.AscarisEntity::new, MobCategory.CREATURE)
                    .sized(0.55f, 1.43f)
                    .build(ASCARIS_ID.toString());

    // ===== 粉白体腔免疫小细胞（体内维度自由漂浮的共生免疫活体） =====
    public static final ResourceLocation ASCARIS_COELOMOCYTE_ID = ResourceLocation.fromNamespaceAndPath(MODID, "ascaris_coelomocyte");
    public static final ResourceKey<EntityType<?>> ASCARIS_COELOMOCYTE_KEY = ResourceKey.create(Registries.ENTITY_TYPE, ASCARIS_COELOMOCYTE_ID);
    public static final EntityType<org.cneko.justarod.body.AscarisCoelomocyteEntity> ASCARIS_COELOMOCYTE =
            EntityType.Builder.<org.cneko.justarod.body.AscarisCoelomocyteEntity>of(org.cneko.justarod.body.AscarisCoelomocyteEntity::new, MobCategory.MISC)
                    .sized(0.58f, 0.58f)
                    .clientTrackingRange(6)
                    .updateInterval(2)
                    .build(ASCARIS_COELOMOCYTE_ID.toString());

    // ===== 粉白/野生蛆娘（人工培育 × 野外流浪双形态） =====
    public static final ResourceLocation MAGGOT_ID = ResourceLocation.fromNamespaceAndPath(MODID, "maggot");
    public static final ResourceKey<EntityType<?>> MAGGOT_KEY = ResourceKey.create(Registries.ENTITY_TYPE, MAGGOT_ID);
    public static final EntityType<org.cneko.justarod.maggot.MaggotEntity> MAGGOT =
            EntityType.Builder.of(org.cneko.justarod.maggot.MaggotEntity::new, MobCategory.CREATURE)
                    .sized(0.56f, 1.09f)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build(MAGGOT_ID.toString());

    public static void registerAll(RegisterEvent.RegisterHelper<EntityType<?>> helper) {
        helper.register(ASCARIS_ID, ASCARIS);
        helper.register(MAGGOT_ID, MAGGOT);
        helper.register(ASCARIS_COELOMOCYTE_ID, ASCARIS_COELOMOCYTE);
    }

    private JREntities() {}
}
