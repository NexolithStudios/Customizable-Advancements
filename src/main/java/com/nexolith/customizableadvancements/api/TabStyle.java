package com.nexolith.customizableadvancements.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec2;

/**
 * Visual style of one advancement tab. Loaded on the client from
 * assets/<namespace>/advancement_tabs/<root path>.json, e.g. the tab whose root is
 * mymod:things/root reads assets/mymod/advancement_tabs/things/root.json.
 */
public record TabStyle(
  int order,
  int backgroundColor,
  List<Layer> layers,
  float darken,
  int lineColor,
  Optional<Integer> lineDoneColor,
  int lineWidth,
  LineStyle lineStyle,
  Map<String, Integer> accents,
  Map<String, FrameSprites> frames,
  Optional<Integer> titleColor,
  Vec2 spacing,
  Map<ResourceLocation, Vec2> positions,
  Optional<String> group,
  Map<ResourceLocation, NodeStyle> nodes,
  boolean dashLocked,
  ToastStyle toast,
  TreeLayout layout
) {
  public static final int DEFAULT_ORDER = 1000;
  public static final Vec2 DEFAULT_SPACING = new Vec2(34, 30);

  public static final Codec<Integer> COLOR = Codec.STRING.comapFlatMap(
    TabStyle::parseColor,
    c -> String.format("#%08X", c)
  );
  public static final Codec<Vec2> VEC2 = Codec.FLOAT.listOf().comapFlatMap(
    l ->
      l.size() == 2
        ? DataResult.success(new Vec2(l.get(0), l.get(1)))
        : DataResult.error(() -> "Expected [x, y]"),
    v -> List.of(v.x, v.y)
  );

  /**
   * The JSON is one flat object. RecordCodecBuilder takes at most 16 fields, so the codec
   * is two flattened halves (Look and Layout) that read and write the same object.
   */
  public static final Codec<TabStyle> CODEC = RecordCodecBuilder.create(i ->
    i
      .group(Look.CODEC.forGetter(Look::of), Layout.CODEC.forGetter(Layout::of))
      .apply(i, TabStyle::combine)
  );

  public static final TabStyle DEFAULT = new TabStyle(
    DEFAULT_ORDER,
    0xFF0C0E12,
    List.of(),
    0.72f,
    0xFF4A505C,
    Optional.empty(),
    2,
    LineStyle.ELBOW,
    Map.of(),
    Map.of(),
    Optional.empty(),
    DEFAULT_SPACING,
    Map.of(),
    Optional.empty(),
    Map.of(),
    false,
    ToastStyle.DEFAULT,
    TreeLayout.VANILLA
  );

  private static TabStyle combine(Look look, Layout layout) {
    return new TabStyle(
      look.order(),
      look.backgroundColor(),
      look.layers(),
      look.darken(),
      look.lineColor(),
      look.lineDoneColor(),
      look.lineWidth(),
      look.lineStyle(),
      layout.accents(),
      layout.frames(),
      look.titleColor(),
      layout.spacing(),
      layout.positions(),
      layout.group(),
      layout.nodes(),
      look.dashLocked(),
      layout.toast(),
      layout.layout()
    );
  }

  /** Background, lines and title color. */
  private record Look(
    int order,
    int backgroundColor,
    List<Layer> layers,
    float darken,
    int lineColor,
    Optional<Integer> lineDoneColor,
    int lineWidth,
    LineStyle lineStyle,
    boolean dashLocked,
    Optional<Integer> titleColor
  ) {
    static final MapCodec<Look> CODEC = RecordCodecBuilder.mapCodec(i ->
      i
        .group(
          Codec.INT.optionalFieldOf("order", DEFAULT_ORDER).forGetter(
            Look::order
          ),
          COLOR.optionalFieldOf("background_color", 0xFF0C0E12).forGetter(
            Look::backgroundColor
          ),
          Layer.CODEC.listOf()
            .optionalFieldOf("layers", List.of())
            .forGetter(Look::layers),
          Codec.floatRange(0f, 1f)
            .optionalFieldOf("darken", 0.72f)
            .forGetter(Look::darken),
          COLOR.optionalFieldOf("line_color", 0xFF4A505C).forGetter(
            Look::lineColor
          ),
          COLOR.optionalFieldOf("line_done_color").forGetter(
            Look::lineDoneColor
          ),
          Codec.intRange(1, 6)
            .optionalFieldOf("line_width", 2)
            .forGetter(Look::lineWidth),
          LineStyle.CODEC.optionalFieldOf(
            "line_style",
            LineStyle.ELBOW
          ).forGetter(Look::lineStyle),
          Codec.BOOL.optionalFieldOf("dash_locked", false).forGetter(
            Look::dashLocked
          ),
          COLOR.optionalFieldOf("title_color").forGetter(Look::titleColor)
        )
        .apply(i, Look::new)
    );

    static Look of(TabStyle s) {
      return new Look(
        s.order(),
        s.backgroundColor(),
        s.layers(),
        s.darken(),
        s.lineColor(),
        s.lineDoneColor(),
        s.lineWidth(),
        s.lineStyle(),
        s.dashLocked(),
        s.titleColor()
      );
    }
  }

  /** Node look, layout, sidebar group and toasts. */
  private record Layout(
    Map<String, Integer> accents,
    Map<String, FrameSprites> frames,
    Vec2 spacing,
    Map<ResourceLocation, Vec2> positions,
    Optional<String> group,
    Map<ResourceLocation, NodeStyle> nodes,
    ToastStyle toast,
    TreeLayout layout
  ) {
    static final MapCodec<Layout> CODEC = RecordCodecBuilder.mapCodec(i ->
      i
        .group(
          Codec.unboundedMap(Codec.STRING, COLOR)
            .optionalFieldOf("accents", Map.of())
            .forGetter(Layout::accents),
          Codec.unboundedMap(Codec.STRING, FrameSprites.CODEC)
            .optionalFieldOf("frames", Map.of())
            .forGetter(Layout::frames),
          VEC2.optionalFieldOf("spacing", DEFAULT_SPACING).forGetter(
            Layout::spacing
          ),
          Codec.unboundedMap(ResourceLocation.CODEC, VEC2)
            .optionalFieldOf("positions", Map.of())
            .forGetter(Layout::positions),
          Codec.STRING.optionalFieldOf("group").forGetter(Layout::group),
          Codec.unboundedMap(ResourceLocation.CODEC, NodeStyle.CODEC)
            .optionalFieldOf("nodes", Map.of())
            .forGetter(Layout::nodes),
          ToastStyle.CODEC.optionalFieldOf(
            "toast",
            ToastStyle.DEFAULT
          ).forGetter(Layout::toast),
          TreeLayout.CODEC.optionalFieldOf(
            "layout",
            TreeLayout.VANILLA
          ).forGetter(Layout::layout)
        )
        .apply(i, Layout::new)
    );

    static Layout of(TabStyle s) {
      return new Layout(
        s.accents(),
        s.frames(),
        s.spacing(),
        s.positions(),
        s.group(),
        s.nodes(),
        s.toast(),
        s.layout()
      );
    }
  }

  /** Accent for a frame type: the tab's override, else the built-in defaults. */
  public int accent(AdvancementType type) {
    Integer custom = accents.get(type.getSerializedName());
    if (custom != null) return custom;
    return switch (type) {
      case TASK -> 0xFF00E5FF;
      case GOAL -> 0xFFFF8A00;
      case CHALLENGE -> 0xFFB066FF;
    };
  }

  public Optional<FrameSprites> frame(AdvancementType type) {
    return Optional.ofNullable(frames.get(type.getSerializedName()));
  }

  /** Accent for one advancement: its node override, else its frame type's. */
  public int accent(ResourceLocation advancement, AdvancementType type) {
    NodeStyle node = nodes.get(advancement);
    if (node != null && node.accent().isPresent()) return node.accent().get();
    return accent(type);
  }

  /** Frame for one advancement: its node override, else its frame type's. */
  public Optional<FrameSprites> frame(
    ResourceLocation advancement,
    AdvancementType type
  ) {
    NodeStyle node = nodes.get(advancement);
    if (node != null && node.frame().isPresent()) return node.frame();
    return frame(type);
  }

  /** Parses "#RRGGBB" or "#AARRGGBB"; throws on bad input (for builders). */
  public static int color(String hex) {
    return parseColor(hex).getOrThrow();
  }

  private static DataResult<Integer> parseColor(String s) {
    String hex = s.startsWith("#") ? s.substring(1) : s;
    try {
      if (hex.length() == 6) return DataResult.success(
        0xFF000000 | Integer.parseInt(hex, 16)
      );
      if (hex.length() == 8) return DataResult.success(
        (int) Long.parseLong(hex, 16)
      );
    } catch (NumberFormatException ignored) {}
    return DataResult.error(
      () -> "Invalid color '" + s + "', expected #RRGGBB or #AARRGGBB"
    );
  }

  /** One background layer: tiled (with parallax/scroll) or stretched over the canvas. */
  public record Layer(
    ResourceLocation texture,
    int tileSize,
    float parallax,
    float alpha,
    Vec2 scroll,
    boolean stretch
  ) {
    public static final Codec<Layer> CODEC = RecordCodecBuilder.create(i ->
      i
        .group(
          ResourceLocation.CODEC.fieldOf("texture").forGetter(Layer::texture),
          Codec.intRange(1, 512)
            .optionalFieldOf("tile_size", 16)
            .forGetter(Layer::tileSize),
          Codec.FLOAT.optionalFieldOf("parallax", 1f).forGetter(
            Layer::parallax
          ),
          Codec.floatRange(0f, 1f)
            .optionalFieldOf("alpha", 1f)
            .forGetter(Layer::alpha),
          VEC2.optionalFieldOf("scroll", Vec2.ZERO).forGetter(Layer::scroll),
          Codec.BOOL.optionalFieldOf("stretch", false).forGetter(Layer::stretch)
        )
        .apply(i, Layer::new)
    );

    public static Layer tiled(ResourceLocation texture, int tileSize) {
      return new Layer(texture, tileSize, 1f, 1f, Vec2.ZERO, false);
    }

    public static Layer stretched(ResourceLocation texture) {
      return new Layer(texture, 16, 0f, 1f, Vec2.ZERO, true);
    }

    public Layer parallax(float parallax) {
      return new Layer(texture, tileSize, parallax, alpha, scroll, stretch);
    }

    public Layer alpha(float alpha) {
      return new Layer(texture, tileSize, parallax, alpha, scroll, stretch);
    }

    /** Auto-scroll speed in pixels per second. */
    public Layer scroll(float x, float y) {
      return new Layer(
        texture,
        tileSize,
        parallax,
        alpha,
        new Vec2(x, y),
        stretch
      );
    }
  }

  /** Custom frame textures for one frame type; locked falls back to the obtained one, greyed out. */
  public record FrameSprites(
    ResourceLocation obtained,
    Optional<ResourceLocation> locked
  ) {
    public static final Codec<FrameSprites> CODEC = RecordCodecBuilder.create(
      i ->
        i
          .group(
            ResourceLocation.CODEC.fieldOf("obtained").forGetter(
              FrameSprites::obtained
            ),
            ResourceLocation.CODEC.optionalFieldOf("locked").forGetter(
              FrameSprites::locked
            )
          )
          .apply(i, FrameSprites::new)
    );
  }

  /**
   * Toast text and sounds for this tab's advancements, keyed by frame type
   * ("task", "goal", "challenge"). Headers are a lang key or plain text.
   */
  public record ToastStyle(
    Map<String, String> headers,
    Map<String, ResourceLocation> sounds
  ) {
    public static final ToastStyle DEFAULT = new ToastStyle(Map.of(), Map.of());
    public static final Codec<ToastStyle> CODEC = RecordCodecBuilder.create(i ->
      i
        .group(
          Codec.unboundedMap(Codec.STRING, Codec.STRING)
            .optionalFieldOf("headers", Map.of())
            .forGetter(ToastStyle::headers),
          Codec.unboundedMap(Codec.STRING, ResourceLocation.CODEC)
            .optionalFieldOf("sounds", Map.of())
            .forGetter(ToastStyle::sounds)
        )
        .apply(i, ToastStyle::new)
    );

    /** Custom header for a frame type, e.g. "SUIT UNLOCKED". */
    public Optional<Component> header(AdvancementType type) {
      String text = headers.get(type.getSerializedName());
      return text == null
        ? Optional.empty()
        : Optional.of(Component.translatableWithFallback(text, text));
    }

    /** Custom unlock sound for a frame type. */
    public Optional<SoundEvent> sound(AdvancementType type) {
      ResourceLocation id = sounds.get(type.getSerializedName());
      return id == null
        ? Optional.empty()
        : Optional.of(SoundEvent.createVariableRangeEvent(id));
    }
  }

  /** Per-advancement look, overriding the frame type's accent and frame. */
  public record NodeStyle(
    Optional<Integer> accent,
    Optional<FrameSprites> frame
  ) {
    public static final Codec<NodeStyle> CODEC = RecordCodecBuilder.create(i ->
      i
        .group(
          COLOR.optionalFieldOf("accent").forGetter(NodeStyle::accent),
          FrameSprites.CODEC.optionalFieldOf("frame").forGetter(
            NodeStyle::frame
          )
        )
        .apply(i, NodeStyle::new)
    );
  }

  /**
   * How the tree is arranged before manual positions apply. VANILLA grows to the right,
   * VERTICAL grows downward, RADIAL puts the root in the middle with rings around it
   * (radial trees always draw straight lines).
   */
  public enum TreeLayout implements StringRepresentable {
    VANILLA("vanilla"),
    VERTICAL("vertical"),
    RADIAL("radial");

    public static final Codec<TreeLayout> CODEC = StringRepresentable.fromEnum(
      TreeLayout::values
    );
    private final String name;

    TreeLayout(String name) {
      this.name = name;
    }

    @Override
    public String getSerializedName() {
      return name;
    }
  }

  public enum LineStyle implements StringRepresentable {
    ELBOW("elbow"),
    STRAIGHT("straight"),
    CURVED("curved");

    public static final Codec<LineStyle> CODEC = StringRepresentable.fromEnum(
      LineStyle::values
    );
    private final String name;

    LineStyle(String name) {
      this.name = name;
    }

    @Override
    public String getSerializedName() {
      return name;
    }
  }
}
