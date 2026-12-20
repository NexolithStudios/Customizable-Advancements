package com.nexolith.customizableadvancements.client;

import com.nexolith.customizableadvancements.CustomizableAdvancements;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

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
  }

  private ClientEvents() {}
}
