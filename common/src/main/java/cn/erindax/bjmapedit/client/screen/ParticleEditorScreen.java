package cn.erindax.bjmapedit.client.screen;

import cn.erindax.bjmapedit.client.DatapackNet;
import cn.erindax.bjmapedit.client.EditorAccess;
import cn.erindax.bjmapedit.client.widget.CommandSuggestionHost;
import cn.erindax.bjmapedit.client.widget.DisplayPack;
import cn.erindax.bjmapedit.client.widget.GiveCommands;
import cn.erindax.bjmapedit.client.widget.ParticleData;
import cn.erindax.bjmapedit.client.widget.ParticlePack;
import cn.erindax.bjmapedit.client.widget.ParticleShapes;
import cn.erindax.bjmapedit.client.widget.SnbtHighlight;
import cn.erindax.bjmapedit.client.widget.SuggestionPopup;
import cn.erindax.bjmapedit.client.widget.UiTheme;
import cn.erindax.bjmapedit.networking.DatapackOps;
import cn.erindax.bjmapedit.networking.payload.DatapackOpPayload;
import cn.erindax.bjmapedit.networking.payload.DatapackOpResultPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.lang.ref.WeakReference;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

public class ParticleEditorScreen extends Screen implements CommandSuggestionHost {
	private static final String K = "screen.bj_mapedit.";
	private static final int PAD = 8;
	private static final int ROW_H = 12;
	private static final int FIELD_H = 16;
	private static final int FOOTER_H = 26;
	private static final int LIST_W = 96;
	private static final int TAB_LAYER_W = 16;
	private static final int OK = 0xFF7EE787;
	private static final int ERR = 0xFFFF7B72;
	private static final int HINT = 0x6E7681;
	private static final int GENERAL = -1;
	private static final String[] PRESET_HEX = {
		"#FF4040", "#FF9030", "#FFD040", "#60FF60", "#40D8FF", "#4080FF", "#B050FF", "#FF60C0", "#FFFFFF", "#808080", "#202020"
	};
	private static final Map<String, String> PARTICLE_KEYS = Map.ofEntries(
		Map.entry("end_rod", "prop_pt_end_rod"),
		Map.entry("soul_fire_flame", "prop_pt_soul_fire"),
		Map.entry("flame", "prop_pt_flame"),
		Map.entry("squid_ink", "prop_pt_squid_ink"),
		Map.entry("electric_spark", "prop_pt_spark"),
		Map.entry("sonic_boom", "prop_pt_sonic"),
		Map.entry("dragon_breath", "prop_pt_dragon"),
		Map.entry("portal", "prop_pt_portal"),
		Map.entry("reverse_portal", "prop_pt_rev_portal"),
		Map.entry("cherry_leaves", "prop_pt_cherry"),
		Map.entry("totem_of_undying", "prop_pt_totem"),
		Map.entry("heart", "prop_pt_heart"),
		Map.entry("enchant", "prop_pt_enchant"),
		Map.entry("witch", "prop_pt_witch"),
		Map.entry("sculk_soul", "prop_pt_sculk_soul"),
		Map.entry("sweep_attack", "prop_pt_sweep"),
		Map.entry("crit", "prop_pt_crit"),
		Map.entry("enchanted_hit", "prop_pt_magic_crit"),
		Map.entry("cloud", "prop_pt_cloud"),
		Map.entry("snowflake", "prop_pt_snow"),
		Map.entry("glow", "prop_pt_glow"),
		Map.entry("firework", "prop_pt_firework"),
		Map.entry("lava", "prop_pt_lava"),
		Map.entry("happy_villager", "prop_pt_emerald"),
		Map.entry("dust", "part_pt_dust"),
		Map.entry("dust_color_transition", "part_pt_dust_fade"),
		Map.entry("entity_effect", "part_pt_effect"),
		Map.entry("smoke", "part_pt_smoke"),
		Map.entry("large_smoke", "part_pt_large_smoke"),
		Map.entry("explosion", "part_pt_explosion"),
		Map.entry("explosion_emitter", "part_pt_explosion_big"),
		Map.entry("flash", "part_pt_flash"),
		Map.entry("campfire_cosy_smoke", "part_pt_campfire"),
		Map.entry("soul", "part_pt_soul"),
		Map.entry("block", "part_pt_block"),
		Map.entry("item", "part_pt_item"),
		Map.entry("falling_dust", "part_pt_falling_dust"),
		Map.entry("note", "part_pt_note"),
		Map.entry("angry_villager", "part_pt_angry"),
		Map.entry("bubble", "part_pt_bubble"),
		Map.entry("dripping_water", "part_pt_drip_water"),
		Map.entry("falling_lava", "part_pt_drip_lava"),
		Map.entry("small_flame", "part_pt_small_flame"),
		Map.entry("poof", "part_pt_poof"),
		Map.entry("white_ash", "part_pt_white_ash"),
		Map.entry("trial_spawner_detection", "part_pt_trial")
	);
	private static final Map<String, Integer> PARTICLE_COLORS = Map.ofEntries(
		Map.entry("flame", 0xFFFF9030),
		Map.entry("small_flame", 0xFFFF9030),
		Map.entry("lava", 0xFFFF6020),
		Map.entry("falling_lava", 0xFFFF6020),
		Map.entry("soul_fire_flame", 0xFF40D8FF),
		Map.entry("soul", 0xFF60C8D8),
		Map.entry("sculk_soul", 0xFF40D8FF),
		Map.entry("end_rod", 0xFFFFFFE8),
		Map.entry("firework", 0xFFFFFFE8),
		Map.entry("electric_spark", 0xFFFFFFB0),
		Map.entry("glow", 0xFF80FFD0),
		Map.entry("flash", 0xFFFFFFFF),
		Map.entry("portal", 0xFFB050FF),
		Map.entry("reverse_portal", 0xFFB050FF),
		Map.entry("dragon_breath", 0xFFD060FF),
		Map.entry("witch", 0xFFA040D0),
		Map.entry("enchant", 0xFFC0A0FF),
		Map.entry("happy_villager", 0xFF60FF60),
		Map.entry("note", 0xFF60FF60),
		Map.entry("heart", 0xFFFF5070),
		Map.entry("angry_villager", 0xFF404040),
		Map.entry("crit", 0xFFFFE080),
		Map.entry("enchanted_hit", 0xFF80C0FF),
		Map.entry("totem_of_undying", 0xFFFFE040),
		Map.entry("cherry_leaves", 0xFFFFA0C8),
		Map.entry("smoke", 0xFF808080),
		Map.entry("large_smoke", 0xFF707070),
		Map.entry("campfire_cosy_smoke", 0xFF909090),
		Map.entry("squid_ink", 0xFF202020),
		Map.entry("cloud", 0xFFE8E8E8),
		Map.entry("poof", 0xFFE8E8E8),
		Map.entry("snowflake", 0xFFE8F4FF),
		Map.entry("white_ash", 0xFFE0E0E0),
		Map.entry("explosion", 0xFFE0E0E0),
		Map.entry("bubble", 0xFF60A0FF),
		Map.entry("dripping_water", 0xFF4080FF),
		Map.entry("sweep_attack", 0xFFF0F0F0),
		Map.entry("sonic_boom", 0xFF40D0E0)
	);

	private record ParticleEntry(String id, String path, String name, String nameLower) {
		String label() {
			return name.isEmpty() ? id : name + "  " + id;
		}
	}

	private record Dot(double depth, int x, int y, int size, int color) {}

	private static final class PvLayer {
		int color;
		boolean velocity;
		double speed;
		double sx;
		double sy;
		double sz;
		double drift;
		int copies;
		int life;
		double ox;
		double oy;
		double oz;
		final List<int[]> emits = new ArrayList<>();
		final List<List<ParticleShapes.Pt>> frames = new ArrayList<>();
	}

	private static ParticleData draft;
	private static String generatedJson;
	private static WeakReference<Object> draftOwner = new WeakReference<>(null);
	private static int tokenSeq;

	private ParticleData model;
	private List<String> made = new ArrayList<>();
	private final Set<String> knownFiles = new TreeSet<>();
	private boolean listed;
	private boolean opened;
	private boolean syncing;
	private boolean busy;
	private int busyTicks;
	private String token = "";
	private String failKey;
	private Runnable afterReload;
	private String pendingJson;
	private String pendingId;
	private String loadingPath;
	private String loadingId;
	private String deletingId;
	private String confirmDelete;
	private boolean confirmLayerDelete;
	private Component status = Component.empty();
	private int statusColor = OK;
	private int madeScroll;
	private int tab = 0;

	private int panelW;
	private int panelH;
	private int leftPos;
	private int topPos;
	private int bodyY;
	private int bodyH;
	private int step;
	private int listX;
	private int formX;
	private int formW;
	private int pvX;
	private int pvW;
	private int footerY;
	private int madeTop;
	private int madeRows;
	private int genX;
	private int genW;
	private int fieldX;
	private int anchorX;
	private int anchorW;
	private int shapeX;
	private int shapeW;
	private int animX;
	private int animW;
	private int faceX;
	private int faceW;
	private int swatchX;
	private int swatch2X;
	private int addTabX;
	private int generalTabW;

	private Button newBtn;
	private Button tplBtn;
	private Button followBtn;
	private Button loopBtn;
	private Button forceBtn;
	private Button editTextBtn;
	private Button dupLayerBtn;
	private Button delLayerBtn;
	private Button copyBtn;
	private Button playBtn;
	private Button stopBtn;

	private EditBox idField;
	private EditBox fxField;
	private EditBox fyField;
	private EditBox fzField;
	private EditBox startField;
	private EditBox endField;
	private CommandSuggestions startSuggestions;
	private CommandSuggestions endSuggestions;
	private EditBox particleField;
	private EditBox colorField;
	private EditBox color2Field;
	private EditBox sizeField;
	private EditBox blockField;
	private EditBox itemField;
	private EditBox optsField;
	private final EditBox[] paramFields = new EditBox[4];
	private EditBox spinField;
	private EditBox oxField;
	private EditBox oyField;
	private EditBox ozField;
	private EditBox sxField;
	private EditBox syField;
	private EditBox szField;
	private EditBox countField;
	private EditBox speedField;
	private EditBox delayField;
	private EditBox durField;
	private EditBox ivField;

	private List<ParticleEntry> allParticles;
	private String particleLang;
	private List<ParticleEntry> particleHits = List.of();
	private int particleIdx;
	private int particleScroll;
	private boolean particlePop;
	private boolean tplOpen;
	private int tplScroll;

	private String pvKey;
	private final List<PvLayer> pvLayers = new ArrayList<>();
	private int pvCycle = 1;
	private boolean pvLoop;
	private double pvExtent = 2;
	private float camYaw = 0.6F;
	private float camPitch = 0.45F;
	private float camZoom = -1;
	private boolean pvPaused;
	private long pvStart = System.currentTimeMillis();
	private int pvPausedTick;
	private boolean pvDragging;
	private double pvLastX;
	private double pvLastY;

