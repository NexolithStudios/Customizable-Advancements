# Customizable Advancements

A redesigned advancement screen, advancement toasts and recipe toasts for NeoForge 1.21.1,
with fully customizable tabs. Client-side only: advancements themselves stay vanilla, so it
works on any server and with any mod's advancements.

- **Screen:** an Overview page, searchable sidebar with filters and groups, zoomable tree with
  a minimap, details panel with every criterion, completion dates and lore pages
- **What's new:** badges and a small celebration for advancements you haven't seen yet
- **Layouts:** vanilla, vertical or radial trees, plus an in-game editor to arrange them
- **Tracker:** pin up to 10 advancements to a HUD list that shows what's left
- **Toasts:** redesigned advancement and recipe toasts with per-tab headers and sounds, plus
  progress toasts
- **For mods:** a datagen builder for tabs, plus client APIs for toasts, pins, opening the
  screen and drawing into it
- **For resource packs:** restyle any tab (vanilla included) with one JSON file

## For players

Install on the client. Every advancement tab, vanilla or modded, uses the new screen.

### Controls

| Action                        | How                                                                        |
| ----------------------------- | -------------------------------------------------------------------------- |
| See all your progress         | **Overview** at the top of the sidebar                                     |
| Move around                   | Drag, or arrow keys                                                        |
| Zoom                          | Scroll wheel, `+` / `-`, or the header buttons                             |
| Fit the whole tab             | `Home` or the **Fit** button                                               |
| Show an advancement's details | Click it (click again or `Esc` to close)                                   |
| Search every tab              | Start typing, or `Ctrl+F`; `Enter` jumps to the first result, `Esc` clears |
| Filter a search               | `is:done`, `type:challenge`, `-is:pinned` and more (below)                 |
| Switch tabs                   | Click in the sidebar, or `Page Up` / `Page Down`                           |
| Jump around a big tab         | Click or drag on the minimap                                               |
| Hide finished branches        | **Hide done** in the header                                                |
| Pin to the HUD                | **Pin** in the details panel                                               |
| Read lore                     | **Lore** in the details panel (when the advancement has pages)             |
| Rearrange a tab               | **Edit layout** in the header, once `screen.layoutEditor` is on            |

Two keybinds are available under _Controls → Customizable Advancements_, unbound by default:
**Show/hide pinned tracker** and **Open pinned advancement**.

Search words match titles, descriptions and criterion names, and every word has to match.
Filters: `is:done`, `is:todo`, `is:started` (some criteria done), `is:pinned`, `is:new`,
`type:task` / `goal` / `challenge`, `tab:<name>` and `id:<text>`. Put `-` in front of anything
to exclude it, and use `"quotes"` for phrases. Filters match by their start, so `is:d` already
means `is:done`. Hover over the search box for a reminder.

### What's new

Advancements completed since you last looked at their tab count as **new**: the tab gets a
`+N` badge in the sidebar, the Overview tags them NEW, and they pulse in the tree. Opening the
tab plays a short burst on each of them, and so does completing one while you're looking.
The first time you join a world, what's already done counts as seen. Seen times are saved
per world in `config/customizable_advancements_seen.json`.

When a pinned advancement gets closer without finishing (one more criterion done), a small
progress toast shows how far along it is. Set `toasts.progressToasts` to `ALL` to get them
for every advancement with several criteria, or `OFF`.

### Settings

Open them from the Mods list (Config button). Everything applies immediately.

