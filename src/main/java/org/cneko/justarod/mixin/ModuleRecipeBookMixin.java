package org.cneko.justarod.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.stats.RecipeBook;
import net.minecraft.stats.ServerRecipeBook;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.config.RoleModules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Vanilla discards unknown recipes on login. Keep disabled unlocks out of the live book and its packets. */
@Mixin(ServerRecipeBook.class)
public abstract class ModuleRecipeBookMixin extends RecipeBook {
    @Unique private CompoundTag justarod$pausedRecipes;

    @ModifyVariable(method = "fromNbt", at = @At("HEAD"), argsOnly = true)
    private CompoundTag justarod$pauseUnlocks(CompoundTag input) {
        justarod$pausedRecipes = null;
        CompoundTag active = input;
        for (String key : List.of("recipes", "toBeDisplayed")) {
            ListTag entries = input.getList(key, Tag.TAG_STRING);
            ListTag paused = new ListTag();
            for (int i = 0; i < entries.size(); i++) {
                String name = entries.getString(i);
                if (!name.startsWith(Justarod.MODID + ":")) continue;
                ResourceLocation id = ResourceLocation.tryParse(name);
                if (id != null && (RoleModules.disabled(id)
                        || ("maggot_feast_platter".equals(id.getPath()) && !JRConfig.isMaggotCookingEnabled()))) {
                    paused.add(entries.get(i));
                }
            }
            if (paused.isEmpty()) continue;
            if (justarod$pausedRecipes == null) {
                justarod$pausedRecipes = new CompoundTag();
                active = input.copy();
            }
            justarod$pausedRecipes.put(key, paused);
            active.getList(key, Tag.TAG_STRING).removeAll(paused);
        }
        return active;
    }

    // The server copies books directly when rebuilding the player after death or returning from the End.
    @Override
    public void copyOverData(RecipeBook source) {
        super.copyOverData(source);
        justarod$pausedRecipes = source instanceof ModuleRecipeBookMixin old && old.justarod$pausedRecipes != null
                ? old.justarod$pausedRecipes.copy() : null;
    }

    @Inject(method = "toNbt", at = @At("RETURN"))
    private void justarod$saveUnlocks(CallbackInfoReturnable<CompoundTag> result) {
        if (justarod$pausedRecipes == null) return;
        for (String key : justarod$pausedRecipes.getAllKeys()) {
            ListTag saved = result.getReturnValue().getList(key, Tag.TAG_STRING);
            saved.addAll(justarod$pausedRecipes.getList(key, Tag.TAG_STRING));
        }
    }
}