	public ParticleEditorScreen() {
		super(Component.translatable(K + "part_title"));
		Object owner = Minecraft.getInstance().getConnection();
		if (draft == null || draftOwner.get() != owner) {
			draft = new ParticleData();
			draftOwner = new WeakReference<>(owner);
			generatedJson = null;
		}
		model = draft;
	}

	@Override
	protected void init() {
		layout();
		tab = Mth.clamp(tab, GENERAL, model.layers.size() - 1);
		newBtn = button("part_new", this::newModel, FIELD_H);
		tplBtn = button("part_template", () -> {
			tplOpen = !tplOpen;
			particlePop = false;
		}, FIELD_H);

		idField = field(24, "aj_id_hint");
		idField.setFilter(s -> s.matches("[a-z0-9_]{0,24}"));
		idField.setResponder(s -> {
			if (!syncing) model.id = s;
		});
		followBtn = button("part_follow_off", () -> {
			model.follow = !model.follow;
			syncAll();
		}, FIELD_H);
		loopBtn = button("part_loop_off", () -> {
			model.loop = !model.loop;
			syncAll();
		}, FIELD_H);
		fxField = numField(s -> model.fx = s);
		fyField = numField(s -> model.fy = s);
		fzField = numField(s -> model.fz = s);
		fxField.setMaxLength(12);
		fyField.setMaxLength(12);
		fzField.setMaxLength(12);
		fxField.setFilter(s -> s.matches("-?[0-9.]{0,11}"));
		fyField.setFilter(s -> s.matches("-?[0-9.]{0,11}"));
		fzField.setFilter(s -> s.matches("-?[0-9.]{0,11}"));
		startField = field(1024, "part_cmd_hint");
		startSuggestions = suggestions(startField);
		startField.setResponder(s -> {
			if (!syncing) model.startCmd = s;
			refreshCmdSuggestions();
		});
		endField = field(1024, "part_cmd_hint");
		endSuggestions = suggestions(endField);
		endField.setResponder(s -> {
			if (!syncing) model.endCmd = s;
			refreshCmdSuggestions();
		});

		particleField = field(96, "part_particle_hint");
		particleField.setResponder(s -> {
			if (syncing) return;
			layer().particle = resolveParticleInput(s.trim());
			updateParticleHits();
			updateVisibility();
		});
		colorField = layerField(7, ParticleData.HEX_PAT, (l, s) -> l.color = s);
		color2Field = layerField(7, ParticleData.HEX_PAT, (l, s) -> l.color2 = s);
		sizeField = layerField(8, ParticleData.NUM_PAT, (l, s) -> l.size = s);
		blockField = layerField(160, null, (l, s) -> l.block = s.trim());
		blockField.setHint(Component.translatable(K + "disp_block_hint").withStyle(Style.EMPTY.withColor(HINT)));
		itemField = layerField(96, null, (l, s) -> l.item = s.trim());
		itemField.setHint(Component.translatable(K + "prop_item_hint").withStyle(Style.EMPTY.withColor(HINT)));
		optsField = layerField(512, null, (l, s) -> l.opts = s);
		SnbtHighlight.attach(optsField);
		optsField.setHint(Component.translatable(K + "part_opts_hint").withStyle(Style.EMPTY.withColor(HINT)));
		for (int i = 0; i < paramFields.length; i++) {
			int idx = i;
			paramFields[i] = layerField(8, ParticleData.NUM_PAT, (l, s) -> l.params[idx] = s);
		}
		spinField = layerField(8, ParticleData.NUM_PAT, (l, s) -> l.spin = s);
		editTextBtn = button("part_edit_points", this::openTextEditor, FIELD_H);
		oxField = layerField(8, ParticleData.NUM_PAT, (l, s) -> l.ox = s);
		oyField = layerField(8, ParticleData.NUM_PAT, (l, s) -> l.oy = s);
		ozField = layerField(8, ParticleData.NUM_PAT, (l, s) -> l.oz = s);
		sxField = layerField(8, ParticleData.NUM_PAT, (l, s) -> l.sx = s);
		syField = layerField(8, ParticleData.NUM_PAT, (l, s) -> l.sy = s);
		szField = layerField(8, ParticleData.NUM_PAT, (l, s) -> l.sz = s);
		countField = layerField(4, "\\d{0,4}", (l, s) -> l.count = s);
		speedField = layerField(8, ParticleData.NUM_PAT, (l, s) -> l.speed = s);
		forceBtn = button("part_force_on", () -> {
			layer().force = !layer().force;
			syncAll();
		}, FIELD_H);
		delayField = layerField(5, ParticleData.DIGITS_5, (l, s) -> l.delay = s);
		durField = layerField(5, ParticleData.DIGITS_5, (l, s) -> l.duration = s);
		ivField = layerField(5, ParticleData.DIGITS_5, (l, s) -> l.interval = s);
		dupLayerBtn = button("part_dup_layer", this::duplicateLayer, FIELD_H);
		delLayerBtn = button("part_del_layer", this::deleteLayer, FIELD_H);

		copyBtn = button("part_copy_call", this::copyCall, 20);
		playBtn = button("part_play", this::playNow, 20);
		stopBtn = button("part_stop", this::stopNow, 20);

		placeWidgets();
		syncAll();
		if (!opened) {
			opened = true;
			requestList();
		}
	}

	private EditBox field(int maxLength, String hintKey) {
		EditBox box = new EditBox(font, 0, 0, 40, FIELD_H, Component.empty());
		box.setMaxLength(maxLength);
		if (hintKey != null) box.setHint(Component.translatable(K + hintKey).withStyle(Style.EMPTY.withColor(HINT)));
		return this.addRenderableWidget(box);
	}

	private EditBox numField(Consumer<String> onChange) {
		EditBox box = field(8, null);
		box.setFilter(s -> s.matches(ParticleData.NUM_PAT));
		box.setResponder(s -> {
			if (!syncing) onChange.accept(s);
		});
		return box;
	}

	private interface LayerSetter {
		void set(ParticleData.Layer l, String value);
	}

	private EditBox layerField(int maxLength, String pattern, LayerSetter setter) {
		EditBox box = field(maxLength, null);
		if (pattern != null) box.setFilter(s -> s.matches(pattern));
		box.setResponder(s -> {
			if (syncing || tab < 0) return;
			setter.set(layer(), s);
			confirmLayerDelete = false;
		});
		return box;
	}

	private CommandSuggestions suggestions(EditBox box) {
		CommandSuggestions cs = new CommandSuggestions(this.minecraft, this, box, font, true, false, 1, 6, false, 0xD0000000);
		cs.setAllowSuggestions(false);
		cs.setAllowHiding(false);
		return cs;
	}

	private Button button(String key, Runnable action, int height) {
		return this.addRenderableWidget(Button.builder(Component.translatable(K + key), b -> action.run()).bounds(0, 0, 40, height).build());
	}

	private ParticleData.Layer layer() {
		int idx = Mth.clamp(tab, 0, model.layers.size() - 1);
		return model.layers.get(idx);
	}

	private void layout() {
		panelW = Mth.clamp(this.width - 16, 440, 640);
		panelH = Mth.clamp(this.height - 8, 250, 330);
		leftPos = (this.width - panelW) / 2;
		topPos = Math.max(4, (this.height - panelH) / 2);
		bodyY = topPos + UiTheme.HEADER_H + 6;
		bodyH = panelH - UiTheme.HEADER_H - FOOTER_H - 10;
		step = bodyH < 210 ? 18 : 20;
		listX = leftPos + PAD;
		formX = listX + LIST_W + 8;
		int inner = panelW - PAD * 2 - LIST_W - 16;
		formW = Mth.clamp((int) (inner * 0.58), 230, 290);
		pvX = formX + formW + 8;
		pvW = leftPos + panelW - PAD - pvX;
		footerY = topPos + panelH - FOOTER_H + 3;
		madeTop = bodyY + step + 12;
		madeRows = Math.max(3, (bodyY + bodyH - madeTop) / ROW_H);
	}

	private void put(AbstractWidget widget, int x, int y, int w) {
		widget.setPosition(x, y);
		widget.setWidth(Math.max(8, w));
	}

	private int widest(String... keys) {
		int w = 0;
		for (String key : keys) w = Math.max(w, font.width(I18n.get(K + key)));
		return w;
	}

	private int rowY(int row) {
		return bodyY + step * (row + 1);
	}

	private void placeTriple(EditBox a, EditBox b, EditBox c, int x0, int x1, int y) {
		int gap = (x1 - x0) / 3;
		put(a, x0 + 9, y, gap - 12);
		put(b, x0 + gap + 9, y, gap - 12);
		put(c, x0 + 2 * gap + 9, y, x1 - (x0 + 2 * gap + 9));
	}

