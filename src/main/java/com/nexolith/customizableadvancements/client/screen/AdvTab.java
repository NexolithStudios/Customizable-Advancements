package com.nexolith.customizableadvancements.client.screen;

import com.nexolith.customizableadvancements.api.TabStyle;
import com.nexolith.customizableadvancements.client.TabStyles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec2;

/** One tab of the screen: its nodes, style and camera. */
final class AdvTab {
  /** Layout editor moves per tab root (grid units), kept while the game runs. */
  private static final Map<
    ResourceLocation,
    Map<ResourceLocation, Vec2>
  > EDITS = new HashMap<>();

  final AdvancementNode root;
  final List<AdvancementNode> nodes = new ArrayList<>();
  TabStyle style = TabStyle.DEFAULT;
  boolean centered;
  private final Map<AdvancementNode, Vec2> layout = new HashMap<>();

  // Camera: what's drawn, and where it's easing to
  double panX, panY;
  float zoom = 1f;
  private double targetX, targetY;
  private float targetZoom = 1f;
  private boolean animating;

  AdvTab(AdvancementNode root) {
    this.root = root;
    rebuild();
  }

  void rebuild() {
    style = TabStyles.get(root.holder().id());
    nodes.clear();
    collect(root);
    computeLayout();
  }

  /** Grid position: an editor move, else the style's manual position, else the layout's. */
  Vec2 grid(AdvancementNode node) {
    ResourceLocation id = node.holder().id();
    Map<ResourceLocation, Vec2> edits = EDITS.get(root.holder().id());
    if (edits != null) {
      Vec2 moved = edits.get(id);
      if (moved != null) return moved;
    }
    Vec2 manual = style.positions().get(id);
    if (manual != null) return manual;
    Vec2 auto = layout.get(node);
    if (auto != null) return auto;
    DisplayInfo d = display(node);
    return new Vec2(d.getX(), d.getY());
  }

  boolean moved(AdvancementNode node) {
    Map<ResourceLocation, Vec2> edits = EDITS.get(root.holder().id());
    return edits != null && edits.containsKey(node.holder().id());
  }

  void move(AdvancementNode node, Vec2 grid) {
    EDITS.computeIfAbsent(root.holder().id(), k -> new LinkedHashMap<>()).put(
      node.holder().id(),
      grid
    );
  }

  boolean hasEdits() {
    Map<ResourceLocation, Vec2> edits = EDITS.get(root.holder().id());
    return edits != null && !edits.isEmpty();
  }

  void resetEdits() {
    EDITS.remove(root.holder().id());
  }

  /** Positions that differ from the automatic layout: the style's, plus editor moves. */
  Map<ResourceLocation, Vec2> manualPositions() {
    Map<ResourceLocation, Vec2> out = new LinkedHashMap<>(style.positions());
    Map<ResourceLocation, Vec2> edits = EDITS.get(root.holder().id());
    if (edits != null) out.putAll(edits);
    return out;
  }

  private static DisplayInfo display(AdvancementNode node) {
    return node.holder().value().display().orElseThrow();
  }

  /** Grid positions for VERTICAL and RADIAL; VANILLA uses vanilla's own positions. */
  private void computeLayout() {
    layout.clear();
    switch (style.layout()) {
      case VANILLA -> {
      }
      case VERTICAL -> {
        for (AdvancementNode node : nodes) {
          DisplayInfo d = display(node);
          layout.put(node, new Vec2(d.getY(), d.getX()));
        }
      }
      case RADIAL -> {
        if (nodes.isEmpty()) return;
        float rootDepth = display(root).getX();
        float minRow = Float.MAX_VALUE,
          maxRow = -Float.MAX_VALUE,
          maxDepth = 0f;
        for (AdvancementNode node : nodes) {
          DisplayInfo d = display(node);
          minRow = Math.min(minRow, d.getY());
          maxRow = Math.max(maxRow, d.getY());
          maxDepth = Math.max(maxDepth, d.getX() - rootDepth);
        }
        // Vanilla rows become angles, depth becomes the ring; the outer ring gets
        // about a grid cell per row
        float rows = maxRow - minRow + 1f;
        float ring = Math.max(
          1.2f,
          (rows / (float) (2 * Math.PI * Math.max(1f, maxDepth))) * 1.4f
        );
        float aspect = style.spacing().x / style.spacing().y;
        for (AdvancementNode node : nodes) {
          DisplayInfo d = display(node);
          double angle =
            rows <= 1f ? 0.0 : (2 * Math.PI * (d.getY() - minRow)) / rows;
          float r = (d.getX() - rootDepth) * ring;
          layout.put(
            node,
            new Vec2(
              (float) (Math.cos(angle) * r),
              (float) (Math.sin(angle) * r * aspect)
            )
          );
        }
      }
    }
  }

  private void collect(AdvancementNode node) {
    if (node.holder().value().display().isPresent()) nodes.add(node);
    for (AdvancementNode child : node.children()) collect(child);
  }

  float percent(Predicate<AdvancementNode> done) {
    if (nodes.isEmpty()) return 0f;
    return nodes.stream().filter(done).count() / (float) nodes.size();
  }

  long count(Predicate<AdvancementNode> done) {
    return nodes.stream().filter(done).count();
  }

  /** Jumps the camera, cancelling any animation. */
  void setView(double x, double y, float z) {
    panX = targetX = x;
    panY = targetY = y;
    zoom = targetZoom = z;
    animating = false;
  }

  /** Eases the camera to a view, or jumps there when smooth is off. */
  void moveTo(double x, double y, float z, boolean smooth) {
    if (!smooth) {
      setView(x, y, z);
      return;
    }
    targetX = x;
    targetY = y;
    targetZoom = z;
    animating = true;
  }

  double targetX() {
    return animating ? targetX : panX;
  }

  double targetY() {
    return animating ? targetY : panY;
  }

  float targetZoom() {
    return animating ? targetZoom : zoom;
  }

  /** Advances the camera animation by dt seconds. */
  void tick(float dt) {
    if (!animating) return;
    double k = 1.0 - Math.exp(-dt * 14.0);
    panX += (targetX - panX) * k;
    panY += (targetY - panY) * k;
    zoom += (float) ((targetZoom - zoom) * k);
    if (
      Math.abs(targetX - panX) < 0.25 &&
      Math.abs(targetY - panY) < 0.25 &&
      Math.abs(targetZoom - zoom) < 0.001f
    ) setView(targetX, targetY, targetZoom);
  }
}
