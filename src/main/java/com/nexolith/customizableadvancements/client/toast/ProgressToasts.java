package com.nexolith.customizableadvancements.client.toast;

import com.google.common.collect.Iterables;
import com.nexolith.customizableadvancements.CustomizableAdvancements;
import com.nexolith.customizableadvancements.client.ClientConfig;
import com.nexolith.customizableadvancements.client.TabStyles;
import com.nexolith.customizableadvancements.client.hud.Pins;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Watches criteria progress (vanilla has no client event for it) and shows a progress toast
 * when an advancement gets closer without finishing. Finishing shows the normal toast.
 */
@EventBusSubscriber(
  modid = CustomizableAdvancements.MOD_ID,
  value = Dist.CLIENT
)
public final class ProgressToasts {
  private static final int CHECK_EVERY_TICKS = 10;
  private static final Map<AdvancementHolder, Integer> COMPLETED =
    new HashMap<>();
  private static @Nullable ClientAdvancements tracked;
  private static int ticks;

  @SubscribeEvent
  static void onTick(ClientTickEvent.Post event) {
    Minecraft mc = Minecraft.getInstance();
    if (mc.player == null) {
      COMPLETED.clear();
      tracked = null;
      return;
    }
    if (++ticks % CHECK_EVERY_TICKS != 0) return;

    ClientAdvancements advancements = mc.player.connection.getAdvancements();
    // A new connection: take a silent baseline first
    boolean baseline = advancements != tracked;
    if (baseline) {
      COMPLETED.clear();
      tracked = advancements;
    }
    ClientConfig.ProgressToastMode mode = ClientConfig.PROGRESS_TOASTS.get();

    for (Map.Entry<
      AdvancementHolder,
      AdvancementProgress
    > entry : advancements.progress.entrySet()) {
      AdvancementProgress progress = entry.getValue();
      int count = Iterables.size(progress.getCompletedCriteria());
      Integer last = COMPLETED.put(entry.getKey(), count);
      if (
        baseline ||
        last == null ||
        count <= last ||
        progress.isDone() ||
        mode == ClientConfig.ProgressToastMode.OFF
      ) continue;
      show(mc, advancements, entry.getKey(), progress, mode);
    }
  }

  private static void show(
    Minecraft mc,
    ClientAdvancements advancements,
    AdvancementHolder holder,
    AdvancementProgress progress,
    ClientConfig.ProgressToastMode mode
  ) {
    AdvancementNode node = advancements.getTree().get(holder);
    Optional<DisplayInfo> display = holder.value().display();
    if (node == null || display.isEmpty()) return;

    boolean pinned = Pins.isPinned(holder.id());
    Component count = progress.getProgressText();
    if (mode == ClientConfig.ProgressToastMode.PINNED && !pinned) return;
    // Advancements with one requirement go straight from nothing to done
    if (count == null && !pinned) return;
    if (count == null) count = Component.literal(
      Math.round(progress.getPercent() * 100) + "%"
    );

    DisplayInfo d = display.get();
    ProgressToast.show(
      mc.getToasts(),
      holder.id(),
      d.getIcon(),
      d.getTitle(),
      TabStyles.get(node.root().holder().id()).accent(holder.id(), d.getType()),
      count,
      progress.getPercent()
    );
  }

  private ProgressToasts() {}
}
