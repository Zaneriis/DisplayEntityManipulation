package fr.zaneriis.dem.edit;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

public interface EditAction {
	void undo();

	void redo();

	Component label();

	/** Modification de NBT d'une entité existante (avant/après sur les mêmes clés). */
	record Merge(UUID uuid, CompoundTag before, CompoundTag after, List<String> removedBefore, List<String> removedAfter, Component label) implements EditAction {
		public Merge(UUID uuid, CompoundTag before, CompoundTag after, Component label) {
			this(uuid, before, after, List.of(), List.of(), label);
		}

		@Override
		public void undo() {
			EditCommands.merge(uuid, before);
			removedBefore.forEach(path -> EditCommands.remove(uuid, path));
		}

		@Override
		public void redo() {
			EditCommands.merge(uuid, after);
			removedAfter.forEach(path -> EditCommands.remove(uuid, path));
		}
	}

	/**
	 * Création (ou suppression, si inversée) d'une entité. L'UUID de l'entité recréée
	 * n'est connu qu'après coup : il est retrouvé par {@link PendingSpawns}.
	 */
	final class Spawn implements EditAction {
		private final String type;
		private final Vec3 pos;
		private final CompoundTag nbt;
		private final boolean inverted;
		private final Component label;
		private UUID uuid;

		public Spawn(String type, Vec3 pos, CompoundTag nbt, UUID uuid, boolean inverted, Component label) {
			this.type = type;
			this.pos = pos;
			this.nbt = nbt;
			this.uuid = uuid;
			this.inverted = inverted;
			this.label = label;
		}

		public void setUuid(UUID uuid) {
			this.uuid = uuid;
		}

		private void create() {
			EditCommands.summon(type, pos, nbt);
			PendingSpawns.expect(type, pos, this::setUuid, false);
		}

		private void destroy() {
			if (uuid != null) {
				EditCommands.kill(uuid);
				uuid = null;
			}
		}

		@Override
		public void undo() {
			if (inverted) create(); else destroy();
		}

		@Override
		public void redo() {
			if (inverted) destroy(); else create();
		}

		@Override
		public Component label() {
			return label;
		}
	}
}
