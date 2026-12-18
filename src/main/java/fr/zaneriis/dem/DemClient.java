package fr.zaneriis.dem;

import fr.zaneriis.dem.edit.EditorController;
import fr.zaneriis.dem.render.EditorHud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.resources.Identifier;

public class DemClient implements ClientModInitializer {
	public static final String MOD_ID = "dem";

	@Override
	public void onInitializeClient() {
		DemKeys.register();
		ClientTickEvents.END_CLIENT_TICK.register(client -> EditorController.get().tick());
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "editor_hud"), new EditorHud());
	}
}
