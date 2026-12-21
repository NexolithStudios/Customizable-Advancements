package com.nexolith.customizableadvancements.client;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * Lore pages from assets/<namespace>/advancement_pages/<advancement path>.json:
 * { "pages": [ <text component>, ... ] }
 */
public final class AdvancementPages extends SimpleJsonResourceReloadListener {
  public static final AdvancementPages INSTANCE = new AdvancementPages();
  public static final Codec<List<Component>> CODEC =
    ComponentSerialization.CODEC.listOf().fieldOf("pages").codec();
  private static final Logger LOGGER = LogUtils.getLogger();

  private Map<ResourceLocation, List<Component>> pages = Map.of();

  private AdvancementPages() {
    super(new Gson(), "advancement_pages");
  }

  public static List<Component> get(ResourceLocation advancement) {
    return INSTANCE.pages.getOrDefault(advancement, List.of());
  }

  @Override
  protected void apply(
    Map<ResourceLocation, JsonElement> files,
    ResourceManager manager,
    ProfilerFiller profiler
  ) {
    Map<ResourceLocation, List<Component>> parsed = new HashMap<>();
    files.forEach((id, json) ->
      CODEC.parse(JsonOps.INSTANCE, json)
        .resultOrPartial(error ->
          LOGGER.error("Invalid advancement pages {}: {}", id, error)
        )
        .ifPresent(list -> parsed.put(id, List.copyOf(list)))
    );
    pages = Map.copyOf(parsed);
    LOGGER.info("Loaded lore pages for {} advancements", pages.size());
  }
}
