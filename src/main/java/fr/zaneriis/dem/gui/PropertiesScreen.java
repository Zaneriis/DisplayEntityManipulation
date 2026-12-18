package fr.zaneriis.dem.gui;

import com.mojang.math.Transformation;
import fr.zaneriis.dem.edit.DisplayGeometry;
import fr.zaneriis.dem.edit.EditAction;
import fr.zaneriis.dem.edit.EditCommands;
import fr.zaneriis.dem.edit.EditorController;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Panneau d'édition de toutes les propriétés d'une display entity. */
public class PropertiesScreen extends Screen {
	private enum Tab { GENERAL, TRANSFORM, CONTENT }

	private record Label(Component text, int x, int y) {}

	private static final Pattern LEGACY_CODE = Pattern.compile("&([0-9a-fk-orA-FK-OR])");
	private static final int ROW = 24;
	private static final int FIELD_H = 18;

	private final UUID uuid;
	private final int entityId;
	private final String typeName;
	private final Kind kind;
	private Tab tab = Tab.GENERAL;
	private CompoundTag original;
	/** Valeurs des champs (texte brut), indexées par id de champ. */
	private final Map<String, String> values = new LinkedHashMap<>();
	private final Map<String, String> initial = new HashMap<>();
	private CompoundTag heldItemTag;
	private final List<Label> labels = new ArrayList<>();
	private Component status = Component.empty();
	private int panelLeft;
	private int panelWidth;

	private enum Kind { TEXT, BLOCK, ITEM, OTHER }

	public PropertiesScreen(Display display) {
		super(Component.translatable("dem.screen.properties"));
		this.uuid = display.getUUID();
		this.entityId = display.getId();
		this.typeName = display.getType().getDescription().getString();
		this.kind = display instanceof Display.TextDisplay ? Kind.TEXT
			: display instanceof Display.BlockDisplay ? Kind.BLOCK
			: display instanceof Display.ItemDisplay ? Kind.ITEM : Kind.OTHER;
		load(display);
	}

	// ------------------------------------------------------------------ modèle

	private static String num(double v) {
		String s = String.format(Locale.ROOT, "%.4f", v);
		s = s.contains(".") ? s.replaceAll("0+$", "").replaceAll("\\.$", "") : s;
		return s.equals("-0") ? "0" : s;
	}

	private void put(String id, String value) {
		values.put(id, value);
		initial.put(id, value);
	}

