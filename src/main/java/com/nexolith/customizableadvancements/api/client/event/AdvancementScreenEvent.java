package com.nexolith.customizableadvancements.api.client.event;

import net.minecraft.advancements.AdvancementNode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/** Fired on NeoForge.EVENT_BUS (client only) by the Customizable Advancements screen. */
public abstract class AdvancementScreenEvent extends Event {
  private final Screen screen;
  private final AdvancementNode node;

  protected AdvancementScreenEvent(Screen screen, AdvancementNode node) {
    this.screen = screen;
    this.node = node;
  }

  public Screen getScreen() {
    return screen;
  }

  /** The advancement shown in the details panel. */
  public AdvancementNode getNode() {
    return node;
  }

  /**
   * Draw extra content into the details panel, above the criteria list.
   * Draw at getX()/getY() within getWidth(), then addHeight() by the space you used.
   */
  public static class RenderDetails extends AdvancementScreenEvent {

    private final GuiGraphics graphics;
    private final int x;
    private final int width;
    private final int mouseX;
    private final int mouseY;
    private int y;

    public RenderDetails(
      Screen screen,
      AdvancementNode node,
      GuiGraphics graphics,
      int x,
      int y,
      int width,
      int mouseX,
      int mouseY
    ) {
      super(screen, node);
      this.graphics = graphics;
      this.x = x;
      this.y = y;
      this.width = width;
      this.mouseX = mouseX;
      this.mouseY = mouseY;
    }

    public GuiGraphics getGraphics() {
      return graphics;
    }

    public int getX() {
      return x;
    }

    public int getY() {
      return y;
    }

    public int getWidth() {
      return width;
    }

    public int getMouseX() {
      return mouseX;
    }

    public int getMouseY() {
      return mouseY;
    }

    /** Moves the next content (other mods' and the criteria list) down. */
    public void addHeight(int height) {
      y += height;
    }
  }

  /**
   * Draw on top of one advancement in the tree, e.g. a badge. Fired after the node is drawn,
   * in tree coordinates (the screen's pan and zoom are already applied): the node's frame
   * covers getX()/getY() to getX() + getSize(), getY() + getSize().
   */
  public static class RenderNode extends AdvancementScreenEvent {

    private final GuiGraphics graphics;
    private final int x;
    private final int y;
    private final int size;
    private final boolean completed;

    public RenderNode(
      Screen screen,
      AdvancementNode node,
      GuiGraphics graphics,
      int x,
      int y,
      int size,
      boolean completed
    ) {
      super(screen, node);
      this.graphics = graphics;
      this.x = x;
      this.y = y;
      this.size = size;
      this.completed = completed;
    }

    public GuiGraphics getGraphics() {
      return graphics;
    }

    public int getX() {
      return x;
    }

    public int getY() {
      return y;
    }

    public int getSize() {
      return size;
    }

    public boolean isCompleted() {
      return completed;
    }
  }

  /** A click on the details panel the screen didn't use itself. Cancel it to mark it handled. */
  public static class DetailsClicked
    extends AdvancementScreenEvent
    implements ICancellableEvent
  {

    private final double mouseX;
    private final double mouseY;
    private final int button;

    public DetailsClicked(
      Screen screen,
      AdvancementNode node,
      double mouseX,
      double mouseY,
      int button
    ) {
      super(screen, node);
      this.mouseX = mouseX;
      this.mouseY = mouseY;
      this.button = button;
    }

    public double getMouseX() {
      return mouseX;
    }

    public double getMouseY() {
      return mouseY;
    }

    public int getButton() {
      return button;
    }
  }
}
