package com.nexolith.customizableadvancements.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client settings, editable from the Mods list config button. */
public final class ClientConfig {

  public static final ModConfigSpec SPEC;

  public static final ModConfigSpec.BooleanValue REPLACE_ADVANCEMENT_TOASTS;
  public static final ModConfigSpec.BooleanValue REPLACE_RECIPE_TOASTS;
  public static final ModConfigSpec.BooleanValue SHOW_RECIPE_TOASTS;
  public static final ModConfigSpec.BooleanValue COMPACT_TOASTS;
  public static final ModConfigSpec.DoubleValue TOAST_DURATION;
  public static final ModConfigSpec.BooleanValue HIDE_COMPLETED;
  public static final ModConfigSpec.BooleanValue SHOW_TRACKER;
  public static final ModConfigSpec.EnumValue<TrackerSide> TRACKER_SIDE;

  public enum TrackerSide {
    LEFT,
    RIGHT,
  }

  static {
    ModConfigSpec.Builder b = new ModConfigSpec.Builder();

    b.push("toasts");
    REPLACE_ADVANCEMENT_TOASTS = b
      .comment("Use the redesigned advancement toasts (false = vanilla's)")
      .define("replaceAdvancementToasts", true);
    REPLACE_RECIPE_TOASTS = b
      .comment("Use the redesigned recipe toasts (false = vanilla's)")
      .define("replaceRecipeToasts", true);
    SHOW_RECIPE_TOASTS = b
      .comment("Show recipe toasts at all")
      .define("showRecipeToasts", true);
    COMPACT_TOASTS = b
      .comment("Smaller one-line toasts")
      .define("compactToasts", false);
    TOAST_DURATION = b
      .comment("Multiplier for how long toasts stay on screen")
      .defineInRange("durationMultiplier", 1.0, 0.25, 4.0);
    b.pop();

    b.push("screen");
    HIDE_COMPLETED = b
      .comment("Hide advancements once they and everything after them are done")
      .define("hideCompleted", false);
    b.pop();

    b.push("tracker");
    SHOW_TRACKER = b
      .comment("Show pinned advancements on the HUD")
      .define("showTracker", true);
    TRACKER_SIDE = b
      .comment("Which side of the screen the tracker sits on")
      .defineEnum("trackerSide", TrackerSide.LEFT);
    b.pop();

    SPEC = b.build();
  }

  private ClientConfig() {}
}
