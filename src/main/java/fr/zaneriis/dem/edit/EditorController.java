package fr.zaneriis.dem.edit;

import fr.zaneriis.dem.DemKeys;
import fr.zaneriis.dem.gui.CreateScreen;
import fr.zaneriis.dem.gui.PropertiesScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.UUID;

/** État global de l'éditeur (mode, sélection, gizmo, historique). */
public final class EditorController {
	public static final double PICK_RANGE = 64.0;
	private static final EditorController INSTANCE = new EditorController();

	private boolean enabled;
	private GizmoMode mode = GizmoMode.MOVE;
	private @Nullable UUID selectedUuid;
	private int selectedId = -1;
	private @Nullable Display hovered;
	private @Nullable Handle hoveredHandle;
	private @Nullable Drag drag;
	private final History history = new History();

	public static EditorController get() {
		return INSTANCE;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public GizmoMode mode() {
		return mode;
	}

	public History history() {
		return history;
	}

	public @Nullable Display hovered() {
		return hovered;
	}

	public @Nullable Handle hoveredHandle() {
		return hoveredHandle;
	}

	public @Nullable Drag drag() {
		return drag;
	}

	private boolean active() {
		Minecraft mc = Minecraft.getInstance();
		return enabled && mc.player != null && mc.level != null && mc.gui.screen() == null;
	}

	public void toggle() {
		enabled = !enabled;
		if (enabled) {
			EditCommands.message(Component.translatable("dem.message.enabled", DemKeys.TOGGLE.getTranslatedKeyMessage()));
			if (!EditCommands.canEdit()) {
				EditCommands.message(Component.translatable("dem.message.no_permission").withStyle(ChatFormatting.RED));
			}
		} else {
			cancelDrag();
			hovered = null;
			hoveredHandle = null;
			EditCommands.message(Component.translatable("dem.message.disabled"));
		}
	}

	public void cycleMode() {
		mode = mode.next();
		cancelDrag();
	}

	public void setMode(GizmoMode mode) {
		this.mode = mode;
	}

	public void select(@Nullable Display display) {
		cancelDrag();
		if (display == null) {
			selectedUuid = null;
			selectedId = -1;
		} else {
			selectedUuid = display.getUUID();
			selectedId = display.getId();
		}
	}

	public @Nullable Display selected() {
		if (selectedUuid == null) {
			return null;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return null;
		}
		Entity entity = mc.level.getEntity(selectedId);
		if (entity instanceof Display display && display.getUUID().equals(selectedUuid) && !display.isRemoved()) {
			return display;
		}
		// L'entité a pu être rechargée avec un autre id réseau
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof Display display && e.getUUID().equals(selectedUuid)) {
				selectedId = e.getId();
				return display;
			}
		}
		return null;
	}

	public static Vec3 rayOrigin() {
		return Minecraft.getInstance().gameRenderer.mainCamera().position();
	}

	public static Vec3 rayDir() {
		Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
		return new Vec3(camera.forwardVector()).normalize();
	}

	public @Nullable Display pickDisplay(Vec3 origin, Vec3 dir, float partialTick) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return null;
		}
		Display best = null;
		double bestT = PICK_RANGE;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof Display display) || e.position().distanceToSqr(origin) > (PICK_RANGE + 16) * (PICK_RANGE + 16)) {
				continue;
			}
			double t = DisplayGeometry.raycast(display, origin, dir, partialTick);
			if (t >= 0 && t < bestT) {
				bestT = t;
				best = display;
			}
		}
		return best;
	}

	/** Axes du gizmo pour l'entité selon le mode courant. */
	public Vec3[] axesFor(Display display, float partialTick) {
		if (mode != GizmoMode.SCALE) {
			return Gizmo.worldAxes();
		}
		Quaternionf q = DisplayGeometry.orientation(display, partialTick).mul(new Quaternionf(DisplayGeometry.transformation(display).leftRotation()));
		Vec3[] axes = new Vec3[3];
		for (int i = 0; i < 3; i++) {
			Vector3f v = new Vector3f(i == 0 ? 1 : 0, i == 1 ? 1 : 0, i == 2 ? 1 : 0);
			q.transform(v);
			axes[i] = new Vec3(v.x, v.y, v.z).normalize();
		}
		return axes;
	}

	/** Appelé à chaque image avant le rendu du gizmo. */
	public void frame(float partialTick) {
		if (!enabled) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		Vec3 origin = rayOrigin();
		Vec3 dir = rayDir();
		if (drag != null) {
			if (!mc.options.keyAttack.isDown() || mc.gui.screen() != null) {
				EditAction action = drag.commit();
				if (action != null) {
					history.push(action);
				}
				drag = null;
			} else {
				drag.update(origin, dir, mc.hasAltDown());
				return;
			}
		}
		if (mc.gui.screen() != null) {
			hovered = null;
			hoveredHandle = null;
			return;
		}
		Display selected = selected();
		hoveredHandle = null;
		if (selected != null) {
			Vec3 pivot = DisplayGeometry.pivot(selected, partialTick);
			double size = Gizmo.size(pivot, origin);
			hoveredHandle = Gizmo.pick(mode, pivot, axesFor(selected, partialTick), size, origin, dir);
		}
		hovered = hoveredHandle == null ? pickDisplay(origin, dir, partialTick) : null;
	}

	/** Clic gauche. Retourne true si l'action vanilla doit être annulée. */
	public boolean onAttackPressed() {
		if (!active()) {
			return false;
		}
		Display selected = selected();
		if (selected != null && hoveredHandle != null) {
			if (!EditCommands.checkPermission()) {
				return true;
			}
			Vec3 origin = rayOrigin();
			Vec3 pivot = DisplayGeometry.pivot(selected, 1.0F);
			Drag d = new Drag(selected, mode, hoveredHandle, axesFor(selected, 1.0F), pivot, Gizmo.size(pivot, origin), origin, rayDir());
			drag = d.isValid() ? d : null;
			return true;
		}
		select(hovered);
		return true;
	}

	public boolean isCapturingAttack() {
		return active();
	}

	/** Clic droit. Retourne true si l'action vanilla doit être annulée. */
	public boolean onUsePressed() {
		if (!active()) {
			return false;
		}
		if (drag != null) {
			cancelDrag();
			return true;
		}
		if (hovered != null) {
			select(hovered);
			openProperties();
			return true;
		}
		Display selected = selected();
		if (selected != null && hoveredHandle != null) {
			openProperties();
			return true;
		}
		return false;
	}

	public void cancelDrag() {
		if (drag != null) {
			drag.cancel();
			drag = null;
		}
	}

	public void openProperties() {
		Display selected = selected();
		if (selected == null) {
			EditCommands.message(Component.translatable("dem.message.no_selection"));
			return;
		}
		Minecraft.getInstance().gui.setScreen(new PropertiesScreen(selected));
	}

	public void openCreate() {
		Minecraft.getInstance().gui.setScreen(new CreateScreen());
	}

	public void deleteSelected() {
		Display selected = selected();
		if (selected == null || !EditCommands.checkPermission()) {
			return;
		}
		EditAction.Spawn action = new EditAction.Spawn(EditCommands.typeId(selected), selected.position(), EditCommands.summonNbt(selected),
			selected.getUUID(), true, Component.translatable("dem.action.delete"));
		action.redo();
		history.push(action);
		select(null);
	}

	public void duplicateSelected() {
		Display selected = selected();
		if (selected == null || !EditCommands.checkPermission()) {
			return;
		}
		String type = EditCommands.typeId(selected);
		Vec3 pos = selected.position();
		EditAction.Spawn action = new EditAction.Spawn(type, pos, EditCommands.summonNbt(selected), null, false, Component.translatable("dem.action.duplicate"));
		EditCommands.summon(type, pos, EditCommands.summonNbt(selected));
		PendingSpawns.expect(type, pos, action::setUuid, true);
		history.push(action);
		EditCommands.message(Component.translatable("dem.message.duplicated"));
	}

	public void spawnNew(String type, Vec3 pos, net.minecraft.nbt.CompoundTag nbt) {
		if (!EditCommands.checkPermission()) {
			return;
		}
		EditAction.Spawn action = new EditAction.Spawn(type, pos, nbt, null, false, Component.translatable("dem.action.create"));
		EditCommands.summon(type, pos, nbt);
		PendingSpawns.expect(type, pos, action::setUuid, true);
		history.push(action);
	}

	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		PendingSpawns.tick();
		if (mc.level == null) {
			if (enabled) {
				enabled = false;
				drag = null;
				history.clear();
				select(null);
			}
			return;
		}
		while (DemKeys.TOGGLE.consumeClick()) {
			toggle();
		}
		if (!enabled) {
			DemKeys.drainAll();
			return;
		}
		while (DemKeys.MODE.consumeClick()) {
			cycleMode();
		}
		while (DemKeys.PROPERTIES.consumeClick()) {
			openProperties();
		}
		while (DemKeys.CREATE.consumeClick()) {
			openCreate();
		}
		while (DemKeys.DELETE.consumeClick()) {
			deleteSelected();
		}
		boolean ctrl = mc.hasControlDown();
		while (DemKeys.UNDO.consumeClick()) {
			if (ctrl) {
				if (mc.hasShiftDown()) history.redo(); else history.undo();
			}
		}
		while (DemKeys.REDO.consumeClick()) {
			if (ctrl) history.redo();
		}
		while (DemKeys.DUPLICATE.consumeClick()) {
			if (ctrl) duplicateSelected();
		}
		while (DemKeys.DESELECT.consumeClick()) {
			select(null);
		}
	}
}
