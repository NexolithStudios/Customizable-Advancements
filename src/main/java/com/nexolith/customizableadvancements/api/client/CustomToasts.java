package com.nexolith.customizableadvancements.api.client;

import com.nexolith.customizableadvancements.api.TabStyle;
import com.nexolith.customizableadvancements.client.toast.StyledToast;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

/**
 * Shows toasts in the Customizable Advancements style, without an advancement behind them.
 * Client-only. Safe to call from any thread; the toast is added on the client thread.
 * <pre>
 * CustomToasts.builder(Items.ELYTRA)
 *   .header(Component.literal("SUIT DELIVERED"))
 *   .title(suitName)
 *   .description(Component.literal("Walk into it to suit up"))
 *   .accent("#00E5FF")
 *   .show();
 * </pre>
 */
public final class CustomToasts {
  public static final long DEFAULT_DURATION_MS = 5000L;
  public static final int DEFAULT_ACCENT = 0xFF00E5FF;

  public static void show(
    ItemStack icon,
    Component header,
    Component title,
    int accent
  ) {
    builder(icon).header(header).title(title).accent(accent).show();
  }

  public static void show(
    ItemStack icon,
    Component header,
    Component title,
    int accent,
    long durationMs,
    @Nullable SoundEvent sound
  ) {
    builder(icon)
      .header(header)
      .title(title)
      .accent(accent)
      .duration(durationMs)
      .sound(sound)
      .show();
  }

  public static Builder builder(ItemStack icon) {
    return new Builder(icon.copy());
  }

  public static Builder builder(ItemLike icon) {
    return new Builder(new ItemStack(icon));
  }

  public static final class Builder {

    private final ItemStack icon;
    private Component header = Component.empty();
    private Component title = Component.empty();
    private @Nullable Component description;
    private int accent = DEFAULT_ACCENT;
    private long durationMs = DEFAULT_DURATION_MS;
    private @Nullable SoundEvent sound;

    private Builder(ItemStack icon) {
      this.icon = icon;
    }

    /** Small accent-colored line on top, e.g. "SUIT DELIVERED". */
    public Builder header(Component header) {
      this.header = header;
      return this;
    }

    public Builder title(Component title) {
      this.title = title;
      return this;
    }

    /** Optional dimmer third line. */
    public Builder description(@Nullable Component description) {
      this.description = description;
      return this;
    }

    /** ARGB color of the accent bar, header and timer. */
    public Builder accent(int argb) {
      this.accent = argb;
      return this;
    }

    /** "#RRGGBB" or "#AARRGGBB". */
    public Builder accent(String hex) {
      return accent(TabStyle.color(hex));
    }

    /** Base time on screen; the player's toast-duration settings still apply. */
    public Builder duration(long millis) {
      this.durationMs = Math.max(500L, millis);
      return this;
    }

    public Builder sound(@Nullable SoundEvent sound) {
      this.sound = sound;
      return this;
    }

    public void show() {
      StyledToast toast = new StyledToast(
        icon,
        header,
        title,
        description,
        accent,
        durationMs,
        sound
      );
      Minecraft mc = Minecraft.getInstance();
      mc.execute(() -> mc.getToasts().addToast(toast));
    }
  }

  private CustomToasts() {}
}
