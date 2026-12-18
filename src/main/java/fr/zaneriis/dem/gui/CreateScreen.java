package fr.zaneriis.dem.gui;

import fr.zaneriis.dem.edit.EditCommands;
import fr.zaneriis.dem.edit.EditorController;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Menu de création d'une nouvelle display entity à l'endroit visé. */
public class CreateScreen extends Screen {
	private final Vec3 hitLocation;
	private final BlockPos placePos;
	private final Direction face;
	private final float playerYaw;

	public CreateScreen() {
		super(Component.translatable("dem.screen.create"));
		Minecraft mc = Minecraft.getInstance();
		HitResult hit = mc.hitResult;
		this.playerYaw = mc.player == null ? 0 : mc.player.getYRot();
		if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
			this.face = blockHit.getDirection();
			this.placePos = blockHit.getBlockPos().relative(face);
			this.hitLocation = blockHit.getLocation().add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.01));
		} else {
			Vec3 eye = mc.player == null ? Vec3.ZERO : mc.player.getEyePosition();
			Vec3 look = mc.player == null ? new Vec3(0, 0, 1) : mc.player.getLookAngle();
			this.hitLocation = eye.add(look.scale(3));
			this.placePos = BlockPos.containing(hitLocation);
			this.face = Direction.UP;
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean isInGameUi() {
		return true;
	}

	@Override
	protected void init() {
		int w = 200;
		int x = (this.width - w) / 2;
		int y = this.height / 2 - 50;
		addRenderableWidget(Button.builder(Component.translatable("dem.create.text"), b -> createText()).bounds(x, y, w, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("dem.create.block"), b -> createBlock()).bounds(x, y + 24, w, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("dem.create.item"), b -> createItem()).bounds(x, y + 48, w, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("dem.button.close"), b -> onClose()).bounds(x, y + 80, w, 20).build());
	}

	/** Rotation (yaw) pour qu'un affichage plat fasse face au joueur, ou à la face visée. */
	private float facingYaw() {
		if (face.getAxis().isHorizontal()) {
			return face.toYRot();
		}
		return playerYaw + 180.0F;
	}

	private void createText() {
		CompoundTag nbt = new CompoundTag();
		nbt.putString("text", "Texte");
		nbt.putString("billboard", "fixed");
		nbt.put("Rotation", EditCommands.rotationList(facingYaw(), 0));
		Vec3 pos = hitLocation;
		if (face == Direction.UP) {
			pos = pos.add(0, 0.0, 0);
		}
		finish("minecraft:text_display", pos, nbt);
	}

	private void createBlock() {
		Minecraft mc = Minecraft.getInstance();
		CompoundTag nbt = new CompoundTag();
		ItemStack held = mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
		if (held.getItem() instanceof BlockItem blockItem) {
			nbt.put("block_state", NbtUtils.writeBlockState(blockItem.getBlock().defaultBlockState()));
		} else {
			nbt.put("block_state", NbtUtils.writeBlockState(Blocks.STONE.defaultBlockState()));
		}
		finish("minecraft:block_display", Vec3.atLowerCornerOf(placePos), nbt);
	}

	private void createItem() {
		Minecraft mc = Minecraft.getInstance();
		CompoundTag nbt = new CompoundTag();
		ItemStack held = mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
		Tag item = null;
		if (!held.isEmpty() && mc.player != null) {
			item = ItemStack.CODEC.encodeStart(mc.player.registryAccess().createSerializationContext(NbtOps.INSTANCE), held.copyWithCount(1)).result().orElse(null);
		}
		if (item == null) {
			CompoundTag diamond = new CompoundTag();
			diamond.putString("id", "minecraft:diamond");
			diamond.putInt("count", 1);
			item = diamond;
		}
		nbt.put("item", item);
		nbt.put("Rotation", EditCommands.rotationList(facingYaw(), 0));
		finish("minecraft:item_display", Vec3.atCenterOf(placePos), nbt);
	}

	private void finish(String type, Vec3 pos, CompoundTag nbt) {
		EditorController.get().spawnNew(type, pos, nbt);
		onClose();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		graphics.centeredText(this.font, this.title.getString(), this.width / 2, this.height / 2 - 70, 0xFF55FFFF);
		graphics.centeredText(this.font, Component.translatable("dem.create.hint").withStyle(ChatFormatting.GRAY).getString(), this.width / 2, this.height / 2 - 58, 0xFFAAAAAA);
		super.extractRenderState(graphics, mouseX, mouseY, a);
	}
}
