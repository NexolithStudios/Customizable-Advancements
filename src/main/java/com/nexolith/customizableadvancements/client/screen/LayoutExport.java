package com.nexolith.customizableadvancements.client.screen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.nexolith.customizableadvancements.api.TabStyle;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec2;
import net.neoforged.fml.loading.FMLPaths;

/** Writes a tab's edited layout as tab-style JSON, ready to merge into a resource pack. */
final class LayoutExport {
  private static final Gson GSON = new GsonBuilder()
    .setPrettyPrinting()
    .create();

  /**
   * Saves customizable_advancements/exports/<namespace>/<root path>.json in the game folder
   * and copies the same JSON to the clipboard. Returns the path relative to the game folder.
   */
  static String export(AdvTab tab) throws IOException {
    JsonObject json = new JsonObject();
    if (tab.style.layout() != TabStyle.TreeLayout.VANILLA) json.addProperty(
      "layout",
      tab.style.layout().getSerializedName()
    );
    JsonObject positions = new JsonObject();
    for (Map.Entry<ResourceLocation, Vec2> entry : tab
      .manualPositions()
      .entrySet()) {
      JsonArray at = new JsonArray();
      at.add(round(entry.getValue().x));
      at.add(round(entry.getValue().y));
      positions.add(entry.getKey().toString(), at);
    }
    json.add("positions", positions);
    String text = GSON.toJson(json);

    ResourceLocation root = tab.root.holder().id();
    String relative =
      "customizable_advancements/exports/" +
      root.getNamespace() +
      "/" +
      root.getPath() +
      ".json";
    Path file = FMLPaths.GAMEDIR.get().resolve(relative);
    Files.createDirectories(file.getParent());
    Files.writeString(file, text);
    Minecraft.getInstance().keyboardHandler.setClipboard(text);
    return relative;
  }

  /** Two decimals, so 1.5 stays 1.5 instead of 1.50000001. */
  private static Float round(float value) {
    return Math.round(value * 100f) / 100f;
  }

  private LayoutExport() {}
}
