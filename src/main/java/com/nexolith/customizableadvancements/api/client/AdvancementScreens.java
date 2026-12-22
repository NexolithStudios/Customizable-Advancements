package com.nexolith.customizableadvancements.api.client;

import com.nexolith.customizableadvancements.client.screen.ModAdvancementScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Opens the Customizable Advancements screen from code. Client-only. */
public final class AdvancementScreens {
  /** Opens the advancement screen, like pressing the advancements key. */
  public static void open() {
    open(null);
  }

  /**
   * Opens the advancement screen on an advancement's tab, centered on it with its details
   * shown. Falls back to the normal screen if the player can't see that advancement yet.
   */
  public static void open(@Nullable ResourceLocation advancement) {
    Minecraft mc = Minecraft.getInstance();
    mc.execute(() -> {
      if (mc.player == null) return;
      mc.setScreen(
        new ModAdvancementScreen(
          mc.player.connection.getAdvancements(),
          mc.screen,
          advancement
        )
      );
    });
  }

  /** Opens the advancement screen on its Overview page. */
  public static void openOverview() {
    Minecraft mc = Minecraft.getInstance();
    mc.execute(() -> {
      if (mc.player == null) return;
      ModAdvancementScreen screen = new ModAdvancementScreen(
        mc.player.connection.getAdvancements(),
        mc.screen
      );
      screen.showOverviewOnOpen();
      mc.setScreen(screen);
    });
  }

  private AdvancementScreens() {}
}
