package com.nexolith.customizableadvancements.client.toast;

import com.nexolith.customizableadvancements.CustomizableAdvancements;
import com.nexolith.customizableadvancements.api.TabStyle;
import com.nexolith.customizableadvancements.client.TabStyles;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ToastAddEvent;

@EventBusSubscriber(
  modid = CustomizableAdvancements.MOD_ID,
  value = Dist.CLIENT
)
public final class ToastHandler {
  @SubscribeEvent
  static void onToast(ToastAddEvent event) {
    if (event.getToast() instanceof RecipeToast recipeToast) {
      event.setCanceled(true);
      ModRecipeToast.addOrUpdate(
        Minecraft.getInstance().getToasts(),
        List.copyOf(recipeToast.recipes)
      );
      return;
    }

    if (!(event.getToast() instanceof AdvancementToast vanilla)) return;

    vanilla.advancement
      .value()
      .display()
      .ifPresent(display -> {
        event.setCanceled(true);
        Minecraft.getInstance()
          .getToasts()
          .addToast(
            new ModAdvancementToast(
              display,
              accentFor(vanilla.advancement, display)
            )
          );
      });
  }

  private static int accentFor(AdvancementHolder holder, DisplayInfo display) {
    Minecraft mc = Minecraft.getInstance();
    if (mc.player != null) {
      AdvancementNode node = mc.player.connection
        .getAdvancements()
        .getTree()
        .get(holder);
      if (node != null) return TabStyles.get(node.root().holder().id()).accent(
        display.getType()
      );
    }
    return TabStyle.DEFAULT.accent(display.getType());
  }
}
