package com.nexolith.customizableadvancements.api;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.Criterion;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.Nullable;

/**
 * One advancement tab defined in code: its advancements (data) and its look (assets).
 * Advancement ids are "<tab>/<name>", the root is "<tab>/root".
 */
public final class AdvancementTab {
  private final ResourceLocation id;
  private final ResourceLocation background;
  private final TabStyle style;
  private final List<Node> nodes;

  private AdvancementTab(
    ResourceLocation id,
    ResourceLocation background,
    TabStyle style,
    List<Node> nodes
  ) {
    this.id = id;
    this.background = background;
    this.style = style;
    this.nodes = nodes;
  }

  public static Builder builder(ResourceLocation id) {
    return new Builder(id);
  }

  /** The tab id; advancement ids are "<id>/<name>". */
  public ResourceLocation id() {
    return id;
  }

  public ResourceLocation rootId() {
    return nodeId("root");
  }

  public ResourceLocation nodeId(String name) {
    return id.withSuffix("/" + name);
  }

  public TabStyle style() {
    return style;
  }

  /** Builds and saves every advancement in this tab, parents before children. */
  public void saveAdvancements(Consumer<AdvancementHolder> saver) {
    Map<String, AdvancementHolder> built = new HashMap<>();
    for (Node node : nodes) {
      Advancement.Builder builder = Advancement.Builder.advancement();
      if (node.parent != null) {
        AdvancementHolder parent = built.get(node.parent);
        if (parent == null) {
          throw new IllegalStateException(
            "Advancement '" +
              node.name +
              "' in tab " +
              id +
              " has parent '" +
              node.parent +
              "', which doesn't exist or is defined after it"
          );
        }
        builder.parent(parent);
      }
      if (node.criteria.isEmpty()) {
        throw new IllegalStateException(
          "Advancement '" + node.name + "' in tab " + id + " has no criteria"
        );
      }

      String key = langKey(node.name);
      builder.display(
        node.icon,
        Component.translatableWithFallback(key + ".title", node.title),
        Component.translatableWithFallback(
          key + ".description",
          node.description
        ),
        node.parent == null ? background : null,
        node.type,
        node.toast,
        node.announce,
        node.hidden
      );

      node.criteria.forEach(builder::addCriterion);
      if (node.requirements != null) {
        builder.requirements(
          new AdvancementRequirements(checkRequirements(node))
        );
      } else {
        builder.requirements(
          node.anyOf
            ? AdvancementRequirements.Strategy.OR
            : AdvancementRequirements.Strategy.AND
        );
      }

      AdvancementRewards.Builder rewards = new AdvancementRewards.Builder();
      boolean hasRewards = false;
      if (node.xp > 0) {
        rewards.addExperience(node.xp);
        hasRewards = true;
      }
      for (ResourceKey<LootTable> table : node.loot) {
        rewards.addLootTable(table);
        hasRewards = true;
      }
      for (ResourceLocation recipe : node.recipes) {
        rewards.addRecipe(recipe);
        hasRewards = true;
      }
      if (node.function != null) {
        rewards.runs(node.function);
        hasRewards = true;
      }
      if (hasRewards) builder.rewards(rewards);

      built.put(node.name, builder.save(saver, nodeId(node.name).toString()));
    }
  }

  /** Every requirement key must be a criterion, and every criterion must be in a group. */
  private List<List<String>> checkRequirements(Node node) {
    Set<String> used = new HashSet<>();
    for (List<String> group : node.requirements) {
      if (group.isEmpty()) throw new IllegalStateException(
        "Advancement '" +
          node.name +
          "' in tab " +
          id +
          " has an empty requirement group"
      );
      for (String key : group) {
        if (!node.criteria.containsKey(key)) throw new IllegalStateException(
          "Advancement '" +
            node.name +
            "' in tab " +
            id +
            " requires criterion '" +
            key +
            "', which it doesn't have"
        );
        used.add(key);
      }
    }
    for (String key : node.criteria.keySet()) {
      if (!used.contains(key)) throw new IllegalStateException(
        "Advancement '" +
          node.name +
          "' in tab " +
          id +
          " has criterion '" +
          key +
          "', which no requirement group uses"
      );
    }
    return node.requirements;
  }

