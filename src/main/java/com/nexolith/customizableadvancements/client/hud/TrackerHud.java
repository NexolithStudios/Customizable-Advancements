package com.nexolith.customizableadvancements.client.hud;

import com.nexolith.customizableadvancements.CustomizableAdvancements;
import com.nexolith.customizableadvancements.client.ClientConfig;
import com.nexolith.customizableadvancements.client.CriterionNames;
import com.nexolith.customizableadvancements.client.TabStyles;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** HUD list of pinned advancements with their remaining criteria. */
public final class TrackerHud implements LayeredDraw.Layer {
  public static final ResourceLocation ID = CustomizableAdvancements.id(
    "tracker"
  );

  private static final int WIDTH = 150;
  private static final int MAX_CRITERIA = 3;
  private static final int PANEL = 0xB0101318;
  private static final int TEXT = 0xFFFFFFFF;
  private static final int TEXT_DIM = 0xFF8A93A3;
  private static final int EDGE = 0xFF232833;

  @Override
  public void render(GuiGraphics g, DeltaTracker delta) {
    Minecraft mc = Minecraft.getInstance();
    if (
      mc.player == null ||
      mc.options.hideGui ||
      !ClientConfig.SHOW_TRACKER.get() ||
      Pins.all().isEmpty()
    ) return;

    ClientAdvancements advancements = mc.player.connection.getAdvancements();
    int x =
      ClientConfig.TRACKER_SIDE.get() == ClientConfig.TrackerSide.LEFT
        ? 4
        : g.guiWidth() - WIDTH - 4;
    int y = g.guiHeight() / 3;

    for (ResourceLocation id : List.copyOf(Pins.all())) {
      AdvancementNode node = advancements.getTree().get(id);
      if (node == null) continue; // not in this world
      Optional<DisplayInfo> display = node.holder().value().display();
      if (display.isEmpty()) continue;
      AdvancementProgress progress = advancements.progress.get(node.holder());
      if (progress != null && progress.isDone()) {
        Pins.unpin(id);
        continue;
      }
      y = renderEntry(g, mc.font, node, display.get(), progress, x, y) + 4;
    }
  }

  private static int renderEntry(
    GuiGraphics g,
    Font font,
    AdvancementNode node,
    DisplayInfo display,
    AdvancementProgress progress,
    int x,
    int y
  ) {
    List<String> lines = new ArrayList<>();
    if (progress != null) {
      int remaining = 0;
      for (String criterion : progress.getRemainingCriteria()) {
        if (remaining++ < MAX_CRITERIA) lines.add(
          CriterionNames.get(node, criterion)
        );
      }
      if (remaining > MAX_CRITERIA) lines.add(
        "+" + (remaining - MAX_CRITERIA) + " more"
      );
    }

    int accent = TabStyles.get(node.root().holder().id()).accent(
      node.holder().id(),
      display.getType()
    );
    int h = 24 + lines.size() * 10 + 2;

    g.fill(x, y, x + WIDTH, y + h, PANEL);
    g.fill(x, y, x + 2, y + h, accent);
    g.renderFakeItem(display.getIcon(), x + 5, y + 4);

    Component count = progress == null ? null : progress.getProgressText();
    int countW = count == null ? 0 : font.width(count) + 4;
    g.drawString(
      font,
      Language.getInstance().getVisualOrder(
        font.substrByWidth(display.getTitle(), WIDTH - 28 - countW)
      ),
      x + 24,
      y + 4,
      TEXT,
      false
    );
    if (count != null) g.drawString(
      font,
      count,
      x + WIDTH - 4 - font.width(count),
      y + 4,
      TEXT_DIM,
      false
    );

    float pct = progress == null ? 0f : progress.getPercent();
    int barW = WIDTH - 28;
    g.fill(x + 24, y + 15, x + 24 + barW, y + 17, EDGE);
    g.fill(x + 24, y + 15, x + 24 + Math.round(barW * pct), y + 17, accent);

    int ly = y + 24;
    for (String line : lines) {
      g.drawString(
        font,
        "· " + font.plainSubstrByWidth(line, WIDTH - 20),
        x + 8,
        ly,
        TEXT_DIM,
        false
      );
      ly += 10;
    }
    return y + h;
  }
}
