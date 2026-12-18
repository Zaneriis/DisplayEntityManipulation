package fr.zaneriis.dem.edit;

import com.mojang.math.Transformation;
import fr.zaneriis.dem.mixin.DisplayAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.UUID;

/** Une manipulation en cours d'une poignée du gizmo. */
public final class Drag {
	private static final double MOVE_SNAP = 1.0 / 16.0;
	private static final double ROTATE_SNAP = Math.toRadians(15);
	private static final double SCALE_SNAP = 1.0 / 16.0;

	public final GizmoMode mode;
	public final Handle handle;
	private final UUID uuid;
	private final int entityId;
	private final Vec3 startPos;
	private final Transformation startTransformation;
	private final Quaternionf orientation;
	private final Vec3 pivot;
	private final Vec3[] axes;
	private final double size;
	private final Vec3 planeNormal;
	private final Vec3 dragAxis;
	private double startParam = Double.NaN;
	private Vec3 startHit;

	private Vec3 currentPos;
	private Transformation currentTransformation;
	private boolean changed;
	/** Valeur affichée dans le HUD (delta, angle ou facteur). */
	public String feedback = "";

	public Drag(Display display, GizmoMode mode, Handle handle, Vec3[] axes, Vec3 pivot, double size, Vec3 origin, Vec3 dir) {
		this.mode = mode;
		this.handle = handle;
		this.uuid = display.getUUID();
		this.entityId = display.getId();
		this.startPos = display.position();
		this.startTransformation = DisplayGeometry.transformation(display);
		this.orientation = DisplayGeometry.orientation(display, 1.0F);
		this.pivot = pivot;
		this.axes = axes;
		this.size = size;
		this.currentPos = startPos;
		this.currentTransformation = startTransformation;

		Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
		Vec3 forward = new Vec3(camera.forwardVector());
		Vec3 up = new Vec3(camera.upVector());

		if (handle == Handle.CENTER) {
			this.planeNormal = forward;
			this.dragAxis = up;
		} else if (handle.isPlane()) {
			this.planeNormal = axes[handle.axis];
			this.dragAxis = null;
		} else if (mode == GizmoMode.ROTATE) {
			this.planeNormal = axes[handle.axis];
			this.dragAxis = null;
		} else {
			this.planeNormal = null;
			this.dragAxis = axes[handle.axis];
		}

		if (mode == GizmoMode.MOVE && (handle.isPlane() || handle == Handle.CENTER) || mode == GizmoMode.ROTATE) {
			this.startHit = Gizmo.intersectPlane(pivot, planeNormal, origin, dir);
		} else {
			this.startParam = Gizmo.closestAxisParam(pivot, dragAxis, origin, dir);
		}
	}

	public UUID uuid() {
		return uuid;
	}

	public boolean isValid() {
		return startHit != null || !Double.isNaN(startParam);
	}

	public Vec3 pivot() {
		return pivot;
	}

	public Vec3[] axes() {
		return axes;
	}

	public double size() {
		return size;
	}

