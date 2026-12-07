package cn.erindax.bjmapedit.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import cn.erindax.bjmapedit.client.DatapackNet;
import cn.erindax.bjmapedit.client.EditorAccess;
import cn.erindax.bjmapedit.client.widget.FilteredEditBox;
import cn.erindax.bjmapedit.client.widget.GiveCommands;
import cn.erindax.bjmapedit.client.widget.InvPicker;
import cn.erindax.bjmapedit.client.widget.ItemNames;
import cn.erindax.bjmapedit.client.widget.ShopCompat;
import cn.erindax.bjmapedit.client.widget.StructData;
import cn.erindax.bjmapedit.client.widget.StructPack;
import cn.erindax.bjmapedit.client.widget.StructWand;
import cn.erindax.bjmapedit.client.widget.SuggestionPopup;
import cn.erindax.bjmapedit.client.widget.UiTheme;
import cn.erindax.bjmapedit.networking.DatapackOps;
import cn.erindax.bjmapedit.networking.payload.DatapackOpPayload;
import cn.erindax.bjmapedit.networking.payload.DatapackOpResultPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

public class StructEditorScreen extends Screen {
	private static final String K = "screen.bj_mapedit.";
	private static final int PAD = 8;
	private static final int ROW_H = 12;
	private static final int ENTRY_H = 18;
	private static final int FIELD_H = 16;
	private static final int FOOTER_H = 26;
	private static final int LIST_W = 100;
	private static final int OK = 0xFF7EE787;
	private static final int ERR = 0xFFFF7B72;
	private static final int WARN = 0xFFE3B341;
	private static final int HINT = 0x6E7681;
	private static final String[] TABS = {"struct_tab_select", "struct_tab_loot", "struct_tab_gen"};

	private static StructData draft;
	private static String savedJson;
	private static WeakReference<Object> draftOwner = new WeakReference<>(null);
	private static int tokenSeq;
	private static int seenRevision = -1;

	private StructData model;
	private List<String> made = new ArrayList<>();
	private final Set<String> knownFiles = new TreeSet<>();
	private boolean listed;
	private boolean opened;
	private boolean syncing;
	private boolean busy;
	private int busyTicks;
	private int phase;
	private String token = "";
	private String failKey;
	private String summary = "";
	private boolean recapture = true;
	private String loadingPath;
	private String loadingId;
	private String deletingId;
	private String confirmDelete;
	private String lastScanKey = "";
	private boolean scanFailed;
	private Component status = Component.empty();
	private int statusColor = OK;
	private int madeScroll;
	private int tab;
	private int selContainer;
	private int selEntry = -1;
	private int containerScroll;
	private int entryScroll;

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
	private int fieldX;
	private int footerY;
	private int madeTop;
	private int madeRows;
	private int saveX;
	private int saveW;
	private final int[] tabX = new int[TABS.length];
	private final int[] tabW = new int[TABS.length];
	private int biomeX;
	private int biomeW;
	private int terrainX;
	private int terrainW;
	private int heightX;
	private int heightW;
	private int cListX;
	private int cListW;
	private int cListTop;
	private int cListRows;
	private int eListX;
	private int eListW;
	private int eListTop;
	private int eListRows;

	private Button newBtn;
	private Button wandBtn;
	private Button clearSelBtn;
	private Button entitiesBtn;
	private Button recaptureBtn;
	private Button rescanBtn;
	private Button pickBtn;
	private Button addIdBtn;
	private Button applyAllBtn;
	private Button genBtn;
	private Button placeBtn;
	private Button copyBtn;

	private EditBox idField;
	private final EditBox[] corner = new EditBox[6];
	private EditBox itemField;
	private EditBox minField;
	private EditBox maxField;
	private EditBox chanceField;
	private EditBox biomeField;
	private EditBox spacingField;
	private EditBox separationField;
	private EditBox yField;

	private final InvPicker invPicker = new InvPicker();
	private List<ItemNames.Entry> itemHits = List.of();
	private int itemIdx;
	private int itemScroll;
	private boolean itemPop;

	public StructEditorScreen() {
		super(Component.translatable(K + "struct_title"));
		Object owner = Minecraft.getInstance().getConnection();
		if (draft == null || draftOwner.get() != owner) {
			draft = new StructData();
			draftOwner = new WeakReference<>(owner);
			savedJson = null;
			StructWand.clear();
			seenRevision = StructWand.revision();
		}
		model = draft;
	}

