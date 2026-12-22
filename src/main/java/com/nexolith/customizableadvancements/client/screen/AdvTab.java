package com.nexolith.customizableadvancements.client.screen;

import com.nexolith.customizableadvancements.api.TabStyle;
import com.nexolith.customizableadvancements.client.TabStyles;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.advancements.AdvancementNode;

/** One tab of the screen: its nodes, style and camera. */
final class AdvTab {
  final AdvancementNode root;
  final List<AdvancementNode> nodes = new ArrayList<>();
  TabStyle style = TabStyle.DEFAULT;
  boolean centered;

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
