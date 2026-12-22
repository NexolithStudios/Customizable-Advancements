package com.nexolith.customizableadvancements.client.toast;

import com.nexolith.customizableadvancements.CustomizableAdvancements;
import com.nexolith.customizableadvancements.api.TabStyle;
import com.nexolith.customizableadvancements.client.ClientConfig;
import com.nexolith.customizableadvancements.client.TabStyles;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
      if (!ClientConfig.SHOW_RECIPE_TOASTS.get()) {
        event.setCanceled(true);
        return;
      }
      if (!ClientConfig.REPLACE_RECIPE_TOASTS.get()) return;
      event.setCanceled(true);
      ModRecipeToast.addOrUpdate(
        Minecraft.getInstance().getToasts(),
        List.copyOf(recipeToast.recipes)
      );
      return;
    }

    if (!(event.getToast() instanceof AdvancementToast vanilla)) return;
    if (!ClientConfig.REPLACE_ADVANCEMENT_TOASTS.get()) return;

    vanilla.advancement
      .value()
      .display()
      .ifPresent(display -> {
        event.setCanceled(true);
        AdvancementType type = display.getType();
        boolean challenge = type == AdvancementType.CHALLENGE;
        TabStyle style = styleFor(vanilla.advancement);
        Component header = style
          .toast()
          .header(type)
          .orElseGet(() ->
            Component.translatable(
              "toast.customizable_advancements." + type.getSerializedName()
            )
          );
        SoundEvent sound = style
          .toast()
          .sound(type)
          .orElse(challenge ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : null);
        Minecraft.getInstance()
          .getToasts()
          .addToast(
            new StyledToast(
              display.getIcon(),
              header,
              display.getTitle(),
              ClientConfig.TOAST_DESCRIPTIONS.get()
                ? display.getDescription()
                : null,
              style.accent(vanilla.advancement.id(), type),
              challenge ? 7000L : 5000L,
              sound
            )
          );
      });
  }

  /** The style of the tab the advancement is in. */
  private static TabStyle styleFor(AdvancementHolder holder) {
    Minecraft mc = Minecraft.getInstance();
    if (mc.player != null) {
      AdvancementNode node = mc.player.connection
        .getAdvancements()
        .getTree()
        .get(holder);
      if (node != null) return TabStyles.get(node.root().holder().id());
    }
    return TabStyle.DEFAULT;
  }

  private ToastHandler() {}
}