	private void placeWidgets() {
		int half = (LIST_W - 4) / 2;
		put(newBtn, listX, bodyY, half);
		put(tplBtn, listX + half + 4, bodyY, LIST_W - half - 4);

		int x1 = formX + formW;
		int lw = widest("part_l_id", "part_l_anchor", "part_l_fixed", "part_l_start", "part_l_end", "part_l_particle", "part_l_color", "part_l_block", "part_l_item", "part_l_opts", "part_l_shape", "part_l_offset", "part_l_spread", "part_l_count");
		fieldX = formX + lw + 6;
		generalTabW = widest("part_tab_general") + 12;
		addTabX = formX + generalTabW + 3 + model.layers.size() * (TAB_LAYER_W + 2);

		put(idField, fieldX, rowY(0), x1 - fieldX);
		anchorW = widest("part_anchor_0", "part_anchor_1", "part_anchor_2") + 14;
		anchorX = fieldX;
		int followW = widest("part_follow_on", "part_follow_off") + 12;
		put(followBtn, x1 - followW, rowY(1), followW);
		placeTriple(fxField, fyField, fzField, fieldX, x1, rowY(2));
		int loopW = widest("part_loop_on", "part_loop_off") + 12;
		put(loopBtn, fieldX, rowY(3), loopW);
		put(startField, fieldX, rowY(4), x1 - fieldX);
		put(endField, fieldX, rowY(5), x1 - fieldX);

		put(particleField, fieldX, rowY(0), x1 - fieldX);
		int sizeLw = widest("part_l_size");
		put(sizeField, x1 - 30, rowY(1), 30);
		int sizeLabelX = sizeField.getX() - sizeLw - 4;
		swatchX = fieldX;
		ParticleData.Layer l = tab >= 0 && tab < model.layers.size() ? layer() : null;
		int kind = l == null ? ParticlePack.KIND_NONE : ParticlePack.kind(l.particle);
		if (kind == ParticlePack.KIND_TRANSITION) {
			int seg = (sizeLabelX - 6 - fieldX) / 2;
			put(colorField, swatchX + 17, rowY(1), seg - 21);
			swatch2X = fieldX + seg + 4;
			put(color2Field, swatch2X + 17, rowY(1), sizeLabelX - 6 - (swatch2X + 17));
		} else if (kind == ParticlePack.KIND_DUST) {
			put(colorField, swatchX + 17, rowY(1), sizeLabelX - 6 - (swatchX + 17));
		} else {
			put(colorField, swatchX + 17, rowY(1), x1 - (swatchX + 17));
		}
		put(blockField, fieldX, rowY(1), x1 - fieldX);
		put(itemField, fieldX, rowY(1), x1 - fieldX);
		put(optsField, fieldX, rowY(1), x1 - fieldX);

		shapeX = fieldX;
		shapeW = widest("part_shape_0", "part_shape_1", "part_shape_2", "part_shape_3", "part_shape_4", "part_shape_5", "part_shape_6", "part_shape_7", "part_shape_8", "part_shape_9", "part_shape_10", "part_shape_11") + 12;
		int animLw = widest("part_l_anim");
		animX = shapeX + shapeW + animLw + 8;
		boolean spin = l != null && l.anim == ParticleData.ANIM_SPIN;
		int spinW = spin ? 34 : 0;
		animW = Math.max(30, x1 - animX - (spin ? spinW + 4 : 0));
		put(spinField, x1 - spinW, rowY(2), spinW);

		int seg4 = formW / 4;
		int plw = 0;
		if (l != null) {
			for (int i = 0; i < ParticleData.paramCount(l.shape); i++) plw = Math.max(plw, font.width(I18n.get(K + "part_p_" + l.shape + "_" + i)));
		}
		for (int i = 0; i < paramFields.length; i++) {
			int sx0 = formX + i * seg4;
			put(paramFields[i], sx0 + plw + 3, rowY(3), seg4 - plw - 7);
		}
		int editW = widest("part_edit_points", "part_edit_cmds") + 14;
		put(editTextBtn, fieldX, rowY(3), editW);

		faceW = widest("part_face_0", "part_face_1", "part_face_2") + 12;
		faceX = x1 - faceW;
		placeTriple(oxField, oyField, ozField, fieldX, faceX - 4, rowY(4));
		placeTriple(sxField, syField, szField, fieldX, x1, rowY(5));
		int forceW = widest("part_force_on", "part_force_off") + 12;
		put(forceBtn, x1 - forceW, rowY(6), forceW);
		int spLw = widest("part_l_speed");
		int cw = (forceBtn.getX() - 6 - fieldX - spLw - 8) / 2;
		put(countField, fieldX, rowY(6), cw);
		put(speedField, fieldX + cw + spLw + 8, rowY(6), cw);
		int seg3 = (formW - font.width(I18n.get(K + "aj_unit_tick")) - 4) / 3;
		int tlw = widest("part_l_delay", "part_l_dur", "part_l_iv");
		put(delayField, formX + tlw + 3, rowY(7), seg3 - tlw - 7);
		put(durField, formX + seg3 + tlw + 3, rowY(7), seg3 - tlw - 7);
		put(ivField, formX + 2 * seg3 + tlw + 3, rowY(7), seg3 - tlw - 7);
		int dupW = widest("part_dup_layer") + 12;
		int delW = widest("part_del_layer", "part_del_layer_confirm") + 12;
		put(dupLayerBtn, formX, rowY(8), dupW);
		put(delLayerBtn, formX + dupW + 4, rowY(8), delW);

		int bx = leftPos + panelW - PAD;
		genW = widest("aj_generate") + 16;
		genX = bx - genW;
		bx = genX - 4;
		for (Button b : List.of(stopBtn, playBtn, copyBtn)) {
			int w = font.width(b.getMessage()) + 12;
			put(b, bx - w, footerY, w);
			bx -= w + 4;
		}
	}

	private static void setText(EditBox box, String text) {
		String v = text == null ? "" : text;
		if (box.getValue().equals(v)) return;
		box.setValue(v);
		box.moveCursorToStart(false);
	}

	private void syncAll() {
		tab = Mth.clamp(tab, GENERAL, model.layers.size() - 1);
		syncing = true;
		setText(idField, model.id);
		setText(fxField, model.fx);
		setText(fyField, model.fy);
		setText(fzField, model.fz);
		setText(startField, model.startCmd);
		setText(endField, model.endCmd);
		if (tab >= 0) {
			ParticleData.Layer l = layer();
			setText(particleField, l.particle);
			setText(colorField, l.color);
			setText(color2Field, l.color2);
			setText(sizeField, l.size);
			setText(blockField, l.block);
			setText(itemField, l.item);
			setText(optsField, l.opts);
			for (int i = 0; i < paramFields.length; i++) setText(paramFields[i], l.params[i]);
			setText(spinField, l.spin);
			setText(oxField, l.ox);
			setText(oyField, l.oy);
			setText(ozField, l.oz);
			setText(sxField, l.sx);
			setText(syField, l.sy);
			setText(szField, l.sz);
			setText(countField, l.count);
			setText(speedField, l.speed);
			setText(delayField, l.delay);
			setText(durField, l.duration);
			setText(ivField, l.interval);
			forceBtn.setMessage(Component.translatable(K + (l.force ? "part_force_on" : "part_force_off")));
			editTextBtn.setMessage(Component.translatable(K + (l.shape == ParticleData.SHAPE_COMMANDS ? "part_edit_cmds" : "part_edit_points")));
		}
		syncing = false;
		followBtn.setMessage(Component.translatable(K + (model.follow ? "part_follow_on" : "part_follow_off")));
		loopBtn.setMessage(Component.translatable(K + (model.loop ? "part_loop_on" : "part_loop_off")));
		delLayerBtn.setMessage(Component.translatable(K + (confirmLayerDelete ? "part_del_layer_confirm" : "part_del_layer")));
		updateVisibility();
	}

	private void updateVisibility() {
		boolean general = tab == GENERAL;
		ParticleData.Layer l = general ? null : layer();
		idField.visible = general;
		followBtn.visible = general && model.anchor != ParticleData.AT_FIXED;
		boolean fixed = general && model.anchor == ParticleData.AT_FIXED;
		fxField.visible = fixed;
		fyField.visible = fixed;
		fzField.visible = fixed;
		loopBtn.visible = general;
		startField.visible = general;
		endField.visible = general;

		boolean layerTab = l != null;
		boolean usesParticle = layerTab && ParticleData.usesParticle(l.shape);
		int kind = usesParticle ? ParticlePack.kind(l.particle) : ParticlePack.KIND_NONE;
		particleField.visible = usesParticle;
		boolean colored = usesParticle && (kind == ParticlePack.KIND_DUST || kind == ParticlePack.KIND_TRANSITION || kind == ParticlePack.KIND_COLOR);
		colorField.visible = colored;
		color2Field.visible = usesParticle && kind == ParticlePack.KIND_TRANSITION;
		sizeField.visible = usesParticle && (kind == ParticlePack.KIND_DUST || kind == ParticlePack.KIND_TRANSITION);
		blockField.visible = usesParticle && kind == ParticlePack.KIND_BLOCK;
		itemField.visible = usesParticle && kind == ParticlePack.KIND_ITEM;
		optsField.visible = usesParticle && kind == ParticlePack.KIND_OTHER;
		int pc = layerTab ? ParticleData.paramCount(l.shape) : 0;
		for (int i = 0; i < paramFields.length; i++) paramFields[i].visible = layerTab && i < pc;
		spinField.visible = layerTab && l.anim == ParticleData.ANIM_SPIN;
		editTextBtn.visible = layerTab && ParticleData.usesText(l.shape);
		oxField.visible = layerTab;
		oyField.visible = layerTab;
		ozField.visible = layerTab;
		boolean spread = layerTab && ParticleData.usesSpread(l.shape);
		sxField.visible = spread;
		syField.visible = spread;
		szField.visible = spread;
		countField.visible = spread;
		speedField.visible = spread;
		forceBtn.visible = usesParticle;
		delayField.visible = layerTab;
		durField.visible = layerTab;
		ivField.visible = layerTab;
		dupLayerBtn.visible = layerTab;
		dupLayerBtn.active = model.layers.size() < ParticleData.MAX_LAYERS;
		delLayerBtn.visible = layerTab;
		delLayerBtn.active = model.layers.size() > 1;
		placeWidgets();
		refreshCmdSuggestions();
	}

	private void setTab(int next) {
		tab = Mth.clamp(next, GENERAL, model.layers.size() - 1);
		confirmLayerDelete = false;
		particleHits = List.of();
		particlePop = false;
		setFocused(null);
		syncAll();
	}

	private void addLayer() {
		if (model.layers.size() >= ParticleData.MAX_LAYERS) {
			error(K + "part_max_layers", ParticleData.MAX_LAYERS);
			return;
		}
		ParticleData.Layer l = new ParticleData.Layer();
		l.applyShapeDefaults(ParticleData.SHAPE_SPREAD);
		model.layers.add(l);
		setTab(model.layers.size() - 1);
	}

	private void duplicateLayer() {
		if (tab < 0 || model.layers.size() >= ParticleData.MAX_LAYERS) return;
		model.layers.add(tab + 1, layer().copy());
		setTab(tab + 1);
	}

	private void deleteLayer() {
		if (tab < 0 || model.layers.size() <= 1) return;
		if (!confirmLayerDelete) {
			confirmLayerDelete = true;
			syncAll();
			return;
		}
		model.layers.remove(tab);
		setTab(Math.min(tab, model.layers.size() - 1));
	}

	private void openTextEditor() {
		if (tab < 0 || this.minecraft == null) return;
		ParticleData.Layer l = layer();
		boolean cmds = l.shape == ParticleData.SHAPE_COMMANDS;
		this.minecraft.setScreen(new LinesEditorScreen(this, Component.translatable(K + (cmds ? "part_edit_cmds" : "part_edit_points")), l.text,
			cmds ? "part_cmds_hint" : "part_points_hint", text -> l.text = text));
	}

	private List<ParticleEntry> particles() {
		String lang = Minecraft.getInstance().getLanguageManager().getSelected();
		if (allParticles != null && lang.equals(particleLang)) return allParticles;
		List<ParticleEntry> out = new ArrayList<>();
		for (Identifier id : BuiltInRegistries.PARTICLE_TYPE.keySet()) {
			String key = PARTICLE_KEYS.get(id.getPath());
			String name = key != null && "minecraft".equals(id.getNamespace()) ? I18n.get(K + key) : "";
			out.add(new ParticleEntry(id.toString(), id.getPath(), name, name.toLowerCase(Locale.ROOT)));
		}
		out.sort(Comparator.comparing((ParticleEntry o) -> o.name.isEmpty()).thenComparing(ParticleEntry::id));
		allParticles = out;
		particleLang = lang;
		return allParticles;
	}

