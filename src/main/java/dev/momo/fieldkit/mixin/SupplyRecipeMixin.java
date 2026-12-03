package dev.momo.fieldkit.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import com.tacz.guns.inventory.GunSmithTableMenu;
import dev.momo.fieldkit.armor.SupplyRecipes;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GunSmithTableMenu.class, remap = false)
public abstract class SupplyRecipeMixin {
    @ModifyReturnValue(method = "getRecipe", at = @At("RETURN"))
    private GunSmithTableRecipe fieldkit$requireMaterials(GunSmithTableRecipe recipe, ResourceLocation id) {
        return SupplyRecipes.isPreview(id, recipe) ? null : recipe;
    }
}
