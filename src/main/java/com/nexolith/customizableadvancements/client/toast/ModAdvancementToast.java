package com.nexolith.customizableadvancements.client.toast;

import com.nexolith.customizableadvancements.api.TabStyle;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

public class ModAdvancementToast implements Toast {
  private static final int WIDTH = 200;
  private static final int HEIGHT = 40;
  private static final int SWEEP_MS = 600;

  private final DisplayInfo display;
  private final int accent;
  private final long duration;
  private boolean playedSound;

  public ModAdvancementToast(DisplayInfo display) {
    this(display, TabStyle.DEFAULT.accent(display.getType()));
  }

  public ModAdvancementToast(DisplayInfo display, int accent) {
    this.display = display;
    this.accent = accent;
    this.duration =
      display.getType() == AdvancementType.CHALLENGE ? 7000L : 5000L;
  }

  @Override
  public Visibility render(GuiGraphics g, ToastComponent toasts, long time) {
    Font font = toasts.getMinecraft().font;
    long shownFor = (long) (duration *
      toasts.getNotificationDisplayTimeMultiplier());

    if (!playedSound) {
      playedSound = true;
      if (display.getType() == AdvancementType.CHALLENGE) {
        toasts
          .getMinecraft()
          .getSoundManager()
          .play(
            SimpleSoundInstance.forUI(
              SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
              1f,
              1f
            )
          );
      }
    }

    // Panel + accent bar + edge lines
    g.fill(0, 0, WIDTH, HEIGHT, 0xE6101318);
    g.fill(0, 0, 3, HEIGHT, accent);
    int faint = (accent & 0x00FFFFFF) | 0x50000000;
    g.fill(3, 0, WIDTH, 1, faint);
    g.fill(3, HEIGHT - 1, WIDTH, HEIGHT, faint);

    // Scan sweep on arrival
    if (time < SWEEP_MS) {
      int x = (int) (WIDTH * (time / (float) SWEEP_MS));
      g.fill(
        Math.max(3, x - 12),
        1,
        x,
        HEIGHT - 1,
        (accent & 0x00FFFFFF) | 0x40000000
      );
    }

    // Icon + text
    g.renderFakeItem(display.getIcon(), 10, 12);
    g.drawString(font, header(display.getType()), 32, 8, accent, false);
    g.drawString(
      font,
      Language.getInstance().getVisualOrder(
        font.substrByWidth(display.getTitle(), WIDTH - 40)
      ),
      32,
      21,
      0xFFFFFFFF,
      false
    );

    // Shrinking timer bar
    float left = 1f - Math.min(1f, time / (float) shownFor);
    g.fill(3, HEIGHT - 3, 3 + (int) ((WIDTH - 3) * left), HEIGHT - 2, accent);

    return time >= shownFor ? Visibility.HIDE : Visibility.SHOW;
  }

  private static Component header(AdvancementType type) {
    return Component.translatable(
      "toast.customizable_advancements." + type.getSerializedName()
    );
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