  private String langKey(String name) {
    return (
      "advancements." +
      id.getNamespace() +
      "." +
      id.getPath().replace('/', '.') +
      "." +
      name
    );
  }

  /** locale -> (translatation key -> text) for every manual translation in this tab. */
  public Map<String, Map<String, String>> translations() {
    Map<String, Map<String, String>> out = new TreeMap<>();
    for (Node node : nodes) {
      String key = langKey(node.name);
      node.translations.forEach((locale, text) -> {
        Map<String, String> lang = out.computeIfAbsent(locale, l ->
          new TreeMap<>()
        );
        lang.put(key + ".title", text[0]);
        if (text[1] != null) lang.put(key + ".description", text[1]);
      });
      node.criterionNames.forEach((criterion, text) ->
        out
          .computeIfAbsent("en_us", l -> new TreeMap<>())
          .put(key + ".criteria." + criterion, text)
      );
      for (int i = 0; i < node.pages.size(); i++) {
        out
          .computeIfAbsent("en_us", l -> new TreeMap<>())
          .put(key + ".page." + (i + 1), node.pages.get(i));
      }
      node.pageTranslations.forEach((locale, texts) -> {
        Map<String, String> lang = out.computeIfAbsent(locale, l ->
          new TreeMap<>()
        );
        texts.forEach((page, text) -> lang.put(key + ".page." + page, text));
      });
      node.criterionTranslations.forEach((locale, names) -> {
        Map<String, String> lang = out.computeIfAbsent(locale, l ->
          new TreeMap<>()
        );
        names.forEach((criterion, text) ->
          lang.put(key + ".criteria." + criterion, text)
        );
      });
    }
    return out;
  }

  /** advancement id -> lore pages, for every advancement in this tab that has any. */
  public Map<ResourceLocation, List<Component>> pages() {
    Map<ResourceLocation, List<Component>> out = new LinkedHashMap<>();
    for (Node node : nodes) {
      if (node.pages.isEmpty()) continue;
      String key = langKey(node.name);
      List<Component> list = new ArrayList<>();
      for (int i = 0; i < node.pages.size(); i++) {
        list.add(
          Component.translatableWithFallback(
            key + ".page." + (i + 1),
            node.pages.get(i)
          )
        );
      }
      out.put(nodeId(node.name), List.copyOf(list));
    }
    return out;
  }

  // ---------- nodes ----------

  public static final class Node {

    private final String name;
    private final @Nullable String parent;
    private ItemStack icon = new ItemStack(Items.BARRIER);
    private String title;
    private String description = "";
    private AdvancementType type = AdvancementType.TASK;
    private boolean toast = true;
    private boolean announce = true;
    private boolean hidden;
    private final Map<String, Criterion<?>> criteria = new LinkedHashMap<>();
    private boolean anyOf;
    private @Nullable List<List<String>> requirements;
    private int xp;
    private final List<ResourceKey<LootTable>> loot = new ArrayList<>();
    private final List<ResourceLocation> recipes = new ArrayList<>();
    private @Nullable ResourceLocation function;
    private @Nullable Vec2 position;
    private Optional<Integer> accent = Optional.empty();
    private Optional<TabStyle.FrameSprites> frame = Optional.empty();
    private final List<String> pages = new ArrayList<>();
    private final Map<String, Map<Integer, String>> pageTranslations =
      new LinkedHashMap<>();
    private final Map<String, String[]> translations = new LinkedHashMap<>();
    private final Map<String, String> criterionNames = new LinkedHashMap<>();
    private final Map<String, Map<String, String>> criterionTranslations =
      new LinkedHashMap<>();

    private Node(String name, @Nullable String parent) {
      this.name = name;
      this.parent = parent;
      this.title = name;
    }

    public Node icon(ItemLike item) {
      this.icon = new ItemStack(item);
      return this;
    }

    public Node icon(ItemStack stack) {
      this.icon = stack.copy();
      return this;
    }

