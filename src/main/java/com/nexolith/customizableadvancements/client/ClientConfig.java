package com.nexolith.customizableadvancements.client;

import com.mojang.logging.LogUtils;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;

/** Client settings, editable from the Mods list config button. */
public final class ClientConfig {
  private static final Logger LOGGER = LogUtils.getLogger();

  public static final ModConfigSpec SPEC;

  public static final ModConfigSpec.BooleanValue REPLACE_ADVANCEMENT_TOASTS;
  public static final ModConfigSpec.BooleanValue REPLACE_RECIPE_TOASTS;
  public static final ModConfigSpec.BooleanValue SHOW_RECIPE_TOASTS;
  public static final ModConfigSpec.BooleanValue COMPACT_TOASTS;
  public static final ModConfigSpec.BooleanValue TOAST_DESCRIPTIONS;
  public static final ModConfigSpec.DoubleValue TOAST_DURATION;
  public static final ModConfigSpec.EnumValue<
    ProgressToastMode
  > PROGRESS_TOASTS;

  public static final ModConfigSpec.BooleanValue HIDE_COMPLETED;
  public static final ModConfigSpec.BooleanValue SMOOTH_CAMERA;
  public static final ModConfigSpec.BooleanValue SHOW_MINIMAP;
  public static final ModConfigSpec.BooleanValue REMEMBER_VIEW;
  public static final ModConfigSpec.IntValue HIGHLIGHT_RECENT_MINUTES;
  public static final ModConfigSpec.BooleanValue NEW_BADGES;
  public static final ModConfigSpec.BooleanValue CELEBRATE;
  public static final ModConfigSpec.BooleanValue LAYOUT_EDITOR;

  public static final ModConfigSpec.BooleanValue SHOW_TRACKER;
  public static final ModConfigSpec.EnumValue<TrackerSide> TRACKER_SIDE;
  public static final ModConfigSpec.DoubleValue TRACKER_Y;
  public static final ModConfigSpec.DoubleValue TRACKER_SCALE;
  public static final ModConfigSpec.IntValue MAX_PINS;
  public static final ModConfigSpec.IntValue TRACKER_CRITERIA;

  public enum ProgressToastMode {
    OFF,
    PINNED,
    ALL,
  }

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
    TOAST_DESCRIPTIONS = b
      .comment("Show the advancement's description under its title")
      .define("showDescriptions", false);
    TOAST_DURATION = b
      .comment("Multiplier for how long toasts stay on screen")
      .defineInRange("durationMultiplier", 1.0, 0.25, 4.0);
    PROGRESS_TOASTS = b
      .comment(
        "Small toasts when an advancement's criteria progress: OFF, PINNED (pinned only) or ALL"
      )
      .defineEnum("progressToasts", ProgressToastMode.PINNED);
    b.pop();

    b.push("screen");
    HIDE_COMPLETED = b
      .comment("Hide advancements once they and everything after them are done")
      .define("hideCompleted", false);
    SMOOTH_CAMERA = b
      .comment(
        "Animate the view when jumping to an advancement or fitting the tree"
      )
      .define("smoothCamera", true);
    SHOW_MINIMAP = b
      .comment("Show a minimap when a tab doesn't fit on screen")
      .define("showMinimap", true);
    REMEMBER_VIEW = b
      .comment("Keep each tab's position and zoom until you close the game")
      .define("rememberView", true);
    HIGHLIGHT_RECENT_MINUTES = b
      .comment(
        "Highlight advancements completed in the last N minutes (0 = off)"
      )
      .defineInRange("highlightRecentMinutes", 10, 0, 1440);
    NEW_BADGES = b
      .comment(
        "Mark advancements completed since you last viewed their tab as new"
      )
      .define("newBadges", true);
    CELEBRATE = b
      .comment("Play a small burst on newly completed advancements")
      .define("celebrate", true);
    LAYOUT_EDITOR = b
      .comment(
        "Show the Edit layout button: drag advancements around and export their positions (for pack and mod makers)"
      )
      .define("layoutEditor", false);
    b.pop();

    b.push("tracker");
    SHOW_TRACKER = b
      .comment("Show pinned advancements on the HUD")
      .define("showTracker", true);
    TRACKER_SIDE = b
      .comment("Which side of the screen the tracker sits on")
      .defineEnum("trackerSide", TrackerSide.LEFT);
    TRACKER_Y = b
      .comment("Vertical position of the tracker (0 = top, 1 = bottom)")
      .defineInRange("trackerY", 0.33, 0.0, 1.0);
    TRACKER_SCALE = b
      .comment("Tracker size")
      .defineInRange("trackerScale", 1.0, 0.5, 2.0);
    MAX_PINS = b
      .comment("How many advancements can be pinned at once")
      .defineInRange("maxPins", 3, 1, 10);
    TRACKER_CRITERIA = b
      .comment("Remaining criteria listed per pinned advancement")
      .defineInRange("criteriaShown", 3, 0, 10);
    b.pop();

    SPEC = b.build();
  }

  /** Changes a setting from in-game UI and writes the file. */
  public static void set(ModConfigSpec.BooleanValue value, boolean newValue) {
    try {
      value.set(newValue);
      value.save();
    } catch (RuntimeException e) {
      LOGGER.warn("Couldn't save Customizable Advancements config", e);
    }
  }

  private ClientConfig() {}
}
