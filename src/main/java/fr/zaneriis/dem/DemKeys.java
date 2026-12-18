package fr.zaneriis.dem;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class DemKeys {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("dem", "main"));

	public static final KeyMapping TOGGLE = key("toggle", InputConstants.KEY_G);
	public static final KeyMapping MODE = key("mode", InputConstants.KEY_R);
	public static final KeyMapping PROPERTIES = key("properties", InputConstants.KEY_I);
	public static final KeyMapping CREATE = key("create", InputConstants.KEY_N);
	public static final KeyMapping DELETE = key("delete", InputConstants.KEY_DELETE);
	public static final KeyMapping UNDO = key("undo", InputConstants.KEY_Z);
	public static final KeyMapping REDO = key("redo", InputConstants.KEY_Y);
	public static final KeyMapping DUPLICATE = key("duplicate", InputConstants.KEY_D);
	public static final KeyMapping DESELECT = key("deselect", InputConstants.UNKNOWN.getValue());

	private static final KeyMapping[] EDIT_KEYS = {MODE, PROPERTIES, CREATE, DELETE, UNDO, REDO, DUPLICATE, DESELECT};

	private DemKeys() {}

	private static KeyMapping key(String name, int code) {
		return new KeyMapping("key.dem." + name, InputConstants.Type.KEYBOARD, code, CATEGORY);
	}

	public static void register() {
		KeyMappingHelper.registerKeyMapping(TOGGLE);
		for (KeyMapping key : EDIT_KEYS) {
			KeyMappingHelper.registerKeyMapping(key);
		}
	}

	public static void drainAll() {
		for (KeyMapping key : EDIT_KEYS) {
			while (key.consumeClick()) {
				// ignoré hors du mode édition
			}
		}
	}
}