| Setting                           | Default  | What it does                                                 |
| --------------------------------- | -------- | ------------------------------------------------------------ |
| `toasts.replaceAdvancementToasts` | `true`   | Redesigned advancement toasts (off = vanilla's)              |
| `toasts.replaceRecipeToasts`      | `true`   | Redesigned recipe toasts (off = vanilla's)                   |
| `toasts.showRecipeToasts`         | `true`   | Show recipe toasts at all                                    |
| `toasts.compactToasts`            | `false`  | Smaller one-line toasts                                      |
| `toasts.showDescriptions`         | `false`  | Advancement description under the title                      |
| `toasts.durationMultiplier`       | `1.0`    | How long toasts stay (0.25–4)                                |
| `toasts.progressToasts`           | `PINNED` | Progress toasts: `OFF`, `PINNED` or `ALL`                    |
| `screen.hideCompleted`            | `false`  | Hide branches that are entirely done                         |
| `screen.smoothCamera`             | `true`   | Animate jumps, zoom buttons and Fit                          |
| `screen.showMinimap`              | `true`   | Minimap when a tab doesn't fit                               |
| `screen.rememberView`             | `true`   | Keep each tab's position and zoom until you quit             |
| `screen.highlightRecentMinutes`   | `10`     | Pulse advancements completed in the last N minutes (0 = off) |
| `screen.newBadges`                | `true`   | Mark advancements completed since you last viewed their tab  |
| `screen.celebrate`                | `true`   | Burst and chime on newly completed advancements              |
| `screen.layoutEditor`             | `false`  | **Edit layout** button (for pack and mod makers)             |
| `tracker.showTracker`             | `true`   | Show the pinned tracker                                      |
| `tracker.trackerSide`             | `LEFT`   | Screen side for the tracker                                  |
| `tracker.trackerY`                | `0.33`   | Vertical position (0 = top, 1 = bottom)                      |
| `tracker.trackerScale`            | `1.0`    | Tracker size (0.5–2)                                         |
| `tracker.maxPins`                 | `3`      | How many advancements can be pinned (1–10)                   |
| `tracker.criteriaShown`           | `3`      | Remaining criteria listed per pin (0–10)                     |

Pins are saved in `config/customizable_advancements_pins.json` and finished advancements
unpin themselves.

## For mod developers

### Defining tabs (datagen)

Define tabs with the builder and generate everything from your `GatherDataEvent` handler:

```java
@SubscribeEvent
static void gatherData(GatherDataEvent event) {
  AdvancementTabs.register(event, "mymod", ModAdvancements::tabs);
}
```

```java
public static List<AdvancementTab> tabs(HolderLookup.Provider registries) {
  return List.of(
    AdvancementTab.builder(ResourceLocation.fromNamespaceAndPath("mymod", "suits"))
      .order(10)
      .group("Super Suits")
      .accent(AdvancementType.TASK, "#00E5FF")
      .lineStyle(TabStyle.LineStyle.CURVED)
      .dashLocked()
      .toastHeader(AdvancementType.TASK, "SUIT UNLOCKED")
      .toastSound(AdvancementType.CHALLENGE, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE)
      .root(n -> n
        .icon(Items.IRON_CHESTPLATE)
        .title("Super Suits")
        .description("Build your first suit")
        .criterion("tick", PlayerTrigger.TriggerInstance.tick()))
      .node("mark_1", "root", n -> n
        .icon(Items.IRON_INGOT)
        .title("Mark I")
        .description("Craft the Mark I suit")
        .criterion("has_suit", InventoryChangeTrigger.TriggerInstance.hasItems(ModItems.MARK_1), "Craft a Mark I")
        .page("The first suit was built in a cave, with a box of scraps.")
        .xp(50)
        .at(1, 0))
      .build()
  );
}
```

This generates the advancements (`data/`), the tab style (`assets/<ns>/advancement_tabs/`),
lore pages (`assets/<ns>/advancement_pages/`) and translations
(`assets/<ns>_generated/lang/`). The advancements are ordinary vanilla JSON, so the library can
be an **optional** dependency: without it, players see your tabs in the vanilla screen.

Advancement ids are `<tab id>/<name>`; the root is `<tab id>/root`.

**Tab options** (`AdvancementTab.Builder`): `order`, `group`, `background` (the texture vanilla's
screen uses), `backgroundColor`, `layer`, `darken`, `lines(color, doneColor)`, `lineWidth`,
`lineStyle`, `layout`, `dashLocked`, `accent(type, hex)`, `frame(type, obtained, locked)`,
`titleColor`, `spacing`, `toastHeader(type, text)`, `toastSound(type, sound)`, then `root(...)`
and `node(...)`.

**Advancement options** (`AdvancementTab.Node`):

| Method                                                    |                                                            |
| --------------------------------------------------------- | ---------------------------------------------------------- |
| `icon`, `title`, `description`                            | Display (English; translators override the generated keys) |
| `translate(locale, title[, description])`                 | Manual translation                                         |
| `goal()`, `challenge()`                                   | Frame type (default task)                                  |
| `hidden()`, `silent()`, `noToast()`, `noAnnounce()`       | Visibility and notifications                               |
| `criterion(key, criterion[, displayName])`                | Criteria; the display name shows in the details panel      |
| `translateCriterion(locale, key, text)`                   | Translated criterion name                                  |
| `anyOf()`                                                 | Complete when any criterion is met (default: all)          |
| `requirements(List.of(List.of("a", "b"), List.of("c")))`  | Custom requirements: (a or b) and c                        |
| `xp(amount)`, `loot(table)`, `recipe(id)`, `function(id)` | Rewards                                                    |
| `page(text)`, `translatePage(locale, page, text)`         | Lore pages                                                 |
| `accent(hex)`, `frame(obtained, locked)`                  | Look of just this advancement                              |
| `at(x, y)`                                                | Manual grid position (default: vanilla's automatic layout) |

The builder fails fast at datagen with a clear message for duplicate or invalid names, missing
parents, advancements without criteria, and requirements that don't match the criteria.

### Client API

All client-only; keep calls in a class that's only loaded when
`ModList.get().isLoaded("customizable_advancements")` is true.

**Toasts in the library's style**, with no advancement behind them:

```java
CustomToasts.builder(Items.ELYTRA)
  .header(Component.literal("SUIT DELIVERED"))
  .title(suitName)
  .description(Component.literal("Walk into it to suit up"))
  .accent("#00E5FF")
  .sound(SoundEvents.UI_TOAST_IN)
  .show();
```

**Pins:** `AdvancementPins.pin(id)`, `unpin(id)`, `isPinned(id)`, `pinned()`, `max()`.

**Opening the screen:** `AdvancementScreens.open()`, `AdvancementScreens.open(id)` to open on
an advancement with its details shown, or `AdvancementScreens.openOverview()`.

**Events** (on `NeoForge.EVENT_BUS`, client side), all subclasses of `AdvancementScreenEvent`:

| Event            |                                                                                          |
| ---------------- | ---------------------------------------------------------------------------------------- |
| `RenderDetails`  | Draw into the details panel above the criteria; call `addHeight` with the space you used |
| `DetailsClicked` | A click on the details panel the screen didn't handle; cancel it when you handle it      |
| `RenderNode`     | Draw over one advancement in the tree (tree coordinates, zoom applied), e.g. a badge     |

## For resource packs

### Tab styles

Style any tab with `assets/<namespace>/advancement_tabs/<root path>.json`, e.g.
`assets/minecraft/advancement_tabs/story/root.json` for the Minecraft tab. Every field is
optional; colors are `"#RRGGBB"` or `"#AARRGGBB"`.

```json
{
  "order": 0,
  "group": "Vanilla",
  "background_color": "#0C0E12",
  "layers": [
    {
      "texture": "minecraft:textures/block/deepslate.png",
      "tile_size": 32,
      "parallax": 0.5,
      "alpha": 0.6
    }
  ],
  "darken": 0.6,
  "layout": "vertical",
  "line_style": "curved",
  "line_color": "#4A505C",
  "line_done_color": "#00E5FF",
  "line_width": 2,
  "dash_locked": true,
  "title_color": "#FFFFFF",
  "accents": { "task": "#00E5FF", "goal": "#FF8A00", "challenge": "#B066FF" },
  "frames": {
    "challenge": { "obtained": "mypack:textures/gui/frame_gold.png" }
  },
  "spacing": [34, 30],
  "positions": { "minecraft:story/mine_stone": [1, 0] },
  "nodes": { "minecraft:story/enter_the_end": { "accent": "#C77DFF" } },
  "toast": {
    "headers": { "challenge": "LEGENDARY!" },
    "sounds": { "goal": "minecraft:entity.player.levelup" }
  }
}
```

| Field                            | Default                      |                                                                                                                              |
| -------------------------------- | ---------------------------- | ---------------------------------------------------------------------------------------------------------------------------- |
| `order`                          | `1000`                       | Sidebar position, lower first                                                                                                |
| `group`                          | none                         | Sidebar group (lang key or text); tabs in a group collapse together                                                          |
| `background_color`               | `#0C0E12`                    | Canvas color under the layers                                                                                                |
| `layers`                         | the tab's vanilla background | Textures drawn in order: `texture`, `tile_size` (16), `parallax` (1), `alpha` (1), `scroll` ([0, 0] px/s), `stretch` (false) |
| `darken`                         | `0.72`                       | Dark overlay over the layers (0–1)                                                                                           |
| `layout`                         | `vanilla`                    | `vanilla` (grows right), `vertical` (grows down) or `radial` (root in the middle, straight lines)                            |
| `line_style`                     | `elbow`                      | `elbow`, `straight` or `curved`                                                                                              |
| `line_color` / `line_done_color` | `#4A505C` / the accent       | Lines to locked / completed advancements                                                                                     |
| `line_width`                     | `2`                          | 1–6                                                                                                                          |
| `dash_locked`                    | `false`                      | Dashed lines to unfinished advancements                                                                                      |
| `title_color`                    | white                        | Tab title in the header                                                                                                      |
| `accents`                        | cyan / orange / purple       | Per frame type (`task`, `goal`, `challenge`)                                                                                 |
| `frames`                         | drawn frames                 | 24×24 textures per frame type: `obtained`, optional `locked`                                                                 |
| `spacing`                        | `[34, 30]`                   | Pixels per grid column and row                                                                                               |
| `positions`                      | from `layout`                | Grid position per advancement id (decimals allowed)                                                                          |
| `nodes`                          | none                         | Per-advancement `accent` and `frame`                                                                                         |
| `toast`                          | none                         | Per frame type: `headers` (lang key or text) and `sounds` (sound event ids)                                                  |

Styles reload with `F3 + T`, even with the screen open.

### Layout editor

Turn on `screen.layoutEditor`, open a tab and press **Edit layout**. Drag advancements to move
them: they snap to half cells, or tenths while you hold `Shift`. **Reset** puts the tab back,
and **Done** or `Esc` leaves the editor. Moves last until you quit the game.

**Export** writes the tab's `layout` and `positions` to
`customizable_advancements/exports/<namespace>/<root path>.json` in the game folder and copies
the same JSON to the clipboard. Merge it into the tab's style file, or use the numbers with
`.at(x, y)` in the builder.

### Lore pages

`assets/<namespace>/advancement_pages/<advancement path>.json` adds a **Lore** button to that
advancement. Pages are text components; long pages continue onto extra sheets.

```json
{
  "pages": [
    "The End is only the beginning.",
    { "translate": "mypack.lore.end.2" }
  ]
}
```

### Criterion names

The details panel and tracker show `advancements.<namespace>.<path with dots>.criteria.<criterion>`
when that lang key exists, e.g.
`advancements.minecraft.adventure.adventuring_time.criteria.minecraft:plains`.
Otherwise they prettify the criterion key.

## Compatibility

Replaces the same screen as Better Advancements, so the two can't be installed together.
Works with any server, with or without the mod installed there.

## License

Apache-2.0
