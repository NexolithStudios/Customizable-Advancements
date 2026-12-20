package com.nexolith.customizableadvancements.client.toast;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

public class ModRecipeToast implements Toast {
  private static final int WIDTH = 200;
  private static final int HEIGHT = 40;
  private static final int SWEEP_MS = 600;
  private static final long DISPLAY_MS = 5000L;
  private static final int ACCENT = 0xFF7CFF8A;

  private final List<RecipeHolder<?>> recipes = new ArrayList<>();
  private long lastChanged;
  private boolean changed = true;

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
    long shownFor = (long) (DISPLAY_MS *
      toasts.getNotificationDisplayTimeMultiplier());
    long since = time - lastChanged;

    // Panel + accent bar + edge lines
    g.fill(0, 0, WIDTH, HEIGHT, 0xE6101318);
    g.fill(0, 0, 3, HEIGHT, ACCENT);
    int faint = (ACCENT & 0x00FFFFFF) | 0x50000000;
    g.fill(3, 0, WIDTH, 1, faint);
    g.fill(3, HEIGHT - 1, WIDTH, HEIGHT, faint);

    // Scan sweep whenever new recipes arrive
    if (since < SWEEP_MS) {
      int x = (int) (WIDTH * (since / (float) SWEEP_MS));
      g.fill(
        Math.max(3, x - 12),
        1,
        x,
        HEIGHT - 1,
        (ACCENT & 0x00FFFFFF) | 0x40000000
      );
    }

    // Cycle through the unlocked recipes
    int index = (int) ((time / Math.max(1L, shownFor / recipes.size())) %
      recipes.size());
    RecipeHolder<?> recipe = recipes.get(index);
    ItemStack result = recipe.value().getResultItem(mc.level.registryAccess());
    ItemStack station = recipe.value().getToastSymbol();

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
      Language.getInstance().getVisualOrder(
        font.substrByWidth(result.getHoverName(), WIDTH - 40)
      ),
      32,
      21,
      0xFFFFFFFF,
      false
    );

    // Shrinking timer bar
    float left = 1f - Math.min(1f, since / (float) shownFor);
    g.fill(3, HEIGHT - 3, 3 + (int) ((WIDTH - 3) * left), HEIGHT - 2, ACCENT);

    return since >= shownFor ? Visibility.HIDE : Visibility.SHOW;
  }

  @Override
  public int width() {
    return WIDTH;
  }

  @Override
  public int height() {
    return HEIGHT;
  }
}
