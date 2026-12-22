package com.nexolith.customizableadvancements.client.screen;

import com.nexolith.customizableadvancements.api.TabStyle;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/** The Overview page: overall progress, recent unlocks, nearly done advancements and every tab. */
final class OverviewPanel {
  /** What the panel needs from the screen. */
  interface Host {
    List<AdvTab> tabs();

    boolean done(AdvancementNode node);

    @Nullable
    Instant completedAt(AdvancementNode node);

    float percent(AdvancementNode node);

    /** Advancements completed in the tab since it was last viewed. */
    int unseen(AdvTab tab);

    boolean isNew(AdvTab tab, AdvancementNode node);

    void openTab(AdvTab tab);

    void openNode(AdvTab tab, AdvancementNode node);
  }

  private static final int MAX_RECENT = 6;
  private static final int MAX_ALMOST = 5;
  private static final int ROW_H = 22;
  private static final int TAB_ROW_H = 24;
  private static final int SECTION_GAP = 14;
  private static final int EDGE = 0xFF232833;
  private static final int TEXT = 0xFFFFFFFF;
  private static final int TEXT_DIM = 0xFF8A93A3;
  private static final int DONE_GREEN = 0xFF55FF88;
  private static final int NEW_COLOR = 0xFFFFD24A;

  private final Host host;
  private final List<Target> targets = new ArrayList<>();
  private double scroll;
  private int contentHeight;
  private int viewHeight;

  private record Target(int x0, int y0, int x1, int y1, Runnable action) {
    boolean contains(double x, double y) {
      return x >= x0 && x < x1 && y >= y0 && y < y1;
    }
  }

  private record Recent(AdvTab tab, AdvancementNode node, Instant at) {}

  private record Almost(AdvTab tab, AdvancementNode node, float percent) {}

  /** Everything the page shows that comes from walking every advancement. */
  private record Summary(
    long total,
    long done,
    long[] typeTotal,
    long[] typeDone,
    List<Recent> recent,
    List<Almost> almost
  ) {}

  private @Nullable Summary summary;

  OverviewPanel(Host host) {
    this.host = host;
  }

  /** Progress or the tabs changed. */
  void invalidate() {
    summary = null;
  }

  private Summary summary() {
    if (summary != null) return summary;
    long total = 0,
      done = 0;
    long[] typeTotal = new long[3],
      typeDone = new long[3];
    List<Recent> recent = new ArrayList<>();
    List<Almost> almost = new ArrayList<>();
    for (AdvTab tab : host.tabs()) {
      for (AdvancementNode node : tab.nodes) {
        int type = display(node).getType().ordinal();
        total++;
        typeTotal[type]++;
        if (host.done(node)) {
          done++;
          typeDone[type]++;
          Instant at = host.completedAt(node);
          if (at != null) recent.add(new Recent(tab, node, at));
        } else {
          float pct = host.percent(node);
          if (pct > 0f) almost.add(new Almost(tab, node, pct));
        }
      }
    }
    recent.sort(Comparator.comparing(Recent::at).reversed());
    almost.sort(Comparator.comparingDouble(Almost::percent).reversed());
    summary = new Summary(
      total,
      done,
      typeTotal,
      typeDone,
      List.copyOf(recent.subList(0, Math.min(MAX_RECENT, recent.size()))),
      List.copyOf(almost.subList(0, Math.min(MAX_ALMOST, almost.size())))
    );
    return summary;
  }

