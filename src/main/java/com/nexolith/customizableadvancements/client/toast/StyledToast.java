package com.nexolith.customizableadvancements.client.toast;

import com.nexolith.customizableadvancements.client.ClientConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The library's toast look: icon, accent header, title, optional description, scan sweep and timer bar. */
public class StyledToast implements Toast {
  static final int WIDTH = 200;
  static final int HEIGHT = 40;
  static final int COMPACT_WIDTH = 160;
  static final int COMPACT_HEIGHT = 32;
  static final int SWEEP_MS = 600;
  static final int PANEL = 0xE6101318;

  private final ItemStack icon;
  private final Component header;
  private final Component title;
  private final @Nullable Component description;
  private final int accent;
  private final long durationMs;
  private final @Nullable SoundEvent sound;
  private final boolean compact;
  private boolean playedSound;

  public StyledToast(
    ItemStack icon,
    Component header,
    Component title,
    int accent,
    long durationMs,
    @Nullable SoundEvent sound
  ) {
    this(icon, header, title, null, accent, durationMs, sound);
  }

  public StyledToast(
    ItemStack icon,
    Component header,
    Component title,
    @Nullable Component description,
    int accent,
    long durationMs,
    @Nullable SoundEvent sound
  ) {
    this.icon = icon;
    this.header = header;
    this.title = title;
    this.description = description;
    this.accent = accent;
    this.durationMs = durationMs;
    this.sound = sound;
    this.compact = ClientConfig.COMPACT_TOASTS.get();
  }

  @Override
  public Visibility render(GuiGraphics g, ToastComponent toasts, long time) {
    Font font = toasts.getMinecraft().font;
    long shownFor = shownFor(toasts, durationMs);
    int w = width(),
      h = height();

    if (!playedSound) {
      playedSound = true;
      if (sound != null) toasts
        .getMinecraft()
        .getSoundManager()
        .play(SimpleSoundInstance.forUI(sound, 1f, 1f));
    }

    drawFrame(g, w, h, accent, time);
    if (compact) {
      g.renderFakeItem(icon, 8, (h - 16) / 2);
      g.drawString(
        font,
        trim(font, title, w - 36),
        30,
        (h - 8) / 2,
        0xFFFFFFFF,
        false
      );
    } else if (description != null) {
      g.renderFakeItem(icon, 10, 12);
      g.drawString(font, header, 32, 5, accent, false);
      g.drawString(font, trim(font, title, w - 40), 32, 16, 0xFFFFFFFF, false);
      g.drawString(
        font,
        trim(font, description, w - 40),
        32,
        27,
        0xFF8A93A3,
        false
      );
    } else {
      g.renderFakeItem(icon, 10, 12);
      g.drawString(font, header, 32, 8, accent, false);
      g.drawString(font, trim(font, title, w - 40), 32, 21, 0xFFFFFFFF, false);
    }
    drawTimer(g, w, h, accent, time, shownFor);

    return time >= shownFor ? Visibility.HIDE : Visibility.SHOW;
  }

  @Override
  public int width() {
    return compact ? COMPACT_WIDTH : WIDTH;
  }

  @Override
  public int height() {
    return compact ? COMPACT_HEIGHT : HEIGHT;
  }

  // ---------- shared with ModRecipeToast ----------

  static long shownFor(ToastComponent toasts, long baseMs) {
    return (long) (baseMs *
      toasts.getNotificationDisplayTimeMultiplier() *
      ClientConfig.TOAST_DURATION.get());
  }

  /** Panel, accent bar, edge lines, and the scan sweep for the first SWEEP_MS. */
  static void drawFrame(
    GuiGraphics g,
    int w,
    int h,
    int accent,
    long sweepTime
  ) {
    g.fill(0, 0, w, h, PANEL);
    g.fill(0, 0, 3, h, accent);
    int faint = (accent & 0x00FFFFFF) | 0x50000000;
    g.fill(3, 0, w, 1, faint);
    g.fill(3, h - 1, w, h, faint);

    if (sweepTime < SWEEP_MS) {
      int x = (int) (w * (sweepTime / (float) SWEEP_MS));
      if (x > 3) g.fill(
        Math.max(3, x - 12),
        1,
        x,
        h - 1,
        (accent & 0x00FFFFFF) | 0x40000000
      );
    }
  }

  /** Shrinking timer bar along the bottom. */
  static void drawTimer(
    GuiGraphics g,
    int w,
    int h,
    int accent,
    long time,
    long shownFor
  ) {
    float left = 1f - Math.min(1f, time / (float) shownFor);
    g.fill(3, h - 3, 3 + (int) ((w - 3) * left), h - 2, accent);
  }

  static FormattedCharSequence trim(Font font, Component text, int width) {
    return Language.getInstance().getVisualOrder(
      font.substrByWidth(text, width)
    );
  }
}
