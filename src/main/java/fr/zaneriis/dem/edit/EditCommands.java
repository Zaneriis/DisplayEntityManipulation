package fr.zaneriis.dem.edit;

import com.mojang.math.Transformation;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.UUID;

/**
 * Toutes les modifications passent par des commandes vanilla (/data, /summon, /kill) :
 * aucun mod serveur n'est nécessaire, mais il faut la permission d'utiliser ces commandes.
 */
public final class EditCommands {
	private EditCommands() {}

	public static boolean canEdit() {
		Minecraft mc = Minecraft.getInstance();
		ClientPacketListener connection = mc.getConnection();
		if (connection == null) {
			return false;
		}
		var root = connection.getCommands().getRoot();
		return root.getChild("data") != null && root.getChild("summon") != null && root.getChild("kill") != null;
	}

	public static boolean checkPermission() {
		if (canEdit()) {
			return true;
		}
		message(Component.translatable("dem.message.no_permission").withStyle(ChatFormatting.RED));
		return false;
	}

	public static void send(String command) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		if (connection != null) {
			connection.sendCommand(command);
		}
	}

	public static void merge(UUID uuid, CompoundTag patch) {
		if (patch.isEmpty()) {
			return;
		}
		send("data merge entity " + uuid + " " + patch);
	}

	public static void remove(UUID uuid, String path) {
		send("data remove entity " + uuid + " " + path);
	}

	public static void summon(String entityTypeId, Vec3 pos, CompoundTag nbt) {
		send(String.format(Locale.ROOT, "summon %s %.5f %.5f %.5f %s", entityTypeId, pos.x, pos.y, pos.z, nbt));
	}

	public static void kill(UUID uuid) {
		send("kill " + uuid);
	}

	public static void message(Component component) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.sendSystemMessage(Component.literal("[DEM] ").withStyle(ChatFormatting.AQUA).append(component));
		}
	}

	/** Sauvegarde complète de l'entité telle que connue par le client. */
	public static CompoundTag snapshot(Entity entity) {
		try {
			TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.level().registryAccess());
			entity.saveWithoutId(out);
			return out.buildResult();
		} catch (Exception e) {
			return new CompoundTag();
		}
	}

	/** NBT utilisable dans /summon pour recréer une copie (sans UUID ni position). */
	public static CompoundTag summonNbt(Entity entity) {
		CompoundTag tag = snapshot(entity);
		for (String key : new String[] {"UUID", "Pos", "Motion", "OnGround", "FallDistance", "Fire", "Air", "PortalCooldown", "Passengers"}) {
			tag.remove(key);
		}
		return tag;
	}

	public static String typeId(Entity entity) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
	}

	public static Tag encodeTransformation(Transformation t) {
		return Transformation.EXTENDED_CODEC.encodeStart(NbtOps.INSTANCE, t).getOrThrow();
	}

	public static CompoundTag transformationPatch(Transformation t) {
		CompoundTag tag = new CompoundTag();
		tag.put("transformation", encodeTransformation(t));
		return tag;
	}

	public static ListTag posList(Vec3 pos) {
		ListTag list = new ListTag();
		list.add(DoubleTag.valueOf(pos.x));
		list.add(DoubleTag.valueOf(pos.y));
		list.add(DoubleTag.valueOf(pos.z));
		return list;
	}

	public static CompoundTag posPatch(Vec3 pos) {
		CompoundTag tag = new CompoundTag();
		tag.put("Pos", posList(pos));
		return tag;
	}

	public static ListTag rotationList(float yaw, float pitch) {
		ListTag list = new ListTag();
		list.add(FloatTag.valueOf(yaw));
		list.add(FloatTag.valueOf(pitch));
		return list;
	}

	public static boolean isDisplay(Entity entity) {
		return entity instanceof Display;
	}
}
