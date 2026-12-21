package com.nexolith.customizableadvancements.client.toast;

import com.nexolith.customizableadvancements.client.ClientConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

public class ModRecipeToast implements Toast {
  private static final long DISPLAY_MS = 5000L;
  private static final int ACCENT = 0xFF7CFF8A;

  private final List<RecipeHolder<?>> recipes = new ArrayList<>();
  private long lastChanged;
  private boolean changed = true;
  private final boolean compact = ClientConfig.COMPACT_TOASTS.get();

  private ModRecipeToast(List<RecipeHolder<?>> recipes) {
    this.recipes.addAll(recipes);
  }

  /** Adds to the toast already on screen, or shows a new one. */
  public static void addOrUpdate(
    ToastComponent toasts,
    List<RecipeHolder<?>> recipes
  ) {
    ModRecipeToast existing = toasts.getToast(ModRecipeToast.class, NO_TOKEN);
    if (existing != null) {
      existing.recipes.addAll(recipes);
      existing.changed = true;
    } else {
      toasts.addToast(new ModRecipeToast(recipes));
    }
  }

  @Override
  public Visibility render(GuiGraphics g, ToastComponent toasts, long time) {
    if (changed) {
      lastChanged = time;
      changed = false;
    }
    Minecraft mc = toasts.getMinecraft();
    if (recipes.isEmpty() || mc.level == null) return Visibility.HIDE;

    Font font = mc.font;
    long shownFor = StyledToast.shownFor(toasts, DISPLAY_MS);
    long since = time - lastChanged;
    int w = width(),
      h = height();

    // Sweep replays whenever new recipes arrive
    StyledToast.drawFrame(g, w, h, ACCENT, since);

    // Cycle through the unlocked recipes
    int index = (int) ((time / Math.max(1L, shownFor / recipes.size())) %
      recipes.size());
    RecipeHolder<?> recipe = recipes.get(index);
    ItemStack result = recipe.value().getResultItem(mc.level.registryAccess());
    ItemStack station = recipe.value().getToastSymbol();

    if (compact) {
      g.renderFakeItem(result, 8, (h - 16) / 2);
      g.drawString(
        font,
        StyledToast.trim(font, result.getHoverName(), w - 36),
        30,
        (h - 8) / 2,
        0xFFFFFFFF,
        false
      );
    } else {
      g.renderFakeItem(result, 10, 12);
      g.pose().pushPose();
      g.pose().translate(4, 4, 200);
      g.pose().scale(0.5f, 0.5f, 1f);
      g.renderFakeItem(station, 0, 0);
      g.pose().popPose();

      Component header =
        recipes.size() == 1
          ? Component.translatable("toast.customizable_advancements.recipe")
          : Component.translatable(
              "toast.customizable_advancements.recipes",
              recipes.size()
            );
      g.drawString(font, header, 32, 8, ACCENT, false);
      g.drawString(
        font,
        StyledToast.trim(font, result.getHoverName(), w - 40),
        32,
        21,
        0xFFFFFFFF,
        false
      );
    }

    StyledToast.drawTimer(g, w, h, ACCENT, since, shownFor);

    return since >= shownFor ? Visibility.HIDE : Visibility.SHOW;
  }

  @Override
  public int width() {
    return compact ? StyledToast.COMPACT_WIDTH : StyledToast.WIDTH;
  }

  @Override
  public int height() {
    return compact ? StyledToast.COMPACT_HEIGHT : StyledToast.HEIGHT;
  }
}
