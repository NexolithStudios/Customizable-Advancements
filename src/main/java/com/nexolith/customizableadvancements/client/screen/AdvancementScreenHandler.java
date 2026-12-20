package com.nexolith.customizableadvancements.client.screen;

import com.nexolith.customizableadvancements.CustomizableAdvancements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(
  modid = CustomizableAdvancements.MOD_ID,
  value = Dist.CLIENT
)
public final class AdvancementScreenHandler {
  @SubscribeEvent
  static void onOpen(ScreenEvent.Opening event) {
    if (!(event.getNewScreen() instanceof AdvancementsScreen vanilla)) return;
    Minecraft mc = Minecraft.getInstance();
    if (mc.player == null) return;
    event.setNewScreen(
      new ModAdvancementScreen(
        mc.player.connection.getAdvancements(),
        vanilla.lastScreen
      )
    );
  }
}
