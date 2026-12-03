package dev.momo.fieldkit.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tacz.guns.client.gui.GunSmithTableScreen;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import dev.momo.fieldkit.armor.SupplyRecipes;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GunSmithTableScreen.class, remap = false)
public abstract class SupplyCraftButtonMixin {
    @ModifyExpressionValue(method = "addCraftButton", at = @At(value = "FIELD",
        target = "Lcom/tacz/guns/client/gui/GunSmithTableScreen;selectedRecipe:Lnet/minecraft/world/item/crafting/RecipeHolder;"))
    private RecipeHolder<GunSmithTableRecipe> fieldkit$previewOnly(RecipeHolder<GunSmithTableRecipe> selected) {
        return selected != null && SupplyRecipes.isPreview(selected.id(), selected.value()) ? null : selected;
    }
}
