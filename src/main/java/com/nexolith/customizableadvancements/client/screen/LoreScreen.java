package com.nexolith.customizableadvancements.client.screen;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/** Reads an advancement's lore pages, then returns to the advancement screen. */
public class LoreScreen extends Screen {

  private static final int W = 220;
  private static final int H = 180;
  private static final int BG = 0xFF0C0E12;
  private static final int PANEL = 0xFF12151B;
  private static final int EDGE = 0xFF232833;
  private static final int TEXT = 0xFFFFFFFF;
  private static final int TEXT_DIM = 0xFF8A93A3;

  private final Screen parent;
  private final List<Component> pages;
  private final int accent;
  private int page;
  private List<FormattedCharSequence> lines = List.of();
  private Button prev;
  private Button next;

  public LoreScreen(
    Screen parent,
    Component title,
    List<Component> pages,
    int accent
  ) {
    super(title);
    this.parent = parent;
    this.pages = pages;
    this.accent = accent;
  }

  private int left() {
    return (width - W) / 2;
  }

  private int top() {
    return (height - H) / 2;
  }

  @Override
  protected void init() {
    prev = addRenderableWidget(
      Button.builder(Component.literal("<"), b -> turn(-1))
        .bounds(left() + 8, top() + H - 26, 20, 18)
        .build()
    );
    next = addRenderableWidget(
      Button.builder(Component.literal(">"), b -> turn(1))
        .bounds(left() + W - 28, top() + H - 26, 20, 18)
        .build()
    );
    turn(0);
  }

  private void turn(int delta) {
    page = Mth.clamp(page + delta, 0, Math.max(0, pages.size() - 1));
    lines = pages.isEmpty() ? List.of() : font.split(pages.get(page), W - 24);
    prev.active = page > 0;
    next.active = page < pages.size() - 1;
  }

  @Override
  public void renderBackground(
    GuiGraphics g,
    int mx,
    int my,
    float partialTick
  ) {
    int x = left(),
      y = top();
    g.fill(0, 0, width, height, BG);
    g.fill(x, y, x + W, y + H, PANEL);
    g.renderOutline(x, y, W, H, EDGE);
    g.fill(x, y, x + W, y + 2, accent);
  }

  @Override
  public void render(GuiGraphics g, int mx, int my, float partialTick) {
    super.render(g, mx, my, partialTick);
    int x = left(),
      y = top();

    g.drawCenteredString(font, title, x + W / 2, y + 10, accent);

    int maxLines = (H - 60) / 10;
    int ly = y + 28;
    for (int i = 0; i < Math.min(lines.size(), maxLines); i++) {
      g.drawString(font, lines.get(i), x + 12, ly, TEXT, false);
      ly += 10;
    }

    g.drawCenteredString(
      font,
      (page + 1) + " / " + Math.max(1, pages.size()),
      x + W / 2,
      y + H - 21,
      TEXT_DIM
    );
  }

  @Override
  public boolean keyPressed(int key, int scan, int modifiers) {
    if (key == GLFW.GLFW_KEY_LEFT) {
      turn(-1);
      return true;
    }
    if (key == GLFW.GLFW_KEY_RIGHT) {
      turn(1);
      return true;
    }
    return super.keyPressed(key, scan, modifiers);
  }

  @Override
  public void onClose() {
    minecraft.setScreen(parent);
  }
}