	private String resolveParticleInput(String text) {
		for (ParticleEntry p : particles()) {
			if (!p.name.isEmpty() && p.name.equalsIgnoreCase(text)) return p.id;
			if (p.path.equalsIgnoreCase(text)) return p.id;
		}
		return text;
	}

	private void updateParticleHits() {
		String q = particleField.getValue().trim().toLowerCase(Locale.ROOT);
		List<ParticleEntry> out = new ArrayList<>();
		for (ParticleEntry p : particles()) {
			if (p.nameLower.contains(q) || p.id.contains(q)) out.add(p);
		}
		particleHits = out;
		particleIdx = 0;
		particleScroll = 0;
		particlePop = true;
		tplOpen = false;
	}

	private boolean particleOpen() {
		return particlePop && particleField.visible && particleField.isFocused() && !particleHits.isEmpty();
	}

	private int particlePopY() {
		return SuggestionPopup.listY(particleField, particleHits.size(), this.height);
	}

	private int particlePopW() {
		return formX + formW - particleField.getX();
	}

	private boolean overParticlePop(double mouseX, double mouseY) {
		return particleOpen() && SuggestionPopup.contains(mouseX, mouseY, particleField.getX(), particlePopY(), particlePopW(), particleHits.size());
	}

	private void pickParticle(int idx) {
		particleField.setValue(particleHits.get(idx).id());
		particleHits = List.of();
		particlePop = false;
	}

	private int tplPopX() {
		return listX;
	}

	private int tplPopY() {
		return tplBtn.getY() + tplBtn.getHeight() + 1;
	}

	private int tplPopW() {
		return LIST_W + 40;
	}

	private boolean overTplPop(double mouseX, double mouseY) {
		return tplOpen && SuggestionPopup.contains(mouseX, mouseY, tplPopX(), tplPopY(), tplPopW(), ParticleData.TEMPLATE_COUNT);
	}

	private void applyTemplate(int idx) {
		tplOpen = false;
		model.applyTemplate(idx);
		setTab(0);
		setStatus(Component.translatable(K + "part_tpl_applied", I18n.get(K + "part_tpl_" + idx)), OK);
	}

	private CommandSuggestions activeCmdSuggestions() {
		if (startField != null && startField.visible && startField.isFocused()) return startSuggestions;
		if (endField != null && endField.visible && endField.isFocused()) return endSuggestions;
		return null;
	}

	private EditBox activeCmdBox() {
		if (startField != null && startField.visible && startField.isFocused()) return startField;
		if (endField != null && endField.visible && endField.isFocused()) return endField;
		return null;
	}

	private void refreshCmdSuggestions() {
		updateOneSuggestion(startSuggestions, startField);
		updateOneSuggestion(endSuggestions, endField);
	}

	private static void updateOneSuggestion(CommandSuggestions cs, EditBox box) {
		if (cs == null || box == null) return;
		if (box.visible && box.isFocused()) {
			cs.setAllowSuggestions(true);
			try {
				cs.updateCommandInfo();
			} catch (Exception ignored) {}
			return;
		}
		cs.setAllowSuggestions(false);
		cs.hide();
		box.setSuggestion(null);
	}

	@Override
	public int[] placeCommandSuggestions(int x, int w, int count) {
		EditBox box = activeCmdBox();
		if (box == null) box = startField;
		int listH = Math.max(1, count) * 12;
		w = Mth.clamp(w, 20, Math.max(20, this.width - 4));
		x = Mth.clamp(x, 2, Math.max(2, this.width - 2 - w));
		int below = box.getY() + box.getHeight() + 1;
		int y = below + listH <= this.height - 2 ? below : Math.max(2, box.getY() - listH - 1);
		return new int[]{x, y, w};
	}

	@Override
	public void renderCommandUsage(GuiGraphics g, List<FormattedCharSequence> lines, int x, int w, int color, Font usageFont, EditBox box) {
		if (lines == null || lines.isEmpty() || box == null) return;
		int boxH = lines.size() * 12;
		w = Mth.clamp(w, 20, Math.max(20, this.width - 4));
		x = Mth.clamp(x, 2, Math.max(2, this.width - 2 - w));
		int y = box.getY() - boxH - 2;
		if (y < 2) y = box.getY() + box.getHeight() + 1;
		for (int i = 0; i < lines.size(); i++) {
			int yy = y + i * 12;
			g.fill(x - 1, yy, x + w, yy + 12, color);
			g.drawString(usageFont, lines.get(i), x, yy + 2, 0xFFE6EDF3);
		}
	}

	private void newModel() {
		confirmDelete = null;
		model = new ParticleData();
		model.id = suggestId();
		draft = model;
		generatedJson = null;
		tab = 0;
		camZoom = -1;
		setStatus(Component.empty(), OK);
		syncAll();
	}

	private String suggestId() {
		for (int i = 1; i < 1000; i++) {
			if (!made.contains("fx_" + i)) return "fx_" + i;
		}
		return "";
	}

	private void setStatus(Component text, int color) {
		status = text;
		statusColor = color;
	}

	private void error(String key, Object... args) {
		setStatus(Component.translatable(key, args), ERR);
	}

