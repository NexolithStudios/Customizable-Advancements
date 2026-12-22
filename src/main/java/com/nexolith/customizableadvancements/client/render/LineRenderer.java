package com.nexolith.customizableadvancements.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/**
 * Draws thick 2D polylines as quads into the GUI buffer, so every line in a frame goes out in
 * one draw call. Add lines, then call end() before changing scissor or render state.
 */
public final class LineRenderer {
  private final GuiGraphics graphics;
  private final VertexConsumer buffer;
  private final Matrix4f pose;

  public LineRenderer(GuiGraphics graphics) {
    this.graphics = graphics;
    this.buffer = graphics.bufferSource().getBuffer(RenderType.gui());
    this.pose = graphics.pose().last().pose();
  }

  /**
   * A polyline through points {x0, y0, x1, y1, ...}.
   *
   * @param dash       dash and gap length in pixels, 0 for a solid line
   * @param squareCaps extend each segment by half the width (fills right-angle corners)
   */
  public void polyline(
    float[] points,
    float width,
    int color,
    float dash,
    boolean squareCaps
  ) {
    float hw = width / 2f;
    if (dash <= 0f) {
      float cap = squareCaps ? hw : 0f;
      for (int i = 0; i + 3 < points.length; i += 2) {
        segment(
          points[i],
          points[i + 1],
          points[i + 2],
          points[i + 3],
          hw,
          color,
          cap
        );
      }
      return;
    }

    // Dashes continue across segment joins
    float phase = 0f;
    boolean on = true;
    for (int i = 0; i + 3 < points.length; i += 2) {
      float ax = points[i],
        ay = points[i + 1];
      float dx = points[i + 2] - ax,
        dy = points[i + 3] - ay;
      float len = (float) Math.sqrt(dx * dx + dy * dy);
      if (len < 1.0e-4f) continue;
      float t = 0f;
      while (t < len) {
        float step = Math.min(dash - phase, len - t);
        if (on) {
          float t1 = t + step;
          segment(
            ax + (dx * t) / len,
            ay + (dy * t) / len,
            ax + (dx * t1) / len,
            ay + (dy * t1) / len,
            hw,
            color,
            0f
          );
        }
        t += step;
        phase += step;
        if (phase >= dash - 1.0e-4f) {
          phase = 0f;
          on = !on;
        }
      }
    }
  }

  /** Sends the batched lines to the GPU. */
  public void end() {
    graphics.flush();
  }

  private void segment(
    float ax,
    float ay,
    float bx,
    float by,
    float hw,
    int color,
    float cap
  ) {
    float dx = bx - ax,
      dy = by - ay;
    float len = (float) Math.sqrt(dx * dx + dy * dy);
    if (len < 1.0e-4f) return;
    float ux = dx / len,
      uy = dy / len;
    ax -= ux * cap;
    ay -= uy * cap;
    bx += ux * cap;
    by += uy * cap;
    float nx = -uy * hw,
      ny = ux * hw;

    float x1 = ax + nx,
      y1 = ay + ny;
    float x2 = ax - nx,
      y2 = ay - ny;
    float x3 = bx - nx,
      y3 = by - ny;
    float x4 = bx + nx,
      y4 = by + ny;

    // Same winding as GuiGraphics.fill, so the quad survives back-face culling
    float cross = (x2 - x1) * (y3 - y2) - (y2 - y1) * (x3 - x2);
    if (cross > 0f) {
      vertex(x1, y1, color);
      vertex(x4, y4, color);
      vertex(x3, y3, color);
      vertex(x2, y2, color);
    } else {
      vertex(x1, y1, color);
      vertex(x2, y2, color);
      vertex(x3, y3, color);
      vertex(x4, y4, color);
    }
  }

  private void vertex(float x, float y, int color) {
    buffer.addVertex(pose, x, y, 0f).setColor(color);
  }
}
