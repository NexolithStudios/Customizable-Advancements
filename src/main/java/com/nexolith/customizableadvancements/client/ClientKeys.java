package com.nexolith.customizableadvancements.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.nexolith.customizableadvancements.CustomizableAdvancements;
import com.nexolith.customizableadvancements.api.client.AdvancementScreens;
import com.nexolith.customizableadvancements.client.hud.Pins;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/** Keybinds (unbound by default, set them in Controls). */
@EventBusSubscriber(
  modid = CustomizableAdvancements.MOD_ID,
  value = Dist.CLIENT
)
public final class ClientKeys {
  public static final String CATEGORY =
    "key.categories.customizable_advancements";

  public static final KeyMapping TOGGLE_TRACKER = new KeyMapping(
    "key.customizable_advancements.toggle_tracker",
    KeyConflictContext.IN_GAME,
    InputConstants.Type.KEYSYM,
    InputConstants.UNKNOWN.getValue(),
    CATEGORY
  );

  public static final KeyMapping OPEN_PINNED = new KeyMapping(
    "key.customizable_advancements.open_pinned",
    KeyConflictContext.IN_GAME,
    InputConstants.Type.KEYSYM,
    InputConstants.UNKNOWN.getValue(),
    CATEGORY
  );

  @SubscribeEvent
  static void onTick(ClientTickEvent.Post event) {
    Minecraft mc = Minecraft.getInstance();

    while (TOGGLE_TRACKER.consumeClick()) {
      boolean show = !ClientConfig.SHOW_TRACKER.get();
      ClientConfig.set(ClientConfig.SHOW_TRACKER, show);
      if (mc.player != null) mc.player.displayClientMessage(
        Component.translatable(
          show
            ? "message.customizable_advancements.tracker_shown"
            : "message.customizable_advancements.tracker_hidden"
        ),
        true
      );
    }

    while (OPEN_PINNED.consumeClick()) {
      if (mc.player == null || mc.screen != null) continue;
      ResourceLocation target = null;
      for (ResourceLocation id : Pins.all()) {
        if (mc.player.connection.getAdvancements().getTree().get(id) != null) {
          target = id;
          break;
        }
      }
      AdvancementScreens.open(target);
    }
  }

  private ClientKeys() {}
}