    /** English text; translators can override "advancements.<ns>.<tab>.<name>.title". */
    public Node title(String title) {
      this.title = title;
      return this;
    }

    public Node description(String description) {
      this.description = description;
      return this;
    }

    /** Adds a lore page (English), read from the details panel's Lore button. */
    public Node page(String text) {
      pages.add(text);
      return this;
    }

    public Node translatePage(String locale, int page, String text) {
      pageTranslations
        .computeIfAbsent(checkLocale(locale), l -> new LinkedHashMap<>())
        .put(page, text);
      return this;
    }

    /** Accent for just this advancement, overriding its frame type's. */
    public Node accent(String hex) {
      this.accent = Optional.of(TabStyle.color(hex));
      return this;
    }

    /** Custom 24x24 frame for just this advancement; locked may be null to grey out obtained. */
    public Node frame(
      ResourceLocation obtained,
      @Nullable ResourceLocation locked
    ) {
      this.frame = Optional.of(
        new TabStyle.FrameSprites(obtained, Optional.ofNullable(locked))
      );
      return this;
    }

    /** Manual translation, e.g. translate("ru_ru", "Сырьё", "Соберите железо..."). */
    public Node translate(
      String locale,
      String title,
      @Nullable String description
    ) {
      translations.put(
        checkLocale(locale),
        new String[] { title, description }
      );
      return this;
    }

    /** Translates only the title. */
    public Node translate(String locale, String title) {
      return translate(locale, title, null);
    }

    public Node goal() {
      this.type = AdvancementType.GOAL;
      return this;
    }

    public Node challenge() {
      this.type = AdvancementType.CHALLENGE;
      return this;
    }

    /** Hidden until completed. */
    public Node hidden() {
      this.hidden = true;
      return this;
    }

    /** No toast and no chat message. */
    public Node silent() {
      this.toast = false;
      this.announce = false;
      return this;
    }

    /** No toast (still announced in chat). */
    public Node noToast() {
      this.toast = false;
      return this;
    }

    /** No chat message (still shows a toast). */
    public Node noAnnounce() {
      this.announce = false;
      return this;
    }

    public Node criterion(String key, Criterion<?> criterion) {
      criteria.put(key, criterion);
      return this;
    }

    /** Criterion with an English display name for the details panel. */
    public Node criterion(
      String key,
      Criterion<?> criterion,
      String displayName
    ) {
      criteria.put(key, criterion);
      criterionNames.put(key, displayName);
      return this;
    }

    /** Manual translation of a criterion's display name. */
    public Node translateCriterion(String locale, String key, String text) {
      criterionTranslations
        .computeIfAbsent(checkLocale(locale), l -> new LinkedHashMap<>())
        .put(key, text);
      return this;
    }

    private String checkLocale(String locale) {
      String code = locale.toLowerCase(Locale.ROOT);
      if (!code.matches("[a-z]{2,3}_[a-z0-9]{2,4}")) {
        throw new IllegalArgumentException(
          "Bad locale '" +
            locale +
            "' on '" +
            name +
            "', expected a code like ru_ru or pt_br"
        );
      }
      return code;
    }

    /** Completes when any criterion is met (default: all). */
    public Node anyOf() {
      this.anyOf = true;
      return this;
    }

    /**
     * Custom requirements: every group must be met, and a group is met by any one of its
     * criteria. List.of(List.of("a", "b"), List.of("c")) means (a or b) and c.
     */
    public Node requirements(List<List<String>> groups) {
      List<List<String>> copy = new ArrayList<>();
      for (List<String> group : groups) copy.add(List.copyOf(group));
      this.requirements = List.copyOf(copy);
      return this;
    }

    /** Experience reward. */
    public Node xp(int amount) {
      if (amount < 0) throw new IllegalArgumentException(
        "xp must be 0 or more, got " + amount + " on '" + name + "'"
      );
      this.xp = amount;
      return this;
    }

    /** Loot table reward, given when completed. */
    public Node loot(ResourceKey<LootTable> table) {
      loot.add(table);
      return this;
    }

