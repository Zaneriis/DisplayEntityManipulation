package fr.zaneriis.dem.edit;

import com.mojang.math.Transformation;
import fr.zaneriis.dem.mixin.DisplayAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Géométrie d'une display entity, calculée exactement comme DisplayRenderer :
 * monde = position + orientation(billboard) * transformation * boîte locale.
 */
public final class DisplayGeometry {
	private DisplayGeometry() {}

	public static Transformation transformation(Display display) {
		return DisplayAccessor.dem$createTransformation(display.getEntityData());
	}

	public static Display.BillboardConstraints billboard(Display display) {
		Display.RenderState state = display.renderState();
		return state == null ? Display.BillboardConstraints.FIXED : state.billboardConstraints();
	}

	/** Orientation appliquée par le renderer avant la transformation. */
	public static Quaternionf orientation(Display display, float partialTick) {
		Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
		float yRot = display.getYRot(partialTick);
		float xRot = display.getXRot(partialTick);
		float camY = camera.yRot() - 180.0F;
		float camX = -camera.xRot();
		float d = (float) (Math.PI / 180.0);
		return switch (billboard(display)) {
			case FIXED -> new Quaternionf().rotationYXZ(-d * yRot, d * xRot, 0.0F);
			case HORIZONTAL -> new Quaternionf().rotationYXZ(-d * yRot, d * camX, 0.0F);
			case VERTICAL -> new Quaternionf().rotationYXZ(-d * camY, d * xRot, 0.0F);
			case CENTER -> new Quaternionf().rotationYXZ(-d * camY, d * camX, 0.0F);
		};
	}

	/** Matrice locale (relative à la position de l'entité). */
	public static Matrix4f localMatrix(Display display, float partialTick) {
		return localMatrix(display, partialTick, transformation(display));
	}

	public static Matrix4f localMatrix(Display display, float partialTick, Transformation transformation) {
		Matrix4f m = new Matrix4f().rotation(orientation(display, partialTick));
		m.mul(transformation.getMatrix());
		return m;
	}

	/** Boîte englobante dans l'espace du modèle (avant transformation). */
	public static AABB localBox(Display display) {
		if (display instanceof Display.BlockDisplay) {
			return new AABB(0, 0, 0, 1, 1, 1);
		}
		if (display instanceof Display.ItemDisplay) {
			return new AABB(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5);
		}
		if (display instanceof Display.TextDisplay text) {
			Font font = Minecraft.getInstance().font;
			Display.TextDisplay.CachedInfo info = text.cacheDisplay((component, width) -> split(font, component, width));
			int width = info.width();
			int height = Math.max(1, info.lines().size()) * 10 - 1;
			double s = 0.025;
			return new AABB(-s * width / 2.0, 0, -0.01, s * (width / 2.0 + 1), s * (height + 1), 0.01);
		}
		return new AABB(-0.25, -0.25, -0.25, 0.25, 0.25, 0.25);
	}

	private static Display.TextDisplay.CachedInfo split(Font font, Component input, int width) {
		List<FormattedCharSequence> lines = font.split(input, width);
		List<Display.TextDisplay.CachedLine> result = new ArrayList<>(lines.size());
		int max = 0;
		for (FormattedCharSequence line : lines) {
			int w = font.width(line);
			max = Math.max(max, w);
			result.add(new Display.TextDisplay.CachedLine(line, w));
		}
		return new Display.TextDisplay.CachedInfo(result, max);
	}

	/** Les 8 coins de la boîte dans le monde. Ordre : bit0=x, bit1=y, bit2=z. */
	public static Vec3[] worldCorners(Display display, float partialTick) {
		Matrix4f m = localMatrix(display, partialTick);
		AABB box = localBox(display);
		Vec3 pos = display.getPosition(partialTick);
		Vec3[] out = new Vec3[8];
		for (int i = 0; i < 8; i++) {
			Vector4f v = new Vector4f(
				(float) ((i & 1) == 0 ? box.minX : box.maxX),
				(float) ((i & 2) == 0 ? box.minY : box.maxY),
				(float) ((i & 4) == 0 ? box.minZ : box.maxZ), 1.0F);
			m.transform(v);
			out[i] = pos.add(v.x, v.y, v.z);
		}
		return out;
	}

	/** Pivot du gizmo : position de l'entité + translation orientée. */
	public static Vec3 pivot(Display display, float partialTick) {
		Vector3f t = new Vector3f(transformation(display).translation());
		orientation(display, partialTick).transform(t);
		return display.getPosition(partialTick).add(t.x, t.y, t.z);
	}

	/**
	 * Intersection rayon / boîte orientée. Retourne la distance le long du rayon
	 * (dir normalisée) ou -1 si pas de collision.
	 */
	public static double raycast(Display display, Vec3 origin, Vec3 dir, float partialTick) {
		Matrix4f m = localMatrix(display, partialTick);
		AABB box = localBox(display).inflate(0.02);
		Matrix4f inv = new Matrix4f(m);
		if (Math.abs(inv.determinant()) < 1.0E-9) {
			return -1;
		}
		inv.invert();
		Vec3 rel = origin.subtract(display.getPosition(partialTick));
		Vector4f o = inv.transform(new Vector4f((float) rel.x, (float) rel.y, (float) rel.z, 1.0F));
		Vector4f d = inv.transform(new Vector4f((float) dir.x, (float) dir.y, (float) dir.z, 0.0F));
		double tMin = 0, tMax = Double.MAX_VALUE;
		double[] os = {o.x, o.y, o.z};
		double[] ds = {d.x, d.y, d.z};
		double[] mins = {box.minX, box.minY, box.minZ};
		double[] maxs = {box.maxX, box.maxY, box.maxZ};
		for (int a = 0; a < 3; a++) {
			if (Math.abs(ds[a]) < 1.0E-12) {
				if (os[a] < mins[a] || os[a] > maxs[a]) {
					return -1;
				}
			} else {
				double t1 = (mins[a] - os[a]) / ds[a];
				double t2 = (maxs[a] - os[a]) / ds[a];
				if (t1 > t2) {
					double tmp = t1;
					t1 = t2;
					t2 = tmp;
				}
				tMin = Math.max(tMin, t1);
				tMax = Math.min(tMax, t2);
				if (tMin > tMax) {
					return -1;
				}
			}
		}
		return tMin;
	}
}