	private static boolean hit(double mouseX, double mouseY, int x, int y, int w, int h) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}

	private static boolean over(AbstractWidget widget, double mouseX, double mouseY) {
		return widget.visible && hit(mouseX, mouseY, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
	}

	private boolean ready() {
		if (busy) {
			error(K + "aj_busy");
			return false;
		}
		if (!EditorAccess.canSendDatapack()) {
			error(K + "need_mod");
			return false;
		}
		return true;
	}

	private boolean canCommand() {
		String problem = EditorAccess.commandProblem();
		if (problem == null) return true;
		error(problem);
		return false;
	}

	private void requestList() {
		if (!EditorAccess.canSendDatapack()) {
			error(K + "need_mod");
			return;
		}
		DatapackNet.send(DatapackOps.LIST, "", "");
	}

	private boolean checkModel() {
		ParticlePack.Issue issue = ParticlePack.problem(model);
		if (issue == null) return true;
		if (issue.layer() >= 0) {
			tab = issue.layer();
			syncAll();
			setStatus(Component.translatable(K + "part_layer_err", issue.layer() + 1, Component.translatable(K + issue.key())), ERR);
		} else {
			tab = GENERAL;
			syncAll();
			error(K + issue.key());
		}
		return false;
	}

	private void generate(Runnable then) {
		if (!ready() || !checkModel()) return;
		confirmDelete = null;
		String json = model.toJson();
		Set<String> ids = new TreeSet<>(made);
		ids.add(model.id);
		Map<String, String> files = new LinkedHashMap<>(ParticlePack.globalFiles(ids));
		files.putAll(ParticlePack.effectFiles(model));
		files.put(ParticlePack.projectFile(model.id), json);
		for (Map.Entry<String, String> e : files.entrySet()) {
			if (!DatapackNet.fits(e.getValue())
				|| !EditorAccess.fits(DatapackOpPayload.CODEC, new DatapackOpPayload(DatapackOps.WRITE, e.getKey(), e.getValue()))) {
				error(K + "too_large");
				return;
			}
		}
		busy = true;
		busyTicks = 0;
		failKey = null;
		afterReload = then;
		pendingJson = json;
		pendingId = model.id;
		token = "bjpt#" + (++tokenSeq);
		String stalePrefix = ParticlePack.effectDir(model.id) + "/";
		for (String old : knownFiles) {
			if (old.startsWith(stalePrefix) && old.endsWith(".mcfunction") && !files.containsKey(old)) DatapackNet.send(DatapackOps.WRITE, old, "");
		}
		for (Map.Entry<String, String> e : files.entrySet()) DatapackNet.send(DatapackOps.WRITE, e.getKey(), e.getValue());
		DatapackNet.send(DatapackOps.RELOAD, token, ParticlePack.PACK);
		setStatus(Component.translatable(K + "aj_generating"), UiTheme.cMuted());
	}

	private void finish(String errorKey) {
		busy = false;
		Runnable then = afterReload;
		afterReload = null;
		if (errorKey != null) {
			error(errorKey);
			return;
		}
		generatedJson = pendingJson;
		if (!made.contains(pendingId)) {
			made.add(pendingId);
			made.sort(null);
		}
		setStatus(Component.translatable(K + "aj_generated", pendingId), OK);
		if (then != null) then.run();
	}

	private void whenGenerated(Runnable action) {
		if (!ready()) return;
		if (model.toJson().equals(generatedJson) && made.contains(model.id)) action.run();
		else generate(action);
	}

	private void copyCall() {
		if (!checkModel()) return;
		String id = model.id;
		whenGenerated(() -> {
			GiveCommands.copy("/" + ParticlePack.callCommand(id));
			setStatus(Component.translatable(K + "copied"), OK);
		});
	}

	private void playNow() {
		if (!canCommand()) return;
		String id = model.id;
		whenGenerated(() -> {
			if (this.minecraft != null) this.minecraft.setScreen(null);
			EditorAccess.sendCommands(List.of("execute at @s run " + ParticlePack.callCommand(id)));
		});
	}

	private void stopNow() {
		if (!canCommand() || !ParticleData.validId(model.id)) return;
		if (EditorAccess.sendCommands(List.of("kill @e[type=minecraft:marker,tag=bjpt.e." + model.id + "]"))) {
			setStatus(Component.translatable(K + "part_stopped", model.id), OK);
		}
	}

	private void loadModel(String id) {
		if (busy) {
			error(K + "aj_busy");
			return;
		}
		confirmDelete = null;
		loadingId = id;
		loadingPath = ParticlePack.projectFile(id);
		DatapackNet.send(DatapackOps.READ, loadingPath, "");
	}

	private void deleteModel(String id) {
		if (!ready()) return;
		if (!id.equals(confirmDelete)) {
			confirmDelete = id;
			error(K + "part_delete_confirm", id);
			return;
		}
		confirmDelete = null;
		if (EditorAccess.commandProblem() == null) EditorAccess.sendCommands(List.of("kill @e[type=minecraft:marker,tag=bjpt.e." + id + "]"));
		List<String> rest = new ArrayList<>(made);
		rest.remove(id);
		deletingId = id;
		if (rest.isEmpty()) {
			DatapackNet.send(DatapackOps.DELETE, ParticlePack.PACK, "");
		} else {
			for (Map.Entry<String, String> e : ParticlePack.globalFiles(rest).entrySet()) DatapackNet.send(DatapackOps.WRITE, e.getKey(), e.getValue());
			DatapackNet.send(DatapackOps.DELETE, ParticlePack.effectDir(id), "");
			DatapackNet.send(DatapackOps.DELETE, ParticlePack.mainFile(id), "");
			DatapackNet.send(DatapackOps.DELETE, ParticlePack.projectFile(id), "");
		}
		made = rest;
		madeScroll = Mth.clamp(madeScroll, 0, Math.max(0, made.size() - madeRows));
		if (id.equals(model.id)) generatedJson = null;
	}

	public void handleNet(DatapackOpResultPayload payload) {
		if (payload == null) return;
		int kind = payload.kind();
		String path = payload.path() == null ? "" : payload.path();
		String extra = payload.extra() == null ? "" : payload.extra();
		if (kind == DatapackOps.KIND_TREE) {
			made = ParticlePack.ids(extra);
			knownFiles.clear();
			String filePrefix = "F\t" + ParticlePack.PACK + "/";
			for (String line : extra.split("\n")) {
				if (line.startsWith(filePrefix)) knownFiles.add(line.substring(2));
			}
			listed = true;
			if (!made.contains(model.id)) generatedJson = null;
			madeScroll = Mth.clamp(madeScroll, 0, Math.max(0, made.size() - madeRows));
		} else if (kind == DatapackOps.KIND_FILE) {
			if (!path.equals(loadingPath)) return;
			loadingPath = null;
			ParticleData loaded = ParticleData.fromJson(extra);
			if (loaded == null) {
				error(K + "aj_load_failed", loadingId);
				return;
			}
			model = loaded;
			draft = model;
			tab = 0;
			camZoom = -1;
			generatedJson = loaded.toJson();
			syncAll();
			setStatus(Component.translatable(K + "aj_loaded", loaded.id), OK);
		} else if (kind == DatapackOps.KIND_ERR) {
			String key = extra.isEmpty() ? K + "file_op_failed" : extra;
			if (loadingPath != null && path.equals(loadingPath)) {
				loadingPath = null;
				error(K + "aj_load_failed", loadingId);
			} else if (!busy) {
				deletingId = null;
				error(key);
				requestList();
			} else if (path.equals(token)) {
				finish(failKey != null ? failKey : key);
			} else if (failKey == null) {
				failKey = key;
			}
		} else if (kind == DatapackOps.KIND_OK) {
			if (busy && path.equals(token)) {
				finish(failKey);
			} else if (deletingId != null && (K + "deleted").equals(extra)) {
				setStatus(Component.translatable(K + "aj_deleted", deletingId), OK);
				deletingId = null;
			}
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (busy && ++busyTicks > 300) finish(K + "reload_failed");
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.renderBackground(g, mouseX, mouseY, partialTick);
		UiTheme.drawPanel(g, leftPos, topPos, panelW, panelH);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		boolean popup = particleOpen() || tplOpen;
		int mx = popup && (overParticlePop(mouseX, mouseY) || overTplPop(mouseX, mouseY)) ? -10000 : mouseX;
		int my = mx == -10000 ? -10000 : mouseY;
		super.render(g, mx, my, partialTick);
		UiTheme.drawHeader(g, font, this.title, leftPos, topPos, panelW);
		int fy = topPos + panelH - FOOTER_H;
		g.fill(leftPos + 1, fy, leftPos + panelW - 1, fy + 1, 0xFF2B2C2D);
		drawLeftRail(g, mx, my);
		drawTabs(g, mx, my);
		if (tab == GENERAL) drawGeneral(g, mx, my);
		else drawLayer(g, mx, my);
		drawPreview(g, mx, my);
		UiTheme.drawButton(g, font, Component.translatable(K + "aj_generate"), genX, footerY, genW, 20, hit(mx, my, genX, footerY, genW, 20), true, true);
		drawStatus(g);
		if (particleOpen()) {
			UiTheme.pushOverlay(g);
			SuggestionPopup.draw(g, font, particleField.getX(), particlePopY(), particlePopW(), particleHits.size(), particleScroll, particleIdx, mouseX, mouseY, i -> particleHits.get(i).label());
		} else if (tplOpen) {
			UiTheme.pushOverlay(g);
			SuggestionPopup.draw(g, font, tplPopX(), tplPopY(), tplPopW(), ParticleData.TEMPLATE_COUNT, tplScroll, -1, mouseX, mouseY, i -> I18n.get(K + "part_tpl_" + i));
		} else {
			CommandSuggestions cs = activeCmdSuggestions();
			if (cs != null) {
				UiTheme.pushOverlay(g);
				cs.render(g, mouseX, mouseY);
			}
			drawTip(g, mouseX, mouseY);
		}
	}

	private void drawLeftRail(GuiGraphics g, int mouseX, int mouseY) {
		int x0 = listX;
		int x1 = listX + LIST_W;
		int h = madeRows * ROW_H;
		UiTheme.clipLabel(g, font, I18n.get(K + "aj_made"), x0, madeTop - 10, LIST_W, UiTheme.cMuted());
		g.fill(x0, madeTop, x1, madeTop + h, UiTheme.cInputBg());
		if (made.isEmpty()) {
			UiTheme.clipLabel(g, font, I18n.get(K + (listed ? "aj_made_empty" : "aj_scanning")), x0 + 4, madeTop + 2, LIST_W - 8, UiTheme.cMuted());
			return;
		}
		for (int i = 0; i < madeRows && i + madeScroll < made.size(); i++) {
			String id = made.get(i + madeScroll);
			int y = madeTop + i * ROW_H;
			boolean hover = hit(mouseX, mouseY, x0, y, LIST_W, ROW_H);
			if (id.equals(model.id)) g.fill(x0, y, x1, y + ROW_H, 0xFF21262D);
			else if (hover) g.fill(x0, y, x1, y + ROW_H, 0xFF191A1B);
			UiTheme.clipLabel(g, font, id, x0 + 4, y + 2, LIST_W - 22, UiTheme.cLabel());
			boolean del = hover && mouseX >= x1 - 14;
			g.drawString(font, "\u00d7", x1 - 10, y + 2, del || id.equals(confirmDelete) ? ERR : UiTheme.cMuted(), false);
		}
		UiTheme.drawThinScrollBar(g, x1 - 3, madeTop, h, madeScroll, Math.max(0, made.size() - madeRows));
	}

	private void drawTab(GuiGraphics g, int x, int w, String text, boolean active, int mouseX, int mouseY) {
		boolean hover = hit(mouseX, mouseY, x, bodyY, w, FIELD_H);
		g.fill(x, bodyY, x + w, bodyY + FIELD_H, active ? UiTheme.cAccent() : hover ? UiTheme.cButtonHover() : UiTheme.cInputBg());
		g.drawCenteredString(font, text, x + w / 2, bodyY + 4, active ? 0xFFFFFFFF : UiTheme.cLabel());
	}

	private void drawTabs(GuiGraphics g, int mouseX, int mouseY) {
		drawTab(g, formX, generalTabW, I18n.get(K + "part_tab_general"), tab == GENERAL, mouseX, mouseY);
		for (int i = 0; i < model.layers.size(); i++) {
			drawTab(g, layerTabX(i), TAB_LAYER_W, String.valueOf(i + 1), tab == i, mouseX, mouseY);
		}
		if (model.layers.size() < ParticleData.MAX_LAYERS) drawTab(g, addTabX, TAB_LAYER_W, "+", false, mouseX, mouseY);
		String title = tab == GENERAL ? "" : I18n.get(K + "part_layer_n", tab + 1);
		int tx = (model.layers.size() < ParticleData.MAX_LAYERS ? addTabX + TAB_LAYER_W : addTabX) + 6;
		UiTheme.clipLabel(g, font, title, tx, bodyY + 4, formX + formW - tx, UiTheme.cMuted());
	}

	private int layerTabX(int i) {
		return formX + generalTabW + 3 + i * (TAB_LAYER_W + 2);
	}

	private void label(GuiGraphics g, String key, int x, int y) {
		g.drawString(font, I18n.get(K + key), x, y + 4, UiTheme.cLabel(), false);
	}

	private void axis(GuiGraphics g, EditBox box, String text) {
		g.drawString(font, text, box.getX() - 8, box.getY() + 4, UiTheme.cMuted(), false);
	}

	private void drawCycleBox(GuiGraphics g, int x, int y, int w, String text, int mouseX, int mouseY) {
		boolean hover = hit(mouseX, mouseY, x, y, w, FIELD_H);
		UiTheme.drawButton(g, font, Component.empty(), x, y, w, FIELD_H, hover, true);
		int textW = Math.min(font.width(text), w - 8);
		UiTheme.clipLabel(g, font, text, x + (w - textW) / 2, y + 4, Math.max(8, w - 8), UiTheme.cButtonText());
	}

	private void drawSwatch(GuiGraphics g, int x, int y, String hex) {
		Integer rgb = DisplayPack.parseRgb(hex);
		g.fill(x, y, x + 15, y + FIELD_H, 0xFF555555);
		g.fill(x + 1, y + 1, x + 14, y + FIELD_H - 1, 0xFF000000 | (rgb == null ? 0xFFFFFF : rgb));
	}

	private void drawGeneral(GuiGraphics g, int mouseX, int mouseY) {
		label(g, "part_l_id", formX, rowY(0));
		label(g, "part_l_anchor", formX, rowY(1));
		drawCycleBox(g, anchorX, rowY(1), anchorW, I18n.get(K + "part_anchor_" + model.anchor), mouseX, mouseY);
		if (model.anchor == ParticleData.AT_FIXED) {
			label(g, "part_l_fixed", formX, rowY(2));
			axis(g, fxField, "X");
			axis(g, fyField, "Y");
			axis(g, fzField, "Z");
		} else {
			UiTheme.clipLabel(g, font, I18n.get(K + (model.follow ? "part_follow_desc" : "part_anchor_desc_" + model.anchor)), fieldX, rowY(2) + 4, formX + formW - fieldX, UiTheme.cMuted());
		}
		UiTheme.clipLabel(g, font, I18n.get(K + (model.loop ? "part_loop_desc" : "part_once_desc")), loopBtn.getX() + loopBtn.getWidth() + 6, rowY(3) + 4,
			formX + formW - loopBtn.getX() - loopBtn.getWidth() - 6, UiTheme.cMuted());
		label(g, "part_l_start", formX, rowY(4));
		label(g, "part_l_end", formX, rowY(5));
		String id = ParticleData.validId(model.id) ? model.id : "<id>";
		int y = rowY(6) + 2;
		UiTheme.clipLabel(g, font, I18n.get(K + "part_call_hint"), formX, y, formW, UiTheme.cMuted());
		UiTheme.clipLabel(g, font, ParticlePack.callCommand(id), formX + 8, y + 11, formW - 8, UiTheme.cLabel());
		UiTheme.clipLabel(g, font, I18n.get(K + "part_stop_hint"), formX, y + 24, formW, UiTheme.cMuted());
		UiTheme.clipLabel(g, font, ParticlePack.stopCommand(id), formX + 8, y + 35, formW - 8, UiTheme.cLabel());
		int total = ParticlePack.totalTicks(model);
		UiTheme.clipLabel(g, font, I18n.get(K + "part_total", total, model.layers.size()), formX, y + 48, formW, UiTheme.cMuted());
	}

	private void drawLayer(GuiGraphics g, int mouseX, int mouseY) {
		ParticleData.Layer l = layer();
		int x1 = formX + formW;
		label(g, "part_l_particle", formX, rowY(0));
		if (!ParticleData.usesParticle(l.shape)) {
			UiTheme.clipLabel(g, font, I18n.get(K + "part_cmd_no_particle"), fieldX, rowY(0) + 4, x1 - fieldX, UiTheme.cMuted());
		} else {
			int kind = ParticlePack.kind(l.particle);
			switch (kind) {
				case ParticlePack.KIND_DUST, ParticlePack.KIND_TRANSITION, ParticlePack.KIND_COLOR -> {
					label(g, "part_l_color", formX, rowY(1));
					drawSwatch(g, swatchX, rowY(1), l.color);
					if (kind == ParticlePack.KIND_TRANSITION) drawSwatch(g, swatch2X, rowY(1), l.color2);
					if (kind != ParticlePack.KIND_COLOR) {
						String sl = I18n.get(K + "part_l_size");
						g.drawString(font, sl, sizeField.getX() - font.width(sl) - 4, rowY(1) + 4, UiTheme.cLabel(), false);
					}
				}
				case ParticlePack.KIND_BLOCK -> label(g, "part_l_block", formX, rowY(1));
				case ParticlePack.KIND_ITEM -> label(g, "part_l_item", formX, rowY(1));
				case ParticlePack.KIND_OTHER -> label(g, "part_l_opts", formX, rowY(1));
				case ParticlePack.KIND_BAD -> UiTheme.clipLabel(g, font, I18n.get(K + "part_unknown_particle"), fieldX, rowY(1) + 4, x1 - fieldX, ERR);
				default -> UiTheme.clipLabel(g, font, I18n.get(K + "part_no_opts"), fieldX, rowY(1) + 4, x1 - fieldX, UiTheme.cMuted());
			}
		}
		label(g, "part_l_shape", formX, rowY(2));
		drawCycleBox(g, shapeX, rowY(2), shapeW, I18n.get(K + "part_shape_" + l.shape), mouseX, mouseY);
		String al = I18n.get(K + "part_l_anim");
		g.drawString(font, al, animX - font.width(al) - 4, rowY(2) + 4, UiTheme.cLabel(), false);
		boolean canAnim = ParticleData.animatable(l.shape);
		if (canAnim) drawCycleBox(g, animX, rowY(2), animW, I18n.get(K + "part_anim_" + l.anim), mouseX, mouseY);
		else UiTheme.clipLabel(g, font, I18n.get(K + "part_anim_none_only"), animX, rowY(2) + 4, x1 - animX, UiTheme.cMuted());

		if (ParticleData.usesText(l.shape)) {
			label(g, "part_l_shape_data", formX, rowY(3));
			int n = l.shape == ParticleData.SHAPE_COMMANDS ? ParticleShapes.commandLines(l.text).size() : countPoints(l.text);
			int tx = editTextBtn.getX() + editTextBtn.getWidth() + 6;
			UiTheme.clipLabel(g, font, I18n.get(K + "part_lines_n", n), tx, rowY(3) + 4, x1 - tx, UiTheme.cMuted());
		} else {
			int seg4 = formW / 4;
			for (int i = 0; i < ParticleData.paramCount(l.shape); i++) {
				g.drawString(font, I18n.get(K + "part_p_" + l.shape + "_" + i), formX + i * seg4, rowY(3) + 4, UiTheme.cLabel(), false);
			}
			if (ParticleData.paramCount(l.shape) == 0) UiTheme.clipLabel(g, font, I18n.get(K + "part_spread_desc"), formX, rowY(3) + 4, formW, UiTheme.cMuted());
		}

		label(g, "part_l_offset", formX, rowY(4));
		boolean world = l.face == ParticleData.FACE_WORLD;
		axis(g, oxField, I18n.get(K + (world ? "part_ax_x" : "part_ax_r")));
		axis(g, oyField, I18n.get(K + (world ? "part_ax_y" : "part_ax_u")));
		axis(g, ozField, I18n.get(K + (world ? "part_ax_z" : "part_ax_f")));
		drawCycleBox(g, faceX, rowY(4), faceW, I18n.get(K + "part_face_" + l.face), mouseX, mouseY);

		if (ParticleData.usesSpread(l.shape)) {
			label(g, "part_l_spread", formX, rowY(5));
			axis(g, sxField, "X");
			axis(g, syField, "Y");
			axis(g, szField, "Z");
			label(g, "part_l_count", formX, rowY(6));
			String sl = I18n.get(K + "part_l_speed");
			g.drawString(font, sl, speedField.getX() - font.width(sl) - 4, rowY(6) + 4, UiTheme.cLabel(), false);
		} else if (ParticleData.velocity(l.shape)) {
			UiTheme.clipLabel(g, font, I18n.get(K + "part_velocity_desc"), formX, rowY(5) + 4, formW, UiTheme.cMuted());
		} else {
			UiTheme.clipLabel(g, font, I18n.get(K + "part_cmds_desc"), formX, rowY(5) + 4, formW, UiTheme.cMuted());
		}

		int seg3 = (formW - font.width(I18n.get(K + "aj_unit_tick")) - 4) / 3;
		label(g, "part_l_delay", formX, rowY(7));
		label(g, "part_l_dur", formX + seg3, rowY(7));
		label(g, "part_l_iv", formX + 2 * seg3, rowY(7));
		g.drawString(font, I18n.get(K + "aj_unit_tick"), ivField.getX() + ivField.getWidth() + 3, rowY(7) + 4, UiTheme.cMuted(), false);

		int ix = delLayerBtn.getX() + delLayerBtn.getWidth() + 6;
		UiTheme.clipLabel(g, font, layerInfo(l), ix, rowY(8) + 4, x1 - ix, UiTheme.cMuted());
	}

	private static int countPoints(String text) {
		List<ParticleShapes.Pt> pts = ParticleShapes.customPoints(text);
		return pts == null ? 0 : pts.size();
	}

	private String layerInfo(ParticleData.Layer l) {
		if (l.shape == ParticleData.SHAPE_COMMANDS) return I18n.get(K + "part_info_cmds", ParticleShapes.frames(l));
		List<ParticleShapes.Pt> base = ParticleShapes.base(l);
		if (base == null) return "";
		return I18n.get(K + "part_info", base.size(), ParticleShapes.frames(l));
	}

	private void drawStatus(GuiGraphics g) {
		String text = status.getString();
		int color = statusColor;
		if (text.isEmpty()) {
			color = UiTheme.cMuted();
			text = I18n.get(K + "part_hint");
		}
		int maxW = copyBtn.getX() - 8 - listX;
		UiTheme.clipLabel(g, font, text, listX, footerY + 6, maxW, color);
	}

	private void drawTip(GuiGraphics g, int mouseX, int mouseY) {
		boolean cycle = false;
		if (tab == GENERAL) {
			cycle = hit(mouseX, mouseY, anchorX, rowY(1), anchorW, FIELD_H);
		} else {
			ParticleData.Layer l = layer();
			cycle = hit(mouseX, mouseY, shapeX, rowY(2), shapeW, FIELD_H)
				|| ParticleData.animatable(l.shape) && hit(mouseX, mouseY, animX, rowY(2), animW, FIELD_H)
				|| hit(mouseX, mouseY, faceX, rowY(4), faceW, FIELD_H);
			int kind = ParticleData.usesParticle(l.shape) ? ParticlePack.kind(l.particle) : ParticlePack.KIND_NONE;
			boolean colored = kind == ParticlePack.KIND_DUST || kind == ParticlePack.KIND_TRANSITION || kind == ParticlePack.KIND_COLOR;
			if (colored && (hit(mouseX, mouseY, swatchX, rowY(1), 15, FIELD_H) || kind == ParticlePack.KIND_TRANSITION && hit(mouseX, mouseY, swatch2X, rowY(1), 15, FIELD_H))) {
				g.setComponentTooltipForNextFrame(font, List.of(Component.translatable(K + "part_tip_swatch")), mouseX, mouseY);
				return;
			}
		}
		if (cycle) {
			g.setComponentTooltipForNextFrame(font, List.of(Component.translatable(K + "aj_tip_cycle")), mouseX, mouseY);
		} else if (pvW >= 60 && hit(mouseX, mouseY, pvX, bodyY, pvW, bodyH) && !pvDragging) {
			g.setComponentTooltipForNextFrame(font, List.of(Component.translatable(K + "part_preview_tip")), mouseX, mouseY);
		}
	}

	private int previewColor(ParticleData.Layer l) {
		ParticleOptions opt = ParticlePack.parsed(l);
		if (opt != null) {
			int kind = ParticlePack.kind(l.particle);
			if (kind == ParticlePack.KIND_DUST || kind == ParticlePack.KIND_TRANSITION || kind == ParticlePack.KIND_COLOR) {
				Integer rgb = DisplayPack.parseRgb(l.color);
				if (rgb != null) return 0xFF000000 | rgb;
			}
			if (kind == ParticlePack.KIND_BLOCK) {
				var id = Identifier.tryParse(l.block.split("\\[")[0].trim());
				if (id != null && BuiltInRegistries.BLOCK.containsKey(id)) return 0xFF000000 | BuiltInRegistries.BLOCK.getValue(id).defaultMapColor().col;
			}
		}
		Identifier id = Identifier.tryParse(l.particle.trim());
		Integer c = id == null ? null : PARTICLE_COLORS.get(id.getPath());
		return c == null ? 0xFFD0D0D0 : c;
	}

	private void rebuildPreview() {
		String key = model.toJson();
		if (key.equals(pvKey)) return;
		pvKey = key;
		pvLayers.clear();
		int total = ParticlePack.totalTicks(model);
		int span = Math.min(total, 600);
		pvLoop = model.loop && total <= 600;
		pvCycle = pvLoop ? Math.max(1, total) : span + 24;
		double extent = 1.5;
		for (ParticleData.Layer l : model.layers) {
			if (!ParticleData.usesParticle(l.shape)) continue;
			List<ParticleShapes.Pt> base = ParticleShapes.base(l);
			int delay = ParticleShapes.delay(l);
			int dur = ParticleShapes.duration(l);
			int iv = ParticleShapes.interval(l);
			if (base == null || base.isEmpty() || delay < 0 || dur < 1 || iv < 1) continue;
			PvLayer p = new PvLayer();
			p.color = previewColor(l);
			p.velocity = ParticleData.velocity(l.shape);
			double[] params = ParticleShapes.params(l);
			p.speed = p.velocity && params != null ? params[1] : 0;
			p.sx = num(l.sx);
			p.sy = num(l.sy);
			p.sz = num(l.sz);
			p.drift = p.velocity ? 0 : num(l.speed);
			p.copies = p.velocity ? 1 : Mth.clamp(ParticleShapes.intVal(l.count, 0, 1000), 1, 3);
			p.life = p.velocity ? 24 : 16;
			p.ox = num(l.ox);
			p.oy = num(l.oy);
			p.oz = num(l.oz);
			boolean animated = ParticleShapes.animated(l);
			int frames = ParticleShapes.frames(l);
			if (animated && frames > ParticleShapes.MAX_FRAMES) frames = ParticleShapes.MAX_FRAMES;
			int emits = Math.min(frames, 600);
			for (int f = 0; f < (animated ? frames : 1); f++) {
				List<ParticleShapes.Pt> pts = ParticleShapes.frame(l, base, f, frames);
				if (pts.size() > ParticleShapes.MAX_POINTS) pts = pts.subList(0, ParticleShapes.MAX_POINTS);
				p.frames.add(pts);
				for (ParticleShapes.Pt pt : pts) {
					extent = Math.max(extent, Math.abs(pt.a() + p.ox));
					extent = Math.max(extent, Math.abs(pt.b() + p.oy));
					extent = Math.max(extent, Math.abs(pt.c() + p.oz));
				}
			}
			for (int f = 0; f < emits; f++) {
				int t = delay + f * iv;
				if (t > delay + dur - 1 || t >= span) break;
				p.emits.add(new int[]{t, animated ? f : 0});
			}
			if (p.velocity) extent = Math.max(extent, p.speed * 10 + 1);
			pvLayers.add(p);
		}
		pvExtent = Math.min(64, extent);
	}

	private static double num(String raw) {
		Double v = ParticleShapes.num(raw, -64, 64);
		return v == null ? 0 : v;
	}

	private static double rand(int a, int b, int c, int d) {
		int h = a * 73856093 ^ b * 19349663 ^ c * 83492791 ^ d * 2654435;
		h ^= h >>> 13;
		h *= 0x5bd1e995;
		h ^= h >>> 15;
		return ((h & 0xFFFF) / 32767.5) - 1.0;
	}

	private int previewTick() {
		if (pvPaused) return pvPausedTick;
		long ms = System.currentTimeMillis() - pvStart;
		return (int) ((ms / 50) % Math.max(1, pvCycle));
	}

	private void drawPreview(GuiGraphics g, int mouseX, int mouseY) {
		if (pvW < 60) return;
		rebuildPreview();
		int x0 = pvX;
		int y0 = bodyY;
		int w = pvW;
		int h = bodyH;
		UiTheme.drawPreviewFrame(g, x0, y0, w, h);
		if (camZoom <= 0) camZoom = (float) (Math.min(w, h) * 0.36 / Math.max(1.5, pvExtent));
		int cx = x0 + w / 2;
		int cy = y0 + h * 3 / 5;
		double cosY = Math.cos(camYaw);
		double sinY = Math.sin(camYaw);
		double cosP = Math.cos(camPitch);
		double sinP = Math.sin(camPitch);
		double dist = Math.max(12, pvExtent * 4);
		List<Dot> dots = new ArrayList<>();
		int grid = (int) Math.min(8, Math.ceil(pvExtent));
		for (int i = -grid; i <= grid; i++) {
			for (int j = -grid * 2; j <= grid * 2; j++) {
				double t = j / 2.0;
				addDot(dots, i, 0, t, 0x40FFFFFF, 1, cx, cy, cosY, sinY, cosP, sinP, dist);
				addDot(dots, t, 0, i, 0x40FFFFFF, 1, cx, cy, cosY, sinY, cosP, sinP, dist);
			}
		}
		double base = model.anchor == ParticleData.AT_EYES ? -1.62 : 0;
		if (model.anchor != ParticleData.AT_FIXED) {
			for (int i = 0; i <= 9; i++) addDot(dots, 0, base + i * 0.2, 0, 0xC0E6EDF3, 2, cx, cy, cosY, sinY, cosP, sinP, dist);
			for (int i = 1; i <= 6; i++) addDot(dots, 0, base + 1.5, i * 0.25, 0xFF3FB0FF, 2, cx, cy, cosY, sinY, cosP, sinP, dist);
		} else {
			for (int i = -3; i <= 3; i++) {
				addDot(dots, i * 0.15, 0, 0, 0xC0E6EDF3, 2, cx, cy, cosY, sinY, cosP, sinP, dist);
				addDot(dots, 0, 0, i * 0.15, 0xC0E6EDF3, 2, cx, cy, cosY, sinY, cosP, sinP, dist);
			}
		}
		int tick = previewTick();
		int budget = 9000;
		for (int li = 0; li < pvLayers.size() && budget > 0; li++) {
			PvLayer p = pvLayers.get(li);
			for (int ei = 0; ei < p.emits.size() && budget > 0; ei++) {
				int[] e = p.emits.get(ei);
				int age = tick - e[0];
				if (pvLoop && age < 0) age += pvCycle;
				if (age < 0 || age >= p.life) continue;
				double fade = 1.0 - (double) age / p.life;
				int alpha = (int) (60 + 195 * fade);
				int color = (alpha << 24) | (p.color & 0xFFFFFF);
				List<ParticleShapes.Pt> pts = p.frames.get(Math.min(e[1], p.frames.size() - 1));
				for (int pi = 0; pi < pts.size() && budget > 0; pi++) {
					ParticleShapes.Pt pt = pts.get(pi);
					for (int k = 0; k < p.copies; k++) {
						double a = pt.a() + p.ox;
						double b = pt.b() + p.oy;
						double c = pt.c() + p.oz;
						if (p.velocity) {
							double disp = (1 - Math.pow(0.92, age)) / 0.08 * p.speed;
							a += pt.va() * disp;
							b += pt.vb() * disp;
							c += pt.vc() * disp;
						} else {
							a += rand(li, ei, pi, k * 3) * p.sx + rand(li, ei, pi, k * 3 + 7) * p.drift * age;
							b += rand(li, ei, pi, k * 3 + 1) * p.sy + rand(li, ei, pi, k * 3 + 8) * p.drift * age;
							c += rand(li, ei, pi, k * 3 + 2) * p.sz + rand(li, ei, pi, k * 3 + 9) * p.drift * age;
						}
						addDot(dots, a, b, c, color, 2, cx, cy, cosY, sinY, cosP, sinP, dist);
						budget--;
					}
				}
			}
		}
		dots.sort(Comparator.comparingDouble(Dot::depth).reversed());
		g.enableScissor(x0 + 1, y0 + 1, x0 + w - 1, y0 + h - 1);
		for (Dot d : dots) g.fill(d.x, d.y, d.x + d.size, d.y + d.size, d.color);
		g.disableScissor();
		g.drawString(font, I18n.get(K + "part_preview"), x0 + 4, y0 + 4, UiTheme.cMuted(), false);
		String play = pvPaused ? "\u25b6" : "\u2016";
		boolean hot = hit(mouseX, mouseY, x0 + w - 14, y0 + 2, 12, 11);
		g.drawString(font, play, x0 + w - 11, y0 + 4, hot ? 0xFFFFFFFF : UiTheme.cMuted(), false);
		int total = ParticlePack.totalTicks(model);
		String time = I18n.get(K + "part_tick", Math.min(tick, total), total);
		g.drawString(font, time, x0 + 4, y0 + h - 12, UiTheme.cMuted(), false);
	}

	private void addDot(List<Dot> dots, double a, double b, double c, int color, int size, int cx, int cy, double cosY, double sinY, double cosP, double sinP, double dist) {
		double x = a * cosY - c * sinY;
		double z = a * sinY + c * cosY;
		double y = b * cosP + z * sinP;
		double depth = -b * sinP + z * cosP;
		double persp = dist / Math.max(0.5, dist + depth);
		int sx = (int) Math.round(cx + x * camZoom * persp);
		int sy = (int) Math.round(cy - y * camZoom * persp);
		dots.add(new Dot(depth, sx, sy, size, color));
	}

	private void cycleColor(boolean second, int dir) {
		ParticleData.Layer l = layer();
		String cur = second ? l.color2 : l.color;
		int idx = -1;
		for (int i = 0; i < PRESET_HEX.length; i++) {
			if (PRESET_HEX[i].equalsIgnoreCase(cur) || PRESET_HEX[i].substring(1).equalsIgnoreCase(cur)) idx = i;
		}
		String next = PRESET_HEX[Math.floorMod(idx + dir, PRESET_HEX.length)];
		if (second) l.color2 = next;
		else l.color = next;
		syncAll();
	}

	private boolean pressed(double mouseX, double mouseY, int button) {
		if (button != 0 && button != 1) return false;
		int dir = button == 0 ? 1 : -1;
		if (hit(mouseX, mouseY, pvX, bodyY, pvW, bodyH) && pvW >= 60) {
			if (button == 1) {
				camYaw = 0.6F;
				camPitch = 0.45F;
				camZoom = -1;
				return true;
			}
			if (hit(mouseX, mouseY, pvX + pvW - 14, bodyY + 2, 12, 11)) {
				UiTheme.playClick();
				if (pvPaused) {
					pvStart = System.currentTimeMillis() - pvPausedTick * 50L;
					pvPaused = false;
				} else {
					pvPausedTick = previewTick();
					pvPaused = true;
				}
				return true;
			}
			pvDragging = true;
			pvLastX = mouseX;
			pvLastY = mouseY;
			return true;
		}
		if (button == 0 && hit(mouseX, mouseY, formX, bodyY, generalTabW, FIELD_H)) {
			UiTheme.playClick();
			setTab(GENERAL);
			return true;
		}
		for (int i = 0; i < model.layers.size(); i++) {
			if (button == 0 && hit(mouseX, mouseY, layerTabX(i), bodyY, TAB_LAYER_W, FIELD_H)) {
				UiTheme.playClick();
				setTab(i);
				return true;
			}
		}
		if (button == 0 && model.layers.size() < ParticleData.MAX_LAYERS && hit(mouseX, mouseY, addTabX, bodyY, TAB_LAYER_W, FIELD_H)) {
			UiTheme.playClick();
			addLayer();
			return true;
		}
		if (tab == GENERAL) {
			if (hit(mouseX, mouseY, anchorX, rowY(1), anchorW, FIELD_H)) {
				UiTheme.playClick();
				model.anchor = Math.floorMod(model.anchor + dir, ParticleData.ANCHOR_COUNT);
				setFocused(null);
				syncAll();
				return true;
			}
		} else {
			ParticleData.Layer l = layer();
			int kind = ParticleData.usesParticle(l.shape) ? ParticlePack.kind(l.particle) : ParticlePack.KIND_NONE;
			boolean colored = kind == ParticlePack.KIND_DUST || kind == ParticlePack.KIND_TRANSITION || kind == ParticlePack.KIND_COLOR;
			if (colored && hit(mouseX, mouseY, swatchX, rowY(1), 15, FIELD_H)) {
				UiTheme.playClick();
				cycleColor(false, dir);
				return true;
			}
			if (kind == ParticlePack.KIND_TRANSITION && hit(mouseX, mouseY, swatch2X, rowY(1), 15, FIELD_H)) {
				UiTheme.playClick();
				cycleColor(true, dir);
				return true;
			}
			if (hit(mouseX, mouseY, shapeX, rowY(2), shapeW, FIELD_H)) {
				UiTheme.playClick();
				l.applyShapeDefaults(l.shape + dir);
				confirmLayerDelete = false;
				camZoom = -1;
				setFocused(null);
				syncAll();
				return true;
			}
			if (ParticleData.animatable(l.shape) && hit(mouseX, mouseY, animX, rowY(2), animW, FIELD_H)) {
				UiTheme.playClick();
				l.anim = Math.floorMod(l.anim + dir, ParticleData.ANIM_COUNT);
				setFocused(null);
				syncAll();
				return true;
			}
			if (hit(mouseX, mouseY, faceX, rowY(4), faceW, FIELD_H)) {
				UiTheme.playClick();
				l.face = Math.floorMod(l.face + dir, ParticleData.FACE_COUNT);
				setFocused(null);
				syncAll();
				return true;
			}
		}
		if (button != 0) return false;
		if (hit(mouseX, mouseY, genX, footerY, genW, 20)) {
			UiTheme.playClick();
			generate(null);
			return true;
		}
		if (hit(mouseX, mouseY, listX, madeTop, LIST_W, madeRows * ROW_H)) {
			int idx = (int) ((mouseY - madeTop) / ROW_H) + madeScroll;
			if (idx < 0 || idx >= made.size()) return true;
			UiTheme.playClick();
			if (mouseX >= listX + LIST_W - 14) deleteModel(made.get(idx));
			else loadModel(made.get(idx));
			return true;
		}
		return false;
	}

	private static void nudgeBox(EditBox box, double delta, double min, double max) {
		Double cur = ParticleShapes.num(box.getValue(), -1.0E9, 1.0E9);
		double next = Mth.clamp((cur == null ? 0 : cur) + delta, min, max);
		String s = new BigDecimal(String.format(Locale.ROOT, "%.2f", next)).stripTrailingZeros().toPlainString();
		box.setValue("-0".equals(s) ? "0" : s);
	}

	private boolean scrolled(double mouseX, double mouseY, double scrollY) {
		if (scrollY == 0) return false;
		int sign = scrollY > 0 ? 1 : -1;
		int cycleDir = -sign;
		boolean shift = Minecraft.getInstance().hasShiftDown();
		if (hit(mouseX, mouseY, pvX, bodyY, pvW, bodyH) && pvW >= 60) {
			if (camZoom <= 0) return true;
			camZoom = (float) Mth.clamp(camZoom * (sign > 0 ? 1.15 : 1 / 1.15), 0.5, 400);
			return true;
		}
		if (hit(mouseX, mouseY, listX, madeTop, LIST_W, madeRows * ROW_H)) {
			madeScroll = Mth.clamp(madeScroll + cycleDir, 0, Math.max(0, made.size() - madeRows));
			return true;
		}
		if (tab == GENERAL) {
			if (hit(mouseX, mouseY, anchorX, rowY(1), anchorW, FIELD_H)) {
				model.anchor = Math.floorMod(model.anchor + cycleDir, ParticleData.ANCHOR_COUNT);
				syncAll();
				return true;
			}
			for (EditBox b : List.of(fxField, fyField, fzField)) {
				if (over(b, mouseX, mouseY)) {
					nudgeBox(b, sign * (shift ? 10 : 1), -3.0E7, 3.0E7);
					return true;
				}
			}
			return false;
		}
		ParticleData.Layer l = layer();
		if (hit(mouseX, mouseY, shapeX, rowY(2), shapeW, FIELD_H)) {
			l.applyShapeDefaults(l.shape + cycleDir);
			camZoom = -1;
			syncAll();
			return true;
		}
		if (ParticleData.animatable(l.shape) && hit(mouseX, mouseY, animX, rowY(2), animW, FIELD_H)) {
			l.anim = Math.floorMod(l.anim + cycleDir, ParticleData.ANIM_COUNT);
			syncAll();
			return true;
		}
		if (hit(mouseX, mouseY, faceX, rowY(4), faceW, FIELD_H)) {
			l.face = Math.floorMod(l.face + cycleDir, ParticleData.FACE_COUNT);
			syncAll();
			return true;
		}
		for (EditBox b : List.of(oxField, oyField, ozField)) {
			if (over(b, mouseX, mouseY)) {
				nudgeBox(b, sign * (shift ? 1 : 0.1), -64, 64);
				return true;
			}
		}
		for (EditBox b : List.of(sxField, syField, szField, sizeField)) {
			if (over(b, mouseX, mouseY)) {
				nudgeBox(b, sign * (shift ? 0.5 : 0.05), 0, 64);
				return true;
			}
		}
		if (over(speedField, mouseX, mouseY)) {
			nudgeBox(speedField, sign * (shift ? 0.1 : 0.01), 0, 10);
			return true;
		}
		if (over(spinField, mouseX, mouseY)) {
			nudgeBox(spinField, sign * (shift ? 15 : 1), -360, 360);
			return true;
		}
		for (EditBox b : List.of(countField, delayField, durField, ivField)) {
			if (over(b, mouseX, mouseY)) {
				int min = b == durField || b == ivField ? 1 : 0;
				nudgeBox(b, sign * (shift ? 10 : 1), min, b == countField ? 1000 : ParticleShapes.MAX_TICKS);
				return true;
			}
		}
		for (int i = 0; i < paramFields.length; i++) {
			EditBox b = paramFields[i];
			if (over(b, mouseX, mouseY)) {
				Double cur = ParticleShapes.num(b.getValue(), -1.0E9, 1.0E9);
				boolean whole = cur != null && cur == Math.rint(cur) && !b.getValue().contains(".");
				boolean tilt = l.shape == ParticleData.SHAPE_RING && i == 2 || l.shape == ParticleData.SHAPE_STAR && i == 3;
				nudgeBox(b, sign * (whole ? (shift ? 10 : 1) : (shift ? 1 : 0.1)), tilt ? -90 : 0, tilt ? 90 : 400);
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mouseX = event.x();
		double mouseY = event.y();
		int button = event.button();
		if (tplOpen) {
			if (button == 0 && overTplPop(mouseX, mouseY)) {
				int idx = SuggestionPopup.hitIndex(mouseX, mouseY, tplPopX(), tplPopY(), tplPopW(), ParticleData.TEMPLATE_COUNT, tplScroll);
				Integer bar = SuggestionPopup.pressBar(tplPopX(), tplPopY(), tplPopW(), ParticleData.TEMPLATE_COUNT, tplScroll, mouseX, mouseY);
				if (bar != null) tplScroll = bar;
				else if (idx >= 0) {
					UiTheme.playClick();
					applyTemplate(idx);
				}
				return true;
			}
			if (!over(tplBtn, mouseX, mouseY)) tplOpen = false;
		}
		if (button == 0 && overParticlePop(mouseX, mouseY)) {
			int total = particleHits.size();
			Integer bar = SuggestionPopup.pressBar(particleField.getX(), particlePopY(), particlePopW(), total, particleScroll, mouseX, mouseY);
			int idx = SuggestionPopup.hitIndex(mouseX, mouseY, particleField.getX(), particlePopY(), particlePopW(), total, particleScroll);
			if (bar != null) particleScroll = bar;
			else if (idx >= 0) {
				UiTheme.playClick();
				pickParticle(idx);
			}
			return true;
		}
		CommandSuggestions cs = activeCmdSuggestions();
		if (cs != null && cs.mouseClicked(event)) return true;
		boolean handled = pressed(mouseX, mouseY, button) || super.mouseClicked(event, doubleClick);
		if (button == 0 && over(particleField, mouseX, mouseY)) {
			updateParticleHits();
		} else {
			particleHits = List.of();
			particlePop = false;
		}
		refreshCmdSuggestions();
		return handled;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		double mouseX = event.x();
		double mouseY = event.y();
		int button = event.button();
		if (pvDragging && button == 0) {
			camYaw += (float) ((mouseX - pvLastX) * 0.012);
			camPitch = Mth.clamp(camPitch + (float) ((mouseY - pvLastY) * 0.012), -1.45F, 1.45F);
			pvLastX = mouseX;
			pvLastY = mouseY;
			return true;
		}
		if (button == 0 && SuggestionPopup.isDragging()) {
			if (tplOpen) tplScroll = SuggestionPopup.dragTo(mouseY);
			else particleScroll = SuggestionPopup.dragTo(mouseY);
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		int button = event.button();
		if (button == 0) {
			SuggestionPopup.endDrag();
			pvDragging = false;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (overTplPop(mouseX, mouseY)) {
			tplScroll = SuggestionPopup.scrollBy(tplScroll, ParticleData.TEMPLATE_COUNT, scrollY);
			return true;
		}
		if (overParticlePop(mouseX, mouseY)) {
			particleScroll = SuggestionPopup.scrollBy(particleScroll, particleHits.size(), scrollY);
			return true;
		}
		CommandSuggestions cs = activeCmdSuggestions();
		if (cs != null && cs.mouseScrolled(Mth.clamp(scrollY, -1.0, 1.0))) return true;
		if (scrolled(mouseX, mouseY, scrollY)) return true;
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int keyCode = event.key();
		if (tplOpen && keyCode == GLFW.GLFW_KEY_ESCAPE) {
			tplOpen = false;
			return true;
		}
		if (particleOpen()) {
			if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
				particleHits = List.of();
				particlePop = false;
				return true;
			}
			if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_TAB) {
				pickParticle(particleIdx);
				return true;
			}
			if (keyCode == GLFW.GLFW_KEY_DOWN || keyCode == GLFW.GLFW_KEY_UP) {
				particleIdx = Mth.clamp(particleIdx + (keyCode == GLFW.GLFW_KEY_DOWN ? 1 : -1), 0, particleHits.size() - 1);
				particleScroll = SuggestionPopup.keepVisible(particleIdx, particleScroll, particleHits.size());
				return true;
			}
		}
		CommandSuggestions cs = activeCmdSuggestions();
		if (cs != null && cs.keyPressed(event)) return true;
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