    /** Recipe reward, unlocked when completed. */
    public Node recipe(ResourceLocation recipe) {
      recipes.add(recipe);
      return this;
    }

    /** Function reward, run as the player when completed. */
    public Node function(ResourceLocation function) {
      this.function = function;
      return this;
    }

    /** Manual grid position (columns, rows). Leave unset to use vanilla's automatic layout. */
    public Node at(float x, float y) {
      this.position = new Vec2(x, y);
      return this;
    }
  }

  // ---------- builder ----------

  public static final class Builder {

    private final ResourceLocation id;
    private ResourceLocation background = ResourceLocation.withDefaultNamespace(
      "textures/gui/advancements/backgrounds/stone.png"
    );
    private int order = TabStyle.DEFAULT_ORDER;
    private int backgroundColor = TabStyle.DEFAULT.backgroundColor();
    private final List<TabStyle.Layer> layers = new ArrayList<>();
    private float darken = TabStyle.DEFAULT.darken();
    private int lineColor = TabStyle.DEFAULT.lineColor();
    private Optional<Integer> lineDoneColor = Optional.empty();
    private int lineWidth = TabStyle.DEFAULT.lineWidth();
    private TabStyle.LineStyle lineStyle = TabStyle.LineStyle.ELBOW;
    private TabStyle.TreeLayout layout = TabStyle.TreeLayout.VANILLA;
    private final Map<String, Integer> accents = new LinkedHashMap<>();
    private final Map<String, TabStyle.FrameSprites> frames =
      new LinkedHashMap<>();
    private Optional<Integer> titleColor = Optional.empty();
    private Vec2 spacing = TabStyle.DEFAULT_SPACING;
    private Optional<String> group = Optional.empty();
    private boolean dashLocked;
    private final Map<String, String> toastHeaders = new LinkedHashMap<>();
    private final Map<String, ResourceLocation> toastSounds =
      new LinkedHashMap<>();
    private final List<Node> nodes = new ArrayList<>();
    private final Set<String> names = new HashSet<>();

    private Builder(ResourceLocation id) {
      this.id = id;
    }

    /** Sidebar position; lower comes first. Tabs without one keep their normal order after these. */
    public Builder order(int order) {
      this.order = order;
      return this;
    }

    /** Texture vanilla's screen (and other mods) use for this tab. */
    public Builder background(ResourceLocation texture) {
      this.background = texture;
      return this;
    }

    public Builder backgroundColor(String hex) {
      this.backgroundColor = TabStyle.color(hex);
      return this;
    }

    /** Adds a background layer; layers draw in order. */
    public Builder layer(TabStyle.Layer layer) {
      layers.add(layer);
      return this;
    }

    /** 0 = no darkening, 1 = black. */
    public Builder darken(float amount) {
      if (amount < 0f || amount > 1f) throw new IllegalArgumentException(
        "darken must be 0-1, got " + amount + " in tab " + id
      );
      this.darken = amount;
      return this;
    }

    public Builder lines(String color, String doneColor) {
      this.lineColor = TabStyle.color(color);
      this.lineDoneColor = Optional.of(TabStyle.color(doneColor));
      return this;
    }

    public Builder lineWidth(int width) {
      if (width < 1 || width > 6) throw new IllegalArgumentException(
        "lineWidth must be 1-6, got " + width + " in tab " + id
      );
      this.lineWidth = width;
      return this;
    }

    /** How the tree is arranged: VANILLA (rightward), VERTICAL (downward) or RADIAL. */
    public Builder layout(TabStyle.TreeLayout layout) {
      this.layout = layout;
      return this;
    }

    public Builder lineStyle(TabStyle.LineStyle style) {
      this.lineStyle = style;
      return this;
    }

    public Builder accent(AdvancementType type, String hex) {
      accents.put(type.getSerializedName(), TabStyle.color(hex));
      return this;
    }

    /** Custom 24x24 frame texture for a type; locked may be null to grey out the obtained one. */
    public Builder frame(
      AdvancementType type,
      ResourceLocation obtained,
      @Nullable ResourceLocation locked
    ) {
      frames.put(
        type.getSerializedName(),
        new TabStyle.FrameSprites(obtained, Optional.ofNullable(locked))
      );
      return this;
    }

