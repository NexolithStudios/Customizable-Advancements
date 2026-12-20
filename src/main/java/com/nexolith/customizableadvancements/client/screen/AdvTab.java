package com.nexolith.customizableadvancements.client.screen;

import com.nexolith.customizableadvancements.api.TabStyle;
import com.nexolith.customizableadvancements.client.TabStyles;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.advancements.AdvancementNode;

final class AdvTab {
  final AdvancementNode root;
  final List<AdvancementNode> nodes = new ArrayList<>();
  TabStyle style = TabStyle.DEFAULT;
  double panX, panY;
  float zoom = 1f;
  boolean centered;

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
}
