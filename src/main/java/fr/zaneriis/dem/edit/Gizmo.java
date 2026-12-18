package fr.zaneriis.dem.edit;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Géométrie et sélection des poignées du gizmo (sans état). */
public final class Gizmo {
	public static final int[] AXIS_COLORS = {0xFFFF4040, 0xFF40FF40, 0xFF4080FF};
	public static final int HOVER_COLOR = 0xFFFFFF40;

	private Gizmo() {}

	/** Taille du gizmo (longueur d'un axe), constante à l'écran. */
	public static double size(Vec3 pivot, Vec3 camera) {
		return Math.max(0.25, pivot.distanceTo(camera) * 0.16);
	}

	public static Vec3[] worldAxes() {
		return new Vec3[] {new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1)};
	}

	/** Paramètre du point de l'axe (pivot + s*axis) le plus proche du rayon, NaN si parallèle. */
	public static double closestAxisParam(Vec3 pivot, Vec3 axis, Vec3 origin, Vec3 dir) {
		Vec3 w0 = pivot.subtract(origin);
		double b = axis.dot(dir);
		double denom = 1.0 - b * b;
		if (denom < 1.0E-4) {
			return Double.NaN;
		}
		double d = axis.dot(w0);
		double e = dir.dot(w0);
		return (b * e - d) / denom;
	}

	/** Distance minimale entre le rayon et le point pivot + s*axis. */
	public static double rayPointDistance(Vec3 point, Vec3 origin, Vec3 dir) {
		Vec3 rel = point.subtract(origin);
		double t = rel.dot(dir);
		if (t < 0) {
			return Double.MAX_VALUE;
		}
		return rel.subtract(dir.scale(t)).length();
	}

	public static @Nullable Vec3 intersectPlane(Vec3 planePoint, Vec3 normal, Vec3 origin, Vec3 dir) {
		double denom = normal.dot(dir);
		if (Math.abs(denom) < 1.0E-6) {
			return null;
		}
		double t = planePoint.subtract(origin).dot(normal) / denom;
		if (t < 0) {
			return null;
		}
		return origin.add(dir.scale(t));
	}

	/** Coins (dans le monde) du petit carré de plan dont la normale est l'axe n. */
	public static Vec3[] planeQuad(Vec3 pivot, Vec3[] axes, int normalAxis, double size) {
		Vec3 u = axes[(normalAxis + 1) % 3];
		Vec3 v = axes[(normalAxis + 2) % 3];
		double a = size * 0.25, b = size * 0.5;
		return new Vec3[] {
			pivot.add(u.scale(a)).add(v.scale(a)),
			pivot.add(u.scale(b)).add(v.scale(a)),
			pivot.add(u.scale(b)).add(v.scale(b)),
			pivot.add(u.scale(a)).add(v.scale(b))
		};
	}

	public static @Nullable Handle pick(GizmoMode mode, Vec3 pivot, Vec3[] axes, double size, Vec3 origin, Vec3 dir) {
		double tolerance = size * 0.09;
		Handle best = null;
		double bestScore = Double.MAX_VALUE;

		switch (mode) {
			case MOVE, SCALE -> {
				// Centre
				double dc = rayPointDistance(pivot, origin, dir);
				if (dc < tolerance * 1.4) {
					best = Handle.CENTER;
					bestScore = dc - tolerance;
				}
				for (int i = 0; i < 3; i++) {
					double s = closestAxisParam(pivot, axes[i], origin, dir);
					if (Double.isNaN(s)) {
						continue;
					}
					if (s < size * 0.15 || s > size * 1.12) {
						continue;
					}
					double dist = rayPointDistance(pivot.add(axes[i].scale(s)), origin, dir);
					if (dist < tolerance && dist < bestScore) {
						best = Handle.axis(i);
						bestScore = dist;
					}
				}
				if (mode == GizmoMode.MOVE) {
					for (int i = 0; i < 3; i++) {
						Vec3 hit = intersectPlane(pivot, axes[i], origin, dir);
						if (hit == null) {
							continue;
						}
						Vec3 rel = hit.subtract(pivot);
						double u = rel.dot(axes[(i + 1) % 3]);
						double v = rel.dot(axes[(i + 2) % 3]);
						if (u >= size * 0.25 && u <= size * 0.5 && v >= size * 0.25 && v <= size * 0.5) {
							double score = -1; // un plan visé est prioritaire sur les axes proches
							if (score < bestScore) {
								best = Handle.plane(i);
								bestScore = score;
							}
						}
					}
				}
			}
			case ROTATE -> {
				for (int i = 0; i < 3; i++) {
					Vec3 hit = intersectPlane(pivot, axes[i], origin, dir);
					if (hit == null) {
						continue;
					}
					double dist = Math.abs(hit.distanceTo(pivot) - size);
					if (dist < tolerance && dist < bestScore) {
						best = Handle.axis(i);
						bestScore = dist;
					}
				}
			}
		}
		return best;
	}
}