    public Builder titleColor(String hex) {
      this.titleColor = Optional.of(TabStyle.color(hex));
      return this;
    }

    /** Sidebar group; tabs sharing one collapse together. A lang key or plain text. */
    public Builder group(String group) {
      this.group = Optional.of(group);
      return this;
    }

    /** Draw lines to not-yet-done advancements dashed. */
    public Builder dashLocked() {
      this.dashLocked = true;
      return this;
    }

    /** Toast header for a frame type, e.g. toastHeader(TASK, "SUIT UNLOCKED"). A lang key or plain text. */
    public Builder toastHeader(AdvancementType type, String header) {
      toastHeaders.put(type.getSerializedName(), header);
      return this;
    }

    /** Sound played when an advancement of this frame type is completed. */
    public Builder toastSound(AdvancementType type, ResourceLocation sound) {
      toastSounds.put(type.getSerializedName(), sound);
      return this;
    }

    public Builder toastSound(AdvancementType type, SoundEvent sound) {
      return toastSound(type, sound.getLocation());
    }

    /** Pixels per grid column/row (default 34 x 30). */
    public Builder spacing(float x, float y) {
      this.spacing = new Vec2(x, y);
      return this;
    }

    /** The tab's root advancement (its icon and title are the tab's). Call first. */
    public Builder root(Consumer<Node> setup) {
      if (!nodes.isEmpty()) throw new IllegalStateException(
        "root() must be called before node() in tab " + id
      );
      Node node = newNode("root", null);
      setup.accept(node);
      nodes.add(node);
      return this;
    }

    /** An advancement under parent, which must be defined before it ("root" for the root). */
    public Builder node(String name, String parent, Consumer<Node> setup) {
      if (nodes.isEmpty()) throw new IllegalStateException(
        "root() must be called before node('" + name + "') in tab " + id
      );
      Node node = newNode(name, parent);
      setup.accept(node);
      nodes.add(node);
      return this;
    }

    private Node newNode(String name, @Nullable String parent) {
      if (
        !ResourceLocation.isValidPath(name)
      ) throw new IllegalArgumentException(
        "Invalid advancement name '" +
          name +
          "' in tab " +
          id +
          ", use only a-z 0-9 _ - . /"
      );
      if (names.contains(name)) throw new IllegalArgumentException(
        "Duplicate advancement name '" + name + "' in tab " + id
      );
      if (parent != null && !names.contains(parent)) {
        throw new IllegalArgumentException(
          "Advancement '" +
            name +
            "' in tab " +
            id +
            " has parent '" +
            parent +
            "', which isn't defined before it"
        );
      }
      names.add(name);
      return new Node(name, parent);
    }

    public AdvancementTab build() {
      if (nodes.isEmpty()) throw new IllegalStateException(
        "Tab " + id + " has no root()"
      );

      Map<ResourceLocation, Vec2> positions = new LinkedHashMap<>();
      Map<ResourceLocation, TabStyle.NodeStyle> nodeStyles =
        new LinkedHashMap<>();
      for (Node node : nodes) {
        ResourceLocation nodeId = id.withSuffix("/" + node.name);
        if (node.position != null) positions.put(nodeId, node.position);
        if (node.accent.isPresent() || node.frame.isPresent()) nodeStyles.put(
          nodeId,
          new TabStyle.NodeStyle(node.accent, node.frame)
        );
      }

      TabStyle style = new TabStyle(
        order,
        backgroundColor,
        List.copyOf(layers),
        darken,
        lineColor,
        lineDoneColor,
        lineWidth,
        lineStyle,
        Map.copyOf(accents),
        Map.copyOf(frames),
        titleColor,
        spacing,
        Map.copyOf(positions),
        group,
        Map.copyOf(nodeStyles),
        dashLocked,
        new TabStyle.ToastStyle(
          Map.copyOf(toastHeaders),
          Map.copyOf(toastSounds)
        ),
        layout
      );
      return new AdvancementTab(id, background, style, List.copyOf(nodes));
    }
  }
}
