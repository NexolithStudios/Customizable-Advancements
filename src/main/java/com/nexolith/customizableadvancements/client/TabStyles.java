package com.nexolith.customizableadvancements.client;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import com.nexolith.customizableadvancements.api.TabStyle;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/** Loads advancement tab styles from assets/<namespace>/advancement_tabs/. */
public final class TabStyles extends SimpleJsonResourceReloadListener {
  public static final TabStyles INSTANCE = new TabStyles();
  private static final Logger LOGGER = LogUtils.getLogger();

  private Map<ResourceLocation, TabStyle> styles = Map.of();
  private static volatile int generation;

  private TabStyles() {
    super(new Gson(), "advancement_tabs");
  }

  public static int generation() {
    return generation;
  }

  public static TabStyle get(ResourceLocation rootAdvancement) {
    return INSTANCE.styles.getOrDefault(rootAdvancement, TabStyle.DEFAULT);
  }

  @Override
  protected void apply(
    Map<ResourceLocation, JsonElement> files,
    ResourceManager manager,
    ProfilerFiller profiler
  ) {
    Map<ResourceLocation, TabStyle> parsed = new HashMap<>();
    files.forEach((id, json) ->
      TabStyle.CODEC.parse(JsonOps.INSTANCE, json)
        .resultOrPartial(error ->
          LOGGER.error("Invalid advancement tab style {}: {}", id, error)
        )
        .ifPresent(style -> parsed.put(id, style))
    );
    styles = Map.copyOf(parsed);
    generation++;
    LOGGER.info("Loaded {} advancement tab styles", styles.size());
  }
}