	@Override
	protected void init() {
		layout();
		pullWand();
		newBtn = button("struct_new", this::newModel, FIELD_H);
		idField = field(24, "aj_id_hint");
		FilteredEditBox.set(idField, s -> s.matches("[a-z0-9_]{0,24}"));
		idField.setResponder(s -> {
			if (!syncing) model.id = s;
		});
		for (int i = 0; i < corner.length; i++) {
			int idx = i;
			EditBox box = field(9, null);
			FilteredEditBox.set(box, s -> s.matches(StructData.COORD_PAT));
			box.setResponder(s -> {
				if (!syncing) cornerTyped(idx, s);
			});
			corner[i] = box;
		}
		wandBtn = button("struct_give_wand", this::giveWand, FIELD_H);
		clearSelBtn = button("struct_clear_sel", this::clearSelection, FIELD_H);
		entitiesBtn = button("struct_entities_off", () -> {
			model.entities = !model.entities;
			syncAll();
		}, FIELD_H);
		recaptureBtn = button("struct_recapture_on", () -> {
			recapture = !recapture;
			syncAll();
		}, FIELD_H);

		rescanBtn = button("struct_rescan", () -> rescan(true), FIELD_H);
		pickBtn = button("struct_pick_inv", () -> {
			if (container() != null) invPicker.open();
		}, FIELD_H);
		itemField = field(96, "struct_item_hint");
		itemField.setResponder(s -> {
			if (!syncing) updateItemHits();
		});
		addIdBtn = this.addRenderableWidget(Button.builder(Component.literal("+"), b -> addById()).bounds(0, 0, 16, FIELD_H).build());
		applyAllBtn = button("struct_apply_all", this::applyToAll, FIELD_H);
		minField = entryField(3, "\\d{0,3}", (e, s) -> e.min = s);
		maxField = entryField(3, "\\d{0,3}", (e, s) -> e.max = s);
		chanceField = entryField(6, "[0-9.]{0,6}", (e, s) -> e.chance = s);

		genBtn = button("struct_gen_off", () -> {
			model.gen = !model.gen;
			syncAll();
		}, FIELD_H);
		biomeField = field(256, "struct_biome_hint");
		biomeField.setResponder(s -> {
			if (!syncing) model.biomeCustom = s;
		});
		spacingField = textField(5, "\\d{0,5}", s -> model.spacing = s);
		separationField = textField(5, "\\d{0,5}", s -> model.separation = s);
		yField = textField(5, StructData.INT_PAT, s -> model.yOffset = s);

		placeBtn = button("struct_place", this::placeNow, 20);
		copyBtn = button("struct_copy", this::copyPlace, 20);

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

	private EditBox textField(int maxLength, String pattern, Consumer<String> onChange) {
		EditBox box = field(maxLength, null);
		FilteredEditBox.set(box, s -> s.matches(pattern));
		box.setResponder(s -> {
			if (!syncing) onChange.accept(s);
		});
		return box;
	}

	private interface EntrySetter {
		void set(StructData.Entry e, String value);
	}

	private EditBox entryField(int maxLength, String pattern, EntrySetter setter) {
		EditBox box = field(maxLength, null);
		FilteredEditBox.set(box, s -> s.matches(pattern));
		box.setResponder(s -> {
			StructData.Entry e = entry();
			if (!syncing && e != null) setter.set(e, s);
		});
		return box;
	}

	private Button button(String key, Runnable action, int height) {
		return this.addRenderableWidget(Button.builder(Component.translatable(K + key), b -> action.run()).bounds(0, 0, 40, height).build());
	}

	private void layout() {
		panelW = Mth.clamp(this.width - 16, 420, 560);
		panelH = Mth.clamp(this.height - 8, 240, 320);
		leftPos = (this.width - panelW) / 2;
		topPos = Math.max(4, (this.height - panelH) / 2);
		bodyY = topPos + UiTheme.HEADER_H + 6;
		bodyH = panelH - UiTheme.HEADER_H - FOOTER_H - 10;
		step = bodyH < 200 ? 18 : 20;
		listX = leftPos + PAD;
		formX = listX + LIST_W + 10;
		formW = leftPos + panelW - PAD - formX;
		footerY = topPos + panelH - FOOTER_H + 3;
		madeTop = bodyY + step + 12;
		madeRows = Math.max(3, (bodyY + bodyH - madeTop) / ROW_H);
	}

	private int rowY(int row) {
		return bodyY + step * (row + 1);
	}

	private void put(AbstractWidget w, int x, int y, int width) {
		w.setPosition(x, y);
		w.setWidth(Math.max(8, width));
	}

	private int widest(String... keys) {
		int w = 0;
		for (String key : keys) w = Math.max(w, font.width(I18n.get(K + key)));
		return w;
	}

	private int textW(Button b) {
		return font.width(b.getMessage()) + 12;
	}

	private void placeWidgets() {
		int x1 = formX + formW;
		put(newBtn, listX, bodyY, LIST_W);
		int tx = formX;
		for (int i = 0; i < TABS.length; i++) {
			tabX[i] = tx;
			tabW[i] = font.width(tabLabel(i)) + 14;
			tx += tabW[i] + 3;
		}
		int lw = widest("struct_l_id", "struct_l_a", "struct_l_b", "struct_l_biome", "struct_l_terrain", "struct_l_height", "struct_l_spacing");
		fieldX = formX + lw + 6;

		put(idField, fieldX, rowY(0), x1 - fieldX);
		for (int r = 0; r < 2; r++) {
			int gap = (x1 - fieldX) / 3;
			for (int c = 0; c < 3; c++) {
				int x = fieldX + c * gap + 9;
				put(corner[r * 3 + c], x, rowY(1 + r), (c == 2 ? x1 - x : gap - 12));
			}
		}
		int bx = formX;
		for (Button b : List.of(wandBtn, clearSelBtn, entitiesBtn)) {
			int w = textW(b);
			put(b, bx, rowY(4), w);
			bx += w + 4;
		}
		put(recaptureBtn, formX, rowY(5), textW(recaptureBtn));

		put(rescanBtn, formX, rowY(0), textW(rescanBtn));
		cListX = formX;
		cListW = Math.max(90, (formW - 6) * 2 / 5);
		cListTop = rowY(1);
		int listBottom = bodyY + bodyH - 2;
		cListRows = Math.max(2, (listBottom - cListTop) / ROW_H);
		eListX = cListX + cListW + 6;
		eListW = x1 - eListX;
		eListTop = rowY(1);
		int controlsY = listBottom - FIELD_H * 2 - 6;
		eListRows = Math.max(1, (controlsY - 4 - eListTop) / ENTRY_H);
		int pickW = textW(pickBtn);
		put(pickBtn, eListX, controlsY, pickW);
		put(addIdBtn, x1 - 16, controlsY, 16);
		put(itemField, eListX + pickW + 4, controlsY, x1 - 20 - (eListX + pickW + 4));
		int fy = controlsY + FIELD_H + 4;
		int cntLw = widest("struct_l_count");
		put(minField, eListX + cntLw + 4, fy, 22);
		put(maxField, minField.getX() + 22 + 10, fy, 22);
		int chLw = widest("struct_l_chance");
		put(chanceField, maxField.getX() + 22 + chLw + 10, fy, 30);
		int applyW = textW(applyAllBtn);
		put(applyAllBtn, x1 - applyW, rowY(0), applyW);

		put(genBtn, formX, rowY(0), textW(genBtn));
		biomeX = fieldX;
		biomeW = x1 - fieldX;
		put(biomeField, fieldX, rowY(2), x1 - fieldX);
		int unitW = font.width(I18n.get(K + "struct_unit_chunk")) + 6;
		int spLw = widest("struct_l_separation");
		int half = (x1 - fieldX - spLw - 8) / 2;
		put(spacingField, fieldX, rowY(3), half - unitW);
		put(separationField, fieldX + half + spLw + 8, rowY(3), half - unitW);
		terrainX = fieldX;
		terrainW = x1 - fieldX;
		heightX = fieldX;
		heightW = widest("struct_height_0", "struct_height_1") + 14;
		put(yField, heightX + heightW + 6 + widest("struct_l_y_0", "struct_l_y_1") + 4, rowY(5), 40);

		int rx = leftPos + panelW - PAD;
		saveW = widest("struct_save") + 18;
		saveX = rx - saveW;
		rx = saveX - 4;
		for (Button b : List.of(placeBtn, copyBtn)) {
			int w = textW(b);
			put(b, rx - w, footerY, w);
			rx -= w + 4;
		}
	}

	private String tabLabel(int i) {
		if (i == StructPack.TAB_LOOT) return I18n.get(K + TABS[i]) + " " + model.containers.size();
		return I18n.get(K + TABS[i]);
	}

	private static void setText(EditBox box, String text) {
		String v = text == null ? "" : text;
		if (box.getValue().equals(v)) return;
		box.setValue(v);
		box.moveCursorToStart(false);
	}

	private boolean mustCapture() {
		return !made.contains(model.id) || !model.selectionKey().equals(model.savedSel);
	}

	private void syncAll() {
		selContainer = model.containers.isEmpty() ? -1 : Mth.clamp(selContainer, 0, model.containers.size() - 1);
		StructData.Container c = container();
		if (c == null || selEntry >= c.entries.size()) selEntry = c == null || c.entries.isEmpty() ? -1 : c.entries.size() - 1;
		syncing = true;
		setText(idField, model.id);
		int[] v = {model.ax, model.ay, model.az, model.bx, model.by, model.bz};
		for (int i = 0; i < 6; i++) {
			boolean has = i < 3 ? model.hasA : model.hasB;
			if (!corner[i].isFocused()) setText(corner[i], has ? String.valueOf(v[i]) : "");
		}
		StructData.Entry e = entry();
		setText(minField, e == null ? "" : e.min);
		setText(maxField, e == null ? "" : e.max);
		setText(chanceField, e == null ? "" : e.chance);
		setText(biomeField, model.biomeCustom);
		setText(spacingField, model.spacing);
		setText(separationField, model.separation);
		setText(yField, model.yOffset);
		syncing = false;
		entitiesBtn.setMessage(Component.translatable(K + (model.entities ? "struct_entities_on" : "struct_entities_off")));
		boolean forced = mustCapture();
		recaptureBtn.setMessage(Component.translatable(K + (forced || recapture ? "struct_recapture_on" : "struct_recapture_off")));
		recaptureBtn.active = !forced;
		genBtn.setMessage(Component.translatable(K + (model.gen ? "struct_gen_on" : "struct_gen_off")));
		updateVisibility();
	}

	private void updateVisibility() {
		boolean sel = tab == StructPack.TAB_SELECT;
		boolean loot = tab == StructPack.TAB_LOOT;
		boolean gen = tab == StructPack.TAB_GEN;
		idField.visible = sel;
		for (EditBox b : corner) b.visible = sel;
		wandBtn.visible = sel;
		clearSelBtn.visible = sel;
		entitiesBtn.visible = sel;
		recaptureBtn.visible = sel && made.contains(model.id);
		StructData.Container c = container();
		rescanBtn.visible = loot;
		boolean hasC = loot && c != null;
		pickBtn.visible = hasC;
		itemField.visible = hasC;
		addIdBtn.visible = hasC;
		applyAllBtn.visible = hasC && model.containers.size() > 1;
		boolean hasE = hasC && entry() != null;
		minField.visible = hasE;
		maxField.visible = hasE;
		chanceField.visible = hasE;
		pickBtn.active = c != null && c.entries.size() < StructData.MAX_ENTRIES;
		addIdBtn.active = pickBtn.active;
		genBtn.visible = gen;
		biomeField.visible = gen && model.gen && model.biome == StructData.BIOME_CUSTOM;
		spacingField.visible = gen && model.gen;
		separationField.visible = gen && model.gen;
		yField.visible = gen && model.gen;
		placeWidgets();
	}

	private StructData.Container container() {
		return selContainer >= 0 && selContainer < model.containers.size() ? model.containers.get(selContainer) : null;
	}

	private StructData.Entry entry() {
		StructData.Container c = container();
		return c != null && selEntry >= 0 && selEntry < c.entries.size() ? c.entries.get(selEntry) : null;
	}

	private void setTab(int next) {
		tab = Mth.clamp(next, 0, TABS.length - 1);
		setFocused(null);
		itemHits = List.of();
		itemPop = false;
		if (tab == StructPack.TAB_LOOT && model.complete() && !model.selectionKey().equals(lastScanKey)) rescan(false);
		syncAll();
	}

	private void pullWand() {
		if (StructWand.revision() == seenRevision) return;
		seenRevision = StructWand.revision();
		BlockPos a = StructWand.a();
		BlockPos b = StructWand.b();
		if (a == null && b == null) {
			model.hasA = false;
			model.hasB = false;
			return;
		}
		model.dim = StructWand.dim();
		if (a != null) {
			model.hasA = true;
			model.ax = a.getX();
			model.ay = a.getY();
			model.az = a.getZ();
		}
		model.hasB = b != null;
		if (b != null) {
			model.bx = b.getX();
			model.by = b.getY();
			model.bz = b.getZ();
		}
	}

	private void pushWand() {
		StructWand.set(model.hasA ? new BlockPos(model.ax, model.ay, model.az) : null, model.hasB ? new BlockPos(model.bx, model.by, model.bz) : null, model.dim);
	}

	private void cornerTyped(int idx, String s) {
		boolean first = idx < 3;
		Integer[] vals = new Integer[3];
		for (int i = 0; i < 3; i++) {
			String t = corner[(first ? 0 : 3) + i].getValue().trim();
			vals[i] = t.matches("-?\\d{1,8}") ? Integer.parseInt(t) : null;
		}
		boolean ok = vals[0] != null && vals[1] != null && vals[2] != null;
		if (first) {
			model.hasA = ok;
			if (ok) {
				model.ax = vals[0];
				model.ay = vals[1];
				model.az = vals[2];
			}
		} else {
			model.hasB = ok;
			if (ok) {
				model.bx = vals[0];
				model.by = vals[1];
				model.bz = vals[2];
			}
		}
		if (model.dim.isEmpty() && this.minecraft != null && this.minecraft.level != null) model.dim = this.minecraft.level.dimension().identifier().toString();
		pushWand();
		recapture = true;
		syncAll();
	}

	private void rescan(boolean loud) {
		List<StructData.Container> found = StructPack.scan(model);
		if (found == null) {
			scanFailed = true;
			if (loud) error(K + "struct_scan_failed");
			return;
		}
		scanFailed = false;
		Map<String, StructData.Container> old = new HashMap<>();
		for (StructData.Container c : model.containers) old.put(c.x + "," + c.y + "," + c.z, c);
		model.containers.clear();
		for (StructData.Container c : found) {
			StructData.Container prev = old.get(c.x + "," + c.y + "," + c.z);
			if (prev != null) c.entries.addAll(prev.entries);
			model.containers.add(c);
		}
		lastScanKey = model.selectionKey();
		selContainer = model.containers.isEmpty() ? -1 : Mth.clamp(selContainer, 0, model.containers.size() - 1);
		containerScroll = Mth.clamp(containerScroll, 0, Math.max(0, model.containers.size() - cListRows));
		if (loud) setStatus(Component.translatable(K + "struct_scanned", model.containers.size()), OK);
		syncAll();
	}

	private void newModel() {
		confirmDelete = null;
		model = new StructData();
		model.id = suggestId();
		draft = model;
		savedJson = null;
		recapture = true;
		lastScanKey = "";
		selContainer = -1;
		selEntry = -1;
		StructWand.clear();
		seenRevision = StructWand.revision();
		tab = StructPack.TAB_SELECT;
		giveWand();
		syncAll();
	}

	private String suggestId() {
		for (int i = 1; i < 1000; i++) {
			if (!made.contains("struct_" + i)) return "struct_" + i;
		}
		return "";
	}

	private void giveWand() {
		if (!canCommand() || this.minecraft == null) return;
		if (StructWand.hasWand(this.minecraft)) {
			setStatus(Component.translatable(K + "struct_wand_have"), OK);
			return;
		}
		if (EditorAccess.sendCommands(List.of(StructWand.giveCommand()))) setStatus(Component.translatable(K + "struct_wand_given"), OK);
	}

	private void clearSelection() {
		StructWand.clear();
		seenRevision = StructWand.revision();
		model.hasA = false;
		model.hasB = false;
		syncAll();
	}

	private void addById() {
		StructData.Container c = container();
		if (c == null || c.entries.size() >= StructData.MAX_ENTRIES) return;
		String text = itemField.getValue().trim();
		String id = null;
		for (ItemNames.Entry e : ItemNames.all()) {
			if (e.name().equalsIgnoreCase(text) || e.idText().equalsIgnoreCase(text) || e.pathLower().equals(text.toLowerCase(Locale.ROOT))) {
				id = e.idText();
				break;
			}
		}
		if (id == null) {
			error(K + "struct_bad_item");
			return;
		}
		StructData.Entry e = new StructData.Entry();
		e.item = id;
		c.entries.add(e);
		selEntry = c.entries.size() - 1;
		itemField.setValue("");
		itemHits = List.of();
		itemPop = false;
		revealEntry();
		syncAll();
	}

	private void addStack(ItemStack stack) {
		StructData.Container c = container();
		if (c == null || stack.isEmpty() || c.entries.size() >= StructData.MAX_ENTRIES) return;
		StructData.Entry e = new StructData.Entry();
		boolean plain = stack.getComponentsPatch().isEmpty();
		e.item = plain ? BuiltInRegistries.ITEM.getKey(stack.getItem()).toString() : ShopCompat.stackSnbt(stack);
		int n = Mth.clamp(stack.getCount(), 1, 64);
		e.min = String.valueOf(n);
		e.max = String.valueOf(n);
		c.entries.add(e);
		selEntry = c.entries.size() - 1;
		revealEntry();
		syncAll();
	}

	private void revealEntry() {
		if (selEntry < entryScroll) entryScroll = selEntry;
		else if (selEntry >= entryScroll + eListRows) entryScroll = selEntry - eListRows + 1;
		entryScroll = Math.max(0, entryScroll);
	}

	private void applyToAll() {
		StructData.Container src = container();
		if (src == null) return;
		for (StructData.Container c : model.containers) {
			if (c == src) continue;
			c.entries.clear();
			for (StructData.Entry e : src.entries) {
				StructData.Entry copy = new StructData.Entry();
				copy.item = e.item;
				copy.min = e.min;
				copy.max = e.max;
				copy.chance = e.chance;
				c.entries.add(copy);
			}
		}
		setStatus(Component.translatable(K + "struct_applied_all", model.containers.size() - 1), OK);
	}

	private void updateItemHits() {
		String q = itemField.getValue().trim().toLowerCase(Locale.ROOT);
		if (q.isEmpty()) {
			itemHits = List.of();
			itemPop = false;
			return;
		}
		List<ItemNames.Entry> out = new ArrayList<>();
		for (ItemNames.Entry e : ItemNames.all()) {
			if (e.nameLower().contains(q) || e.idLower().contains(q)) out.add(e);
			if (out.size() >= 200) break;
		}
		itemHits = out;
		itemIdx = 0;
		itemScroll = 0;
		itemPop = true;
	}

	private boolean itemOpen() {
		return itemPop && itemField.visible && itemField.isFocused() && !itemHits.isEmpty();
	}

	private int itemPopY() {
		return SuggestionPopup.listY(itemField, itemHits.size(), this.height);
	}

	private int itemPopW() {
		return formX + formW - itemField.getX();
	}

	private boolean overItemPop(double mx, double my) {
		return itemOpen() && SuggestionPopup.contains(mx, my, itemField.getX(), itemPopY(), itemPopW(), itemHits.size());
	}

	private void pickItemHit(int idx) {
		syncing = true;
		itemField.setValue(itemHits.get(idx).idText());
		syncing = false;
		itemHits = List.of();
		itemPop = false;
		addById();
	}

	private void setStatus(Component text, int color) {
		status = text;
		statusColor = color;
	}

	private void error(String key, Object... args) {
		setStatus(Component.translatable(key, args), ERR);
	}

	private static boolean hit(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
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

	private void save() {
		if (!ready() || !canCommand()) return;
		boolean capture = mustCapture() || recapture;
		if (capture && model.complete() && !model.selectionKey().equals(lastScanKey)) rescan(false);
		StructPack.Issue issue = StructPack.problem(model, capture);
		if (issue != null) {
			tab = issue.tab();
			syncAll();
			error(K + issue.key());
			return;
		}
		confirmDelete = null;
		busy = true;
		busyTicks = 0;
		phase = 1;
		failKey = null;
		token = "bjstruct#" + (++tokenSeq);
		DatapackNet.send(DatapackOps.STRUCT_SAVE, token, StructPack.spec(model, capture));
		setStatus(Component.translatable(K + "struct_saving"), UiTheme.cMuted());
	}

	private void writeFiles(String reply) {
		summary = reply;
		model.savedSel = model.selectionKey();
		Map<String, String> files = StructPack.files(model);
		for (Map.Entry<String, String> e : files.entrySet()) {
			if (!DatapackNet.fits(e.getValue()) || !EditorAccess.fits(DatapackOpPayload.CODEC, new DatapackOpPayload(DatapackOps.WRITE, e.getKey(), e.getValue()))) {
				busy = false;
				error(K + "too_large");
				return;
			}
		}
		if (!model.gen) {
			for (String f : StructPack.worldgenFiles(model.id)) {
				if (knownFiles.contains(f)) DatapackNet.send(DatapackOps.DELETE, f, "");
			}
		}
		for (Map.Entry<String, String> e : files.entrySet()) DatapackNet.send(DatapackOps.WRITE, e.getKey(), e.getValue());
		phase = 2;
		token = "bjstruct#" + (++tokenSeq);
		DatapackNet.send(DatapackOps.RELOAD, token, StructPack.PACK);
	}

	private void finish(String errorKey) {
		busy = false;
		phase = 0;
		if (errorKey != null) {
			error(errorKey);
			return;
		}
		savedJson = model.toJson();
		if (!made.contains(model.id)) {
			made.add(model.id);
			made.sort(null);
		}
		recapture = false;
		if (EditorAccess.commandProblem() == null) EditorAccess.sendCommands(List.of(StructWand.clearCommand()));
		StructWand.clear();
		seenRevision = StructWand.revision();
		String size = "";
		try {
			var o = com.google.gson.JsonParser.parseString(summary).getAsJsonObject();
			var s = o.getAsJsonArray("size");
			size = s.get(0).getAsInt() + "×" + s.get(1).getAsInt() + "×" + s.get(2).getAsInt();
		} catch (RuntimeException ignored) {}
		if (model.gen) setStatus(Component.translatable(K + "struct_saved_gen", model.id, size), WARN);
		else setStatus(Component.translatable(K + "struct_saved", model.id, size), OK);
		syncAll();
	}

	private void placeNow() {
		if (!canCommand()) return;
		if (!made.contains(model.id)) {
			error(K + "struct_need_save");
			return;
		}
		if (EditorAccess.sendCommands(List.of("execute at @s run " + StructPack.placeCommand(model.id)))) {
			setStatus(Component.translatable(K + "struct_placed", model.id), OK);
		}
	}

	private void copyPlace() {
		if (!made.contains(model.id)) {
			error(K + "struct_need_save");
			return;
		}
		GiveCommands.copy("/" + StructPack.placeCommand(model.id));
		setStatus(Component.translatable(K + "copied"), OK);
	}

	private void loadModel(String id) {
		if (busy) {
			error(K + "aj_busy");
			return;
		}
		confirmDelete = null;
		loadingId = id;
		loadingPath = StructPack.projectFile(id);
		DatapackNet.send(DatapackOps.READ, loadingPath, "");
	}

	private void deleteModel(String id) {
		if (!ready()) return;
		if (!id.equals(confirmDelete)) {
			confirmDelete = id;
			error(K + "struct_delete_confirm", id);
			return;
		}
		confirmDelete = null;
		List<String> rest = new ArrayList<>(made);
		rest.remove(id);
		deletingId = id;
		if (rest.isEmpty()) {
			DatapackNet.send(DatapackOps.DELETE, StructPack.PACK, "");
		} else {
			List<String> paths = new ArrayList<>(StructPack.worldgenFiles(id));
			paths.add(StructPack.structureFile(id));
			paths.add(StructPack.projectFile(id));
			for (String p : paths) {
				if (knownFiles.contains(p)) DatapackNet.send(DatapackOps.DELETE, p, "");
			}
			String loot = StructPack.lootDir(id) + "/";
			for (String f : knownFiles) {
				if (f.startsWith(loot)) {
					DatapackNet.send(DatapackOps.DELETE, StructPack.lootDir(id), "");
					break;
				}
			}
		}
		made = rest;
		madeScroll = Mth.clamp(madeScroll, 0, Math.max(0, made.size() - madeRows));
		if (id.equals(model.id)) savedJson = null;
	}

	public void handleNet(DatapackOpResultPayload payload) {
		if (payload == null) return;
		int kind = payload.kind();
		String path = payload.path() == null ? "" : payload.path();
		String extra = payload.extra() == null ? "" : payload.extra();
		if (kind == DatapackOps.KIND_TREE) {
			made = StructPack.ids(extra);
			knownFiles.clear();
			for (String line : extra.split("\n")) {
				if (line.startsWith("F\t" + StructPack.PACK + "/")) knownFiles.add(line.substring(2));
			}
			listed = true;
			madeScroll = Mth.clamp(madeScroll, 0, Math.max(0, made.size() - madeRows));
			syncAll();
		} else if (kind == DatapackOps.KIND_FILE) {
			if (!path.equals(loadingPath)) return;
			loadingPath = null;
			StructData loaded = StructData.fromJson(extra);
			if (loaded == null) {
				error(K + "aj_load_failed", loadingId);
				return;
			}
			model = loaded;
			draft = model;
			savedJson = loaded.toJson();
			recapture = false;
			lastScanKey = model.selectionKey();
			selContainer = model.containers.isEmpty() ? -1 : 0;
			selEntry = -1;
			pushWand();
			seenRevision = StructWand.revision();
			tab = StructPack.TAB_SELECT;
			syncAll();
			setStatus(Component.translatable(K + "aj_loaded", loaded.id), OK);
		} else if (kind == DatapackOps.KIND_ERR) {
			String key = extra.isEmpty() ? K + "file_op_failed" : extra;
			if (loadingPath != null && path.equals(loadingPath)) {
				loadingPath = null;
				error(K + "aj_load_failed", loadingId);
			} else if (busy && path.equals(token)) {
				finish(failKey != null ? failKey : key);
			} else if (busy) {
				if (failKey == null) failKey = key;
			} else {
				deletingId = null;
				error(key);
				requestList();
			}
		} else if (kind == DatapackOps.KIND_OK) {
			if (busy && path.equals(token)) {
				if (phase == 1) writeFiles(extra);
				else finish(failKey);
			} else if (deletingId != null && (K + "deleted").equals(extra)) {
				setStatus(Component.translatable(K + "aj_deleted", deletingId), OK);
				deletingId = null;
			}
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (busy && ++busyTicks > 400) finish(K + "reload_failed");
		int before = seenRevision;
		pullWand();
		if (before != seenRevision) {
			recapture = true;
			syncAll();
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		UiTheme.drawPanel(g, leftPos, topPos, panelW, panelH);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		boolean blocked = invPicker.isOpen() || overItemPop(mouseX, mouseY);
		int mx = blocked ? -10000 : mouseX;
		int my = blocked ? -10000 : mouseY;
		super.extractRenderState(g, mx, my, partialTick);
		UiTheme.drawHeader(g, font, this.title, leftPos, topPos, panelW);
		int fy = topPos + panelH - FOOTER_H;
		g.fill(leftPos + 1, fy, leftPos + panelW - 1, fy + 1, 0xFF2B2C2D);
		drawLeftRail(g, mx, my);
		drawTabs(g, mx, my);
		if (tab == StructPack.TAB_SELECT) drawSelect(g);
		else if (tab == StructPack.TAB_LOOT) drawLoot(g, mx, my);
		else drawGen(g, mx, my);
		UiTheme.drawButton(g, font, Component.translatable(K + "struct_save"), saveX, footerY, saveW, 20, hit(mx, my, saveX, footerY, saveW, 20), !busy, true);
		drawStatus(g);
		if (itemOpen()) {
			UiTheme.pushOverlay(g);
			SuggestionPopup.draw(g, font, itemField.getX(), itemPopY(), itemPopW(), itemHits.size(), itemScroll, itemIdx, mouseX, mouseY, i -> itemHits.get(i).name() + "  " + itemHits.get(i).idText());
		}
		if (invPicker.isOpen()) invPicker.render(g, font, this.width, this.height, mouseX, mouseY);
		else if (!itemOpen()) drawTip(g, mouseX, mouseY);
	}

	private void drawLeftRail(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int x0 = listX;
		int x1 = listX + LIST_W;
		int h = madeRows * ROW_H;
		UiTheme.clipLabel(g, font, I18n.get(K + "struct_made"), x0, madeTop - 10, LIST_W, UiTheme.cMuted());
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
			g.text(font, "\u00d7", x1 - 10, y + 2, del || id.equals(confirmDelete) ? ERR : UiTheme.cMuted(), false);
		}
		UiTheme.drawThinScrollBar(g, x1 - 3, madeTop, h, madeScroll, Math.max(0, made.size() - madeRows));
	}

	private void drawTabs(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		for (int i = 0; i < TABS.length; i++) {
			boolean active = i == tab;
			boolean hover = hit(mouseX, mouseY, tabX[i], bodyY, tabW[i], FIELD_H);
			g.fill(tabX[i], bodyY, tabX[i] + tabW[i], bodyY + FIELD_H, active ? UiTheme.cAccent() : hover ? UiTheme.cButtonHover() : UiTheme.cInputBg());
			g.centeredText(font, tabLabel(i), tabX[i] + tabW[i] / 2, bodyY + 4, active ? 0xFFFFFFFF : UiTheme.cLabel());
		}
	}

	private void label(GuiGraphicsExtractor g, String key, int x, int y) {
		g.text(font, I18n.get(K + key), x, y + 4, UiTheme.cLabel(), false);
	}

	private void axis(GuiGraphicsExtractor g, EditBox box, String text) {
		g.text(font, text, box.getX() - 8, box.getY() + 4, UiTheme.cMuted(), false);
	}

	private void drawCycleBox(GuiGraphicsExtractor g, int x, int y, int w, String text, int mouseX, int mouseY) {
		boolean hover = hit(mouseX, mouseY, x, y, w, FIELD_H);
		UiTheme.drawButton(g, font, Component.empty(), x, y, w, FIELD_H, hover, true);
		int textW = Math.min(font.width(text), w - 8);
		UiTheme.clipLabel(g, font, text, x + (w - textW) / 2, y + 4, Math.max(8, w - 8), UiTheme.cButtonText());
	}

	private void paragraph(GuiGraphicsExtractor g, String key, int y, int bottom, Object... args) {
		List<FormattedCharSequence> lines = font.split(Component.translatable(K + key, args), formW);
		for (int i = 0; i < lines.size() && y + i * 11 + 9 <= bottom; i++) {
			g.text(font, lines.get(i), formX, y + i * 11, UiTheme.cMuted(), false);
		}
	}

	private void drawSelect(GuiGraphicsExtractor g) {
		label(g, "struct_l_id", formX, rowY(0));
		label(g, "struct_l_a", formX, rowY(1));
		label(g, "struct_l_b", formX, rowY(2));
		String[] ax = {"X", "Y", "Z"};
		for (int i = 0; i < 6; i++) axis(g, corner[i], ax[i % 3]);
		int[] s = model.size();
		String info;
		int color;
		if (s == null) {
			info = I18n.get(K + "struct_sel_none");
			color = UiTheme.cMuted();
		} else {
			boolean big = s[0] > StructWand.MAX_SIDE || s[1] > StructWand.MAX_SIDE || s[2] > StructWand.MAX_SIDE;
			info = I18n.get(K + (big ? "struct_sel_big" : "struct_sel_size"), s[0], s[1], s[2], (long) s[0] * s[1] * s[2], StructWand.MAX_SIDE);
			color = big ? ERR : UiTheme.cLabel();
		}
		UiTheme.clipLabel(g, font, info, formX, rowY(3) + 4, formW, color);
		if (recaptureBtn.visible) {
			int x = recaptureBtn.getX() + recaptureBtn.getWidth() + 6;
			String key = mustCapture() ? "struct_recapture_forced" : recapture ? "struct_recapture_desc_on" : "struct_recapture_desc_off";
			UiTheme.clipLabel(g, font, I18n.get(K + key), x, rowY(5) + 4, formX + formW - x, UiTheme.cMuted());
		}
		paragraph(g, "struct_select_hint", rowY(6), bodyY + bodyH);
	}

	private String blockName(String id) {
		Identifier rl = Identifier.tryParse(id);
		if (rl == null || !BuiltInRegistries.BLOCK.containsKey(rl)) return id;
		return BuiltInRegistries.BLOCK.getValue(rl).getName().getString();
	}

	private void drawLoot(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int x1 = formX + formW;
		int infoX = rescanBtn.getX() + rescanBtn.getWidth() + 6;
		int infoEnd = applyAllBtn.visible ? applyAllBtn.getX() - 4 : x1;
		UiTheme.clipLabel(g, font, I18n.get(K + "struct_loot_info", model.containers.size(), model.lootCount()), infoX, rowY(0) + 4, infoEnd - infoX, UiTheme.cMuted());
		if (model.containers.isEmpty()) {
			String key = !model.complete() ? "struct_need_sel" : scanFailed ? "struct_scan_failed" : "struct_no_containers";
			paragraph(g, key, rowY(1) + 4, bodyY + bodyH);
			return;
		}
		int h = cListRows * ROW_H;
		g.fill(cListX, cListTop, cListX + cListW, cListTop + h, UiTheme.cInputBg());
		int ox = model.minX();
		int oy = model.minY();
		int oz = model.minZ();
		for (int i = 0; i < cListRows && i + containerScroll < model.containers.size(); i++) {
			int idx = i + containerScroll;
			StructData.Container c = model.containers.get(idx);
			int y = cListTop + i * ROW_H;
			boolean hover = hit(mouseX, mouseY, cListX, y, cListW, ROW_H);
			if (idx == selContainer) g.fill(cListX, y, cListX + cListW, y + ROW_H, 0xFF21262D);
			else if (hover) g.fill(cListX, y, cListX + cListW, y + ROW_H, 0xFF191A1B);
			String n = c.entries.isEmpty() ? "" : String.valueOf(c.entries.size());
			int nw = font.width(n);
			UiTheme.clipLabel(g, font, blockName(c.block) + " " + (c.x - ox) + "," + (c.y - oy) + "," + (c.z - oz), cListX + 3, y + 2, cListW - nw - 10, UiTheme.cLabel());
			if (!n.isEmpty()) g.text(font, n, cListX + cListW - nw - 5, y + 2, OK, false);
		}
		UiTheme.drawThinScrollBar(g, cListX + cListW - 3, cListTop, h, containerScroll, Math.max(0, model.containers.size() - cListRows));

		StructData.Container c = container();
		if (c == null) return;
		int eh = eListRows * ENTRY_H;
		g.fill(eListX, eListTop, eListX + eListW, eListTop + eh, UiTheme.cInputBg());
		if (c.entries.isEmpty()) {
			List<FormattedCharSequence> lines = font.split(Component.translatable(K + "struct_no_entries"), eListW - 8);
			for (int i = 0; i < lines.size() && i * 11 + 13 <= eh; i++) g.text(font, lines.get(i), eListX + 4, eListTop + 4 + i * 11, UiTheme.cMuted(), false);
		}
		for (int i = 0; i < eListRows && i + entryScroll < c.entries.size(); i++) {
			int idx = i + entryScroll;
			StructData.Entry e = c.entries.get(idx);
			int y = eListTop + i * ENTRY_H;
			boolean hover = hit(mouseX, mouseY, eListX, y, eListW, ENTRY_H);
			if (idx == selEntry) g.fill(eListX, y, eListX + eListW, y + ENTRY_H, 0xFF21262D);
			else if (hover) g.fill(eListX, y, eListX + eListW, y + ENTRY_H, 0xFF191A1B);
			ItemStack st = StructPack.stack(e);
			if (!st.isEmpty()) g.item(st, eListX + 1, y + 1);
			String right = e.min.equals(e.max) ? e.min : e.min + "-" + e.max;
			right = right + " · " + e.chance + "%";
			int rw = font.width(right);
			boolean del = hover && mouseX >= eListX + eListW - 12;
			g.text(font, "\u00d7", eListX + eListW - 9, y + 5, del ? ERR : UiTheme.cMuted(), false);
			g.text(font, right, eListX + eListW - 14 - rw, y + 5, UiTheme.cMuted(), false);
			String name = st.isEmpty() ? e.item : st.getHoverName().getString();
			UiTheme.clipLabel(g, font, name, eListX + 20, y + 5, eListW - 38 - rw, st.isEmpty() ? ERR : UiTheme.cLabel());
		}
		UiTheme.drawThinScrollBar(g, eListX + eListW - 3, eListTop, eh, entryScroll, Math.max(0, c.entries.size() - eListRows));
		if (entry() != null) {
			int fy = minField.getY();
			label(g, "struct_l_count", eListX, fy);
			g.text(font, "-", minField.getX() + minField.getWidth() + 3, fy + 4, UiTheme.cMuted(), false);
			String cl = I18n.get(K + "struct_l_chance");
			g.text(font, cl, chanceField.getX() - font.width(cl) - 4, fy + 4, UiTheme.cLabel(), false);
			g.text(font, "%", chanceField.getX() + chanceField.getWidth() + 3, fy + 4, UiTheme.cMuted(), false);
		}
	}

	private void drawGen(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int x = genBtn.getX() + genBtn.getWidth() + 6;
		UiTheme.clipLabel(g, font, I18n.get(K + (model.gen ? "struct_gen_desc_on" : "struct_gen_desc_off")), x, rowY(0) + 4, formX + formW - x, UiTheme.cMuted());
		if (!model.gen) {
			paragraph(g, "struct_gen_hint_off", rowY(1) + 4, bodyY + bodyH);
			return;
		}
		label(g, "struct_l_biome", formX, rowY(1));
		drawCycleBox(g, biomeX, rowY(1), biomeW, I18n.get(K + "struct_biome_" + model.biome), mouseX, mouseY);
		if (model.biome != StructData.BIOME_CUSTOM) {
			UiTheme.clipLabel(g, font, StructData.BIOMES[model.biome], fieldX, rowY(2) + 4, formX + formW - fieldX, UiTheme.cMuted());
		}
		label(g, "struct_l_spacing", formX, rowY(3));
		String unit = I18n.get(K + "struct_unit_chunk");
		g.text(font, unit, spacingField.getX() + spacingField.getWidth() + 3, rowY(3) + 4, UiTheme.cMuted(), false);
		String sl = I18n.get(K + "struct_l_separation");
		g.text(font, sl, separationField.getX() - font.width(sl) - 4, rowY(3) + 4, UiTheme.cLabel(), false);
		g.text(font, unit, separationField.getX() + separationField.getWidth() + 3, rowY(3) + 4, UiTheme.cMuted(), false);
		label(g, "struct_l_terrain", formX, rowY(4));
		drawCycleBox(g, terrainX, rowY(4), terrainW, I18n.get(K + "struct_terrain_" + model.terrain), mouseX, mouseY);
		label(g, "struct_l_height", formX, rowY(5));
		drawCycleBox(g, heightX, rowY(5), heightW, I18n.get(K + "struct_height_" + model.height), mouseX, mouseY);
		String yl = I18n.get(K + "struct_l_y_" + model.height);
		g.text(font, yl, yField.getX() - font.width(yl) - 4, rowY(5) + 4, UiTheme.cLabel(), false);
		paragraph(g, "struct_gen_hint", rowY(6) + 2, bodyY + bodyH);
	}

	private void drawStatus(GuiGraphicsExtractor g) {
		String text = status.getString();
		int color = statusColor;
		if (text.isEmpty()) {
			color = UiTheme.cMuted();
			text = I18n.get(K + "struct_hint");
		}
		UiTheme.clipLabel(g, font, text, listX, footerY + 6, copyBtn.getX() - 8 - listX, color);
	}

	private void drawTip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		if (tab == StructPack.TAB_GEN && model.gen && (hit(mouseX, mouseY, biomeX, rowY(1), biomeW, FIELD_H)
			|| hit(mouseX, mouseY, terrainX, rowY(4), terrainW, FIELD_H) || hit(mouseX, mouseY, heightX, rowY(5), heightW, FIELD_H))) {
			g.setComponentTooltipForNextFrame(font, List.of(Component.translatable(K + "aj_tip_cycle")), mouseX, mouseY);
			return;
		}
		if (tab == StructPack.TAB_LOOT) {
			StructData.Container c = container();
			if (c == null) return;
			for (int i = 0; i < eListRows && i + entryScroll < c.entries.size(); i++) {
				int y = eListTop + i * ENTRY_H;
				if (hit(mouseX, mouseY, eListX, y, 18, ENTRY_H)) {
					ItemStack st = StructPack.stack(c.entries.get(i + entryScroll));
					if (!st.isEmpty()) g.setComponentTooltipForNextFrame(font, getTooltipFromItem(this.minecraft, st), mouseX, mouseY);
					return;
				}
			}
		}
	}

	private boolean pressed(double mx, double my, int button) {
		if (button != InputConstants.MOUSE_BUTTON_LEFT && button != InputConstants.MOUSE_BUTTON_RIGHT) return false;
		int dir = button == InputConstants.MOUSE_BUTTON_LEFT ? 1 : -1;
		for (int i = 0; i < TABS.length; i++) {
			if (button == InputConstants.MOUSE_BUTTON_LEFT && hit(mx, my, tabX[i], bodyY, tabW[i], FIELD_H)) {
				UiTheme.playClick();
				setTab(i);
				return true;
			}
		}
		if (tab == StructPack.TAB_GEN && model.gen) {
			if (hit(mx, my, biomeX, rowY(1), biomeW, FIELD_H)) {
				UiTheme.playClick();
				model.biome = Math.floorMod(model.biome + dir, StructData.BIOMES.length);
				syncAll();
				return true;
			}
			if (hit(mx, my, terrainX, rowY(4), terrainW, FIELD_H)) {
				UiTheme.playClick();
				model.terrain = Math.floorMod(model.terrain + dir, StructData.TERRAIN.length);
				return true;
			}
			if (hit(mx, my, heightX, rowY(5), heightW, FIELD_H)) {
				UiTheme.playClick();
				model.height = model.height == StructData.HEIGHT_SURFACE ? StructData.HEIGHT_FIXED : StructData.HEIGHT_SURFACE;
				model.yOffset = model.height == StructData.HEIGHT_FIXED ? "30" : "0";
				syncAll();
				return true;
			}
		}
		if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;
		if (!busy && hit(mx, my, saveX, footerY, saveW, 20)) {
			UiTheme.playClick();
			save();
			return true;
		}
		if (tab == StructPack.TAB_LOOT && !model.containers.isEmpty()) {
			if (hit(mx, my, cListX, cListTop, cListW, cListRows * ROW_H)) {
				int idx = (int) ((my - cListTop) / ROW_H) + containerScroll;
				if (idx >= 0 && idx < model.containers.size()) {
					UiTheme.playClick();
					selContainer = idx;
					StructData.Container c = container();
					selEntry = c.entries.isEmpty() ? -1 : 0;
					entryScroll = 0;
					syncAll();
				}
				return true;
			}
			StructData.Container c = container();
			if (c != null && hit(mx, my, eListX, eListTop, eListW, eListRows * ENTRY_H)) {
				int idx = (int) ((my - eListTop) / ENTRY_H) + entryScroll;
				if (idx >= 0 && idx < c.entries.size()) {
					UiTheme.playClick();
					if (mx >= eListX + eListW - 12) {
						c.entries.remove(idx);
						selEntry = Math.min(selEntry, c.entries.size() - 1);
					} else {
						selEntry = idx;
					}
					setFocused(null);
					syncAll();
				}
				return true;
			}
		}
		if (hit(mx, my, listX, madeTop, LIST_W, madeRows * ROW_H)) {
			int idx = (int) ((my - madeTop) / ROW_H) + madeScroll;
			if (idx < 0 || idx >= made.size()) return true;
			UiTheme.playClick();
			if (mx >= listX + LIST_W - 14) deleteModel(made.get(idx));
			else loadModel(made.get(idx));
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		int button = event.button();
		if (invPicker.isOpen()) {
			ItemStack picked = button == InputConstants.MOUSE_BUTTON_LEFT ? invPicker.stackAt(this.width, this.height, mx, my) : ItemStack.EMPTY;
			if (!picked.isEmpty()) {
				UiTheme.playClick();
				invPicker.close();
				addStack(picked);
			} else if (button == InputConstants.MOUSE_BUTTON_RIGHT || button == InputConstants.MOUSE_BUTTON_LEFT && !invPicker.inPanel(this.width, this.height, mx, my)) {
				invPicker.close();
			}
			return true;
		}
		if (button == InputConstants.MOUSE_BUTTON_LEFT && overItemPop(mx, my)) {
			int total = itemHits.size();
			Integer bar = SuggestionPopup.pressBar(itemField.getX(), itemPopY(), itemPopW(), total, itemScroll, mx, my);
			int idx = SuggestionPopup.hitIndex(mx, my, itemField.getX(), itemPopY(), itemPopW(), total, itemScroll);
			if (bar != null) itemScroll = bar;
			else if (idx >= 0) {
				UiTheme.playClick();
				pickItemHit(idx);
			}
			return true;
		}
		boolean handled = pressed(mx, my, button) || super.mouseClicked(event, doubleClick);
		if (!(button == InputConstants.MOUSE_BUTTON_LEFT && itemField.visible && itemField.isMouseOver(mx, my))) {
			itemHits = List.of();
			itemPop = false;
		}
		return handled;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		double my = event.y();
		int button = event.button();
		if (button == InputConstants.MOUSE_BUTTON_LEFT && SuggestionPopup.isDragging()) {
			itemScroll = SuggestionPopup.dragTo(my);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		int button = event.button();
		if (button == InputConstants.MOUSE_BUTTON_LEFT) SuggestionPopup.endDrag();
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		if (invPicker.isOpen()) return true;
		if (overItemPop(mx, my)) {
			itemScroll = SuggestionPopup.scrollBy(itemScroll, itemHits.size(), scrollY);
			return true;
		}
		int dir = scrollY > 0 ? -1 : 1;
		if (hit(mx, my, listX, madeTop, LIST_W, madeRows * ROW_H)) {
			madeScroll = Mth.clamp(madeScroll + dir, 0, Math.max(0, made.size() - madeRows));
			return true;
		}
		if (tab == StructPack.TAB_LOOT) {
			if (hit(mx, my, cListX, cListTop, cListW, cListRows * ROW_H)) {
				containerScroll = Mth.clamp(containerScroll + dir, 0, Math.max(0, model.containers.size() - cListRows));
				return true;
			}
			StructData.Container c = container();
			if (c != null && hit(mx, my, eListX, eListTop, eListW, eListRows * ENTRY_H)) {
				entryScroll = Mth.clamp(entryScroll + dir, 0, Math.max(0, c.entries.size() - eListRows));
				return true;
			}
		}
		if (tab == StructPack.TAB_GEN && model.gen) {
			if (hit(mx, my, biomeX, rowY(1), biomeW, FIELD_H)) {
				model.biome = Math.floorMod(model.biome + dir, StructData.BIOMES.length);
				syncAll();
				return true;
			}
			if (hit(mx, my, terrainX, rowY(4), terrainW, FIELD_H)) {
				model.terrain = Math.floorMod(model.terrain + dir, StructData.TERRAIN.length);
				return true;
			}
		}
		return super.mouseScrolled(mx, my, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int keyCode = event.key();
		if (invPicker.isOpen()) {
			if (keyCode == InputConstants.KEY_ESCAPE) invPicker.close();
			return true;
		}
		if (itemOpen()) {
			if (keyCode == InputConstants.KEY_ESCAPE) {
				itemHits = List.of();
				itemPop = false;
				return true;
			}
			if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER || keyCode == InputConstants.KEY_TAB) {
				pickItemHit(itemIdx);
				return true;
			}
			if (keyCode == InputConstants.KEY_DOWN || keyCode == InputConstants.KEY_UP) {
				itemIdx = Mth.clamp(itemIdx + (keyCode == InputConstants.KEY_DOWN ? 1 : -1), 0, itemHits.size() - 1);
				itemScroll = SuggestionPopup.keepVisible(itemIdx, itemScroll, itemHits.size());
				return true;
			}
		}
		if (itemField.visible && itemField.isFocused() && (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER)) {
			addById();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (invPicker.isOpen()) return true;
		return super.charTyped(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