	private void load(Display display) {
		original = EditCommands.snapshot(display);
		values.clear();
		initial.clear();
		heldItemTag = null;

		put("pos.x", num(display.getX()));
		put("pos.y", num(display.getY()));
		put("pos.z", num(display.getZ()));
		put("rot.yaw", num(display.getYRot()));
		put("rot.pitch", num(display.getXRot()));
		put("billboard", original.getStringOr("billboard", "fixed"));
		put("view_range", num(original.getFloatOr("view_range", 1.0F)));
		put("shadow_radius", num(original.getFloatOr("shadow_radius", 0.0F)));
		put("shadow_strength", num(original.getFloatOr("shadow_strength", 1.0F)));
		int glow = original.getIntOr("glow_color_override", -1);
		put("glow_color_override", glow == -1 ? "" : String.format(Locale.ROOT, "#%06X", glow & 0xFFFFFF));
		put("Glowing", Boolean.toString(original.getBooleanOr("Glowing", false)));
		CompoundTag brightness = original.getCompound("brightness").orElse(null);
		put("brightness.on", Boolean.toString(brightness != null));
		put("brightness.block", Integer.toString(brightness == null ? 15 : brightness.getIntOr("block", 15)));
		put("brightness.sky", Integer.toString(brightness == null ? 15 : brightness.getIntOr("sky", 15)));
		put("teleport_duration", Integer.toString(original.getIntOr("teleport_duration", 0)));
		put("interpolation_duration", Integer.toString(original.getIntOr("interpolation_duration", 0)));
		put("width", num(original.getFloatOr("width", 0.0F)));
		put("height", num(original.getFloatOr("height", 0.0F)));

		Transformation t = DisplayGeometry.transformation(display);
		putVec("tr", new Vector3f(t.translation()));
		putVec("left", eulerDegrees(t.leftRotation()));
		putVec("scale", new Vector3f(t.scale()));
		putVec("right", eulerDegrees(t.rightRotation()));

		switch (kind) {
			case TEXT -> {
				Display.TextDisplay text = (Display.TextDisplay) display;
				put("text", textToEditable(text));
				put("line_width", Integer.toString(text.getLineWidth()));
				put("background", String.format(Locale.ROOT, "#%08X", text.getBackgroundColor()));
				put("text_opacity", Integer.toString(text.getTextOpacity() & 0xFF));
				put("alignment", original.getStringOr("alignment", "center"));
				put("shadow", Boolean.toString(original.getBooleanOr("shadow", false)));
				put("see_through", Boolean.toString(original.getBooleanOr("see_through", false)));
				put("default_background", Boolean.toString(original.getBooleanOr("default_background", false)));
			}
			case BLOCK -> put("block_state", BlockStateParser.serialize(((Display.BlockDisplay) display).getBlockState()));
			case ITEM -> {
				Display.ItemDisplay item = (Display.ItemDisplay) display;
				ItemStack stack = item.getItemStack();
				put("item.id", stack.isEmpty() ? "minecraft:air" : stack.typeHolder().getRegisteredName());
				put("item.count", Integer.toString(Math.max(1, stack.getCount())));
				put("item_display", item.getItemTransform().getSerializedName());
			}
			default -> {}
		}
	}

	private void putVec(String prefix, Vector3f v) {
		put(prefix + ".x", num(v.x));
		put(prefix + ".y", num(v.y));
		put(prefix + ".z", num(v.z));
	}

	private static Vector3f eulerDegrees(org.joml.Quaternionfc q) {
		Vector3f e = new Quaternionf(q).getEulerAnglesXYZ(new Vector3f());
		return new Vector3f((float) Math.toDegrees(e.x), (float) Math.toDegrees(e.y), (float) Math.toDegrees(e.z));
	}

	private String textToEditable(Display.TextDisplay text) {
		Component component = text.getText();
		if (component.getSiblings().isEmpty() && component.getStyle().isEmpty() && component.getContents() instanceof PlainTextContents plain) {
			return plain.text().replace('§', '&');
		}
		Tag tag = original.get("text");
		return tag == null ? component.getString() : tag.toString();
	}

