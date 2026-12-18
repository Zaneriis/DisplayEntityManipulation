package fr.zaneriis.dem.render;

import fr.zaneriis.dem.edit.DisplayGeometry;
import fr.zaneriis.dem.edit.Drag;
import fr.zaneriis.dem.edit.EditorController;
import fr.zaneriis.dem.edit.Gizmo;
import fr.zaneriis.dem.edit.GizmoMode;
import fr.zaneriis.dem.edit.Handle;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Dessine les contours des display entities et le gizmo via le système de gizmos vanilla. */
public final class EditorRenderer {
	private static final int[][] EDGES = {
		{0, 1}, {2, 3}, {4, 5}, {6, 7},
		{0, 2}, {1, 3}, {4, 6}, {5, 7},
		{0, 4}, {1, 5}, {2, 6}, {3, 7}
	};
	private static final double OUTLINE_RANGE = 48.0;

	private EditorRenderer() {}

	public static void onFrame() {
		EditorController controller = EditorController.get();
		Minecraft mc = Minecraft.getInstance();
		if (!controller.isEnabled() || mc.level == null || mc.player == null) {
			return;
		}
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		controller.frame(pt);

		Vec3 camera = EditorController.rayOrigin();
		Display selected = controller.selected();
		Display hovered = controller.hovered();

		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof Display display) || e == selected) {
				continue;
			}
			if (e.position().distanceToSqr(camera) > OUTLINE_RANGE * OUTLINE_RANGE) {
				continue;
			}
			int color = typeColor(display);
			boolean isHovered = e == hovered;
			drawBox(DisplayGeometry.worldCorners(display, pt), isHovered ? 0xFFFFFFFF : (color & 0x00FFFFFF) | 0x90000000, isHovered ? 3.0F : 1.5F, false);
		}

		if (selected != null) {
			drawBox(DisplayGeometry.worldCorners(selected, pt), 0xFFFFFFFF, 3.0F, false);
			drawBox(DisplayGeometry.worldCorners(selected, pt), 0x60FFFFFF, 1.0F, true);
			drawGizmo(controller, selected, pt, camera);
		}
	}

	public static int typeColor(Display display) {
		if (display instanceof Display.TextDisplay) return 0xFFFFD040;
		if (display instanceof Display.BlockDisplay) return 0xFF40E0FF;
		if (display instanceof Display.ItemDisplay) return 0xFFFF60FF;
		return 0xFFFFFFFF;
	}

	private static void drawBox(Vec3[] c, int color, float width, boolean onTop) {
		for (int[] edge : EDGES) {
			var props = Gizmos.line(c[edge[0]], c[edge[1]], color, width);
			if (onTop) {
				props.setAlwaysOnTop();
			}
		}
	}

	private static void line(Vec3 a, Vec3 b, int color, float width) {
		Gizmos.line(a, b, color, width).setAlwaysOnTop();
	}

	private static void drawGizmo(EditorController controller, Display selected, float pt, Vec3 camera) {
		Drag drag = controller.drag();
		GizmoMode mode = controller.mode();
		Vec3 pivot;
		Vec3[] axes;
		double size;
		Handle active;
		if (drag != null) {
			// Pendant un déplacement, le pivot suit l'entité
			pivot = mode == GizmoMode.MOVE ? DisplayGeometry.pivot(selected, pt) : drag.pivot();
			axes = mode == GizmoMode.SCALE ? controller.axesFor(selected, pt) : drag.axes();
			size = drag.size();
			active = drag.handle;
		} else {
			pivot = DisplayGeometry.pivot(selected, pt);
			axes = controller.axesFor(selected, pt);
			size = Gizmo.size(pivot, camera);
			active = controller.hoveredHandle();
		}

		switch (mode) {
			case MOVE -> {
				for (int i = 0; i < 3; i++) {
					int color = active == Handle.axis(i) ? Gizmo.HOVER_COLOR : Gizmo.AXIS_COLORS[i];
					Vec3 end = pivot.add(axes[i].scale(size));
					line(pivot, end, color, 4.0F);
					drawArrowHead(pivot, end, axes[i], axes[(i + 1) % 3], axes[(i + 2) % 3], size * 0.12, color);
				}
				for (int i = 0; i < 3; i++) {
					int color = active == Handle.plane(i) ? Gizmo.HOVER_COLOR : Gizmo.AXIS_COLORS[i];
					Vec3[] q = Gizmo.planeQuad(pivot, axes, i, size);
					for (int k = 0; k < 4; k++) {
						line(q[k], q[(k + 1) % 4], color, 2.5F);
					}
				}
				drawCenter(pivot, size, active == Handle.CENTER);
			}
			case ROTATE -> {
				for (int i = 0; i < 3; i++) {
					int color = active == Handle.axis(i) ? Gizmo.HOVER_COLOR : Gizmo.AXIS_COLORS[i];
					drawCircle(pivot, axes[(i + 1) % 3], axes[(i + 2) % 3], size, color, active == Handle.axis(i) ? 5.0F : 3.0F);
				}
			}
			case SCALE -> {
				for (int i = 0; i < 3; i++) {
					int color = active == Handle.axis(i) ? Gizmo.HOVER_COLOR : Gizmo.AXIS_COLORS[i];
					Vec3 end = pivot.add(axes[i].scale(size));
					line(pivot, end, color, 4.0F);
					drawCube(end, axes, size * 0.07, color);
				}
				drawCenter(pivot, size, active == Handle.CENTER);
			}
		}
	}

	private static void drawArrowHead(Vec3 base, Vec3 tip, Vec3 axis, Vec3 u, Vec3 v, double len, int color) {
		Vec3 back = tip.subtract(axis.scale(len));
		double r = len * 0.45;
		for (int k = 0; k < 8; k++) {
			double a = k * Math.PI / 4;
			Vec3 p = back.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r));
			line(p, tip, color, 3.0F);
		}
	}

	private static void drawCircle(Vec3 center, Vec3 u, Vec3 v, double radius, int color, float width) {
		int segments = 48;
		Vec3 prev = center.add(u.scale(radius));
		for (int k = 1; k <= segments; k++) {
			double a = k * Math.PI * 2 / segments;
			Vec3 p = center.add(u.scale(Math.cos(a) * radius)).add(v.scale(Math.sin(a) * radius));
			line(prev, p, color, width);
			prev = p;
		}
	}

	private static void drawCube(Vec3 center, Vec3[] axes, double half, int color) {
		Vec3[] c = new Vec3[8];
		for (int i = 0; i < 8; i++) {
			c[i] = center
				.add(axes[0].scale((i & 1) == 0 ? -half : half))
				.add(axes[1].scale((i & 2) == 0 ? -half : half))
				.add(axes[2].scale((i & 4) == 0 ? -half : half));
		}
		for (int[] edge : EDGES) {
			line(c[edge[0]], c[edge[1]], color, 3.0F);
		}
	}

	private static void drawCenter(Vec3 pivot, double size, boolean hovered) {
		Gizmos.point(pivot, hovered ? Gizmo.HOVER_COLOR : 0xFFFFFFFF, (float) (hovered ? 14.0 : 10.0)).setAlwaysOnTop();
	}
}
