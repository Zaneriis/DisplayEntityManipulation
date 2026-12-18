package fr.zaneriis.dem.edit;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** Retrouve, côté client, les entités qu'on vient de faire apparaître via /summon. */
public final class PendingSpawns {
	private record Pending(String type, Vec3 pos, Consumer<UUID> callback, boolean select, Set<UUID> known, long expiresAt) {}

	private static final List<Pending> PENDING = new ArrayList<>();

	private PendingSpawns() {}

	public static void expect(String type, Vec3 pos, Consumer<UUID> callback, boolean select) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		Set<UUID> known = new HashSet<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof Display) {
				known.add(e.getUUID());
			}
		}
		PENDING.add(new Pending(type, pos, callback, select, known, mc.level.getGameTime() + 100));
	}

	public static void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			PENDING.clear();
			return;
		}
		Iterator<Pending> it = PENDING.iterator();
		while (it.hasNext()) {
			Pending p = it.next();
			if (mc.level.getGameTime() > p.expiresAt) {
				it.remove();
				continue;
			}
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof Display && !p.known.contains(e.getUUID())
					&& EditCommands.typeId(e).equals(p.type) && e.position().distanceToSqr(p.pos) < 1.0E-3) {
					p.callback.accept(e.getUUID());
					if (p.select) {
						EditorController.get().select((Display) e);
					}
					it.remove();
					break;
				}
			}
		}
	}
}
