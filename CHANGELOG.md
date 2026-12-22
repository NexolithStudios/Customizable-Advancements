# Changelog

## 3.0.0

### Overview and new badges

- New **Overview** page at the top of the sidebar: overall progress with task, goal and
  challenge counts, recently completed advancements, the ones that are almost done, and every
  tab's progress. Click anything to jump to it. `AdvancementScreens.openOverview()` opens the
  screen there.
- Advancements completed since you last viewed their tab are marked new: `+N` badges on tabs
  and groups in the sidebar, NEW tags in the Overview and a pulse in the tree
  (`screen.newBadges`). Seen times are saved per world in
  `config/customizable_advancements_seen.json`; in a world you join for the first time,
  whatever is already done counts as seen.
- Opening a tab with new advancements, or completing one while you look at its tab, plays a
  short burst and chime (`screen.celebrate`).

### Layouts

- Tabs can use another layout: `vanilla` (grows right), `vertical` (grows down) or `radial`
  (root in the middle, rings around it). Set `"layout"` in a tab style or `.layout(...)` in
  the builder. Connectors follow the layout; radial tabs always use straight lines.
- In-game layout editor (`screen.layoutEditor`, off by default): **Edit layout**, drag
  advancements (half-cell snapping, `Shift` for tenths), **Reset**, and **Export** the
  positions as tab-style JSON to `customizable_advancements/exports/` and the clipboard.

### Search and progress

- Search filters: `is:done`, `is:todo`, `is:started`, `is:pinned`, `is:new`, `type:task`,
  `type:goal`, `type:challenge`, `tab:<name>` and `id:<text>`. `-` in front excludes,
  `"quotes"` match a phrase, and filters match by their start (`is:d`). Hover over the search
  box for help.
- Search words also match criterion names now, not just titles and descriptions.
- Progress toasts: a small toast with a progress bar when an advancement gets closer without
  finishing; more progress updates the same toast. `toasts.progressToasts`: `OFF`, `PINNED`
  (default) or `ALL`.

### Upgrading

- `TabStyle` has a new last component, `layout`. Code that calls the record's constructor
  directly has to pass one (`TabStyle.TreeLayout.VANILLA` keeps the old behavior). JSON styles
  and the builder need no changes.

## 2.0.0

### Screen

- Connectors are now real thick lines drawn in one batch: smooth diagonals and curves with an
  even width, and much faster on big tabs. Dashes run continuously along curves.
- Smooth camera for jumps, zoom buttons, arrow keys and Fit (`screen.smoothCamera`).
- Tabs open fitted to the view (zooming out to 60% if needed); **Fit** / `Home` fits the
  whole tab down to 25%.
- Header toolbar: zoom out, zoom in, Fit, and a **Hide done / Show done** toggle that saves
  to the config.
- Minimap in the corner when a tab doesn't fit; click or drag on it to move
  (`screen.showMinimap`).
- Keyboard: arrows pan, `+`/`-` zoom, `Page Up`/`Page Down` switch tabs, `Ctrl+F` or just
  typing starts a search, `Enter` jumps to the first result, `Esc` clears the search, then
  closes the details panel, then the screen.
- Each tab's position and zoom are remembered until you quit (`screen.rememberView`).
- Recently completed advancements pulse (`screen.highlightRecentMinutes`).
- Details panel: completion date, and the criteria list scrolls instead of cutting off.
- Sidebar: overall progress footer, scrollbar, and tooltips with each tab's progress
  (or a search result's description).
- Fixed: coming back from the Lore screen closed the details panel and reset the view.

### Toasts

- Per-tab toast headers and sounds per frame type (`toast` in tab styles,
  `toastHeader` / `toastSound` in the builder).
- Optional description line on advancement toasts (`toasts.showDescriptions`).
- `CustomToasts.builder(...)` with header, title, description, accent, duration and sound.
  Safe to call from any thread.

### Tracker

- Configurable position (`tracker.trackerY`), size (`tracker.trackerScale`), max pins (1–10,
  `tracker.maxPins`) and criteria shown (`tracker.criteriaShown`).
- Entries flash when they make progress.
- Keybinds (unbound by default): show/hide the tracker, open the first pinned advancement.

### API

- `AdvancementPins`: pin, unpin and list pinned advancements.
- `AdvancementScreens.open()` / `open(advancementId)`.
- `AdvancementScreenEvent.RenderNode` to draw badges on advancements in the tree.
- Builder: loot, recipe and function rewards, custom requirement groups, `noToast()`,
  `noAnnounce()`, `AdvancementTab.id()`.
- Builder validation: duplicate or invalid names, parents defined later (or never), and
  requirements that don't match the criteria now fail at datagen with a clear message.
- Lore pages too long for the reader continue on extra sheets.

### Other

- CI uploads the built jar as an artifact.

### Upgrading from 1.x

- Tab style JSON is unchanged; the new `toast` field is optional.
- `TabStyle` gained a `toast` component, so code calling its constructor directly needs one
  more argument (`TabStyle.ToastStyle.DEFAULT`). The builder is unaffected.
- New config options are added to the existing file with their defaults.

## 1.3.0 and earlier

See the git history.