  void render(
    GuiGraphics g,
    Font font,
    int x0,
    int y0,
    int x1,
    int y1,
    int mx,
    int my
  ) {
    targets.clear();
    viewHeight = y1 - y0;
    scroll = Mth.clamp(scroll, 0, maxScroll());
    int width = Math.min(x1 - x0 - 32, 460);
    int left = x0 + (x1 - x0 - width) / 2;
    int top = y0 + 12 - (int) scroll;
    int y = top;

    Summary sum = summary();
    long total = sum.total(),
      done = sum.done();
    long[] typeTotal = sum.typeTotal(),
      typeDone = sum.typeDone();
    List<Recent> recent = sum.recent();
    List<Almost> almost = sum.almost();

    g.enableScissor(x0, y0, x1, y1);

    // Overall
    y = section(
      g,
      font,
      Component.translatable(
        "screen.customizable_advancements.overview.overall"
      ),
      left,
      y
    );
    String totals =
      done +
      " / " +
      total +
      "  " +
      (total == 0 ? 0 : (100 * done) / total) +
      "%";
    g.drawString(
      font,
      totals,
      left + width - font.width(totals),
      y - 13,
      TEXT,
      false
    );
    g.fill(left, y, left + width, y + 5, EDGE);
    g.fill(
      left,
      y,
      left + (total == 0 ? 0 : (int) ((width * done) / total)),
      y + 5,
      DONE_GREEN
    );
    y += 12;
    int tx = left;
    for (AdvancementType type : List.of(
      AdvancementType.TASK,
      AdvancementType.GOAL,
      AdvancementType.CHALLENGE
    )) {
      Component label = Component.translatable(
        "screen.customizable_advancements.overview." +
          type.getSerializedName() +
          "s",
        typeDone[type.ordinal()],
        typeTotal[type.ordinal()]
      );
      g.drawString(font, label, tx, y, TabStyle.DEFAULT.accent(type), false);
      tx += font.width(label) + 14;
    }
    y += 10 + SECTION_GAP;

    // Recently completed
    y = section(
      g,
      font,
      Component.translatable(
        "screen.customizable_advancements.overview.recent"
      ),
      left,
      y
    );
    if (recent.isEmpty()) {
      g.drawString(
        font,
        Component.translatable(
          "screen.customizable_advancements.overview.nothing_yet"
        ),
        left,
        y + 2,
        TEXT_DIM,
        false
      );
      y += 14;
    }
    for (Recent r : recent) {
      y = nodeRow(
        g,
        font,
        left,
        width,
        y,
        y0,
        y1,
        mx,
        my,
        r.tab(),
        r.node(),
        ago(r.at()),
        host.isNew(r.tab(), r.node()),
        -1f
      );
    }
    y += SECTION_GAP;

    // Almost there
    if (!almost.isEmpty()) {
      y = section(
        g,
        font,
        Component.translatable(
          "screen.customizable_advancements.overview.almost"
        ),
        left,
        y
      );
      for (Almost a : almost) {
        y = nodeRow(
          g,
          font,
          left,
          width,
          y,
          y0,
          y1,
          mx,
          my,
          a.tab(),
          a.node(),
          Component.literal(Math.round(a.percent() * 100) + "%"),
          false,
          a.percent()
        );
      }
      y += SECTION_GAP;
    }

    // Every tab
    y = section(
      g,
      font,
      Component.translatable("screen.customizable_advancements.overview.tabs"),
      left,
      y
    );
    for (AdvTab tab : host.tabs()) {
      y = tabRow(g, font, left, width, y, y0, y1, mx, my, tab);
    }

    contentHeight = y - top + 12;
    g.disableScissor();

    if (maxScroll() > 0) {
      int track = viewHeight;
      int barH = Math.max(12, (track * track) / contentHeight);
      int barY = y0 + (int) (((track - barH) * scroll) / maxScroll());
      g.fill(x1 - 4, barY, x1 - 2, barY + barH, 0x60FFFFFF);
    }
  }

  boolean mouseClicked(double mx, double my) {
    for (Target t : targets) {
      if (t.contains(mx, my)) {
        t.action().run();
        return true;
      }
    }
    return false;
  }

  void mouseScrolled(double scrollY) {
    scroll = Mth.clamp(scroll - scrollY * 16, 0, maxScroll());
  }

  void scrollBy(double pixels) {
    scroll = Mth.clamp(scroll + pixels, 0, maxScroll());
  }

  private double maxScroll() {
    return Math.max(0, contentHeight - viewHeight);
  }

  private int section(GuiGraphics g, Font font, Component title, int x, int y) {
    g.drawString(font, title, x, y, TEXT_DIM, false);
    return y + 13;
  }

