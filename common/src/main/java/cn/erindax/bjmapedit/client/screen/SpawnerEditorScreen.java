package cn.erindax.bjmapedit.client.screen;

import cn.erindax.bjmapedit.client.EditorAccess;
import cn.erindax.bjmapedit.client.widget.GiveCommands;
import cn.erindax.bjmapedit.client.widget.SafeIds;
import cn.erindax.bjmapedit.client.widget.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SpawnerEditorScreen extends Screen {
	private static final String K = "screen.bj_mapedit.";
	private static final int PAD = 8;
	private static final int LINE = 22;
	private static final int BOX_H = 16;
	private static final int FOOTER_H = 30;
	private static final int NUM_W = 52;
	private static final int OK = 0xFF7EE787;
	private static final int ERR = 0xFFFF7B72;
	private static final String[] NUM_KEYS = {"MinSpawnDelay", "MaxSpawnDelay", "SpawnCount", "MaxNearbyEntities", "RequiredPlayerRange", "SpawnRange", "Delay"};
	private static final int[] NUM_DEF = {200, 800, 4, 6, 16, 4, 20};
	private static final String[] NUM_LABELS = {"spawner_min_delay", "spawner_max_delay", "spawner_count", "spawner_nearby", "spawner_range", "spawner_spawn_range", "spawner_delay"};
	private static final String LIGHT_RULES = "custom_spawn_rules:{block_light_limit:{min_inclusive:0,max_inclusive:15},sky_light_limit:{min_inclusive:0,max_inclusive:15}}";

	private record Target(BlockPos pos, boolean replace) {}

	private static String savedEntity = "";
	private static String savedNbt = "";
	private static final String[] savedNums = {"", "", "", "", "", "", ""};
	private static boolean savedIgnoreLight;
	private static boolean importOnReturn;

	private EditBox entityBox;
	private EditBox nbtBox;
	private final EditBox[] numBoxes = new EditBox[NUM_KEYS.length];
	private Button lightBtn;
	private Component status = Component.empty();
	private int statusColor;
	private long statusAt;
	private int leftPos;
	private int topPos;
	private int panelW;
	private int panelH;
	private int labelW;
	private int numLabelW;
	private int colW;
	private int rowY;

	public SpawnerEditorScreen() {
		super(Component.translatable(K + "spawner_title"));
	}

	@Override
	protected void init() {
		panelW = Mth.clamp(this.width - 16, 320, 440);
		panelH = UiTheme.HEADER_H + 8 + 8 * LINE + FOOTER_H;
		leftPos = (this.width - panelW) / 2;
		topPos = Math.max(4, (this.height - panelH) / 2);
		labelW = Math.max(font.width(I18n.get(K + "spawner_entity")), font.width(I18n.get(K + "spawner_nbt")));
		numLabelW = 0;
		for (String key : NUM_LABELS) numLabelW = Math.max(numLabelW, font.width(I18n.get(K + key)));
		colW = (panelW - 2 * PAD) / 2;
		rowY = topPos + UiTheme.HEADER_H + 8;
		int inputX = leftPos + PAD + labelW + 8;
		int inputW = leftPos + panelW - PAD - inputX;

		entityBox = box(inputX, rowY, Math.max(80, inputW / 2), 256, I18n.get(K + "spawner_entity_hint"));
		entityBox.setResponder(s -> savedEntity = s);
		entityBox.setValue(savedEntity);
		nbtBox = box(inputX, rowY + LINE, inputW, 32767, I18n.get(K + "spawner_nbt_hint"));
		nbtBox.setResponder(s -> savedNbt = s);
		nbtBox.setValue(savedNbt);

		int half = (inputW - 4) / 2;
		this.addRenderableWidget(Button.builder(Component.translatable(K + "spawner_import"), b -> importFromEditor(true))
			.bounds(inputX, rowY + 2 * LINE - 2, half, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable(K + "spawner_edit"), b -> editEntity())
			.bounds(inputX + half + 4, rowY + 2 * LINE - 2, inputW - half - 4, 20).build());

		for (int i = 0; i < NUM_KEYS.length; i++) {
			int idx = i;
			EditBox nb = box(numLabelX(i % 2) + numLabelW + 6, rowY + (3 + i / 2) * LINE, NUM_W, 6, I18n.get(K + "spawner_default", NUM_DEF[i]));
			nb.setResponder(s -> savedNums[idx] = s);
			nb.setValue(savedNums[i]);
			numBoxes[i] = nb;
		}
		lightBtn = this.addRenderableWidget(Button.builder(lightLabel(), b -> {
			savedIgnoreLight = !savedIgnoreLight;
			b.setMessage(lightLabel());
		}).bounds(numLabelX(1), rowY + 6 * LINE - 2, colW - 4, 20).build());

		int footerY = topPos + panelH - FOOTER_H + (FOOTER_H - 20) / 2;
		int btnW = (panelW - 2 * PAD - 12) / 3;
		this.addRenderableWidget(Button.builder(Component.translatable(K + "spawner_copy"), b -> copyCommand())
			.bounds(leftPos + PAD, footerY, btnW, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable(K + "spawner_give"), b -> give())
			.bounds(leftPos + PAD + btnW + 6, footerY, btnW, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable(K + "spawner_place"), b -> place())
			.bounds(leftPos + panelW - PAD - btnW, footerY, btnW, 20).build());

		if (importOnReturn) {
			importOnReturn = false;
			importFromEditor(false);
		}
	}

	private EditBox box(int x, int y, int w, int max, String hint) {
		EditBox b = new EditBox(font, x, y, w, BOX_H, Component.empty());
		b.setMaxLength(max);
		b.setHint(Component.literal(hint).withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
		return this.addRenderableWidget(b);
	}

	private int numLabelX(int col) {
		return leftPos + PAD + col * colW;
	}

	private Component lightLabel() {
		return Component.translatable(K + (savedIgnoreLight ? "spawner_light_on" : "spawner_light_off"));
	}

	private static boolean intOk(String s) {
		try {
			int v = Integer.parseInt(s.trim());
			return v >= 0 && v <= 32767;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	private void setStatus(Component text, int color) {
		status = text;
		statusColor = color;
		statusAt = System.currentTimeMillis();
	}

	private void importFromEditor(boolean manual) {
		String type = EntityEditorScreen.lastEntityType();
		if (type == null || type.isEmpty()) {
			if (manual) setStatus(Component.translatable(K + "spawner_no_entity"), ERR);
			return;
		}
		String nbt = EntityEditorScreen.lastEntityNbt();
		entityBox.setValue(type);
		nbtBox.setValue(nbt == null || nbt.equals("{}") ? "" : nbt);
		nbtBox.setCursorPosition(0);
		nbtBox.setHighlightPos(0);
		setStatus(Component.translatable(K + "spawner_imported", entityName(type)), OK);
	}

	private void editEntity() {
		importOnReturn = true;
		Minecraft.getInstance().gui.setScreen(new EntityEditorScreen(this));
	}

	private static String entityName(String id) {
		var rl = SafeIds.tryParse(id);
		EntityType<?> type = rl == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElse(null);
		return type == null ? id : type.getDescription().getString();
	}

	private String resolveEntity() {
		String in = entityBox.getValue().trim();
		if (in.isEmpty()) return null;
		var rl = SafeIds.tryParse(in.indexOf(':') < 0 ? "minecraft:" + in.toLowerCase(Locale.ROOT) : in);
		if (rl != null && BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) return rl.toString();
		for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
			if (type.getDescription().getString().equals(in)) return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
		}
		return null;
	}

	private Target target() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return null;
		HitResult hit = mc.player.pick(64.0, 1.0F, false);
		if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) return null;
		BlockPos pos = block.getBlockPos();
		if (mc.level.getBlockState(pos).is(Blocks.SPAWNER)) return new Target(pos, true);
		return new Target(pos.relative(block.getDirection()), false);
	}

	private static String at(BlockPos pos) {
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}

	private String spawnerNbt() {
		String type = resolveEntity();
		if (type == null) {
			setStatus(Component.translatable(K + "spawner_bad_entity"), ERR);
			return null;
		}
		String nbt = nbtBox.getValue().trim();
		String inner = "";
		if (!nbt.isEmpty()) {
			if (!nbt.startsWith("{") || !nbt.endsWith("}")) {
				setStatus(Component.translatable(K + "spawner_bad_nbt"), ERR);
				return null;
			}
			inner = nbt.substring(1, nbt.length() - 1).trim();
		}
		StringBuilder sb = new StringBuilder("{SpawnData:{entity:{id:\"").append(type).append('"');
		if (!inner.isEmpty()) sb.append(',').append(inner);
		sb.append('}');
		if (savedIgnoreLight) sb.append(',').append(LIGHT_RULES);
		sb.append('}');
		for (int i = 0; i < NUM_KEYS.length; i++) {
			String v = numBoxes[i].getValue().trim();
			if (v.isEmpty()) continue;
			if (!intOk(v)) {
				setStatus(Component.translatable(K + "spawner_bad_number", I18n.get(K + NUM_LABELS[i])), ERR);
				return null;
			}
			sb.append(',').append(NUM_KEYS[i]).append(':').append(Integer.parseInt(v)).append('s');
		}
		return sb.append('}').toString();
	}

	private static String giveItem(String nbt) {
		return "minecraft:spawner[block_entity_data={id:\"minecraft:mob_spawner\"," + nbt.substring(1) + "]";
	}

	private void place() {
		Target t = target();
		if (t == null) {
			setStatus(Component.translatable(K + "spawner_target_none"), ERR);
			return;
		}
		String nbt = spawnerNbt();
		if (nbt == null) return;
		List<String> cmds = new ArrayList<>();
		if (t.replace()) cmds.add("setblock " + at(t.pos()) + " minecraft:air");
		cmds.add("setblock " + at(t.pos()) + " minecraft:spawner" + nbt);
		if (EditorAccess.sendCommands(cmds)) {
			setStatus(Component.translatable(K + (t.replace() ? "spawner_replaced" : "spawner_placed"), at(t.pos())), OK);
		}
	}

	private void give() {
		String nbt = spawnerNbt();
		if (nbt == null) return;
		if (EditorAccess.sendCommands(List.of("give @s " + giveItem(nbt)))) {
			setStatus(Component.translatable(K + "spawner_given"), OK);
		}
	}

	private void copyCommand() {
		String nbt = spawnerNbt();
		if (nbt == null) return;
		Target t = target();
		GiveCommands.copy(t == null ? "/give @p " + giveItem(nbt) : "/setblock " + at(t.pos()) + " minecraft:spawner" + nbt);
	}

	private String targetText() {
		Target t = target();
		if (t == null) return I18n.get(K + "spawner_target_none");
		return I18n.get(K + (t.replace() ? "spawner_target_replace" : "spawner_target_place"), at(t.pos()));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		UiTheme.drawPanel(g, leftPos, topPos, panelW, panelH);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		UiTheme.drawHeader(g, font, this.title, leftPos, topPos, panelW);
		UiTheme.label(g, font, I18n.get(K + "spawner_entity"), leftPos + PAD, rowY + 4);
		UiTheme.label(g, font, I18n.get(K + "spawner_nbt"), leftPos + PAD, rowY + LINE + 4);
		int nameX = entityBox.getX() + entityBox.getWidth() + 6;
		String type = resolveEntity();
		String name = type != null ? entityName(type) : entityBox.getValue().isBlank() ? "" : I18n.get(K + "spawner_bad_entity");
		UiTheme.clipLabel(g, font, name, nameX, rowY + 4, leftPos + panelW - PAD - nameX, type != null ? UiTheme.cMuted() : ERR);
		for (int i = 0; i < NUM_KEYS.length; i++) {
			String v = numBoxes[i].getValue().trim();
			int lx = numLabelX(i % 2);
			int ly = rowY + (3 + i / 2) * LINE + 4;
			if (v.isEmpty() || intOk(v)) UiTheme.label(g, font, I18n.get(K + NUM_LABELS[i]), lx, ly);
			else UiTheme.clipLabel(g, font, I18n.get(K + NUM_LABELS[i]), lx, ly, numLabelW + 4, ERR);
		}
		String text = System.currentTimeMillis() - statusAt < 6000L ? status.getString() : "";
		int color = statusColor;
		if (text.isEmpty()) {
			text = targetText();
			color = UiTheme.cMuted();
		}
		UiTheme.clipLabel(g, font, text, leftPos + PAD, rowY + 7 * LINE + 4, panelW - 2 * PAD, color);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
