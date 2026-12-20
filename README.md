# Customizable Advancements

A redesigned advancement screen, advancement toasts and recipe toasts for NeoForge 1.21.1,
with fully customizable tabs. Client-side only; advancements themselves stay vanilla.

## For players

Install on the client. Any advancement tab (vanilla or modded) gets the new screen.

## For mod developers

Define tabs with the builder and generate everything with datagen:

```java
@SubscribeEvent
static void gatherData(GatherDataEvent event) {
  AdvancementTabs.register(event, "mymod", ModAdvancements::tabs);
}
```

Your advancements are ordinary vanilla JSON, so this mod can be an **optional** dependency:
without it, players see your tabs in the vanilla screen.

## For resource packs

Style any tab with `assets/<namespace>/advancement_tabs/<root path>.json`,
e.g. `assets/minecraft/advancement_tabs/story/root.json` for the Minecraft tab.
