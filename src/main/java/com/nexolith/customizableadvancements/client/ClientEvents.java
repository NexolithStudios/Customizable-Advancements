package com.nexolith.customizableadvancements.client;

import com.nexolith.customizableadvancements.CustomizableAdvancements;
import com.nexolith.customizableadvancements.client.hud.TrackerHud;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(
  modid = CustomizableAdvancements.MOD_ID,
  value = Dist.CLIENT
)
public final class ClientEvents {
  @SubscribeEvent
  static void registerReloadListeners(
    RegisterClientReloadListenersEvent event
  ) {
    event.registerReloadListener(TabStyles.INSTANCE);
    event.registerReloadListener(AdvancementPages.INSTANCE);
  }

  @SubscribeEvent
  static void registerGuiLayer(RegisterGuiLayersEvent event) {
    // Below the F3 screen so debug info stays on top
    event.registerBelow(
      VanillaGuiLayers.DEBUG_OVERLAY,
      TrackerHud.ID,
      new TrackerHud()
    );
  }

  @SubscribeEvent
  static void registerKeys(RegisterKeyMappingsEvent event) {
    event.register(ClientKeys.TOGGLE_TRACKER);
    event.register(ClientKeys.OPEN_PINNED);
  }

  private ClientEvents() {}
}
