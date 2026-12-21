package com.nexolith.customizableadvancements.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nexolith.customizableadvancements.api.TabStyle;
import com.nexolith.customizableadvancements.api.client.CustomToasts;
import com.nexolith.customizableadvancements.api.client.event.AdvancementScreenEvent;
import com.nexolith.customizableadvancements.client.AdvancementPages;
import com.nexolith.customizableadvancements.client.ClientConfig;
import com.nexolith.customizableadvancements.client.CriterionNames;
import com.nexolith.customizableadvancements.client.TabStyles;
import com.nexolith.customizableadvancements.client.hud.Pins;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSeenAdvancementsPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec2;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

public class ModAdvancementScreen
  extends Screen
  implements ClientAdvancements.Listener
{
  private static final int SIDEBAR_W = 130;
  private static final int DETAILS_W = 160;
  private static final int HEADER_H = 26;
  private static final int TABS_Y = 28;
  private static final int TAB_H = 24;
  private static final int NODE = 24;
  private static final int GROUP_H = 14;
  private static final int RESULT_H = 22;
  private static final int DASH = 4;

  private static final Set<String> COLLAPSED = new HashSet<>();

  private static final int BG = 0xFF0C0E12;
  private static final int PANEL = 0xFF12151B;
  private static final int EDGE = 0xFF232833;
  private static final int LOCKED = 0xFF4A505C;
  private static final int LOCKED_FILL = 0xFF1A1D23;
  private static final int TEXT = 0xFFFFFFFF;
  private static final int TEXT_DIM = 0xFF8A93A3;
  private static final int DONE_GREEN = 0xFF55FF88;

  private final ClientAdvancements advancements;
  private final @Nullable Screen parent;
  private final Map<AdvancementHolder, AdvTab> tabs = new LinkedHashMap<>();
  private final Map<AdvancementHolder, AdvancementProgress> progress =
    new HashMap<>();
  private List<AdvTab> orderedTabs = List.of();

  private @Nullable AdvTab selected;
  private @Nullable AdvancementNode focused;
  private @Nullable AdvancementNode hovered;
  private EditBox search;
  private String query = "";
  private boolean listening;
  private boolean dirty = true;
  private int styleGeneration = -1;
  private boolean pressed;
  private double dragDistance;
  private double sidebarScroll;
  private List<Row> rows = List.of();
  private boolean rowsDirty = true;
  private int lastWidth = -1;
  private int lastHeight = -1;
  private @Nullable Rect pinButton;
  private @Nullable Rect loreButton;

  private record Rect(int x0, int y0, int x1, int y1) {
    boolean contains(double x, double y) {
      return x >= x0 && x < x1 && y >= y0 && y < y1;
    }
  }

  private record Row(
    int y,
    int h,
    @Nullable AdvTab tab,
    @Nullable String group,
    @Nullable AdvancementNode result
  ) {}

  public ModAdvancementScreen(
    ClientAdvancements advancements,
    @Nullable Screen parent
  ) {
    super(Component.translatable("gui.advancements"));
    this.advancements = advancements;
    this.parent = parent;
  }

  // ---------- lifecycle ----------

  @Override
  protected void init() {
    if (!listening) {
      listening = true;
      advancements.setListener(this);
    }
    refreshTabs();

    Component hint = Component.translatable(
      "screen.customizable_advancements.advancements.search"
    );
    search = new EditBox(font, 8, 7, SIDEBAR_W - 16, 14, hint);
    search.setHint(hint.copy().withStyle(ChatFormatting.DARK_GRAY));
    search.setValue(query);
    search.setResponder(s -> {
      query = s.toLowerCase(Locale.ROOT);
      sidebarScroll = 0;
      rowsDirty = true;
    });
    addRenderableWidget(search);

    if (width != lastWidth || height != lastHeight) {
      tabs.values().forEach(t -> t.centered = false);
      lastWidth = width;
      lastHeight = height;
    }
    if (selected == null && !orderedTabs.isEmpty()) select(orderedTabs.get(0));
  }

  @Override
  public void removed() {
    advancements.setListener(null);
    listening = false;
    ClientPacketListener connection = minecraft.getConnection();
    if (connection != null) connection.send(
      ServerboundSeenAdvancementsPacket.closedScreen()
    );
  }

  @Override
  public void onClose() {
    minecraft.setScreen(parent);
  }

  private void select(AdvTab tab) {
    selected = tab;
    focused = null;
    hovered = null;
    advancements.setSelectedTab(tab.root.holder(), true);
  }

  private void refreshTabs() {
    boolean restyled = styleGeneration != TabStyles.generation();
    styleGeneration = TabStyles.generation();
    tabs.values().forEach(AdvTab::rebuild);
    if (restyled) tabs.values().forEach(t -> t.centered = false);
    List<AdvTab> list = new ArrayList<>(tabs.values());
    list.sort(Comparator.comparingInt(t -> t.style.order()));
    orderedTabs = list;
    dirty = false;
    rowsDirty = true;
  }

  // ---------- ClientAdvancements.Listener ----------

  @Override
  public void onAddAdvancementRoot(AdvancementNode node) {
    if (node.holder().value().display().isEmpty()) return;
    tabs.put(node.holder(), new AdvTab(node));
    dirty = true;
  }

  @Override
  public void onRemoveAdvancementRoot(AdvancementNode node) {
    AdvTab removed = tabs.remove(node.holder());
    dirty = true;
    if (removed == selected) {
      selected = tabs.isEmpty() ? null : tabs.values().iterator().next();
      focused = null;
    }
  }

  @Override
  public void onAddAdvancementTask(AdvancementNode node) {
    dirty = true;
  }

  @Override
  public void onRemoveAdvancementTask(AdvancementNode node) {
    dirty = true;
    if (node == focused) focused = null;
  }

  @Override
  public void onAdvancementsCleared() {
    tabs.clear();
    progress.clear();
    orderedTabs = List.of();
    rows = List.of();
    selected = null;
    focused = null;
    hovered = null;
  }

  @Override
  public void onUpdateAdvancementProgress(
    AdvancementNode node,
    AdvancementProgress p
  ) {
    progress.put(node.holder(), p);
  }

  @Override
  public void onSelectedTabChanged(@Nullable AdvancementHolder holder) {
    AdvTab tab = holder == null ? null : tabs.get(holder);
    if (tab != selected) {
      selected = tab;
      focused = null;
    }
  }

  // ---------- helpers ----------

  private int canvasX0() {
    return SIDEBAR_W;
  }

  private int canvasX1() {
    return focused != null ? width - DETAILS_W : width;
  }

  private int canvasY0() {
    return HEADER_H;
  }

  private boolean inCanvas(double mx, double my) {
    return (
      mx >= canvasX0() && mx < canvasX1() && my >= canvasY0() && my < height
    );
  }

  private static DisplayInfo display(AdvancementNode node) {
    return node.holder().value().display().orElseThrow();
  }

  /** Grid position: the style's manual override, else vanilla's automatic layout. */
  private static Vec2 grid(AdvTab tab, AdvancementNode node) {
    Vec2 manual = tab.style.positions().get(node.holder().id());
    if (manual != null) return manual;
    DisplayInfo d = display(node);
    return new Vec2(d.getX(), d.getY());
  }

  private static int nx(AdvTab tab, AdvancementNode node) {
    return Math.round(grid(tab, node).x * tab.style.spacing().x);
  }

  private static int ny(AdvTab tab, AdvancementNode node) {
    return Math.round(grid(tab, node).y * tab.style.spacing().y);
  }

  private boolean done(AdvancementNode node) {
    AdvancementProgress p = progress.get(node.holder());
    return p != null && p.isDone();
  }

  private boolean visible(AdvTab tab, AdvancementNode node) {
    if (
      node == tab.root || node == focused || !ClientConfig.HIDE_COMPLETED.get()
    ) return true;
    return !doneSubtree(node);
  }

  private boolean doneSubtree(AdvancementNode node) {
    if (
      node.holder().value().display().isPresent() && !done(node)
    ) return false;
    for (AdvancementNode child : node.children()) {
      if (!doneSubtree(child)) return false;
    }
    return true;
  }

  private boolean matches(AdvancementNode node) {
    if (query.isEmpty()) return true;
    DisplayInfo d = display(node);
    return (
      d.getTitle().getString().toLowerCase(Locale.ROOT).contains(query) ||
      d.getDescription().getString().toLowerCase(Locale.ROOT).contains(query)
    );
  }

  private static int darkTint(int color) {
    int r = ((color >> 16) & 0xFF) / 4,
      g = ((color >> 8) & 0xFF) / 4,
      b = (color & 0xFF) / 4;
    return 0xFF000000 | (r << 16) | (g << 8) | b;
  }

  private FormattedCharSequence trim(Component text, int width) {
    return Language.getInstance().getVisualOrder(
      font.substrByWidth(text, width)
    );
  }

  private void center(AdvTab tab) {
    tab.centered = true;
    if (tab.nodes.isEmpty()) return;

    int minX = Integer.MAX_VALUE,
      minY = Integer.MAX_VALUE,
      maxX = Integer.MIN_VALUE,
      maxY = Integer.MIN_VALUE;
    for (AdvancementNode n : tab.nodes) {
      minX = Math.min(minX, nx(tab, n));
      maxX = Math.max(maxX, nx(tab, n));
      minY = Math.min(minY, ny(tab, n));
      maxY = Math.max(maxY, ny(tab, n));
    }
    int w = canvasX1() - canvasX0(),
      h = height - canvasY0();
    int treeW = maxX - minX + NODE,
      treeH = maxY - minY + NODE;

    tab.zoom = 1f;
    tab.panX = treeW > w ? 20 - minX : (w - treeW) / 2.0 - minX;
    tab.panY = treeH > h ? 20 - minY : (h - treeH) / 2.0 - minY;
  }

  // ---------- rendering ----------

  @Override
  public void renderBackground(
    GuiGraphics g,
    int mx,
    int my,
    float partialTick
  ) {
    g.fill(0, 0, width, height, BG);
    g.fill(0, 0, SIDEBAR_W, height, PANEL);
    g.fill(SIDEBAR_W - 1, 0, SIDEBAR_W, height, EDGE);
  }

  @Override
  public void render(GuiGraphics g, int mx, int my, float partialTick) {
    if (dirty || styleGeneration != TabStyles.generation()) refreshTabs();
    if (rowsDirty) buildRows();

    super.render(g, mx, my, partialTick);
    renderSidebar(g, mx, my);

    if (selected == null) {
      hovered = null;
      g.drawCenteredString(
        font,
        Component.translatable("advancements.empty"),
        (SIDEBAR_W + width) / 2,
        height / 2,
        TEXT_DIM
      );
      return;
    }

    if (!selected.centered) center(selected);
    renderCanvas(g, mx, my);
    renderHeader(g);
    pinButton = null;
    loreButton = null;
    if (focused != null) renderDetails(g, mx, my);
    if (hovered != null && !pressed) renderNodeTooltip(g, hovered, mx, my);
  }

  /** Tabs (with group headers), or search results across every tab while searching. */
  private void buildRows() {
    rowsDirty = false;
    List<Row> out = new ArrayList<>();
    int y = 0;

    if (!query.isEmpty()) {
      for (AdvTab tab : orderedTabs) {
        for (AdvancementNode node : tab.nodes) {
          if (!matches(node)) continue;
          out.add(new Row(y, RESULT_H, tab, null, node));
          y += RESULT_H;
        }
      }
    } else {
      // Ungrouped tabs keep their place; a group sits where its first tab would
      List<Object> order = new ArrayList<>();
      Map<String, List<AdvTab>> groups = new LinkedHashMap<>();
      for (AdvTab tab : orderedTabs) {
        Optional<String> group = tab.style.group();
        if (group.isEmpty()) {
          order.add(tab);
          continue;
        }
        List<AdvTab> members = groups.get(group.get());
        if (members == null) {
          members = new ArrayList<>();
          groups.put(group.get(), members);
          order.add(group.get());
        }
        members.add(tab);
      }

      for (Object entry : order) {
        if (entry instanceof AdvTab tab) {
          out.add(new Row(y, TAB_H, tab, null, null));
          y += TAB_H;
          continue;
        }
        String group = (String) entry;
        out.add(new Row(y, GROUP_H, null, group, null));
        y += GROUP_H;
        if (COLLAPSED.contains(group)) continue;
        for (AdvTab tab : groups.get(group)) {
          out.add(new Row(y, TAB_H, tab, group, null));
          y += TAB_H;
        }
      }
    }

    rows = out;
    sidebarScroll = Mth.clamp(sidebarScroll, 0, maxSidebarScroll());
  }

  private double maxSidebarScroll() {
    if (rows.isEmpty()) return 0;
    Row last = rows.get(rows.size() - 1);
    return Math.max(0, last.y() + last.h() - (height - TABS_Y));
  }

  private void renderSidebar(GuiGraphics g, int mx, int my) {
    g.enableScissor(0, TABS_Y, SIDEBAR_W - 1, height);
    int top = TABS_Y - (int) sidebarScroll;

    for (Row row : rows) {
      int y = top + row.y();
      if (y + row.h() < TABS_Y || y > height) continue;
      boolean isHovered =
        mx < SIDEBAR_W && my >= Math.max(y, TABS_Y) && my < y + row.h();
      if (row.result() != null) renderResultRow(g, row, y, isHovered);
      else if (row.tab() != null) renderTabRow(g, row, y, isHovered);
      else renderGroupRow(g, row, y, isHovered);
    }

    if (rows.isEmpty() && !query.isEmpty()) g.drawString(
      font,
      Component.translatable(
        "screen.customizable_advancements.advancements.no_results"
      ),
      8,
      TABS_Y + 6,
      TEXT_DIM,
      false
    );
    g.disableScissor();
  }

  private void renderTabRow(GuiGraphics g, Row row, int y, boolean isHovered) {
    AdvTab tab = row.tab();
    boolean isSelected = tab == selected;
    int indent = row.group() != null ? 6 : 0;
    int accent = tab.style.accent(AdvancementType.TASK);

    if (isSelected) {
      g.fill(
        0,
        y,
        SIDEBAR_W - 1,
        y + TAB_H,
        (accent & 0x00FFFFFF) | 0x33000000
      );
      g.fill(0, y, 2, y + TAB_H, accent);
    } else if (isHovered) {
      g.fill(0, y, SIDEBAR_W - 1, y + TAB_H, 0x18FFFFFF);
    }

    DisplayInfo d = display(tab.root);
    g.renderFakeItem(d.getIcon(), 6 + indent, y + 4);
    g.drawString(
      font,
      trim(d.getTitle(), SIDEBAR_W - 34 - indent),
      26 + indent,
      y + 4,
      isSelected ? TEXT : TEXT_DIM,
      false
    );

    int barW = SIDEBAR_W - 34 - indent;
    g.fill(26 + indent, y + 16, 26 + indent + barW, y + 18, EDGE);
    g.fill(
      26 + indent,
      y + 16,
      26 + indent + Math.round(barW * tab.percent(this::done)),
      y + 18,
      accent
    );
  }

  private void renderGroupRow(
    GuiGraphics g,
    Row row,
    int y,
    boolean isHovered
  ) {
    if (isHovered) g.fill(0, y, SIDEBAR_W - 1, y + row.h(), 0x18FFFFFF);
    boolean open = !COLLAPSED.contains(row.group());
    Component label = Component.literal(open ? "▼ " : "▶ ").append(
      Component.translatableWithFallback(row.group(), row.group())
    );
    g.drawString(font, trim(label, SIDEBAR_W - 12), 6, y + 3, TEXT_DIM, false);
  }

  private void renderResultRow(
    GuiGraphics g,
    Row row,
    int y,
    boolean isHovered
  ) {
    AdvancementNode node = row.result();
    DisplayInfo d = display(node);
    if (node == focused) {
      int accent = row.tab().style.accent(node.holder().id(), d.getType());
      g.fill(
        0,
        y,
        SIDEBAR_W - 1,
        y + row.h(),
        (accent & 0x00FFFFFF) | 0x33000000
      );
      g.fill(0, y, 2, y + row.h(), accent);
    } else if (isHovered) {
      g.fill(0, y, SIDEBAR_W - 1, y + row.h(), 0x18FFFFFF);
    }

    g.renderFakeItem(d.getIcon(), 6, y + 3);
    g.drawString(
      font,
      trim(d.getTitle(), SIDEBAR_W - 34),
      26,
      y + 3,
      done(node) ? DONE_GREEN : TEXT,
      false
    );
    g.drawString(
      font,
      trim(display(row.tab().root).getTitle(), SIDEBAR_W - 34),
      26,
      y + 12,
      TEXT_DIM,
      false
    );
  }

  /** Opens a result's tab, focuses the node and centers the view on it. */
  private void jumpTo(AdvTab tab, AdvancementNode node) {
    if (tab != selected) select(tab);
    focused = node;
    int w = canvasX1() - canvasX0(),
      h = height - canvasY0();
    tab.panX = w / 2.0 - (nx(tab, node) + NODE / 2.0) * tab.zoom;
    tab.panY = h / 2.0 - (ny(tab, node) + NODE / 2.0) * tab.zoom;
    tab.centered = true;
  }

  private void renderHeader(GuiGraphics g) {
    int x0 = canvasX0(),
      x1 = canvasX1();
    TabStyle style = selected.style;
    g.fill(x0, 0, x1, HEADER_H, PANEL);
    g.fill(x0, HEADER_H - 1, x1, HEADER_H, EDGE);
    g.drawString(
      font,
      trim(display(selected.root).getTitle(), x1 - x0 - 120),
      x0 + 10,
      9,
      style.titleColor().orElse(TEXT),
      false
    );

    long doneCount = selected.nodes.stream().filter(this::done).count();
    int total = Math.max(1, selected.nodes.size());
    String stats =
      doneCount +
      " / " +
      selected.nodes.size() +
      "   " +
      Math.round((100f * doneCount) / total) +
      "%";
    g.drawString(
      font,
      stats,
      x1 - 10 - font.width(stats),
      9,
      style.accent(AdvancementType.TASK),
      false
    );
  }

  private void renderCanvas(GuiGraphics g, int mx, int my) {
    AdvTab tab = selected;
    int x0 = canvasX0(),
      y0 = canvasY0(),
      x1 = canvasX1(),
      y1 = height;
    PoseStack pose = g.pose();

    g.enableScissor(x0, y0, x1, y1);
    renderTabBackground(g, tab, x0, y0, x1, y1);

    pose.pushPose();
    pose.translate(x0 + tab.panX, y0 + tab.panY, 0);
    pose.scale(tab.zoom, tab.zoom, 1f);

    for (AdvancementNode node : tab.nodes) {
      AdvancementNode parentNode = node.parent();
      if (
        parentNode == null ||
        parentNode.holder().value().display().isEmpty() ||
        !visible(tab, node)
      ) continue;
      int color = done(node)
        ? tab.style
            .lineDoneColor()
            .orElse(
              (tab.style.accent(node.holder().id(), display(node).getType()) &
                  0x00FFFFFF) |
                0xC0000000
            )
        : tab.style.lineColor();
      drawConnector(
        g,
        tab,
        parentNode,
        node,
        color,
        tab.style.dashLocked() && !done(node)
      );
    }

    hovered = null;
    boolean mouseIn = inCanvas(mx, my);
    double cmx = (mx - x0 - tab.panX) / tab.zoom;
    double cmy = (my - y0 - tab.panY) / tab.zoom;

    for (AdvancementNode node : tab.nodes) {
      if (!visible(tab, node)) continue;
      int x = nx(tab, node),
        y = ny(tab, node);
      drawNode(g, tab, node, display(node), x, y);
      if (
        mouseIn && cmx >= x && cmx < x + NODE && cmy >= y && cmy < y + NODE
      ) hovered = node;
    }

    pose.popPose();
    g.disableScissor();
  }

  private void renderTabBackground(
    GuiGraphics g,
    AdvTab tab,
    int x0,
    int y0,
    int x1,
    int y1
  ) {
    TabStyle style = tab.style;
    g.fill(x0, y0, x1, y1, style.backgroundColor());

    if (style.layers().isEmpty()) {
      display(tab.root)
        .getBackground()
        .ifPresent(texture ->
          drawLayer(g, tab, TabStyle.Layer.tiled(texture, 16), x0, y0, x1, y1)
        );
    } else {
      for (TabStyle.Layer layer : style.layers())
        drawLayer(g, tab, layer, x0, y0, x1, y1);
    }

    int alpha = Math.round(style.darken() * 255);
    if (alpha > 0) g.fill(x0, y0, x1, y1, (alpha << 24) | 0x080A0E);
  }

  private void drawLayer(
    GuiGraphics g,
    AdvTab tab,
    TabStyle.Layer layer,
    int x0,
    int y0,
    int x1,
    int y1
  ) {
    ResourceLocation texture = layer.texture();
    RenderSystem.enableBlend();
    g.setColor(1f, 1f, 1f, layer.alpha());

    if (layer.stretch()) {
      g.blit(texture, x0, y0, 0, 0, x1 - x0, y1 - y0, x1 - x0, y1 - y0);
    } else {
      float scale = 1f + (tab.zoom - 1f) * layer.parallax();
      int size = Math.max(4, Math.round(layer.tileSize() * scale));
      double time = Util.getMillis() / 1000.0;
      double ox = tab.panX * layer.parallax() + time * layer.scroll().x;
      double oy = tab.panY * layer.parallax() + time * layer.scroll().y;
      int startX = x0 + (int) Mth.positiveModulo(ox, size) - size;
      int startY = y0 + (int) Mth.positiveModulo(oy, size) - size;
      for (int ty = startY; ty < y1; ty += size) {
        for (int tx = startX; tx < x1; tx += size) {
          g.blit(texture, tx, ty, 0, 0, size, size, size, size);
        }
      }
    }

    g.setColor(1f, 1f, 1f, 1f);
    RenderSystem.disableBlend();
  }

  private static void drawConnector(
    GuiGraphics g,
    AdvTab tab,
    AdvancementNode from,
    AdvancementNode to,
    int color,
    boolean dashed
  ) {
    int w = tab.style.lineWidth();
    int lo = w / 2,
      hi = w - lo;
    int px = nx(tab, from) + NODE / 2,
      py = ny(tab, from) + NODE / 2;
    int cx = nx(tab, to) + NODE / 2,
      cy = ny(tab, to) + NODE / 2;

    switch (tab.style.lineStyle()) {
      case STRAIGHT -> {
        int steps = Math.max(1, Math.max(Math.abs(cx - px), Math.abs(cy - py)));
        for (int i = 0; i <= steps; i++) {
          if (dashed && (i / DASH) % 2 == 1) continue;
          float t = i / (float) steps;
          dot(
            g,
            px + Math.round((cx - px) * t),
            py + Math.round((cy - py) * t),
            lo,
            hi,
            color
          );
        }
      }
      case CURVED -> {
        // Cubic bezier, leaving the parent and entering the child horizontally
        float midX = (px + cx) / 2f;
        int steps = Math.max(1, Math.abs(cx - px) + Math.abs(cy - py));
        for (int i = 0; i <= steps; i++) {
          if (dashed && (i / DASH) % 2 == 1) continue;
          float t = i / (float) steps,
            u = 1 - t;
          float x =
            u * u * u * px +
            3 * u * u * t * midX +
            3 * u * t * t * midX +
            t * t * t * cx;
          float y =
            u * u * u * py +
            3 * u * u * t * py +
            3 * u * t * t * cy +
            t * t * t * cy;
          dot(g, Math.round(x), Math.round(y), lo, hi, color);
        }
      }
      case ELBOW -> {
        int mid = nx(tab, to) - Math.round(tab.style.spacing().x - NODE) / 2;
        hLine(g, px, mid, py, lo, hi, color, dashed);
        vLine(g, mid, py, cy, lo, hi, color, dashed);
        hLine(g, mid, cx, cy, lo, hi, color, dashed);
      }
    }
  }

  private static void dot(
    GuiGraphics g,
    int x,
    int y,
    int lo,
    int hi,
    int color
  ) {
    g.fill(x - lo, y - lo, x + hi, y + hi, color);
  }

  private static void hLine(
    GuiGraphics g,
    int x0,
    int x1,
    int y,
    int lo,
    int hi,
    int color,
    boolean dashed
  ) {
    int a = Math.min(x0, x1),
      b = Math.max(x0, x1) + hi;
    if (!dashed) {
      g.fill(a, y - lo, b, y + hi, color);
      return;
    }
    for (int x = a; x < b; x += DASH * 2) {
      g.fill(x, y - lo, Math.min(x + DASH, b), y + hi, color);
    }
  }

  private static void vLine(
    GuiGraphics g,
    int x,
    int y0,
    int y1,
    int lo,
    int hi,
    int color,
    boolean dashed
  ) {
    int a = Math.min(y0, y1),
      b = Math.max(y0, y1) + hi;
    if (!dashed) {
      g.fill(x - lo, a, x + hi, b, color);
      return;
    }
    for (int y = a; y < b; y += DASH * 2) {
      g.fill(x - lo, y, x + hi, Math.min(y + DASH, b), color);
    }
  }

  private void drawNode(
    GuiGraphics g,
    AdvTab tab,
    AdvancementNode node,
    DisplayInfo d,
    int x,
    int y
  ) {
    boolean isDone = done(node);
    int accent = tab.style.accent(node.holder().id(), d.getType());
    var sprites = tab.style.frame(node.holder().id(), d.getType());

    if (sprites.isPresent()) {
      ResourceLocation texture = isDone
        ? sprites.get().obtained()
        : sprites.get().locked().orElse(sprites.get().obtained());
      boolean grey = !isDone && sprites.get().locked().isEmpty();
      RenderSystem.enableBlend();
      if (grey) g.setColor(0.45f, 0.45f, 0.45f, 1f);
      g.blit(texture, x, y, 0, 0, NODE, NODE, NODE, NODE);
      g.setColor(1f, 1f, 1f, 1f);
      RenderSystem.disableBlend();
    } else {
      drawProceduralFrame(
        g,
        d.getType(),
        x,
        y,
        isDone ? accent : LOCKED,
        isDone ? darkTint(accent) : LOCKED_FILL
      );
    }

    g.renderFakeItem(d.getIcon(), x + 4, y + 4);
    if (Pins.isPinned(node.holder().id())) {
      g.pose().pushPose();
      g.pose().translate(0, 0, 200);
      g.fill(x + NODE - 6, y + 2, x + NODE - 2, y + 6, TEXT);
      g.pose().popPose();
    }
    if (node == focused) g.renderOutline(
      x - 4,
      y - 4,
      NODE + 8,
      NODE + 8,
      TEXT
    );

    if (!matches(node)) {
      g.pose().pushPose();
      g.pose().translate(0, 0, 250);
      g.fill(x - 3, y - 3, x + NODE + 3, y + NODE + 3, 0xC00C0E12);
      g.pose().popPose();
    }
  }

  private static void drawProceduralFrame(
    GuiGraphics g,
    AdvancementType type,
    int x,
    int y,
    int border,
    int fill
  ) {
    switch (type) {
      case TASK -> {
        g.fill(x, y, x + NODE, y + NODE, border);
        g.fill(x + 2, y + 2, x + NODE - 2, y + NODE - 2, fill);
      }
      case GOAL -> {
        chamfered(g, x, y, NODE, 6, border);
        chamfered(g, x + 2, y + 2, NODE - 4, 5, fill);
      }
      case CHALLENGE -> {
        g.fill(x - 2, y - 2, x + 3, y + 3, border);
        g.fill(x + NODE - 3, y - 2, x + NODE + 2, y + 3, border);
        g.fill(x - 2, y + NODE - 3, x + 3, y + NODE + 2, border);
        g.fill(x + NODE - 3, y + NODE - 3, x + NODE + 2, y + NODE + 2, border);
        g.fill(x, y, x + NODE, y + NODE, border);
        g.fill(x + 2, y + 2, x + NODE - 2, y + NODE - 2, fill);
        g.renderOutline(
          x + 3,
          y + 3,
          NODE - 6,
          NODE - 6,
          (border & 0x00FFFFFF) | 0x80000000
        );
      }
    }
  }

  private static void chamfered(
    GuiGraphics g,
    int x,
    int y,
    int size,
    int cut,
    int color
  ) {
    g.fill(x + cut, y, x + size - cut, y + size, color);
    g.fill(x, y + cut, x + size, y + size - cut, color);
    g.fill(
      x + cut / 2,
      y + cut / 2,
      x + size - cut / 2,
      y + size - cut / 2,
      color
    );
  }

  private void renderNodeTooltip(
    GuiGraphics g,
    AdvancementNode node,
    int mx,
    int my
  ) {
    DisplayInfo d = display(node);
    List<FormattedCharSequence> lines = new ArrayList<>();
    lines.add(
      d
        .getTitle()
        .copy()
        .withColor(
          selected.style.accent(node.holder().id(), d.getType()) & 0x00FFFFFF
        )
        .getVisualOrderText()
    );
    lines.addAll(font.split(d.getDescription(), 180));

    AdvancementProgress p = progress.get(node.holder());
    if (p != null && !p.isDone()) {
      Component text = p.getProgressText();
      if (text != null) lines.add(
        text.copy().withStyle(ChatFormatting.GRAY).getVisualOrderText()
      );
    }
    g.renderTooltip(font, lines, mx, my);
  }

  private void renderDetails(GuiGraphics g, int mx, int my) {
    AdvancementNode node = focused;
    DisplayInfo d = display(node);
    int x0 = width - DETAILS_W,
      x = x0 + 10,
      w = DETAILS_W - 20;
    int accent = selected.style.accent(node.holder().id(), d.getType());
    boolean isDone = done(node);

    g.fill(x0, 0, width, height, PANEL);
    g.fill(x0, 0, x0 + 1, height, EDGE);

    g.pose().pushPose();
    g.pose().translate(x, 10, 0);
    g.pose().scale(2f, 2f, 1f);
    g.renderFakeItem(d.getIcon(), 0, 0);
    g.pose().popPose();

    g.drawString(
      font,
      Component.translatable(
        "advancement.customizable_advancements.type." +
          d.getType().getSerializedName()
      ),
      x + 40,
      13,
      accent,
      false
    );
    g.drawString(
      font,
      Component.translatable(
        isDone
          ? "advancement.customizable_advancements.complete"
          : "advancement.customizable_advancements.incomplete"
      ),
      x + 40,
      25,
      isDone ? DONE_GREEN : TEXT_DIM,
      false
    );

    int y = 52;
    for (FormattedCharSequence line : font.split(d.getTitle(), w)) {
      g.drawString(font, line, x, y, TEXT, false);
      y += 10;
    }
    y += 4;
    for (FormattedCharSequence line : font.split(d.getDescription(), w)) {
      g.drawString(font, line, x, y, TEXT_DIM, false);
      y += 10;
    }
    y += 8;

    AdvancementProgress p = progress.get(node.holder());
    float pct = p == null ? 0f : p.getPercent();
    g.fill(x, y, x + w, y + 3, EDGE);
    g.fill(x, y, x + Math.round(w * pct), y + 3, accent);
    y += 12;

    pinButton = drawButton(
      g,
      x,
      y,
      Component.translatable(
        Pins.isPinned(node.holder().id())
          ? "advancement.customizable_advancements.unpin"
          : "advancement.customizable_advancements.pin"
      ),
      accent,
      mx,
      my
    );
    if (!AdvancementPages.get(node.holder().id()).isEmpty()) loreButton =
      drawButton(
        g,
        pinButton.x1() + 4,
        y,
        Component.translatable("advancement.customizable_advancements.lore"),
        accent,
        mx,
        my
      );
    y += 20;

    // Other mods' details
    y = NeoForge.EVENT_BUS.post(
      new AdvancementScreenEvent.RenderDetails(this, node, g, x, y, w, mx, my)
    ).getY();

    if (p == null) return;

    g.drawString(
      font,
      Component.translatable("advancement.customizable_advancements.criteria"),
      x,
      y,
      TEXT,
      false
    );
    y += 12;

    List<String> completed = new ArrayList<>();
    p.getCompletedCriteria().forEach(completed::add);
    List<String> remaining = new ArrayList<>();
    p.getRemainingCriteria().forEach(remaining::add);

    int total = completed.size() + remaining.size();
    int shown = 0;
    for (int i = 0; i < total; i++) {
      if (y > height - 22 && i < total - 1) {
        g.drawString(
          font,
          "+" + (total - shown) + " more",
          x,
          y,
          TEXT_DIM,
          false
        );
        break;
      }
      boolean c = i < completed.size();
      String name = CriterionNames.get(
        node,
        c ? completed.get(i) : remaining.get(i - completed.size())
      );
      g.drawString(
        font,
        (c ? "✔ " : "✘ ") + font.plainSubstrByWidth(name, w - 12),
        x,
        y,
        c ? DONE_GREEN : TEXT_DIM,
        false
      );
      y += 10;
      shown++;
    }
  }

  private Rect drawButton(
    GuiGraphics g,
    int x,
    int y,
    Component label,
    int accent,
    int mx,
    int my
  ) {
    Rect r = new Rect(x, y, x + font.width(label) + 10, y + 14);
    boolean hover = r.contains(mx, my);
    g.fill(
      r.x0(),
      r.y0(),
      r.x1(),
      r.y1(),
      (accent & 0x00FFFFFF) | (hover ? 0x55000000 : 0x22000000)
    );
    g.renderOutline(r.x0(), r.y0(), r.x1() - r.x0(), r.y1() - r.y0(), accent);
    g.drawString(font, label, x + 5, y + 3, TEXT, false);
    return r;
  }

  private void togglePin(AdvancementNode node) {
    playClick();
    if (!Pins.toggle(node.holder().id())) CustomToasts.show(
      new ItemStack(Items.BARRIER),
      Component.translatable("toast.customizable_advancements.tracker_full"),
      Component.translatable(
        "toast.customizable_advancements.tracker_full.desc",
        Pins.MAX
      ),
      0xFFFF5555
    );
  }

  private void openLore(AdvancementNode node) {
    playClick();
    DisplayInfo d = display(node);
    minecraft.setScreen(
      new LoreScreen(
        this,
        d.getTitle(),
        AdvancementPages.get(node.holder().id()),
        selected.style.accent(node.holder().id(), d.getType())
      )
    );
  }

  private void playClick() {
    minecraft
      .getSoundManager()
      .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
  }

  // ---------- input ----------

  @Override
  public boolean mouseClicked(double mx, double my, int button) {
    if (super.mouseClicked(mx, my, button)) return true;
    setFocused(null);

    if (focused != null && mx >= width - DETAILS_W) {
      if (pinButton != null && pinButton.contains(mx, my)) {
        togglePin(focused);
      } else if (loreButton != null && loreButton.contains(mx, my)) {
        openLore(focused);
      } else {
        NeoForge.EVENT_BUS.post(
          new AdvancementScreenEvent.DetailsClicked(
            this,
            focused,
            mx,
            my,
            button
          )
        );
      }
      return true;
    }

    if (mx < SIDEBAR_W && my >= TABS_Y) {
      double ry = my - TABS_Y + sidebarScroll;
      for (Row row : rows) {
        if (ry < row.y() || ry >= row.y() + row.h()) continue;
        if (row.result() != null) {
          jumpTo(row.tab(), row.result());
        } else if (row.tab() != null) {
          select(row.tab());
        } else {
          if (!COLLAPSED.remove(row.group())) COLLAPSED.add(row.group());
          rowsDirty = true;
        }
        return true;
      }
      return false;
    }

    if (button == 0 && selected != null && inCanvas(mx, my)) {
      pressed = true;
      dragDistance = 0;
      return true;
    }
    return false;
  }

  @Override
  public boolean mouseDragged(
    double mx,
    double my,
    int button,
    double dx,
    double dy
  ) {
    if (pressed && selected != null) {
      selected.panX += dx;
      selected.panY += dy;
      dragDistance += Math.abs(dx) + Math.abs(dy);
      return true;
    }
    return super.mouseDragged(mx, my, button, dx, dy);
  }

  @Override
  public boolean mouseReleased(double mx, double my, int button) {
    if (pressed && button == 0) {
      pressed = false;
      if (dragDistance < 3) focused = hovered == focused ? null : hovered;
      return true;
    }
    return super.mouseReleased(mx, my, button);
  }

  @Override
  public boolean mouseScrolled(
    double mx,
    double my,
    double scrollX,
    double scrollY
  ) {
    if (mx < SIDEBAR_W) {
      sidebarScroll = Mth.clamp(
        sidebarScroll - scrollY * 12,
        0,
        maxSidebarScroll()
      );
      return true;
    }
    if (selected != null && inCanvas(mx, my)) {
      float old = selected.zoom;
      float zoom = Mth.clamp(
        old * (scrollY > 0 ? 1.15f : 1f / 1.15f),
        0.4f,
        2.5f
      );
      double cx = mx - canvasX0(),
        cy = my - canvasY0();
      selected.panX = cx - ((cx - selected.panX) * zoom) / old;
      selected.panY = cy - ((cy - selected.panY) * zoom) / old;
      selected.zoom = zoom;
      return true;
    }
    return false;
  }

  @Override
  public boolean keyPressed(int key, int scan, int modifiers) {
    if (
      !search.isFocused() &&
      minecraft.options.keyAdvancements.matches(key, scan)
    ) {
      onClose();
      return true;
    }
    return super.keyPressed(key, scan, modifiers);
  }
}
