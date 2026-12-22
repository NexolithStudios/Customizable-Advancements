package com.nexolith.customizableadvancements.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nexolith.customizableadvancements.api.TabStyle;
import com.nexolith.customizableadvancements.api.client.CustomToasts;
import com.nexolith.customizableadvancements.api.client.event.AdvancementScreenEvent;
import com.nexolith.customizableadvancements.client.AdvancementPages;
import com.nexolith.customizableadvancements.client.ClientConfig;
import com.nexolith.customizableadvancements.client.CriterionNames;
import com.nexolith.customizableadvancements.client.SeenTracker;
import com.nexolith.customizableadvancements.client.TabStyles;
import com.nexolith.customizableadvancements.client.hud.Pins;
import com.nexolith.customizableadvancements.client.render.LineRenderer;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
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
import net.minecraft.advancements.CriterionProgress;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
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
import org.lwjgl.glfw.GLFW;

public class ModAdvancementScreen
  extends Screen
  implements ClientAdvancements.Listener
{
  private static final int SIDEBAR_W = 130;
  private static final int DETAILS_W = 160;
  private static final int HEADER_H = 26;
  private static final int TABS_Y = 28;
  private static final int TAB_H = 24;
  private static final int FOOTER_H = 22;
  private static final int NODE = 24;
  private static final int GROUP_H = 14;
  private static final int RESULT_H = 22;
  private static final float DASH = 4f;
  private static final float MIN_ZOOM = 0.25f;
  private static final float MAX_ZOOM = 2.5f;
  /** Smallest zoom used when a tab is first shown; the Fit button goes down to MIN_ZOOM. */
  private static final float AUTO_FIT_ZOOM = 0.6f;
  private static final float ZOOM_STEP = 1.15f;
  private static final int MINIMAP_W = 110;
  private static final int MINIMAP_H = 80;
  private static final int PAN_STEP = 48;
  private static final int OVERVIEW_H = 20;
  private static final long BURST_MS = 900L;
  private static final int MAX_BURSTS = 12;
  private static final int NEW_COLOR = 0xFFFFD24A;

  /** Collapsed sidebar groups, kept while the game runs. */
  private static final Set<String> COLLAPSED = new HashSet<>();
  /** Camera per tab root, kept while the game runs (see the rememberView setting). */
  private static final Map<ResourceLocation, View> VIEWS = new HashMap<>();

  private static final int BG = 0xFF0C0E12;
  private static final int PANEL = 0xFF12151B;
  private static final int EDGE = 0xFF232833;
  private static final int LOCKED = 0xFF4A505C;
  private static final int LOCKED_FILL = 0xFF1A1D23;
  private static final int TEXT = 0xFFFFFFFF;
  private static final int TEXT_DIM = 0xFF8A93A3;
  private static final int DONE_GREEN = 0xFF55FF88;

  private static final DateTimeFormatter DATE_FORMAT =
    DateTimeFormatter.ofLocalizedDateTime(
      FormatStyle.MEDIUM,
      FormatStyle.SHORT
    ).withZone(ZoneId.systemDefault());

  private final ClientAdvancements advancements;
  private final @Nullable Screen parent;
  private final Map<AdvancementHolder, AdvTab> tabs = new LinkedHashMap<>();
  private final Map<AdvancementHolder, AdvancementProgress> progress =
    new HashMap<>();
  private List<AdvTab> orderedTabs = List.of();

  private @Nullable AdvTab selected;
  private @Nullable AdvancementNode focused;
  private @Nullable AdvancementNode hovered;
  private @Nullable ResourceLocation pendingFocus;
  private @Nullable Set<AdvancementHolder> replayed;
  private EditBox search;
  private String query = "";
  private boolean listening;
  private boolean dirty = true;
  private int styleGeneration = -1;
  private boolean initialized;
  private int lastWidth;
  private int lastHeight;
  private long lastFrame;

  private boolean pressed;
  private boolean minimapDragging;
  private double dragDistance;
  private double sidebarScroll;
  private List<Row> rows = List.of();
  private boolean rowsDirty = true;
  private double detailsScroll;
  private int detailsListHeight;
  private @Nullable AdvancementNode detailsFor;

  private @Nullable Rect pinButton;
  private @Nullable Rect loreButton;
  private @Nullable Rect zoomOutButton;
  private @Nullable Rect zoomInButton;
  private @Nullable Rect fitButton;
  private @Nullable Rect hideDoneButton;
  private @Nullable Rect editButton;
  private @Nullable Rect exportButton;
  private @Nullable Rect resetButton;
  private @Nullable Rect doneEditingButton;
  private @Nullable Minimap minimap;

  private boolean overview;
  private boolean overviewOnOpen;
  private final OverviewPanel overviewPanel = new OverviewPanel(
    new OverviewHost()
  );
  private SearchQuery searchQuery = SearchQuery.EMPTY;
  private final Map<AdvancementNode, Boolean> matchCache = new HashMap<>();
  /** Completion time per advancement until its progress changes (empty: not done). */
  private final Map<AdvancementNode, Optional<Instant>> completedCache =
    new HashMap<>();
  /** Sidebar badge count per tab until progress or the seen state changes. */
  private final Map<AdvTab, Integer> unseenCache = new HashMap<>();
  /** When each tab was last viewed (cached from SeenTracker). */
  private final Map<ResourceLocation, Long> seenAt = new HashMap<>();
  /** When each tab visited during this screen was last viewed before that visit. */
  private final Map<ResourceLocation, Long> visitBaseline = new HashMap<>();
  private @Nullable AdvTab visitedTab;
  private final List<Burst> bursts = new ArrayList<>();
  private boolean editing;
  private @Nullable AdvancementNode draggingNode;
  private double dragOffsetX;
  private double dragOffsetY;

  /** An unlock animation on one node, starting at start (it may be in the future). */
  private record Burst(AdvancementNode node, long start) {}

  private record Rect(int x0, int y0, int x1, int y1) {
    boolean contains(double x, double y) {
      return x >= x0 && x < x1 && y >= y0 && y < y1;
    }
  }

  /** A sidebar row: the Overview, a tab (group set if inside one), a group header, or a search result. */
  private record Row(
    int y,
    int h,
    @Nullable AdvTab tab,
    @Nullable String group,
    @Nullable AdvancementNode result,
    boolean overview
  ) {
    Row(
      int y,
      int h,
      @Nullable AdvTab tab,
      @Nullable String group,
      @Nullable AdvancementNode result
    ) {
      this(y, h, tab, group, result, false);
    }
  }

  private record View(double panX, double panY, float zoom) {}

  /** Where the minimap was drawn, to turn clicks on it back into tree positions. */
  private record Minimap(
    Rect rect,
    float scale,
    int minX,
    int minY,
    int offsetX,
    int offsetY
  ) {}

  private record Bounds(int minX, int minY, int maxX, int maxY) {
    int width() {
      return maxX - minX + NODE;
    }

    int height() {
      return maxY - minY + NODE;
    }
  }

  public ModAdvancementScreen(
    ClientAdvancements advancements,
    @Nullable Screen parent
  ) {
    this(advancements, parent, null);
  }

  /** Opens on the given advancement (centered, details shown) if the player can see it. */
  public ModAdvancementScreen(
    ClientAdvancements advancements,
    @Nullable Screen parent,
    @Nullable ResourceLocation focusOnOpen
  ) {
    super(Component.translatable("gui.advancements"));
    this.advancements = advancements;
    this.parent = parent;
    this.pendingFocus = focusOnOpen;
  }

  // ---------- lifecycle ----------

  @Override
  protected void init() {
    if (!listening) {
      // Re-attaching (e.g. back from the lore screen) replays every root; tabs that
      // aren't replayed were removed while we weren't listening.
      listening = true;
      replayed = new HashSet<>();
      advancements.setListener(this);
      tabs.keySet().retainAll(replayed);
      replayed = null;
      if (selected != null && !tabs.containsValue(selected)) selected = null;
    }
    refreshTabs();

    Component hint = Component.translatable(
      "screen.customizable_advancements.advancements.search"
    );
    search = new EditBox(font, 8, 7, SIDEBAR_W - 16, 14, hint);
    search.setHint(hint.copy().withStyle(ChatFormatting.DARK_GRAY));
    search.setTooltip(
      Tooltip.create(
        Component.translatable(
          "screen.customizable_advancements.advancements.search.help"
        )
      )
    );
    search.setTooltipDelay(Duration.ofMillis(700));
    search.setValue(query);
    search.setResponder(s -> {
      query = s.toLowerCase(Locale.ROOT);
      searchQuery = SearchQuery.parse(s);
      sidebarScroll = 0;
      rowsDirty = true;
      matchCache.clear();
    });
    addRenderableWidget(search);

    // Recenter after a resize, but not when coming back from the lore screen
    if (initialized && (width != lastWidth || height != lastHeight)) {
      tabs.values().forEach(t -> t.centered = false);
    }
    initialized = true;
    lastWidth = width;
    lastHeight = height;
    lastFrame = Util.getMillis();

    if (selected == null && !orderedTabs.isEmpty()) select(orderedTabs.get(0));
    if (pendingFocus != null) {
      openOn(pendingFocus);
      pendingFocus = null;
    }
    if (overviewOnOpen) {
      overviewOnOpen = false;
      openOverview();
    }
  }

  /** Opens on the Overview page instead of a tab; call before the screen is shown. */
  public void showOverviewOnOpen() {
    overviewOnOpen = true;
  }

  @Override
  public void removed() {
    if (!overview && visitedTab != null) markSeen(visitedTab);
    saveViews();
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
    overview = false;
    focused = null;
    hovered = null;
    draggingNode = null;
    advancements.setSelectedTab(tab.root.holder(), true);
  }

  private void refreshTabs() {
    boolean restyled = styleGeneration != TabStyles.generation();
    styleGeneration = TabStyles.generation();
    tabs.values().forEach(AdvTab::rebuild);
    if (restyled && initialized) tabs.values().forEach(t -> t.centered = false);
    List<AdvTab> list = new ArrayList<>(tabs.values());
    list.sort(Comparator.comparingInt(t -> t.style.order()));
    orderedTabs = list;
    dirty = false;
    rowsDirty = true;
    completedCache.clear();
    invalidateDerived();
    if (
      focused != null && (selected == null || !selected.nodes.contains(focused))
    ) focused = null;
  }

  private void saveViews() {
    if (!ClientConfig.REMEMBER_VIEW.get()) return;
    for (AdvTab tab : tabs.values()) {
      if (tab.centered) VIEWS.put(
        tab.root.holder().id(),
        new View(tab.targetX(), tab.targetY(), tab.targetZoom())
      );
    }
  }

  /** Selects the advancement's tab and centers on it, if it's in a loaded tab. */
  private void openOn(ResourceLocation id) {
    AdvancementNode node = advancements.getTree().get(id);
    if (node == null || node.holder().value().display().isEmpty()) return;
    AdvTab tab = tabs.get(node.root().holder());
    if (tab == null || !tab.nodes.contains(node)) return;
    jumpTo(tab, node, false);
  }

  // ---------- ClientAdvancements.Listener ----------

  @Override
  public void onAddAdvancementRoot(AdvancementNode node) {
    if (node.holder().value().display().isEmpty()) return;
    if (replayed != null) replayed.add(node.holder());
    AdvTab existing = tabs.get(node.holder());
    if (existing != null && existing.root == node) {
      // Same tab replayed: keep its camera and the selection
      dirty = true;
      return;
    }
    AdvTab tab = new AdvTab(node);
    View view = ClientConfig.REMEMBER_VIEW.get()
      ? VIEWS.get(node.holder().id())
      : null;
    if (view != null) {
      tab.setView(view.panX(), view.panY(), view.zoom());
      tab.centered = true;
    }
    tabs.put(node.holder(), tab);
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
    boolean wasDone = done(node);
    progress.put(node.holder(), p);
    completedCache.remove(node);
    invalidateDerived();
    // Completed while looking at its tab (not during the replay when the screen opens)
    if (
      replayed == null &&
      !wasDone &&
      p.isDone() &&
      !overview &&
      selected != null &&
      node.root() == selected.root
    ) celebrate(List.of(node));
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

  private int canvasWidth() {
    return canvasX1() - canvasX0();
  }

  private int canvasHeight() {
    return height - canvasY0();
  }

  private boolean inCanvas(double mx, double my) {
    return (
      mx >= canvasX0() && mx < canvasX1() && my >= canvasY0() && my < height
    );
  }

  private boolean overMinimap(double mx, double my) {
    return minimap != null && minimap.rect().contains(mx, my);
  }

  private static DisplayInfo display(AdvancementNode node) {
    return node.holder().value().display().orElseThrow();
  }

  /** Grid position: the style's manual override, else vanilla's automatic layout. */
  private static Vec2 grid(AdvTab tab, AdvancementNode node) {
    return tab.grid(node);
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

  /** When the advancement was completed: its last criterion's date. */
  private @Nullable Instant completedAt(AdvancementNode node) {
    return completedCache
      .computeIfAbsent(node, n -> Optional.ofNullable(findCompletedAt(n)))
      .orElse(null);
  }

  /** When the last criterion was obtained, for a completed advancement. */
  private @Nullable Instant findCompletedAt(AdvancementNode node) {
    AdvancementProgress p = progress.get(node.holder());
    if (p == null || !p.isDone()) return null;
    Instant latest = null;
    for (String criterion : p.getCompletedCriteria()) {
      CriterionProgress c = p.getCriterion(criterion);
      Instant at = c == null ? null : c.getObtained();
      if (at != null && (latest == null || at.isAfter(latest))) latest = at;
    }
    return latest;
  }

  private boolean recentlyCompleted(AdvancementNode node) {
    int minutes = ClientConfig.HIGHLIGHT_RECENT_MINUTES.get();
    if (minutes <= 0) return false;
    Instant at = completedAt(node);
    return (
      at != null &&
      Duration.between(at, Instant.now()).compareTo(
        Duration.ofMinutes(minutes)
      ) <
      0
    );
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
    if (searchQuery.isEmpty()) return true;
    return matchCache.computeIfAbsent(node, n ->
      searchQuery.matches(n, searchContext)
    );
  }

  /** Progress, pins or the seen state changed: drop what was computed from them. */
  private void invalidateDerived() {
    matchCache.clear();
    unseenCache.clear();
    overviewPanel.invalidate();
    if (!searchQuery.isEmpty()) rowsDirty = true;
  }

  private final SearchQuery.Context searchContext = new SearchQuery.Context() {
    @Override
    public boolean done(AdvancementNode node) {
      return ModAdvancementScreen.this.done(node);
    }

    @Override
    public boolean started(AdvancementNode node) {
      AdvancementProgress p = progress.get(node.holder());
      return p != null && !p.isDone() && p.hasProgress();
    }

    @Override
    public boolean pinned(AdvancementNode node) {
      return Pins.isPinned(node.holder().id());
    }

    @Override
    public boolean isNew(AdvancementNode node) {
      AdvTab tab = tabs.get(node.root().holder());
      return tab != null && completedSinceVisit(tab, node);
    }

    @Override
    public String tabText(AdvancementNode node) {
      AdvTab tab = tabs.get(node.root().holder());
      if (tab == null) return "";
      return (
        display(tab.root).getTitle().getString() +
        " " +
        tab.root.holder().id()
      ).toLowerCase(Locale.ROOT);
    }
  };

  // ---------- new since last viewed ----------

  private long seen(AdvTab tab) {
    return seenAt.computeIfAbsent(
      tab.root.holder().id(),
      SeenTracker::lastSeen
    );
  }

  private void markSeen(AdvTab tab) {
    ResourceLocation id = tab.root.holder().id();
    SeenTracker.markSeen(id);
    seenAt.put(id, System.currentTimeMillis());
    invalidateDerived();
  }

  /** Shown as new: see completedSinceVisit (off with the newBadges setting). */
  private boolean isNew(AdvTab tab, AdvancementNode node) {
    return ClientConfig.NEW_BADGES.get() && completedSinceVisit(tab, node);
  }

  /** Completed since the tab was last viewed before this screen opened (or ever, if not visited). */
  private boolean completedSinceVisit(AdvTab tab, AdvancementNode node) {
    Instant at = completedAt(node);
    if (at == null) return false;
    Long baseline = visitBaseline.get(tab.root.holder().id());
    return at.toEpochMilli() > (baseline != null ? baseline : seen(tab));
  }

  /** Badge count: completed since the tab was last viewed; 0 for the tab on screen. */
  private int unseenCount(AdvTab tab) {
    if (!ClientConfig.NEW_BADGES.get()) return 0;
    if (!overview && tab == visitedTab) return 0;
    return unseenCache.computeIfAbsent(tab, t -> {
      long since = seen(t);
      int count = 0;
      for (AdvancementNode node : t.nodes) {
        Instant at = completedAt(node);
        if (at != null && at.toEpochMilli() > since) count++;
      }
      return count;
    });
  }

  /** The player is looking at this tab: celebrate what's new in it and mark it seen. */
  private void visit(AdvTab tab) {
    // Leaving a tab marks it seen, so what completed while it was on screen isn't new later
    if (visitedTab != null && visitedTab != tab) markSeen(visitedTab);
    visitedTab = tab;
    long before = seen(tab);
    visitBaseline.putIfAbsent(tab.root.holder().id(), before);
    List<AdvancementNode> fresh = new ArrayList<>();
    for (AdvancementNode node : tab.nodes) {
      Instant at = completedAt(node);
      if (at != null && at.toEpochMilli() > before) fresh.add(node);
    }
    markSeen(tab);
    celebrate(fresh);
  }

  private void celebrate(List<AdvancementNode> nodes) {
    if (nodes.isEmpty() || !ClientConfig.CELEBRATE.get()) return;
    long now = Util.getMillis();
    for (int i = 0; i < Math.min(nodes.size(), MAX_BURSTS); i++) {
      bursts.add(new Burst(nodes.get(i), now + i * 90L));
    }
    minecraft
      .getSoundManager()
      .play(
        SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f, 0.8f)
      );
  }

  private void openOverview() {
    if (!overview && visitedTab != null) markSeen(visitedTab);
    overview = true;
    visitedTab = null;
    focused = null;
    hovered = null;
    editing = false;
    draggingNode = null;
  }

  private static int darkTint(int color) {
    int r = ((color >> 16) & 0xFF) / 4,
      g = ((color >> 8) & 0xFF) / 4,
      b = (color & 0xFF) / 4;
    return 0xFF000000 | (r << 16) | (g << 8) | b;
  }

  private static int withAlpha(int color, int alpha) {
    return (color & 0x00FFFFFF) | (Mth.clamp(alpha, 0, 255) << 24);
  }

  private FormattedCharSequence trim(Component text, int width) {
    return Language.getInstance().getVisualOrder(
      font.substrByWidth(text, width)
    );
  }

  private @Nullable Bounds bounds(AdvTab tab) {
    int minX = Integer.MAX_VALUE,
      minY = Integer.MAX_VALUE,
      maxX = Integer.MIN_VALUE,
      maxY = Integer.MIN_VALUE;
    boolean any = false;
    for (AdvancementNode n : tab.nodes) {
      if (!visible(tab, n)) continue;
      any = true;
      minX = Math.min(minX, nx(tab, n));
      maxX = Math.max(maxX, nx(tab, n));
      minY = Math.min(minY, ny(tab, n));
      maxY = Math.max(maxY, ny(tab, n));
    }
    return any ? new Bounds(minX, minY, maxX, maxY) : null;
  }

  /** Fits the tree in view (zooming out no further than minZoom) and centers it. */
  private void fit(AdvTab tab, float minZoom, boolean smooth) {
    tab.centered = true;
    Bounds b = bounds(tab);
    if (b == null) return;
    int w = canvasWidth(),
      h = canvasHeight();
    float zoom = Mth.clamp(
      Math.min((w - 40f) / b.width(), (h - 40f) / b.height()),
      minZoom,
      1f
    );
    double panX =
      b.width() * zoom > w - 40
        ? 20 - b.minX() * zoom
        : (w - b.width() * zoom) / 2.0 - b.minX() * zoom;
    double panY =
      b.height() * zoom > h - 40
        ? 20 - b.minY() * zoom
        : (h - b.height() * zoom) / 2.0 - b.minY() * zoom;
    tab.moveTo(panX, panY, zoom, smooth);
  }

  /** Zooms by factor around a point in canvas coordinates. */
  private void zoomAt(
    AdvTab tab,
    float factor,
    double cx,
    double cy,
    boolean smooth
  ) {
    // Smooth zooms chain onto the running animation; instant ones start from what's on screen
    float old = smooth ? tab.targetZoom() : tab.zoom;
    double fromX = smooth ? tab.targetX() : tab.panX;
    double fromY = smooth ? tab.targetY() : tab.panY;
    float zoom = Mth.clamp(old * factor, MIN_ZOOM, MAX_ZOOM);
    double panX = cx - ((cx - fromX) * zoom) / old;
    double panY = cy - ((cy - fromY) * zoom) / old;
    tab.moveTo(panX, panY, zoom, smooth);
  }

  private boolean smooth() {
    return ClientConfig.SMOOTH_CAMERA.get();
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

    long now = Util.getMillis();
    float dt = Mth.clamp((now - lastFrame) / 1000f, 0f, 0.1f);
    lastFrame = now;
    if (selected != null) selected.tick(dt);
    if (!overview && selected != null && selected != visitedTab) visit(
      selected
    );

    super.render(g, mx, my, partialTick);
    renderSidebar(g, mx, my);
    renderSidebarFooter(g);

    pinButton = null;
    loreButton = null;
    zoomOutButton = null;
    zoomInButton = null;
    fitButton = null;
    hideDoneButton = null;
    editButton = null;
    exportButton = null;
    resetButton = null;
    doneEditingButton = null;
    minimap = null;

    if (overview) {
      hovered = null;
      renderOverview(g, mx, my);
      renderSidebarTooltip(g, mx, my);
      return;
    }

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

    if (!selected.centered) fit(selected, AUTO_FIT_ZOOM, false);
    renderCanvas(g, mx, my);
    if (ClientConfig.SHOW_MINIMAP.get()) renderMinimap(g);
    renderHeader(g, mx, my);
    if (focused != null) renderDetails(g, mx, my);
    else detailsFor = null;

    if (hovered != null && !pressed && !minimapDragging) {
      renderNodeTooltip(g, hovered, mx, my);
    } else {
      renderSidebarTooltip(g, mx, my);
    }
  }

  /** Tabs (with group headers), or search results across every tab while searching. */
  private void buildRows() {
    rowsDirty = false;
    List<Row> out = new ArrayList<>();
    int y = 0;

    if (!searchQuery.isEmpty()) {
      for (AdvTab tab : orderedTabs) {
        for (AdvancementNode node : tab.nodes) {
          if (!matches(node)) continue;
          out.add(new Row(y, RESULT_H, tab, null, node));
          y += RESULT_H;
        }
      }
    } else {
      out.add(new Row(y, OVERVIEW_H, null, null, null, true));
      y += OVERVIEW_H;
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

  private int sidebarListBottom() {
    return Math.max(TABS_Y, height - FOOTER_H);
  }

  private double maxSidebarScroll() {
    if (rows.isEmpty()) return 0;
    Row last = rows.get(rows.size() - 1);
    return Math.max(0, last.y() + last.h() - (sidebarListBottom() - TABS_Y));
  }

  private @Nullable Row rowAt(double mx, double my) {
    if (
      mx >= SIDEBAR_W || my < TABS_Y || my >= sidebarListBottom()
    ) return null;
    double ry = my - TABS_Y + sidebarScroll;
    for (Row row : rows) {
      if (ry >= row.y() && ry < row.y() + row.h()) return row;
    }
    return null;
  }

  private void renderSidebar(GuiGraphics g, int mx, int my) {
    int bottom = sidebarListBottom();
    g.enableScissor(0, TABS_Y, SIDEBAR_W - 1, bottom);
    int top = TABS_Y - (int) sidebarScroll;
    Row hoveredRow = rowAt(mx, my);

    for (Row row : rows) {
      int y = top + row.y();
      if (y + row.h() < TABS_Y || y > bottom) continue;
      boolean isHovered = row == hoveredRow;
      if (row.overview()) renderOverviewRow(g, y, isHovered);
      else if (row.result() != null) renderResultRow(g, row, y, isHovered);
      else if (row.tab() != null) renderTabRow(g, row, y, isHovered);
      else renderGroupRow(g, row, y, isHovered);
    }

    if (rows.isEmpty() && !searchQuery.isEmpty()) g.drawString(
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

    // Scrollbar
    double max = maxSidebarScroll();
    if (max > 0) {
      int track = bottom - TABS_Y;
      int contentH = track + (int) max;
      int barH = Math.max(12, (track * track) / contentH);
      int barY = TABS_Y + (int) (((track - barH) * sidebarScroll) / max);
      g.fill(SIDEBAR_W - 4, barY, SIDEBAR_W - 2, barY + barH, 0x60FFFFFF);
    }
  }

  /** Overall progress over every tab. */
  private void renderSidebarFooter(GuiGraphics g) {
    int y = sidebarListBottom();
    g.fill(0, y, SIDEBAR_W - 1, y + 1, EDGE);
    long done = 0,
      total = 0;
    for (AdvTab tab : orderedTabs) {
      done += tab.count(this::done);
      total += tab.nodes.size();
    }
    String text =
      done +
      " / " +
      total +
      "  " +
      (total == 0 ? 0 : (100 * done) / total) +
      "%";
    g.drawString(
      font,
      Component.translatable(
        "screen.customizable_advancements.advancements.total"
      ),
      8,
      y + 4,
      TEXT_DIM,
      false
    );
    g.drawString(
      font,
      text,
      SIDEBAR_W - 8 - font.width(text),
      y + 4,
      TEXT,
      false
    );
    int barW = SIDEBAR_W - 16;
    g.fill(8, y + 15, 8 + barW, y + 17, EDGE);
    g.fill(
      8,
      y + 15,
      8 + (total == 0 ? 0 : (int) ((barW * done) / total)),
      y + 17,
      DONE_GREEN
    );
  }

  private void renderSidebarTooltip(GuiGraphics g, int mx, int my) {
    Row row = rowAt(mx, my);
    if (row == null || row.tab() == null) return;
    if (row.result() != null) {
      DisplayInfo d = display(row.result());
      List<FormattedCharSequence> lines = new ArrayList<>(
        font.split(d.getDescription(), 180)
      );
      if (!lines.isEmpty()) g.renderTooltip(font, lines, mx, my);
      return;
    }
    AdvTab tab = row.tab();
    long done = tab.count(this::done);
    int total = tab.nodes.size();
    List<Component> lines = List.of(
      display(tab.root).getTitle(),
      Component.translatable(
        "screen.customizable_advancements.advancements.tab_progress",
        done,
        total,
        total == 0 ? 0 : (100 * done) / total
      ).withStyle(ChatFormatting.GRAY)
    );
    g.renderComponentTooltip(font, lines, mx, my);
  }

  private void renderTabRow(GuiGraphics g, Row row, int y, boolean isHovered) {
    AdvTab tab = row.tab();
    boolean isSelected = tab == selected && !overview;
    int indent = row.group() != null ? 6 : 0;
    int accent = tab.style.accent(AdvancementType.TASK);

    if (isSelected) {
      g.fill(0, y, SIDEBAR_W - 1, y + TAB_H, withAlpha(accent, 0x33));
      g.fill(0, y, 2, y + TAB_H, accent);
    } else if (isHovered) {
      g.fill(0, y, SIDEBAR_W - 1, y + TAB_H, 0x18FFFFFF);
    }

    DisplayInfo d = display(tab.root);
    g.renderFakeItem(d.getIcon(), 6 + indent, y + 4);
    int unseen = unseenCount(tab);
    int badgeW =
      unseen > 0
        ? OverviewPanel.drawBadge(
            g,
            font,
            SIDEBAR_W - 6,
            y + 3,
            Component.literal("+" + unseen),
            NEW_COLOR
          ) +
          3
        : 0;
    g.drawString(
      font,
      trim(d.getTitle(), SIDEBAR_W - 34 - indent - badgeW),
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
    int unseen = 0;
    for (AdvTab tab : orderedTabs) {
      if (tab.style.group().filter(row.group()::equals).isPresent()) unseen +=
        unseenCount(tab);
    }
    int badgeW =
      unseen > 0
        ? OverviewPanel.drawBadge(
            g,
            font,
            SIDEBAR_W - 6,
            y + 2,
            Component.literal("+" + unseen),
            NEW_COLOR
          ) +
          3
        : 0;
    g.drawString(
      font,
      trim(label, SIDEBAR_W - 12 - badgeW),
      6,
      y + 3,
      TEXT_DIM,
      false
    );
  }

  private void renderOverviewRow(GuiGraphics g, int y, boolean isHovered) {
    if (overview) {
      g.fill(0, y, SIDEBAR_W - 1, y + OVERVIEW_H, 0x33FFFFFF);
      g.fill(0, y, 2, y + OVERVIEW_H, TEXT);
    } else if (isHovered) {
      g.fill(0, y, SIDEBAR_W - 1, y + OVERVIEW_H, 0x18FFFFFF);
    }
    int unseen = 0;
    for (AdvTab tab : orderedTabs) unseen += unseenCount(tab);
    int badgeW =
      unseen > 0
        ? OverviewPanel.drawBadge(
            g,
            font,
            SIDEBAR_W - 6,
            y + 5,
            Component.literal("+" + unseen),
            NEW_COLOR
          ) +
          3
        : 0;
    g.drawString(
      font,
      trim(
        Component.translatable("screen.customizable_advancements.overview"),
        SIDEBAR_W - 14 - badgeW
      ),
      8,
      y + 6,
      overview ? TEXT : TEXT_DIM,
      false
    );
  }

  /** The Overview page in place of the tree. */
  private void renderOverview(GuiGraphics g, int mx, int my) {
    int x0 = canvasX0(),
      x1 = width;
    g.fill(x0, HEADER_H, x1, height, BG);
    g.fill(x0, 0, x1, HEADER_H, PANEL);
    g.fill(x0, HEADER_H - 1, x1, HEADER_H, EDGE);
    g.drawString(
      font,
      Component.translatable("screen.customizable_advancements.overview"),
      x0 + 10,
      9,
      TEXT,
      false
    );
    overviewPanel.render(g, font, x0, HEADER_H, x1, height, mx, my);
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
      g.fill(0, y, SIDEBAR_W - 1, y + row.h(), withAlpha(accent, 0x33));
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

  /** Opens a node's tab, focuses it and centers the view on it. */
  private void jumpTo(AdvTab tab, AdvancementNode node, boolean smooth) {
    overview = false;
    if (tab != selected) {
      select(tab);
      smooth = false; // a new tab: no animation from wherever it was
    }
    focused = node;
    float zoom = Math.max(tab.targetZoom(), AUTO_FIT_ZOOM);
    tab.moveTo(
      canvasWidth() / 2.0 - (nx(tab, node) + NODE / 2.0) * zoom,
      canvasHeight() / 2.0 - (ny(tab, node) + NODE / 2.0) * zoom,
      zoom,
      smooth
    );
    tab.centered = true;
  }

  private void renderHeader(GuiGraphics g, int mx, int my) {
    int x0 = canvasX0(),
      x1 = canvasX1();
    TabStyle style = selected.style;
    int accent = style.accent(AdvancementType.TASK);
    g.fill(x0, 0, x1, HEADER_H, PANEL);
    g.fill(x0, HEADER_H - 1, x1, HEADER_H, EDGE);

    if (editing) {
      renderEditorHeader(g, mx, my, x0, x1, accent);
      return;
    }

    // Toolbar, right to left
    boolean hiding = ClientConfig.HIDE_COMPLETED.get();
    hideDoneButton = drawButtonRightAligned(
      g,
      x1 - 6,
      6,
      Component.translatable(
        hiding
          ? "screen.customizable_advancements.advancements.show_done"
          : "screen.customizable_advancements.advancements.hide_done"
      ),
      accent,
      hiding,
      mx,
      my
    );
    fitButton = drawButtonRightAligned(
      g,
      hideDoneButton.x0() - 3,
      6,
      Component.translatable(
        "screen.customizable_advancements.advancements.fit"
      ),
      accent,
      false,
      mx,
      my
    );
    zoomInButton = drawButtonRightAligned(
      g,
      fitButton.x0() - 3,
      6,
      Component.literal("+"),
      accent,
      false,
      mx,
      my
    );
    zoomOutButton = drawButtonRightAligned(
      g,
      zoomInButton.x0() - 3,
      6,
      Component.literal("-"),
      accent,
      false,
      mx,
      my
    );

    long doneCount = selected.count(this::done);
    int total = Math.max(1, selected.nodes.size());
    String stats =
      doneCount +
      " / " +
      selected.nodes.size() +
      "  " +
      Math.round((100f * doneCount) / total) +
      "%";
    int left = zoomOutButton.x0();
    if (ClientConfig.LAYOUT_EDITOR.get()) {
      editButton = drawButtonRightAligned(
        g,
        left - 6,
        6,
        Component.translatable("screen.customizable_advancements.editor.edit"),
        accent,
        false,
        mx,
        my
      );
      left = editButton.x0();
    }
    int statsX = left - 8 - font.width(stats);
    g.drawString(font, stats, statsX, 9, accent, false);
    g.drawString(
      font,
      trim(display(selected.root).getTitle(), Math.max(0, statsX - x0 - 20)),
      x0 + 10,
      9,
      style.titleColor().orElse(TEXT),
      false
    );
  }

  private void renderEditorHeader(
    GuiGraphics g,
    int mx,
    int my,
    int x0,
    int x1,
    int accent
  ) {
    doneEditingButton = drawButtonRightAligned(
      g,
      x1 - 6,
      6,
      Component.translatable("screen.customizable_advancements.editor.done"),
      accent,
      true,
      mx,
      my
    );
    resetButton = drawButtonRightAligned(
      g,
      doneEditingButton.x0() - 3,
      6,
      Component.translatable("screen.customizable_advancements.editor.reset"),
      accent,
      false,
      mx,
      my
    );
    exportButton = drawButtonRightAligned(
      g,
      resetButton.x0() - 3,
      6,
      Component.translatable("screen.customizable_advancements.editor.export"),
      accent,
      false,
      mx,
      my
    );
    g.drawString(
      font,
      trim(
        Component.translatable("screen.customizable_advancements.editor.hint"),
        Math.max(0, exportButton.x0() - x0 - 20)
      ),
      x0 + 10,
      9,
      NEW_COLOR,
      false
    );
  }

  /** Faint lines through the grid cells' centers, for the layout editor. */
  private void renderEditorGrid(GuiGraphics g, AdvTab tab) {
    float sx = tab.style.spacing().x,
      sy = tab.style.spacing().y;
    double left = -tab.panX / tab.zoom,
      top = -tab.panY / tab.zoom;
    double right = left + canvasWidth() / tab.zoom,
      bottom = top + canvasHeight() / tab.zoom;
    float width = 1f / tab.zoom;
    LineRenderer lines = new LineRenderer(g);
    for (
      int i = (int) Math.floor(left / sx) - 1;
      i <= Math.ceil(right / sx);
      i++
    ) {
      float x = i * sx + NODE / 2f;
      lines.polyline(
        new float[] { x, (float) top, x, (float) bottom },
        width,
        0x22FFFFFF,
        0f,
        false
      );
    }
    for (
      int j = (int) Math.floor(top / sy) - 1;
      j <= Math.ceil(bottom / sy);
      j++
    ) {
      float y = j * sy + NODE / 2f;
      lines.polyline(
        new float[] { (float) left, y, (float) right, y },
        width,
        0x22FFFFFF,
        0f,
        false
      );
    }
    lines.end();
  }

  /** Expanding rings and sparks on newly completed advancements. */
  private void renderBursts(GuiGraphics g, AdvTab tab) {
    long now = Util.getMillis();
    bursts.removeIf(b -> now - b.start() > BURST_MS);
    if (bursts.isEmpty()) return;
    LineRenderer lines = new LineRenderer(g);
    for (Burst burst : bursts) {
      AdvancementNode node = burst.node();
      if (node.root() != tab.root || !visible(tab, node)) continue;
      float t = (now - burst.start()) / (float) BURST_MS;
      if (t < 0f) continue;
      int accent = tab.style.accent(
        node.holder().id(),
        display(node).getType()
      );
      int color = withAlpha(accent, Math.round(0xE0 * (1f - t)));
      float cx = nx(tab, node) + NODE / 2f,
        cy = ny(tab, node) + NODE / 2f;
      float r = NODE * 0.6f + 22f * t;

      int segments = 32;
      float[] ring = new float[(segments + 1) * 2];
      for (int k = 0; k <= segments; k++) {
        double a = (2 * Math.PI * k) / segments;
        ring[k * 2] = cx + (float) Math.cos(a) * r;
        ring[k * 2 + 1] = cy + (float) Math.sin(a) * r;
      }
      lines.polyline(ring, 2f * (1f - t) + 0.75f, color, 0f, false);

      for (int k = 0; k < 8; k++) {
        double a = (k * Math.PI) / 4 + t * 0.8;
        float d0 = r + 3f + 4f * t,
          d1 = d0 + 4f;
        lines.polyline(
          new float[] {
            cx + (float) Math.cos(a) * d0,
            cy + (float) Math.sin(a) * d0,
            cx + (float) Math.cos(a) * d1,
            cy + (float) Math.sin(a) * d1,
          },
          1.5f,
          color,
          0f,
          false
        );
      }
    }
    lines.end();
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

    if (editing) renderEditorGrid(g, tab);
    LineRenderer lines = new LineRenderer(g);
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
              withAlpha(
                tab.style.accent(node.holder().id(), display(node).getType()),
                0xC0
              )
            )
        : tab.style.lineColor();
      drawConnector(
        lines,
        tab,
        parentNode,
        node,
        color,
        tab.style.dashLocked() && !done(node)
      );
    }
    lines.end();

    hovered = null;
    boolean mouseIn = inCanvas(mx, my) && !overMinimap(mx, my);
    double cmx = (mx - x0 - tab.panX) / tab.zoom;
    double cmy = (my - y0 - tab.panY) / tab.zoom;
    float pulse = (float) (0.5 + 0.5 * Math.sin(Util.getMillis() / 250.0));

    for (AdvancementNode node : tab.nodes) {
      if (!visible(tab, node)) continue;
      int x = nx(tab, node),
        y = ny(tab, node);
      DisplayInfo d = display(node);
      if (recentlyCompleted(node) || isNew(tab, node)) {
        int accent = tab.style.accent(node.holder().id(), d.getType());
        g.renderOutline(
          x - 3,
          y - 3,
          NODE + 6,
          NODE + 6,
          withAlpha(accent, 0x40 + Math.round(0xA0 * pulse))
        );
      }
      drawNode(g, tab, node, d, x, y);
      if (editing && tab.moved(node)) g.renderOutline(
        x - 2,
        y - 2,
        NODE + 4,
        NODE + 4,
        NEW_COLOR
      );
      NeoForge.EVENT_BUS.post(
        new AdvancementScreenEvent.RenderNode(
          this,
          node,
          g,
          x,
          y,
          NODE,
          done(node)
        )
      );
      if (
        mouseIn && cmx >= x && cmx < x + NODE && cmy >= y && cmy < y + NODE
      ) hovered = node;
    }
    renderBursts(g, tab);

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
    LineRenderer lines,
    AdvTab tab,
    AdvancementNode from,
    AdvancementNode to,
    int color,
    boolean dashed
  ) {
    float width = tab.style.lineWidth();
    float dash = dashed ? DASH : 0f;
    float px = nx(tab, from) + NODE / 2f,
      py = ny(tab, from) + NODE / 2f;
    float cx = nx(tab, to) + NODE / 2f,
      cy = ny(tab, to) + NODE / 2f;
    TabStyle.TreeLayout layout = tab.style.layout();
    boolean vertical = layout == TabStyle.TreeLayout.VERTICAL;
    TabStyle.LineStyle lineStyle =
      layout == TabStyle.TreeLayout.RADIAL
        ? TabStyle.LineStyle.STRAIGHT
        : tab.style.lineStyle();

    switch (lineStyle) {
      case STRAIGHT -> lines.polyline(
        new float[] { px, py, cx, cy },
        width,
        color,
        dash,
        false
      );
      case CURVED -> {
        // Cubic bezier, leaving the parent and entering the child along the tree's direction
        float c1x, c1y, c2x, c2y;
        if (vertical) {
          float midY = (py + cy) / 2f;
          c1x = px;
          c1y = midY;
          c2x = cx;
          c2y = midY;
        } else {
          float midX = (px + cx) / 2f;
          c1x = midX;
          c1y = py;
          c2x = midX;
          c2y = cy;
        }
        int steps = Mth.clamp(
          (int) ((Math.abs(cx - px) + Math.abs(cy - py)) / 6f),
          8,
          48
        );
        float[] points = new float[(steps + 1) * 2];
        for (int i = 0; i <= steps; i++) {
          float t = i / (float) steps,
            u = 1 - t;
          float a = u * u * u,
            b = 3 * u * u * t,
            c = 3 * u * t * t,
            d = t * t * t;
          points[i * 2] = a * px + b * c1x + c * c2x + d * cx;
          points[i * 2 + 1] = a * py + b * c1y + c * c2y + d * cy;
        }
        lines.polyline(points, width, color, dash, false);
      }
      case ELBOW -> {
        if (vertical) {
          float mid =
            ny(tab, to) - Math.round(tab.style.spacing().y - NODE) / 2;
          lines.polyline(
            new float[] { px, py, px, mid, cx, mid, cx, cy },
            width,
            color,
            dash,
            true
          );
        } else {
          float mid =
            nx(tab, to) - Math.round(tab.style.spacing().x - NODE) / 2;
          lines.polyline(
            new float[] { px, py, mid, py, mid, cy, cx, cy },
            width,
            color,
            dash,
            true
          );
        }
      }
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
          withAlpha(border, 0x80)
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

  /** Overview of the whole tree in the canvas corner, when it doesn't fit on screen. */
  private void renderMinimap(GuiGraphics g) {
    AdvTab tab = selected;
    Bounds b = bounds(tab);
    if (b == null) return;
    int cw = canvasWidth(),
      ch = canvasHeight();
    if (b.width() * tab.zoom <= cw && b.height() * tab.zoom <= ch) return;

    float scale = Math.min(
      (MINIMAP_W - 8f) / b.width(),
      (MINIMAP_H - 8f) / b.height()
    );
    int w = Math.max(24, Math.round(b.width() * scale) + 8);
    int h = Math.max(24, Math.round(b.height() * scale) + 8);
    int x0 = canvasX1() - w - 6,
      y0 = height - h - 6;
    int offX = x0 + (w - Math.round(b.width() * scale)) / 2;
    int offY = y0 + (h - Math.round(b.height() * scale)) / 2;
    minimap = new Minimap(
      new Rect(x0, y0, x0 + w, y0 + h),
      scale,
      b.minX(),
      b.minY(),
      offX,
      offY
    );

    g.pose().pushPose();
    g.pose().translate(0, 0, 300);
    g.fill(x0, y0, x0 + w, y0 + h, 0xD0101318);
    g.renderOutline(x0, y0, w, h, EDGE);

    int dot = Math.max(2, Math.round(NODE * scale));
    for (AdvancementNode node : tab.nodes) {
      if (!visible(tab, node)) continue;
      int px = offX + Math.round((nx(tab, node) - b.minX()) * scale);
      int py = offY + Math.round((ny(tab, node) - b.minY()) * scale);
      int color = done(node)
        ? tab.style.accent(node.holder().id(), display(node).getType())
        : LOCKED;
      g.fill(px, py, px + dot, py + dot, color);
    }

    // The part of the tree currently in view
    float vx0 = (float) ((-tab.panX / tab.zoom - b.minX()) * scale);
    float vy0 = (float) ((-tab.panY / tab.zoom - b.minY()) * scale);
    int vx = offX + Math.round(vx0);
    int vy = offY + Math.round(vy0);
    int vw = Math.round((cw / tab.zoom) * scale);
    int vh = Math.round((ch / tab.zoom) * scale);
    int cx0 = Mth.clamp(vx, x0, x0 + w),
      cy0 = Mth.clamp(vy, y0, y0 + h);
    int cx1 = Mth.clamp(vx + vw, x0, x0 + w),
      cy1 = Mth.clamp(vy + vh, y0, y0 + h);
    if (cx1 - cx0 > 1 && cy1 - cy0 > 1) g.renderOutline(
      cx0,
      cy0,
      cx1 - cx0,
      cy1 - cy0,
      0xC0FFFFFF
    );
    g.pose().popPose();
  }

  /** Centers the camera on the tree position under a point of the minimap. */
  private void moveToMinimap(double mx, double my) {
    if (minimap == null || selected == null) return;
    AdvTab tab = selected;
    double treeX = minimap.minX() + (mx - minimap.offsetX()) / minimap.scale();
    double treeY = minimap.minY() + (my - minimap.offsetY()) / minimap.scale();
    tab.setView(
      canvasWidth() / 2.0 - treeX * tab.zoom,
      canvasHeight() / 2.0 - treeY * tab.zoom,
      tab.zoom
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
    if (node != detailsFor) {
      detailsFor = node;
      detailsScroll = 0;
    }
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

    Instant completed = completedAt(node);
    if (completed != null) {
      y += 4;
      for (FormattedCharSequence line : font.split(
        Component.translatable(
          "advancement.customizable_advancements.completed_on",
          DATE_FORMAT.format(completed)
        ),
        w
      )) {
        g.drawString(font, line, x, y, TEXT_DIM, false);
        y += 10;
      }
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
      false,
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
        false,
        mx,
        my
      );
    y += 20;

    // Other mods' details
    y = NeoForge.EVENT_BUS.post(
      new AdvancementScreenEvent.RenderDetails(this, node, g, x, y, w, mx, my)
    ).getY();

    detailsListHeight = 0;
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

    List<String> completedCriteria = new ArrayList<>();
    p.getCompletedCriteria().forEach(completedCriteria::add);
    List<String> remaining = new ArrayList<>();
    p.getRemainingCriteria().forEach(remaining::add);

    // Scrollable criteria list
    int listTop = y,
      listBottom = Math.max(listTop, height - 6);
    int total = completedCriteria.size() + remaining.size();
    detailsListHeight = Math.max(0, listBottom - listTop);
    double maxScroll = Math.max(0, total * 10 - detailsListHeight);
    detailsScroll = Mth.clamp(detailsScroll, 0, maxScroll);

    g.enableScissor(x0 + 1, listTop, width, listBottom);
    int ly = listTop - (int) detailsScroll;
    for (int i = 0; i < total; i++, ly += 10) {
      if (ly + 10 < listTop || ly > listBottom) continue;
      boolean c = i < completedCriteria.size();
      String name = CriterionNames.get(
        node,
        c
          ? completedCriteria.get(i)
          : remaining.get(i - completedCriteria.size())
      );
      g.drawString(
        font,
        (c ? "✔ " : "✘ ") + font.plainSubstrByWidth(name, w - 14),
        x,
        ly,
        c ? DONE_GREEN : TEXT_DIM,
        false
      );
    }
    g.disableScissor();

    if (maxScroll > 0 && detailsListHeight > 0) {
      int barH = Math.max(
        10,
        (detailsListHeight * detailsListHeight) / (total * 10)
      );
      int barY =
        listTop +
        (int) (((detailsListHeight - barH) * detailsScroll) / maxScroll);
      g.fill(width - 4, barY, width - 2, barY + barH, 0x60FFFFFF);
    }
  }

  private Rect drawButton(
    GuiGraphics g,
    int x,
    int y,
    Component label,
    int accent,
    boolean active,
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
      withAlpha(accent, active ? 0x80 : hover ? 0x55 : 0x22)
    );
    g.renderOutline(r.x0(), r.y0(), r.x1() - r.x0(), r.y1() - r.y0(), accent);
    g.drawString(font, label, x + 5, y + 3, TEXT, false);
    return r;
  }

  private Rect drawButtonRightAligned(
    GuiGraphics g,
    int right,
    int y,
    Component label,
    int accent,
    boolean active,
    int mx,
    int my
  ) {
    return drawButton(
      g,
      right - font.width(label) - 10,
      y,
      label,
      accent,
      active,
      mx,
      my
    );
  }

  /** Gives the Overview page what it needs from this screen. */
  private final class OverviewHost implements OverviewPanel.Host {

    @Override
    public List<AdvTab> tabs() {
      return orderedTabs;
    }

    @Override
    public boolean done(AdvancementNode node) {
      return ModAdvancementScreen.this.done(node);
    }

    @Override
    public @Nullable Instant completedAt(AdvancementNode node) {
      return ModAdvancementScreen.this.completedAt(node);
    }

    @Override
    public float percent(AdvancementNode node) {
      AdvancementProgress p = progress.get(node.holder());
      return p == null ? 0f : p.getPercent();
    }

    @Override
    public int unseen(AdvTab tab) {
      return unseenCount(tab);
    }

    @Override
    public boolean isNew(AdvTab tab, AdvancementNode node) {
      return ModAdvancementScreen.this.isNew(tab, node);
    }

    @Override
    public void openTab(AdvTab tab) {
      playClick();
      select(tab);
    }

    @Override
    public void openNode(AdvTab tab, AdvancementNode node) {
      playClick();
      jumpTo(tab, node, false);
    }
  }

  private void exportLayout() {
    if (selected == null) return;
    playClick();
    try {
      String path = LayoutExport.export(selected);
      CustomToasts.builder(new ItemStack(Items.WRITABLE_BOOK))
        .header(
          Component.translatable(
            "toast.customizable_advancements.layout_exported"
          )
        )
        .title(Component.literal(path))
        .description(
          Component.translatable(
            "toast.customizable_advancements.layout_exported.desc"
          )
        )
        .accent(NEW_COLOR)
        .show();
    } catch (IOException e) {
      CustomToasts.builder(new ItemStack(Items.BARRIER))
        .header(
          Component.translatable(
            "toast.customizable_advancements.export_failed"
          )
        )
        .title(Component.literal(String.valueOf(e.getMessage())))
        .accent(0xFFFF5555)
        .show();
    }
  }

  private void togglePin(AdvancementNode node) {
    playClick();
    invalidateDerived();
    if (!Pins.toggle(node.holder().id())) CustomToasts.builder(
      new ItemStack(Items.BARRIER)
    )
      .header(
        Component.translatable("toast.customizable_advancements.tracker_full")
      )
      .title(
        Component.translatable(
          "toast.customizable_advancements.tracker_full.desc",
          Pins.max()
        )
      )
      .accent(0xFFFF5555)
      .show();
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

  private void switchTab(int direction) {
    if (orderedTabs.isEmpty()) return;
    if (overview || selected == null) {
      select(orderedTabs.get(direction > 0 ? 0 : orderedTabs.size() - 1));
      return;
    }
    int index = orderedTabs.indexOf(selected);
    index = Math.floorMod(index + direction, orderedTabs.size());
    select(orderedTabs.get(index));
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

    if (overview && mx >= canvasX0()) {
      if (my >= HEADER_H) overviewPanel.mouseClicked(mx, my);
      return true;
    }

    if (selected != null && my < HEADER_H && mx >= canvasX0()) {
      if (doneEditingButton != null && doneEditingButton.contains(mx, my)) {
        playClick();
        editing = false;
      } else if (resetButton != null && resetButton.contains(mx, my)) {
        playClick();
        selected.resetEdits();
      } else if (exportButton != null && exportButton.contains(mx, my)) {
        exportLayout();
      } else if (editButton != null && editButton.contains(mx, my)) {
        playClick();
        editing = true;
      } else if (hideDoneButton != null && hideDoneButton.contains(mx, my)) {
        playClick();
        ClientConfig.set(
          ClientConfig.HIDE_COMPLETED,
          !ClientConfig.HIDE_COMPLETED.get()
        );
      } else if (fitButton != null && fitButton.contains(mx, my)) {
        playClick();
        fit(selected, MIN_ZOOM, smooth());
      } else if (zoomInButton != null && zoomInButton.contains(mx, my)) {
        playClick();
        zoomAt(
          selected,
          ZOOM_STEP * ZOOM_STEP,
          canvasWidth() / 2.0,
          canvasHeight() / 2.0,
          smooth()
        );
      } else if (zoomOutButton != null && zoomOutButton.contains(mx, my)) {
        playClick();
        zoomAt(
          selected,
          1f / (ZOOM_STEP * ZOOM_STEP),
          canvasWidth() / 2.0,
          canvasHeight() / 2.0,
          smooth()
        );
      }
      return true;
    }

    if (mx < SIDEBAR_W && my >= TABS_Y) {
      Row row = rowAt(mx, my);
      if (row == null) return false;
      if (row.overview()) {
        playClick();
        openOverview();
      } else if (row.result() != null) {
        jumpTo(row.tab(), row.result(), smooth());
      } else if (row.tab() != null) {
        select(row.tab());
      } else {
        if (!COLLAPSED.remove(row.group())) COLLAPSED.add(row.group());
        rowsDirty = true;
      }
      return true;
    }

    if (button == 0 && overMinimap(mx, my)) {
      minimapDragging = true;
      moveToMinimap(mx, my);
      return true;
    }

    if (button == 0 && selected != null && inCanvas(mx, my)) {
      pressed = true;
      dragDistance = 0;
      if (editing && hovered != null) {
        draggingNode = hovered;
        dragOffsetX = toTreeX(mx) - nx(selected, hovered);
        dragOffsetY = toTreeY(my) - ny(selected, hovered);
      }
      return true;
    }
    return false;
  }

  private double toTreeX(double mx) {
    return (mx - canvasX0() - selected.panX) / selected.zoom;
  }

  private double toTreeY(double my) {
    return (my - canvasY0() - selected.panY) / selected.zoom;
  }

  /** Moves the dragged node under the mouse, snapped to half cells (tenths with Shift). */
  private void dragNode(double mx, double my) {
    AdvTab tab = selected;
    float step = hasShiftDown() ? 0.1f : 0.5f;
    float gx = (float) ((toTreeX(mx) - dragOffsetX) / tab.style.spacing().x);
    float gy = (float) ((toTreeY(my) - dragOffsetY) / tab.style.spacing().y);
    tab.move(
      draggingNode,
      new Vec2(Math.round(gx / step) * step, Math.round(gy / step) * step)
    );
  }

  @Override
  public boolean mouseDragged(
    double mx,
    double my,
    int button,
    double dx,
    double dy
  ) {
    if (minimapDragging) {
      moveToMinimap(mx, my);
      return true;
    }
    if (pressed && selected != null) {
      dragDistance += Math.abs(dx) + Math.abs(dy);
      if (draggingNode != null) {
        if (dragDistance >= 3) dragNode(mx, my);
      } else {
        selected.setView(selected.panX + dx, selected.panY + dy, selected.zoom);
      }
      return true;
    }
    return super.mouseDragged(mx, my, button, dx, dy);
  }

  @Override
  public boolean mouseReleased(double mx, double my, int button) {
    if (minimapDragging && button == 0) {
      minimapDragging = false;
      return true;
    }
    if (pressed && button == 0) {
      pressed = false;
      draggingNode = null;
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
    if (overview) {
      overviewPanel.mouseScrolled(scrollY);
      return true;
    }
    if (focused != null && mx >= width - DETAILS_W) {
      detailsScroll = Math.max(0, detailsScroll - scrollY * 10);
      return true;
    }
    if (selected != null && inCanvas(mx, my)) {
      zoomAt(
        selected,
        scrollY > 0 ? ZOOM_STEP : 1f / ZOOM_STEP,
        mx - canvasX0(),
        my - canvasY0(),
        false
      );
      return true;
    }
    return false;
  }

  @Override
  public boolean keyPressed(int key, int scan, int modifiers) {
    if (search.isFocused()) {
      if (key == GLFW.GLFW_KEY_ESCAPE) {
        if (!query.isEmpty()) search.setValue("");
        search.setFocused(false);
        setFocused(null);
        return true;
      }
      if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
        for (Row row : rows) {
          if (row.result() != null) {
            jumpTo(row.tab(), row.result(), smooth());
            break;
          }
        }
        return true;
      }
      return super.keyPressed(key, scan, modifiers);
    }

    if (key == GLFW.GLFW_KEY_F && hasControlDown()) {
      setFocused(search);
      search.setFocused(true);
      return true;
    }
    if (key == GLFW.GLFW_KEY_ESCAPE) {
      if (!query.isEmpty()) {
        search.setValue("");
        return true;
      }
      if (focused != null) {
        focused = null;
        return true;
      }
      if (editing) {
        editing = false;
        return true;
      }
      return super.keyPressed(key, scan, modifiers);
    }
    if (minecraft.options.keyAdvancements.matches(key, scan)) {
      onClose();
      return true;
    }

    if (key == GLFW.GLFW_KEY_PAGE_UP) {
      switchTab(-1);
      return true;
    }
    if (key == GLFW.GLFW_KEY_PAGE_DOWN) {
      switchTab(1);
      return true;
    }

    if (overview) {
      if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
        overviewPanel.scrollBy(key == GLFW.GLFW_KEY_UP ? -24 : 24);
        return true;
      }
      return super.keyPressed(key, scan, modifiers);
    }

    AdvTab tab = selected;
    if (tab != null) {
      double cx = canvasWidth() / 2.0,
        cy = canvasHeight() / 2.0;
      switch (key) {
        case GLFW.GLFW_KEY_LEFT -> {
          pan(tab, PAN_STEP, 0);
          return true;
        }
        case GLFW.GLFW_KEY_RIGHT -> {
          pan(tab, -PAN_STEP, 0);
          return true;
        }
        case GLFW.GLFW_KEY_UP -> {
          pan(tab, 0, PAN_STEP);
          return true;
        }
        case GLFW.GLFW_KEY_DOWN -> {
          pan(tab, 0, -PAN_STEP);
          return true;
        }
        case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> {
          zoomAt(tab, ZOOM_STEP, cx, cy, smooth());
          return true;
        }
        case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> {
          zoomAt(tab, 1f / ZOOM_STEP, cx, cy, smooth());
          return true;
        }
        case GLFW.GLFW_KEY_HOME -> {
          fit(tab, MIN_ZOOM, smooth());
          return true;
        }
        default -> {
        }
      }
    }
    return super.keyPressed(key, scan, modifiers);
  }

  private void pan(AdvTab tab, double dx, double dy) {
    tab.moveTo(
      tab.targetX() + dx,
      tab.targetY() + dy,
      tab.targetZoom(),
      smooth()
    );
  }

  /** Typing a letter or digit anywhere starts a search. */
  @Override
  public boolean charTyped(char c, int modifiers) {
    if (!search.isFocused() && Character.isLetterOrDigit(c)) {
      setFocused(search);
      search.setFocused(true);
      return search.charTyped(c, modifiers);
    }
    return super.charTyped(c, modifiers);
  }
}
