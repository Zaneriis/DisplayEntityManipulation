package fr.zaneriis.dem.render;

import fr.zaneriis.dem.DemKeys;
import fr.zaneriis.dem.edit.Drag;
import fr.zaneriis.dem.edit.EditCommands;
import fr.zaneriis.dem.edit.EditorController;
import fr.zaneriis.dem.edit.GizmoMode;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;

import java.util.ArrayList;
import java.util.List;

/** Petit panneau d'aide en haut à gauche quand le mode édition est actif. */
public final class EditorHud implements HudElement {
	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		EditorController controller = EditorController.get();
		Minecraft mc = Minecraft.getInstance();
		if (!controller.isEnabled()) {
			return;
		}
		Font font = mc.font;
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable("dem.hud.title", controller.mode().label()));
		Display selected = controller.selected();
		if (selected != null) {
			lines.add(Component.translatable("dem.hud.selected", selected.getType().getDescription()));
		} else {
			lines.add(Component.translatable("dem.hud.no_selection"));
		}
		Drag drag = controller.drag();
		if (drag != null) {
			lines.add(Component.literal(drag.feedback));
		} else {
			lines.add(Component.translatable("dem.hud.help.click"));
			lines.add(Component.translatable("dem.hud.help.mode", DemKeys.MODE.getTranslatedKeyMessage()));
			lines.add(Component.translatable("dem.hud.help.properties", DemKeys.PROPERTIES.getTranslatedKeyMessage()));
			lines.add(Component.translatable("dem.hud.help.create", DemKeys.CREATE.getTranslatedKeyMessage()));
			lines.add(Component.translatable("dem.hud.help.edit",
				DemKeys.DUPLICATE.getTranslatedKeyMessage(), DemKeys.DELETE.getTranslatedKeyMessage(),
				DemKeys.UNDO.getTranslatedKeyMessage(), DemKeys.REDO.getTranslatedKeyMessage()));
			{
				lines.add(Component.translatable("dem.hud.help.snap"));
			}
		}
		if (!EditCommands.canEdit()) {
			lines.add(Component.translatable("dem.hud.no_permission"));
		}

		int width = 0;
		for (Component line : lines) {
			width = Math.max(width, font.width(line));
		}
		int x = 4, y = 4;
		graphics.fill(x - 2, y - 2, x + width + 2, y + lines.size() * 10, 0x90000000);
		for (int i = 0; i < lines.size(); i++) {
			graphics.text(font, lines.get(i), x, y + i * 10, i == 0 ? 0xFF55FFFF : 0xFFFFFFFF);
		}
	}
}
