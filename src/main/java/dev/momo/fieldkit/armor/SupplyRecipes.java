package dev.momo.fieldkit.armor;

import com.tacz.guns.crafting.GunSmithTableRecipe;
import dev.momo.fieldkit.FieldKit;
import net.minecraft.resources.ResourceLocation;

public final class SupplyRecipes {
    private SupplyRecipes() {}

    public static boolean isPreview(ResourceLocation id, GunSmithTableRecipe recipe) {
        return recipe != null && id.getNamespace().equals(FieldKit.ID)
                && id.getPath().startsWith("station/") && recipe.getInputs().isEmpty();
    }
}
