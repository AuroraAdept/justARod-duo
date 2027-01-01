package org.cneko.justarod.maggot;

import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.config.JRConfig;

/** Keep old items registered, but omit the platter recipe from the server's recipe book. */
record MaggotCookingCondition() implements ResourceCondition {
    static final ResourceConditionType<MaggotCookingCondition> TYPE = ResourceConditionType.create(
            Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_cooking"), MapCodec.unit(new MaggotCookingCondition()));

    @Override
    public ResourceConditionType<?> getType() {
        return TYPE;
    }

    @Override
    public boolean test(RegistryOps.RegistryInfoLookup lookup) {
        return JRConfig.isMaggotCookingEnabled();
    }
}
