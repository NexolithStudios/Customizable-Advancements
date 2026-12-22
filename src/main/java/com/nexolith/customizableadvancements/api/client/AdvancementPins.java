package com.nexolith.customizableadvancements.api.client;

import com.nexolith.customizableadvancements.client.hud.Pins;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * The advancements pinned to the HUD tracker. Client-only; call on the client thread.
 * Pins are saved to the client's config folder and shared by every world.
 */
public final class AdvancementPins {
  /** Pins an advancement. Returns false if the tracker is full or it's already pinned. */
  public static boolean pin(ResourceLocation advancement) {
    return !Pins.isPinned(advancement) && Pins.toggle(advancement);
  }

  /** Returns false if it wasn't pinned. */
  public static boolean unpin(ResourceLocation advancement) {
    if (!Pins.isPinned(advancement)) return false;
    Pins.unpin(advancement);
    return true;
  }

  public static boolean isPinned(ResourceLocation advancement) {
    return Pins.isPinned(advancement);
  }

  /** Pinned advancements, oldest first. */
  public static List<ResourceLocation> pinned() {
    return List.copyOf(Pins.all());
  }

  /** How many can be pinned at once (from the client config). */
  public static int max() {
    return Pins.max();
  }

  private AdvancementPins() {}
}