	private Display entity() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && mc.level.getEntity(entityId) instanceof Display d && d.getUUID().equals(uuid) ? d : null;
	}

	// ------------------------------------------------------------------ interface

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
		labels.clear();
		panelWidth = Math.min(340, this.width - 20);
		panelLeft = (this.width - panelWidth) / 2;
		int x = panelLeft;
		int tabW = (panelWidth - 8) / 3;
		addTabButton(Tab.GENERAL, Component.translatable("dem.tab.general"), x, tabW);
		addTabButton(Tab.TRANSFORM, Component.translatable("dem.tab.transform"), x + tabW + 4, tabW);
		addTabButton(Tab.CONTENT, contentTabName(), x + 2 * (tabW + 4), tabW);

		int y = 46;
		switch (tab) {
			case GENERAL -> buildGeneral(y);
			case TRANSFORM -> buildTransform(y);
			case CONTENT -> buildContent(y);
		}

		int by = this.height - 28;
		int bw = (panelWidth - 8) / 3;
		addRenderableWidget(Button.builder(Component.translatable("dem.button.apply"), b -> apply(false)).bounds(x, by, bw, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("dem.button.apply_close"), b -> apply(true)).bounds(x + bw + 4, by, bw, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("dem.button.close"), b -> onClose()).bounds(x + 2 * (bw + 4), by, bw, 20).build());
	}

	private Component contentTabName() {
		return switch (kind) {
			case TEXT -> Component.translatable("dem.tab.text");
			case BLOCK -> Component.translatable("dem.tab.block");
			case ITEM -> Component.translatable("dem.tab.item");
			case OTHER -> Component.translatable("dem.tab.content");
		};
	}

	private void addTabButton(Tab target, Component name, int x, int w) {
		Button button = Button.builder(tab == target ? name.copy().withStyle(ChatFormatting.UNDERLINE, ChatFormatting.YELLOW) : name, b -> {
			tab = target;
			rebuildWidgets();
		}).bounds(x, 22, w, 20).build();
		addRenderableWidget(button);
	}

	private int labelWidth() {
		return 92;
	}

	private void label(String key, int y) {
		labels.add(new Label(Component.translatable(key), panelLeft, y + 5));
	}

	/** Une ligne avec n champs texte. */
	private void fieldRow(String labelKey, int y, String... ids) {
		label(labelKey, y);
		int x0 = panelLeft + labelWidth();
		int avail = panelWidth - labelWidth();
		int w = (avail - (ids.length - 1) * 4) / ids.length;
		for (int i = 0; i < ids.length; i++) {
			addField(ids[i], x0 + i * (w + 4), y, w);
		}
	}

	private EditBox addField(String id, int x, int y, int w) {
		EditBox box = new EditBox(this.font, x, y, w, FIELD_H, Component.literal(id));
		box.setMaxLength(32000);
		box.setValue(values.getOrDefault(id, ""));
		box.setResponder(v -> values.put(id, v));
		addRenderableWidget(box);
		return box;
	}

	private void toggle(String id, int x, int y, int w, Component name) {
		boolean value = Boolean.parseBoolean(values.getOrDefault(id, "false"));
		addRenderableWidget(CycleButton.onOffBuilder(value).create(x, y, w, FIELD_H, name, (b, v) -> values.put(id, Boolean.toString(v))));
	}

	private <T> void cycle(String id, int x, int y, int w, Component name, List<T> options, Function<T, String> toId, Function<T, Component> display) {
		String current = values.getOrDefault(id, "");
		T initialValue = options.get(0);
		for (T option : options) {
			if (toId.apply(option).equals(current)) {
				initialValue = option;
			}
		}
		addRenderableWidget(CycleButton.builder(display, initialValue).withValues(options)
			.create(x, y, w, FIELD_H, name, (b, v) -> values.put(id, toId.apply(v))));
	}

	private void buildGeneral(int y) {
		fieldRow("dem.field.position", y, "pos.x", "pos.y", "pos.z");
		y += ROW;
		fieldRow("dem.field.rotation", y, "rot.yaw", "rot.pitch");
		y += ROW;
		label("dem.field.billboard", y);
		cycle("billboard", panelLeft + labelWidth(), y, panelWidth - labelWidth(), Component.translatable("dem.field.billboard"),
			List.of(Display.BillboardConstraints.values()), Display.BillboardConstraints::getSerializedName,
			v -> Component.translatable("dem.billboard." + v.getSerializedName()));
		y += ROW;
		fieldRow("dem.field.view_shadow", y, "view_range", "shadow_radius", "shadow_strength");
		y += ROW;
		label("dem.field.glow", y);
		int half = (panelWidth - labelWidth() - 4) / 2;
		toggle("Glowing", panelLeft + labelWidth(), y, half, Component.translatable("dem.field.glowing"));
		EditBox glow = addField("glow_color_override", panelLeft + labelWidth() + half + 4, y, half);
		glow.setTooltip(Tooltip.create(Component.translatable("dem.tooltip.glow_color")));
		y += ROW;
		label("dem.field.brightness", y);
		int third = (panelWidth - labelWidth() - 8) / 3;
		toggle("brightness.on", panelLeft + labelWidth(), y, third, Component.translatable("dem.field.override"));
		addField("brightness.block", panelLeft + labelWidth() + third + 4, y, third).setTooltip(Tooltip.create(Component.translatable("dem.tooltip.block_light")));
		addField("brightness.sky", panelLeft + labelWidth() + 2 * (third + 4), y, third).setTooltip(Tooltip.create(Component.translatable("dem.tooltip.sky_light")));
		y += ROW;
		fieldRow("dem.field.durations", y, "teleport_duration", "interpolation_duration");
		y += ROW;
		fieldRow("dem.field.culling", y, "width", "height");
	}

	private void buildTransform(int y) {
		fieldRow("dem.field.translation", y, "tr.x", "tr.y", "tr.z");
		y += ROW;
		fieldRow("dem.field.left_rotation", y, "left.x", "left.y", "left.z");
		y += ROW;
		fieldRow("dem.field.scale", y, "scale.x", "scale.y", "scale.z");
		y += ROW;
		fieldRow("dem.field.right_rotation", y, "right.x", "right.y", "right.z");
		y += ROW + 6;
		int bw = (panelWidth - 8) / 3;
		addRenderableWidget(Button.builder(Component.translatable("dem.button.reset_rotation"), b -> {
			setValues("left", "0", "0", "0");
			setValues("right", "0", "0", "0");
			rebuildWidgets();
		}).bounds(panelLeft, y, bw, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("dem.button.reset_scale"), b -> {
			setValues("scale", "1", "1", "1");
			rebuildWidgets();
		}).bounds(panelLeft + bw + 4, y, bw, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("dem.button.center"), b -> {
			// Centre le modèle sur la position de l'entité
			float sx = parseFloatOr("scale.x", 1), sy = parseFloatOr("scale.y", 1), sz = parseFloatOr("scale.z", 1);
			if (kind == Kind.BLOCK) {
				setValues("tr", num(-sx / 2), num(-sy / 2), num(-sz / 2));
			} else {
				setValues("tr", "0", "0", "0");
			}
			rebuildWidgets();
		}).bounds(panelLeft + 2 * (bw + 4), y, bw, 20).build());
		y += ROW;
		labels.add(new Label(Component.translatable("dem.hint.euler").withStyle(ChatFormatting.GRAY), panelLeft, y + 4));
	}

	private void buildContent(int y) {
		switch (kind) {
			case TEXT -> {
				label("dem.field.text", y);
				MultiLineEditBox box = MultiLineEditBox.builder().setX(panelLeft + labelWidth()).setY(y)
					.build(this.font, panelWidth - labelWidth(), 60, Component.translatable("dem.field.text"));
				box.setCharacterLimit(32000);
				box.setValue(values.getOrDefault("text", ""), true);
				box.setValueListener(v -> values.put("text", v));
				addRenderableWidget(box);
				y += 64;
				labels.add(new Label(Component.translatable("dem.hint.text").withStyle(ChatFormatting.GRAY), panelLeft, y + 2));
				y += 14;
				fieldRow("dem.field.line_width_opacity", y, "line_width", "text_opacity");
				y += ROW;
				fieldRow("dem.field.background", y, "background");
				y += ROW;
				label("dem.field.alignment", y);
				cycle("alignment", panelLeft + labelWidth(), y, panelWidth - labelWidth(), Component.translatable("dem.field.alignment"),
					List.of("center", "left", "right"), s -> s, s -> Component.translatable("dem.align." + s));
				y += ROW;
				label("dem.field.flags", y);
				int third = (panelWidth - labelWidth() - 8) / 3;
				toggle("shadow", panelLeft + labelWidth(), y, third, Component.translatable("dem.field.shadow"));
				toggle("see_through", panelLeft + labelWidth() + third + 4, y, third, Component.translatable("dem.field.see_through"));
				toggle("default_background", panelLeft + labelWidth() + 2 * (third + 4), y, third, Component.translatable("dem.field.default_background"));
			}
			case BLOCK -> {
				fieldRow("dem.field.block_state", y, "block_state");
				y += ROW;
				addRenderableWidget(Button.builder(Component.translatable("dem.button.held_block"), b -> {
					Minecraft mc = Minecraft.getInstance();
					if (mc.player != null && mc.player.getMainHandItem().getItem() instanceof net.minecraft.world.item.BlockItem blockItem) {
						values.put("block_state", BlockStateParser.serialize(blockItem.getBlock().defaultBlockState()));
						rebuildWidgets();
					} else {
						status = Component.translatable("dem.error.no_held_block").withStyle(ChatFormatting.RED);
					}
				}).bounds(panelLeft + labelWidth(), y, panelWidth - labelWidth(), 20).build());
				y += ROW;
				labels.add(new Label(Component.translatable("dem.hint.block").withStyle(ChatFormatting.GRAY), panelLeft, y + 4));
			}
			case ITEM -> {
				fieldRow("dem.field.item", y, "item.id", "item.count");
				y += ROW;
				addRenderableWidget(Button.builder(Component.translatable("dem.button.held_item"), b -> {
					Minecraft mc = Minecraft.getInstance();
					if (mc.player != null && !mc.player.getMainHandItem().isEmpty()) {
						ItemStack stack = mc.player.getMainHandItem();
						Tag tag = ItemStack.CODEC.encodeStart(mc.player.registryAccess().createSerializationContext(NbtOps.INSTANCE), stack).result().orElse(null);
						if (tag instanceof CompoundTag compound) {
							heldItemTag = compound;
							values.put("item.id", stack.typeHolder().getRegisteredName());
							values.put("item.count", Integer.toString(stack.getCount()));
							rebuildWidgets();
						}
					} else {
						status = Component.translatable("dem.error.no_held_item").withStyle(ChatFormatting.RED);
					}
				}).bounds(panelLeft + labelWidth(), y, panelWidth - labelWidth(), 20).build());
				y += ROW;
				label("dem.field.item_display", y);
				cycle("item_display", panelLeft + labelWidth(), y, panelWidth - labelWidth(), Component.translatable("dem.field.item_display"),
					List.of(ItemDisplayContext.values()), ItemDisplayContext::getSerializedName,
					v -> Component.literal(v.getSerializedName()));
			}
			case OTHER -> labels.add(new Label(Component.translatable("dem.hint.no_content"), panelLeft, y + 4));
		}
	}

	private void setValues(String prefix, String x, String y, String z) {
		values.put(prefix + ".x", x);
		values.put(prefix + ".y", y);
		values.put(prefix + ".z", z);
	}

	private float parseFloatOr(String id, float fallback) {
		try {
			return Float.parseFloat(values.getOrDefault(id, "").trim().replace(',', '.'));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		graphics.fill(panelLeft - 6, 4, panelLeft + panelWidth + 6, this.height - 4, 0xC0101010);
		Display display = entity();
		Component title = Component.literal(typeName).withStyle(ChatFormatting.AQUA)
			.append(Component.literal("  " + uuid.toString().substring(0, 8) + "…").withStyle(ChatFormatting.DARK_GRAY));
		if (display == null) {
			title = title.copy().append(Component.translatable("dem.screen.entity_gone").withStyle(ChatFormatting.RED));
		}
		graphics.text(this.font, title, panelLeft, 9, 0xFFFFFFFF);
		for (Label label : labels) {
			graphics.text(this.font, label.text(), label.x(), label.y(), 0xFFE0E0E0);
		}
		graphics.text(this.font, status, panelLeft, this.height - 40, 0xFFFFFFFF);
		super.extractRenderState(graphics, mouseX, mouseY, a);
	}

	// ------------------------------------------------------------------ application

	private static final class ParseException extends Exception {
		ParseException(String field) {
			super(field);
		}
	}

	private String raw(String id) {
		return values.getOrDefault(id, "").trim();
	}

	private double d(String id) throws ParseException {
		try {
			return Double.parseDouble(raw(id).replace(',', '.'));
		} catch (NumberFormatException e) {
			throw new ParseException(id);
		}
	}

	private float f(String id) throws ParseException {
		return (float) d(id);
	}

	private int i(String id) throws ParseException {
		try {
			return Integer.parseInt(raw(id));
		} catch (NumberFormatException e) {
			throw new ParseException(id);
		}
	}

	private boolean b(String id) {
		return Boolean.parseBoolean(raw(id));
	}

	private int color(String id, boolean alpha) throws ParseException {
		String s = raw(id);
		if (s.startsWith("#")) s = s.substring(1);
		if (s.startsWith("0x") || s.startsWith("0X")) s = s.substring(2);
		try {
			long v = Long.parseLong(s, 16);
			if (alpha && s.length() <= 6) {
				v |= 0xFF000000L;
			}
			return (int) v;
		} catch (NumberFormatException e) {
			throw new ParseException(id);
		}
	}

	private boolean dirty(String... ids) {
		for (String id : ids) {
			if (!values.getOrDefault(id, "").equals(initial.getOrDefault(id, ""))) {
				return true;
			}
		}
		return false;
	}

	private boolean dirtyPrefix(String... prefixes) {
		for (String id : values.keySet()) {
			for (String prefix : prefixes) {
				if (id.startsWith(prefix) && dirty(id)) {
					return true;
				}
			}
		}
		return false;
	}

	private void apply(boolean close) {
		Display display = entity();
		if (display == null) {
			status = Component.translatable("dem.screen.entity_gone").withStyle(ChatFormatting.RED);
			return;
		}
		if (!EditCommands.checkPermission()) {
			status = Component.translatable("dem.message.no_permission").withStyle(ChatFormatting.RED);
			return;
		}
		CompoundTag after = new CompoundTag();
		Set<String> removeAfter = new LinkedHashSet<>();
		try {
			if (dirty("pos.x", "pos.y", "pos.z")) {
				after.put("Pos", EditCommands.posList(new net.minecraft.world.phys.Vec3(d("pos.x"), d("pos.y"), d("pos.z"))));
			}
			if (dirty("rot.yaw", "rot.pitch")) {
				after.put("Rotation", EditCommands.rotationList(f("rot.yaw"), f("rot.pitch")));
			}
			if (dirty("billboard")) after.putString("billboard", raw("billboard"));
			if (dirty("view_range")) after.putFloat("view_range", f("view_range"));
			if (dirty("shadow_radius")) after.putFloat("shadow_radius", f("shadow_radius"));
			if (dirty("shadow_strength")) after.putFloat("shadow_strength", f("shadow_strength"));
			if (dirty("glow_color_override")) {
				after.putInt("glow_color_override", raw("glow_color_override").isEmpty() ? -1 : color("glow_color_override", false) & 0xFFFFFF);
			}
			if (dirty("Glowing")) after.putBoolean("Glowing", b("Glowing"));
			if (dirty("brightness.on", "brightness.block", "brightness.sky")) {
				if (b("brightness.on")) {
					CompoundTag brightness = new CompoundTag();
					brightness.putInt("block", Math.clamp(i("brightness.block"), 0, 15));
					brightness.putInt("sky", Math.clamp(i("brightness.sky"), 0, 15));
					after.put("brightness", brightness);
				} else {
					removeAfter.add("brightness");
				}
			}
			if (dirty("teleport_duration")) after.putInt("teleport_duration", Math.clamp(i("teleport_duration"), 0, 59));
			if (dirty("interpolation_duration")) after.putInt("interpolation_duration", Math.max(0, i("interpolation_duration")));
			if (dirty("width")) after.putFloat("width", f("width"));
			if (dirty("height")) after.putFloat("height", f("height"));

			if (dirtyPrefix("tr.", "left.", "scale.", "right.")) {
				Transformation t = new Transformation(
					new Vector3f(f("tr.x"), f("tr.y"), f("tr.z")),
					new Quaternionf().rotationXYZ((float) Math.toRadians(d("left.x")), (float) Math.toRadians(d("left.y")), (float) Math.toRadians(d("left.z"))),
					new Vector3f(f("scale.x"), f("scale.y"), f("scale.z")),
					new Quaternionf().rotationXYZ((float) Math.toRadians(d("right.x")), (float) Math.toRadians(d("right.y")), (float) Math.toRadians(d("right.z"))));
				after.put("transformation", EditCommands.encodeTransformation(t));
			}

			switch (kind) {
				case TEXT -> {
					if (dirty("text")) after.put("text", parseText(values.getOrDefault("text", "")));
					if (dirty("line_width")) after.putInt("line_width", Math.max(1, i("line_width")));
					if (dirty("background")) after.putInt("background", color("background", true));
					if (dirty("text_opacity")) after.putByte("text_opacity", (byte) Math.clamp(i("text_opacity"), 0, 255));
					if (dirty("alignment")) after.putString("alignment", raw("alignment"));
					if (dirty("shadow")) after.putBoolean("shadow", b("shadow"));
					if (dirty("see_through")) after.putBoolean("see_through", b("see_through"));
					if (dirty("default_background")) after.putBoolean("default_background", b("default_background"));
				}
				case BLOCK -> {
					if (dirty("block_state")) {
						try {
							BlockState state = BlockStateParser.parseForBlock(display.level().registryAccess().lookupOrThrow(Registries.BLOCK), raw("block_state"), false).blockState();
							after.put("block_state", NbtUtils.writeBlockState(state));
						} catch (Exception e) {
							throw new ParseException("block_state");
						}
					}
				}
				case ITEM -> {
					if (dirty("item.id", "item.count") || heldItemTag != null) {
						String id = raw("item.id");
						if (!id.contains(":")) id = "minecraft:" + id;
						CompoundTag base = heldItemTag != null ? heldItemTag.copy() : original.getCompound("item").map(CompoundTag::copy).orElseGet(CompoundTag::new);
						if (!id.equals(base.getStringOr("id", ""))) {
							base = new CompoundTag();
						}
						base.putString("id", id);
						base.putInt("count", Math.max(1, i("item.count")));
						after.put("item", base);
					}
					if (dirty("item_display")) after.putString("item_display", raw("item_display"));
				}
				default -> {}
			}
		} catch (ParseException e) {
			status = Component.translatable("dem.error.invalid_field", e.getMessage()).withStyle(ChatFormatting.RED);
			return;
		}

		if (after.isEmpty() && removeAfter.isEmpty()) {
			status = Component.translatable("dem.message.no_change").withStyle(ChatFormatting.GRAY);
			if (close) onClose();
			return;
		}

		CompoundTag before = new CompoundTag();
		List<String> removeBefore = new ArrayList<>();
		for (String key : after.keySet()) {
			Tag old = original.get(key);
			if (old != null) {
				before.put(key, old.copy());
			} else {
				removeBefore.add(key);
			}
		}
		for (String key : removeAfter) {
			Tag old = original.get(key);
			if (old != null) {
				before.put(key, old.copy());
			}
		}

		EditAction.Merge action = new EditAction.Merge(uuid, before, after, removeBefore, List.copyOf(removeAfter), Component.translatable("dem.action.properties"));
		action.redo();
		EditorController.get().history().push(action);

		// Le nouvel état devient la référence (les « dirty » repartent de zéro)
		initial.putAll(values);
		original.merge(after);
		removeAfter.forEach(original::remove);
		heldItemTag = null;
		status = Component.translatable("dem.message.applied").withStyle(ChatFormatting.GREEN);
		if (close) {
			onClose();
		}
	}

	private static Tag parseText(String input) throws ParseException {
		String trimmed = input.trim();
		if (trimmed.startsWith("{") || trimmed.startsWith("[") || (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length() > 1)) {
			try {
				return TagParser.create(NbtOps.INSTANCE).parseFully(trimmed);
			} catch (Exception e) {
				throw new ParseException("text");
			}
		}
		return StringTag.valueOf(LEGACY_CODE.matcher(input).replaceAll("§$1"));
	}
}
