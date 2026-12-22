package com.nexolith.customizableadvancements.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.nexolith.customizableadvancements.CustomizableAdvancements;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.slf4j.Logger;

/**
 * Remembers, per world and tab, when the player last looked at each advancement tab, so
 * advancements completed since then can be shown as new. The first time a world is joined,
 * everything already completed counts as seen. Saved to
 * config/customizable_advancements_seen.json.
 */
@EventBusSubscriber(
  modid = CustomizableAdvancements.MOD_ID,
  value = Dist.CLIENT
)
public final class SeenTracker {
  private static final Logger LOGGER = LogUtils.getLogger();
  private static final Gson GSON = new GsonBuilder()
    .setPrettyPrinting()
    .create();
  private static JsonObject data;

  /** The current world: its save folder in singleplayer, the server address in multiplayer. */
  public static String worldKey() {
    Minecraft mc = Minecraft.getInstance();
    IntegratedServer local = mc.getSingleplayerServer();
    if (local != null) {
      Path folder = local
        .getWorldPath(LevelResource.ROOT)
        .toAbsolutePath()
        .normalize()
        .getFileName();
      return "world:" + (folder == null ? "unknown" : folder.toString());
    }
    ServerData server = mc.getCurrentServer();
    if (server != null) return "server:" + server.ip;
    return "unknown";
  }

  /** Starts the "new" baseline when a world is first joined, not when the screen first opens. */
  @SubscribeEvent
  static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
    try {
      world();
    } catch (RuntimeException e) {
      LOGGER.warn("Couldn't read seen advancements", e);
    }
  }

  /** Epoch millis when the tab was last viewed in this world. */
  public static long lastSeen(ResourceLocation tab) {
    try {
      JsonObject world = world();
      JsonObject tabs = world.getAsJsonObject("tabs");
      JsonElement at = tabs.get(tab.toString());
      return at != null ? at.getAsLong() : world.get("since").getAsLong();
    } catch (RuntimeException e) {
      LOGGER.warn("Bad seen-advancements data, starting over", e);
      data = new JsonObject();
      return System.currentTimeMillis();
    }
  }

  /** Marks everything in the tab as seen as of now. */
  public static void markSeen(ResourceLocation tab) {
    try {
      world()
        .getAsJsonObject("tabs")
        .addProperty(tab.toString(), System.currentTimeMillis());
      save();
    } catch (RuntimeException e) {
      LOGGER.warn("Couldn't update seen advancements", e);
    }
  }

  private static JsonObject world() {
    load();
    String key = worldKey();
    JsonElement existing = data.get(key);
    JsonObject world;
    if (existing != null && existing.isJsonObject()) {
      world = existing.getAsJsonObject();
    } else {
      world = new JsonObject();
      data.add(key, world);
    }
    boolean changed = false;
    if (!world.has("since")) {
      world.addProperty("since", System.currentTimeMillis());
      changed = true;
    }
    JsonElement tabs = world.get("tabs");
    if (tabs == null || !tabs.isJsonObject()) {
      world.add("tabs", new JsonObject());
      changed = true;
    }
    if (changed) save();
    return world;
  }

  private static Path file() {
    return FMLPaths.CONFIGDIR.get().resolve(
      "customizable_advancements_seen.json"
    );
  }

  private static void load() {
    if (data != null) return;
    data = new JsonObject();
    Path file = file();
    if (!Files.exists(file)) return;
    try (Reader reader = Files.newBufferedReader(file)) {
      JsonElement json = JsonParser.parseReader(reader);
      if (json.isJsonObject()) data = json.getAsJsonObject();
    } catch (Exception e) {
      LOGGER.warn("Couldn't read seen advancements", e);
    }
  }

  private static void save() {
    try {
      Files.writeString(file(), GSON.toJson(data));
    } catch (IOException e) {
      LOGGER.warn("Couldn't save seen advancements", e);
    }
  }

  private SeenTracker() {}
}
