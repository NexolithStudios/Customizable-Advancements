package com.nexolith.customizableadvancements.client.hud;

import com.nexolith.customizableadvancements.CustomizableAdvancements;
import com.nexolith.customizableadvancements.client.ClientConfig;
import com.nexolith.customizableadvancements.client.CriterionNames;
import com.nexolith.customizableadvancements.client.TabStyles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.Util;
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
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/** HUD list of pinned advancements with their remaining criteria. */
public final class TrackerHud implements LayeredDraw.Layer {
  public static final ResourceLocation ID = CustomizableAdvancements.id(
    "tracker"
  );

  private static final int WIDTH = 150;
  private static final int GAP = 4;
  private static final long FLASH_MS = 700L;
  private static final int PANEL = 0xB0101318;
  private static final int TEXT = 0xFFFFFFFF;
  private static final int TEXT_DIM = 0xFF8A93A3;
  private static final int EDGE = 0xFF232833;

  /** Last seen completion per pin, so entries flash when they progress. */
  private final Map<ResourceLocation, Float> lastPercent = new HashMap<>();
  private final Map<ResourceLocation, Long> flashUntil = new HashMap<>();

  private record Entry(
    ResourceLocation id,
    AdvancementNode node,
    DisplayInfo display,
    @Nullable AdvancementProgress progress,
    List<String> lines
  ) {
    int height() {
      return 24 + lines.size() * 10 + 2;
    }
  }

  @Override
  public void render(GuiGraphics g, DeltaTracker delta) {
    Minecraft mc = Minecraft.getInstance();
    if (
      mc.player == null ||
      mc.options.hideGui ||
      !ClientConfig.SHOW_TRACKER.get()
    ) return;
    if (Pins.all().isEmpty()) {
      lastPercent.clear();
      flashUntil.clear();
      return;
    }

    ClientAdvancements advancements = mc.player.connection.getAdvancements();
    long now = Util.getMillis();
    List<Entry> entries = new ArrayList<>();
    for (ResourceLocation id : List.copyOf(Pins.all())) {
      if (entries.size() >= Pins.max()) break;
      AdvancementNode node = advancements.getTree().get(id);
      if (node == null) continue; // not in this world
      Optional<DisplayInfo> display = node.holder().value().display();
      if (display.isEmpty()) continue;
      AdvancementProgress progress = advancements.progress.get(node.holder());
      if (progress != null && progress.isDone()) {
        Pins.unpin(id);
        lastPercent.remove(id);
        flashUntil.remove(id);
        continue;
      }

      float pct = progress == null ? 0f : progress.getPercent();
      Float last = lastPercent.put(id, pct);
      if (last != null && pct > last + 1.0e-4f) flashUntil.put(
        id,
        now + FLASH_MS
      );
      entries.add(
        new Entry(id, node, display.get(), progress, lines(node, progress))
      );
    }
    if (entries.isEmpty()) return;

    float scale = (float) (double) ClientConfig.TRACKER_SCALE.get();
    int totalH = -GAP;
    for (Entry e : entries) totalH += e.height() + GAP;
    float scaledW = WIDTH * scale,
      scaledH = totalH * scale;
    float x =
      ClientConfig.TRACKER_SIDE.get() == ClientConfig.TrackerSide.LEFT
        ? 4f
        : g.guiWidth() - scaledW - 4f;
    float room = Math.max(0f, g.guiHeight() - scaledH - 4f);
    float y = 2f + room * (float) (double) ClientConfig.TRACKER_Y.get();

    g.pose().pushPose();
    g.pose().translate(x, y, 0f);
    g.pose().scale(scale, scale, 1f);
    int cy = 0;
    for (Entry e : entries) {
      long flashLeft = flashUntil.getOrDefault(e.id(), 0L) - now;
      float flash = flashLeft > 0 ? flashLeft / (float) FLASH_MS : 0f;
      renderEntry(g, mc.font, e, cy, flash);
      cy += e.height() + GAP;
    }
    g.pose().popPose();
  }

  private static List<String> lines(
    AdvancementNode node,
    @Nullable AdvancementProgress progress
  ) {
    List<String> lines = new ArrayList<>();
    if (progress == null) return lines;
    int max = ClientConfig.TRACKER_CRITERIA.get();
    int remaining = 0;
    for (String criterion : progress.getRemainingCriteria()) {
      if (remaining++ < max) lines.add(CriterionNames.get(node, criterion));
    }
    if (remaining > max && max > 0) lines.add(
      "+" + (remaining - max) + " more"
    );
    return lines;
  }

  private static void renderEntry(
    GuiGraphics g,
    Font font,
    Entry e,
    int y,
    float flash
  ) {
    DisplayInfo display = e.display();
    AdvancementProgress progress = e.progress();
    int accent = TabStyles.get(e.node().root().holder().id()).accent(
      e.id(),
      display.getType()
    );
    int h = e.height();

    g.fill(0, y, WIDTH, y + h, PANEL);
    if (flash > 0f) {
      int alpha = Mth.clamp(Math.round(0x70 * flash), 0, 255);
      g.fill(0, y, WIDTH, y + h, (accent & 0x00FFFFFF) | (alpha << 24));
    }
    g.fill(0, y, 2, y + h, accent);
    g.renderFakeItem(display.getIcon(), 5, y + 4);

    Component count = progress == null ? null : progress.getProgressText();
    int countW = count == null ? 0 : font.width(count) + 4;
    g.drawString(
      font,
      Language.getInstance().getVisualOrder(
        font.substrByWidth(display.getTitle(), WIDTH - 28 - countW)
      ),
      24,
      y + 4,
      TEXT,
      false
    );
    if (count != null) g.drawString(
      font,
      count,
      WIDTH - 4 - font.width(count),
      y + 4,
      TEXT_DIM,
      false
    );

    float pct = progress == null ? 0f : progress.getPercent();
    int barW = WIDTH - 28;
    g.fill(24, y + 15, 24 + barW, y + 17, EDGE);
    g.fill(24, y + 15, 24 + Math.round(barW * pct), y + 17, accent);

    int ly = y + 24;
    for (String line : e.lines()) {
      g.drawString(
        font,
        "· " + font.plainSubstrByWidth(line, WIDTH - 20),
        8,
        ly,
        TEXT_DIM,
        false
      );
      ly += 10;
    }
  }
}
