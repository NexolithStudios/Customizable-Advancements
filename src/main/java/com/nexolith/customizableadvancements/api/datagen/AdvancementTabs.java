package com.nexolith.customizableadvancements.api.datagen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.nexolith.customizableadvancements.api.AdvancementTab;
import com.nexolith.customizableadvancements.api.TabStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.data.AdvancementProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/**
 * Datagen entry point. From your mod's GatherDataEvent handler:
 * <pre>AdvancementTabs.register(event, "mymod", ModAdvancements::tabs);</pre>
 * Generates the advancements (data), tab styles and translations (assets).
 */
public final class AdvancementTabs {
  public static void register(
    GatherDataEvent event,
    String modId,
    Function<HolderLookup.Provider, List<AdvancementTab>> tabs
  ) {
    DataGenerator generator = event.getGenerator();
    PackOutput output = generator.getPackOutput();
    CompletableFuture<HolderLookup.Provider> lookup = event.getLookupProvider();

    generator.addProvider(
      event.includeServer(),
      new AdvancementProvider(
        output,
        lookup,
        event.getExistingFileHelper(),
        List.of((registries, saver, files) ->
          tabs.apply(registries).forEach(tab -> tab.saveAdvancements(saver))
        )
      )
    );
    generator.addProvider(
      event.includeClient(),
      new StyleProvider(output, lookup, modId, tabs)
    );
    generator.addProvider(
      event.includeClient(),
      new LangProvider(output, lookup, modId, tabs)
    );
    generator.addProvider(
      event.includeClient(),
      new PagesProvider(output, lookup, modId, tabs)
    );
  }

  /** Writes assets/<ns>/advancement_tabs/<tab>/root.json for every tab. */
  private record StyleProvider(
    PackOutput output,
    CompletableFuture<HolderLookup.Provider> lookup,
    String modId,
    Function<HolderLookup.Provider, List<AdvancementTab>> tabs
  ) implements DataProvider {
    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
      PackOutput.PathProvider paths = output.createPathProvider(
        PackOutput.Target.RESOURCE_PACK,
        "advancement_tabs"
      );
      return lookup.thenCompose(registries ->
        CompletableFuture.allOf(
          tabs
            .apply(registries)
            .stream()
            .map(tab -> {
              JsonElement json = TabStyle.CODEC.encodeStart(
                JsonOps.INSTANCE,
                tab.style()
              ).getOrThrow();
              return DataProvider.saveStable(
                cache,
                json,
                paths.json(tab.rootId())
              );
            })
            .toArray(CompletableFuture[]::new)
        )
      );
    }

    @Override
    public String getName() {
      return "Advancement tab styles: " + modId;
    }
  }

  /**
   * Writes assets/<modid>_generated/lang/<locale>.json from translate() calls. The separate
   * namespace never collides with hand-written lang files; Minecraft merges every namespace's.
   */
  private record LangProvider(
    PackOutput output,
    CompletableFuture<HolderLookup.Provider> lookup,
    String modId,
    Function<HolderLookup.Provider, List<AdvancementTab>> tabs
  ) implements DataProvider {
    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
      PackOutput.PathProvider paths = output.createPathProvider(
        PackOutput.Target.RESOURCE_PACK,
        "lang"
      );
      return lookup.thenCompose(registries -> {
        Map<String, Map<String, String>> merged = new TreeMap<>();
        for (AdvancementTab tab : tabs.apply(registries)) {
          tab
            .translations()
            .forEach((locale, entries) ->
              merged
                .computeIfAbsent(locale, l -> new TreeMap<>())
                .putAll(entries)
            );
        }
        return CompletableFuture.allOf(
          merged
            .entrySet()
            .stream()
            .map(entry -> {
              JsonObject json = new JsonObject();
              entry.getValue().forEach(json::addProperty);
              return DataProvider.saveStable(
                cache,
                json,
                paths.json(
                  ResourceLocation.fromNamespaceAndPath(
                    modId + "_generated",
                    entry.getKey()
                  )
                )
              );
            })
            .toArray(CompletableFuture[]::new)
        );
      });
    }

    @Override
    public String getName() {
      return "Advancement translations: " + modId;
    }
  }

  /** Writes assets/<ns>/advancement_pages/<tab>/<name>.json for advancements with lore pages. */
  private record PagesProvider(
    PackOutput output,
    CompletableFuture<HolderLookup.Provider> lookup,
    String modId,
    Function<HolderLookup.Provider, List<AdvancementTab>> tabs
  ) implements DataProvider {
    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
      PackOutput.PathProvider paths = output.createPathProvider(
        PackOutput.Target.RESOURCE_PACK,
        "advancement_pages"
      );
      return lookup.thenCompose(registries -> {
        List<CompletableFuture<?>> writes = new ArrayList<>();
        for (AdvancementTab tab : tabs.apply(registries)) {
          tab
            .pages()
            .forEach((id, pages) -> {
              JsonObject json = new JsonObject();
              json.add(
                "pages",
                ComponentSerialization.CODEC.listOf()
                  .encodeStart(JsonOps.INSTANCE, pages)
                  .getOrThrow()
              );
              writes.add(DataProvider.saveStable(cache, json, paths.json(id)));
            });
        }
        return CompletableFuture.allOf(
          writes.toArray(CompletableFuture[]::new)
        );
      });
    }

    @Override
    public String getName() {
      return "Advancement lore pages: " + modId;
    }
  }

  private AdvancementTabs() {}
}
