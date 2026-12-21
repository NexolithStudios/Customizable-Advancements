package com.nexolith.customizableadvancements.client;

import net.minecraft.advancements.AdvancementNode;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;

/** Display names for advancement criteria, shared by the screen and the tracker HUD. */
public final class CriterionNames {
  /** Lang key "advancements.<ns>.<path with dots>.criteria.<key>" if present, else a prettified key. */
  public static String get(AdvancementNode node, String criterion) {
    ResourceLocation id = node.holder().id();
    String key =
      "advancements." +
      id.getNamespace() +
      "." +
      id.getPath().replace('/', '.') +
      ".criterion." +
      criterion;
    Language lang = Language.getInstance();
    return lang.has(key) ? lang.getOrDefault(key) : pretty(criterion);
  }

  private static String pretty(String criterion) {
    String s = criterion.contains(":")
      ? criterion.substring(criterion.indexOf(':') + 1)
      : criterion;
    s = s.replace('/', ' ').replace('_', ' ');
    return s.isEmpty()
      ? s
      : Character.toUpperCase(s.charAt(0)) + s.substring(1);
  }

  private CriterionNames() {}
}
