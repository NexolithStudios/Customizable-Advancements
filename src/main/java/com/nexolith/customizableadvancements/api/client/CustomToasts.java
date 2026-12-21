package com.nexolith.customizableadvancements.api.client;

import com.nexolith.customizableadvancements.client.toast.StyledToast;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Shows toasts in the Customizable Advancements style, without an advancement behind them.
 * Client-only: call on the client thread. Accent is ARGB, e.g. TabStyle.color("#00E5FF").
 */
public final class CustomToasts {
  public static final long DEFAULT_DURATION_MS = 5000L;

  public static void show(
    ItemStack icon,
    Component header,
    Component title,
    int accent
  ) {
    show(icon, header, title, accent, DEFAULT_DURATION_MS, null);
  }

  public static void show(
    ItemStack icon,
    Component header,
    Component title,
    int accent,
    long durationMs,
    @Nullable SoundEvent sound
  ) {
    Minecraft.getInstance()
      .getToasts()
      .addToast(
        new StyledToast(icon.copy(), header, title, accent, durationMs, sound)
      );
  }

  private CustomToasts() {}
}
