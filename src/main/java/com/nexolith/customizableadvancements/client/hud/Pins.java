package com.nexolith.customizableadvancements.client.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.nexolith.customizableadvancements.client.ClientConfig;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

/** Advancements pinned to the HUD tracker, saved to config/customizable_advancements_pins.json. */
public final class Pins {
  /** Upper bound of the maxPins setting; pins past the current setting stay saved but hidden. */
  private static final int HARD_LIMIT = 10;
  private static final Logger LOGGER = LogUtils.getLogger();
  private static final Set<ResourceLocation> PINNED = new LinkedHashSet<>();
  private static boolean loaded;

  public static Set<ResourceLocation> all() {
    load();
    return Collections.unmodifiableSet(PINNED);
  }

  /** How many can be pinned at once. */
  public static int max() {
    try {
      return ClientConfig.MAX_PINS.get();
    } catch (RuntimeException e) {
      return 3; // config not loaded yet
    }
  }

  public static boolean isPinned(ResourceLocation id) {
    load();
    return PINNED.contains(id);
  }

  /** Pins or unpins. Returns false if pinning failed because the tracker is full. */
  public static boolean toggle(ResourceLocation id) {
    load();
    if (PINNED.remove(id)) {
      save();
      return true;
    }
    if (PINNED.size() >= max()) return false;
    PINNED.add(id);
    save();
    return true;
  }

  public static void unpin(ResourceLocation id) {
    load();
    if (PINNED.remove(id)) save();
  }

  private static Path file() {
    return FMLPaths.CONFIGDIR.get().resolve(
      "customizable_advancements_pins.json"
    );
  }

  private static void load() {
    if (loaded) return;
    loaded = true;
    Path file = file();
    if (!Files.exists(file)) return;
    try (Reader reader = Files.newBufferedReader(file)) {
      for (JsonElement e : JsonParser.parseReader(reader).getAsJsonArray()) {
        ResourceLocation id = ResourceLocation.tryParse(e.getAsString());
        if (id != null && PINNED.size() < HARD_LIMIT) PINNED.add(id);
      }
    } catch (Exception e) {
      LOGGER.warn("Couldn't read pinned advancements", e);
    }
  }

  private static void save() {
    JsonArray array = new JsonArray();
    PINNED.forEach(id -> array.add(id.toString()));
    try {
      Files.writeString(file(), array.toString());
    } catch (IOException e) {
      LOGGER.warn("Couldn't save pinned advancements", e);
    }
  }

  private Pins() {}
}
