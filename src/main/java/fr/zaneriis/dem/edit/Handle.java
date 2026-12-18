package fr.zaneriis.dem.edit;

/** Poignées du gizmo. */
public enum Handle {
	X(0), Y(1), Z(2),
	/** Plans (déplacement) : normal = axe indiqué. */
	PLANE_X(0), PLANE_Y(1), PLANE_Z(2),
	CENTER(-1);

	public final int axis;

	Handle(int axis) {
		this.axis = axis;
	}

	public boolean isAxis() {
		return this == X || this == Y || this == Z;
	}

	public boolean isPlane() {
		return this == PLANE_X || this == PLANE_Y || this == PLANE_Z;
	}

	public static Handle axis(int i) {
		return values()[i];
	}

	public static Handle plane(int i) {
		return values()[3 + i];
	}
}
