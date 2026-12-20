package com.nexolith.customizableadvancements;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.common.Mod;

/**
 * Customizable Advancements: replaces the advancement screen, advancement toasts and recipe toasts,
 * and lets mods (via api.AdvancementTab) or resource packs (via advancement_tabs/*.json) style each tab.
 * Purely client-side visuals plus a datagen API; advancements themselves stay vanilla.
 */
@Mod(CustomizableAdvancements.MOD_ID)
public class CustomizableAdvancements {
  public static final String MOD_ID = "customizable_advancements";

  public static ResourceLocation id(String path) {
    return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
  }
}
