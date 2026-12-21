package com.nexolith.customizableadvancements.client;

import com.nexolith.customizableadvancements.CustomizableAdvancements;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = CustomizableAdvancements.MOD_ID, dist = Dist.CLIENT)
public final class CustomizableAdvancementsClient {
  public CustomizableAdvancementsClient(ModContainer container) {
    container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    container.registerExtensionPoint(
      IConfigScreenFactory.class,
      ConfigurationScreen::new
    );
  }
}
