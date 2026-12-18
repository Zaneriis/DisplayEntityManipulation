package fr.zaneriis.dem.edit;

import net.minecraft.network.chat.Component;

public enum GizmoMode {
	MOVE("move"),
	ROTATE("rotate"),
	SCALE("scale");

	private final String id;

	GizmoMode(String id) {
		this.id = id;
	}

	public Component label() {
		return Component.translatable("dem.mode." + id);
	}

	public GizmoMode next() {
		return values()[(ordinal() + 1) % values().length];
	}
}
