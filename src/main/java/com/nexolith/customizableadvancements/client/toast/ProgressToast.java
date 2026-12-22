package com.nexolith.customizableadvancements.client.toast;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Small toast for criteria progress ("Monster Hunter 12/35"); updates in place while shown. */
public class ProgressToast implements Toast {
  private static final int WIDTH = 160;
  private static final int HEIGHT = 32;
  private static final long DISPLAY_MS = 3000L;
  private static final int EDGE = 0xFF232833;

  private final ResourceLocation advancement;
  private final ItemStack icon;
  private final Component title;
  private final int accent;
  private Component count;
  private float percent;
  private boolean changed = true;
  private long lastChanged;

  private ProgressToast(
    ResourceLocation advancement,
    ItemStack icon,
    Component title,
    int accent,
    Component count,
    float percent
  ) {
    this.advancement = advancement;
    this.icon = icon;
    this.title = title;
    this.accent = accent;
    this.count = count;
    this.percent = percent;
  }

  /** Updates the advancement's toast if it's on screen, or shows a new one. */
  public static void show(
    ToastComponent toasts,
    ResourceLocation advancement,
    ItemStack icon,
    Component title,
    int accent,
    Component count,
    float percent
  ) {
    ProgressToast existing = toasts.getToast(ProgressToast.class, advancement);
    if (existing != null) {
      existing.count = count;
      existing.percent = percent;
      existing.changed = true;
    } else {
      toasts.addToast(
        new ProgressToast(advancement, icon, title, accent, count, percent)
      );
    }
  }

  @Override
  public Object getToken() {
    return advancement;
  }

  @Override
  public Visibility render(GuiGraphics g, ToastComponent toasts, long time) {
    if (changed) {
      lastChanged = time;
      changed = false;
    }
    Font font = toasts.getMinecraft().font;
    long shownFor = StyledToast.shownFor(toasts, DISPLAY_MS);
    long since = time - lastChanged;
    int w = width(),
      h = height();

    StyledToast.drawFrame(g, w, h, accent, since);
    g.renderFakeItem(icon, 8, (h - 16) / 2);

    int countW = font.width(count);
    g.drawString(
      font,
      StyledToast.trim(font, title, w - 40 - countW),
      30,
      7,
      0xFFFFFFFF,
      false
    );
    g.drawString(font, count, w - 8 - countW, 7, accent, false);

    int barW = w - 38;
    g.fill(30, 20, 30 + barW, 23, EDGE);
    g.fill(30, 20, 30 + Math.round(barW * percent), 23, accent);

    StyledToast.drawTimer(g, w, h, accent, since, shownFor);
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