  private int nodeRow(
    GuiGraphics g,
    Font font,
    int left,
    int width,
    int y,
    int y0,
    int y1,
    int mx,
    int my,
    AdvTab tab,
    AdvancementNode node,
    Component right,
    boolean isNew,
    float percent
  ) {
    DisplayInfo d = display(node);
    boolean visible = y + ROW_H > y0 && y < y1;
    boolean hover =
      visible &&
      mx >= left &&
      mx < left + width &&
      my >= Math.max(y, y0) &&
      my < Math.min(y + ROW_H, y1);
    if (hover) g.fill(left - 4, y, left + width + 4, y + ROW_H, 0x18FFFFFF);

    int accent = tab.style.accent(node.holder().id(), d.getType());
    g.fill(left - 4, y + 2, left - 2, y + ROW_H - 2, accent);
    g.renderFakeItem(d.getIcon(), left + 2, y + 3);

    int rightW = font.width(right);
    g.drawString(font, right, left + width - rightW, y + 3, TEXT_DIM, false);
    int badgeW = 0;
    if (isNew) badgeW =
      drawBadge(
        g,
        font,
        left + width - rightW - 6,
        y + 2,
        Component.translatable("screen.customizable_advancements.overview.new"),
        NEW_COLOR
      ) +
      6;
    if (percent >= 0f) {
      int barW = 40;
      g.fill(left + width - barW, y + 14, left + width, y + 16, EDGE);
      g.fill(
        left + width - barW,
        y + 14,
        left + width - barW + Math.round(barW * percent),
        y + 16,
        accent
      );
    }

    int textW = width - 24 - rightW - badgeW - 6;
    // The tab name sits beside the progress bar, if there is one
    int subW = percent >= 0f ? Math.min(textW, width - 24 - 46) : textW;
    g.drawString(
      font,
      trim(font, d.getTitle(), textW),
      left + 24,
      y + 3,
      TEXT,
      false
    );
    g.drawString(
      font,
      trim(font, display(tab.root).getTitle(), subW),
      left + 24,
      y + 12,
      TEXT_DIM,
      false
    );

    if (visible) targets.add(
      new Target(
        left - 4,
        Math.max(y, y0),
        left + width + 4,
        Math.min(y + ROW_H, y1),
        () -> host.openNode(tab, node)
      )
    );
    return y + ROW_H;
  }

  private int tabRow(
    GuiGraphics g,
    Font font,
    int left,
    int width,
    int y,
    int y0,
    int y1,
    int mx,
    int my,
    AdvTab tab
  ) {
    boolean visible = y + TAB_ROW_H > y0 && y < y1;
    boolean hover =
      visible &&
      mx >= left &&
      mx < left + width &&
      my >= Math.max(y, y0) &&
      my < Math.min(y + TAB_ROW_H, y1);
    if (hover) g.fill(left - 4, y, left + width + 4, y + TAB_ROW_H, 0x18FFFFFF);

    int accent = tab.style.accent(AdvancementType.TASK);
    DisplayInfo d = display(tab.root);
    g.renderFakeItem(d.getIcon(), left + 2, y + 4);

    long done = tab.count(host::done);
    int total = tab.nodes.size();
    String count = done + " / " + total;
    int countW = font.width(count);
    g.drawString(font, count, left + width - countW, y + 4, TEXT_DIM, false);

    int unseen = host.unseen(tab);
    int badgeW = 0;
    if (unseen > 0) badgeW =
      drawBadge(
        g,
        font,
        left + width - countW - 6,
        y + 3,
        Component.literal("+" + unseen),
        NEW_COLOR
      ) +
      6;

    g.drawString(
      font,
      trim(font, d.getTitle(), width - 24 - countW - badgeW - 6),
      left + 24,
      y + 4,
      TEXT,
      false
    );
    int barW = width - 24;
    g.fill(left + 24, y + 15, left + 24 + barW, y + 17, EDGE);
    g.fill(
      left + 24,
      y + 15,
      left + 24 + Math.round(barW * tab.percent(host::done)),
      y + 17,
      accent
    );

    if (visible) targets.add(
      new Target(
        left - 4,
        Math.max(y, y0),
        left + width + 4,
        Math.min(y + TAB_ROW_H, y1),
        () -> host.openTab(tab)
      )
    );
    return y + TAB_ROW_H;
  }

  /** A small pill ending at rightX; returns its width. */
  static int drawBadge(
    GuiGraphics g,
    Font font,
    int rightX,
    int y,
    Component text,
    int color
  ) {
    int w = font.width(text) + 6;
    g.fill(rightX - w, y, rightX, y + 10, color);
    g.drawString(font, text, rightX - w + 3, y + 1, 0xFF101318, false);
    return w;
  }

  /** "just now", "5m ago", "3h ago", "2d ago". */
  static Component ago(Instant at) {
    long minutes = Math.max(0, Duration.between(at, Instant.now()).toMinutes());
    if (minutes < 1) return Component.translatable(
      "screen.customizable_advancements.time.now"
    );
    if (minutes < 60) return Component.translatable(
      "screen.customizable_advancements.time.minutes",
      minutes
    );
    if (minutes < 60 * 24) return Component.translatable(
      "screen.customizable_advancements.time.hours",
      minutes / 60
    );
    return Component.translatable(
      "screen.customizable_advancements.time.days",
      minutes / (60 * 24)
    );
  }

  private static FormattedCharSequence trim(
    Font font,
    Component text,
    int width
  ) {
    return Language.getInstance().getVisualOrder(
      font.substrByWidth(text, Math.max(0, width))
    );
  }

  private static DisplayInfo display(AdvancementNode node) {
    return node.holder().value().display().orElseThrow();
  }
}