	private Display entity() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return null;
		}
		return mc.level.getEntity(entityId) instanceof Display d && d.getUUID().equals(uuid) ? d : null;
	}

	private static double snap(double value, double step) {
		return Math.round(value / step) * step;
	}

	public void update(Vec3 origin, Vec3 dir, boolean snap) {
		Display display = entity();
		if (display == null) {
			return;
		}
		switch (mode) {
			case MOVE -> updateMove(display, origin, dir, snap);
			case ROTATE -> updateRotate(display, origin, dir, snap);
			case SCALE -> updateScale(display, origin, dir, snap);
		}
	}

	private void updateMove(Display display, Vec3 origin, Vec3 dir, boolean snap) {
		Vec3 delta;
		if (handle.isAxis()) {
			double s = Gizmo.closestAxisParam(pivot, dragAxis, origin, dir);
			if (Double.isNaN(s)) {
				return;
			}
			double d = s - startParam;
			if (snap) {
				d = snap(d, MOVE_SNAP);
			}
			delta = dragAxis.scale(d);
		} else {
			Vec3 hit = Gizmo.intersectPlane(pivot, planeNormal, origin, dir);
			if (hit == null) {
				return;
			}
			delta = hit.subtract(startHit);
			if (snap) {
				delta = new Vec3(snap(delta.x, MOVE_SNAP), snap(delta.y, MOVE_SNAP), snap(delta.z, MOVE_SNAP));
			}
		}
		currentPos = startPos.add(delta);
		changed = delta.lengthSqr() > 1.0E-10;
		display.snapTo(currentPos.x, currentPos.y, currentPos.z);
		feedback = String.format(java.util.Locale.ROOT, "Δ %.3f %.3f %.3f", delta.x, delta.y, delta.z);
	}

	private void updateRotate(Display display, Vec3 origin, Vec3 dir, boolean snap) {
		Vec3 hit = Gizmo.intersectPlane(pivot, planeNormal, origin, dir);
		if (hit == null || startHit == null) {
			return;
		}
		Vec3 v0 = startHit.subtract(pivot);
		Vec3 v1 = hit.subtract(pivot);
		if (v0.lengthSqr() < 1.0E-8 || v1.lengthSqr() < 1.0E-8) {
			return;
		}
		v0 = v0.normalize();
		v1 = v1.normalize();
		double angle = Math.atan2(planeNormal.dot(v0.cross(v1)), v0.dot(v1));
		if (snap) {
			angle = snap(angle, ROTATE_SNAP);
		}
		Vec3 axis = axes[handle.axis];
		Quaternionf worldRotation = new Quaternionf().rotationAxis((float) angle, (float) axis.x, (float) axis.y, (float) axis.z);
		// L' = O^-1 * R * O * L
		Quaternionf inverseOrientation = new Quaternionf(orientation).invert();
		Quaternionf left = new Quaternionf(inverseOrientation).mul(worldRotation).mul(orientation).mul(startTransformation.leftRotation());
		left.normalize();
		currentTransformation = new Transformation(
			new Vector3f(startTransformation.translation()), left,
			new Vector3f(startTransformation.scale()), new Quaternionf(startTransformation.rightRotation()));
		changed = Math.abs(angle) > 1.0E-6;
		display.getEntityData().set(DisplayAccessor.dem$leftRotationId(), left);
		feedback = String.format(java.util.Locale.ROOT, "%.1f°", Math.toDegrees(angle));
	}

	private void updateScale(Display display, Vec3 origin, Vec3 dir, boolean snap) {
		double s = Gizmo.closestAxisParam(pivot, dragAxis, origin, dir);
		if (Double.isNaN(s) || Double.isNaN(startParam)) {
			return;
		}
		Vector3f scale = new Vector3f(startTransformation.scale());
		double factor;
		if (handle == Handle.CENTER) {
			factor = Math.max(0.01, 1.0 + (s - startParam) / size);
			scale.mul((float) factor);
			if (snap) {
				scale.set((float) snap(scale.x, SCALE_SNAP), (float) snap(scale.y, SCALE_SNAP), (float) snap(scale.z, SCALE_SNAP));
			}
		} else {
			if (Math.abs(startParam) < 1.0E-3) {
				return;
			}
			factor = s / startParam;
			float value = (float) (scale.get(handle.axis) * factor);
			if (snap) {
				value = (float) snap(value, SCALE_SNAP);
			}
			scale.setComponent(handle.axis, value);
		}
		currentTransformation = new Transformation(
			new Vector3f(startTransformation.translation()), new Quaternionf(startTransformation.leftRotation()),
			scale, new Quaternionf(startTransformation.rightRotation()));
		changed = true;
		display.getEntityData().set(DisplayAccessor.dem$scaleId(), scale);
		feedback = String.format(java.util.Locale.ROOT, "%.3f × %.3f × %.3f", scale.x, scale.y, scale.z);
	}

	/** Restaure l'état initial côté client. */
	public void cancel() {
		Display display = entity();
		if (display == null) {
			return;
		}
		display.snapTo(startPos.x, startPos.y, startPos.z);
		display.getEntityData().set(DisplayAccessor.dem$leftRotationId(), new Quaternionf(startTransformation.leftRotation()));
		display.getEntityData().set(DisplayAccessor.dem$scaleId(), new Vector3f(startTransformation.scale()));
	}

	/** Envoie la modification au serveur et retourne l'action pour l'historique. */
	public EditAction commit() {
		if (!changed) {
			return null;
		}
		EditAction.Merge action;
		if (mode == GizmoMode.MOVE) {
			action = new EditAction.Merge(uuid, EditCommands.posPatch(startPos), EditCommands.posPatch(currentPos), Component.translatable("dem.action.move"));
		} else {
			action = new EditAction.Merge(uuid, EditCommands.transformationPatch(startTransformation), EditCommands.transformationPatch(currentTransformation),
				Component.translatable(mode == GizmoMode.ROTATE ? "dem.action.rotate" : "dem.action.scale"));
		}
		action.redo();
		return action;
	}
}
