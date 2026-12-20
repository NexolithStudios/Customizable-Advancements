package com.nexolith.customizableadvancements.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.resources.ResourceLocation;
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
  Map<ResourceLocation, Vec2> positions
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

  public static final Codec<TabStyle> CODEC = RecordCodecBuilder.create(i ->
    i
      .group(
        Codec.INT.optionalFieldOf("order", DEFAULT_ORDER).forGetter(
          TabStyle::order
        ),
        COLOR.optionalFieldOf("background_color", 0xFF0C0E12).forGetter(
          TabStyle::backgroundColor
        ),
        Layer.CODEC.listOf()
          .optionalFieldOf("layers", List.of())
          .forGetter(TabStyle::layers),
        Codec.floatRange(0f, 1f)
          .optionalFieldOf("darken", 0.72f)
          .forGetter(TabStyle::darken),
        COLOR.optionalFieldOf("line_color", 0xFF4A505C).forGetter(
          TabStyle::lineColor
        ),
        COLOR.optionalFieldOf("line_done_color").forGetter(
          TabStyle::lineDoneColor
        ),
        Codec.intRange(1, 6)
          .optionalFieldOf("line_width", 2)
          .forGetter(TabStyle::lineWidth),
        LineStyle.CODEC.optionalFieldOf(
          "line_style",
          LineStyle.ELBOW
        ).forGetter(TabStyle::lineStyle),
        Codec.unboundedMap(Codec.STRING, COLOR)
          .optionalFieldOf("accents", Map.of())
          .forGetter(TabStyle::accents),
        Codec.unboundedMap(Codec.STRING, FrameSprites.CODEC)
          .optionalFieldOf("frames", Map.of())
          .forGetter(TabStyle::frames),
        COLOR.optionalFieldOf("title_color").forGetter(TabStyle::titleColor),
        VEC2.optionalFieldOf("spacing", DEFAULT_SPACING).forGetter(
          TabStyle::spacing
        ),
        Codec.unboundedMap(ResourceLocation.CODEC, VEC2)
          .optionalFieldOf("positions", Map.of())
          .forGetter(TabStyle::positions)
      )
      .apply(i, TabStyle::new)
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
    Map.of()
  );

  /** Accent for a frame type: the tab's override, else the Super Suits defaults. */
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

  public enum LineStyle implements StringRepresentable {
    ELBOW("elbow"),
    STRAIGHT("straight");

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
