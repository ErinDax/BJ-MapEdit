package cn.erindax.bjmapedit.client.screen;

import cn.erindax.bjmapedit.client.DatapackNet;
import cn.erindax.bjmapedit.client.EditorAccess;
import cn.erindax.bjmapedit.client.widget.CameraData;
import cn.erindax.bjmapedit.client.widget.CameraPack;
import cn.erindax.bjmapedit.client.widget.CameraTool;
import cn.erindax.bjmapedit.client.widget.GiveCommands;
import cn.erindax.bjmapedit.client.widget.UiTheme;
import cn.erindax.bjmapedit.networking.DatapackOps;
import cn.erindax.bjmapedit.networking.payload.DatapackOpPayload;
import cn.erindax.bjmapedit.networking.payload.DatapackOpResultPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;

import java.lang.ref.WeakReference;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

public class CameraEditorScreen extends Screen {
	private static final String K = "screen.bj_mapedit.";
	private static final int PAD = 8;
	private static final int ROW_H = 12;
	private static final int FIELD_H = 16;
	private static final int FOOTER_H = 26;
	private static final int LIST_W = 96;
	private static final int OK = 0xFF7EE787;
	private static final int ERR = 0xFFFF7B72;
	private static final int HINT = 0x6E7681;

	private static CameraData draft;
	private static String generatedJson;
	private static WeakReference<Object> draftOwner = new WeakReference<>(null);
	private static int tokenSeq;
	private static int recEvery = 5;

	private CameraData model;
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
	private Component status = Component.empty();
	private int statusColor = OK;
	private int madeScroll;
	private int keyScroll;
	private int sel;

	private int panelW;
	private int panelH;
	private int leftPos;
	private int topPos;
	private int bodyY;
	private int bodyH;
	private int step;
	private int listX;
	private int madeTop;
	private int madeRows;
	private int colA;
	private int colAW;
	private int colB;
	private int colBW;
	private int fieldA;
	private int fieldB;
	private int footerY;
	private int pathX;
	private int pathW;
	private int endX;
	private int endW;
	private int easeX;
	private int easeW;
	private int keysTop;
	private int keyRows;

	private Button newBtn;
	private Button delKeyBtn;
	private Button setHereBtn;
	private Button gotoBtn;
	private Button upBtn;
	private Button downBtn;
	private Button addBtn;
	private Button recBtn;
	private Button showBtn;
	private Button genBtn;
	private Button copyBtn;
	private Button playBtn;
	private Button stopBtn;
	private EditBox idField;
	private EditBox startField;
	private EditBox endField;
	private EditBox nextField;
	private EditBox xField;
	private EditBox yField;
	private EditBox zField;
	private EditBox yawField;
	private EditBox pitchField;
	private EditBox timeField;
	private EditBox holdField;
	private EditBox recField;

	public CameraEditorScreen() {
		super(Component.translatable(K + "cam_title"));
		Object owner = Minecraft.getInstance().getConnection();
		if (draft == null || draftOwner.get() != owner) {
			draft = new CameraData();
			draftOwner = new WeakReference<>(owner);
			generatedJson = null;
		}
		model = draft;
		if (CameraTool.stopRecording()) {
			sel = Math.max(0, model.keys.size() - 1);
			setStatus(Component.translatable(K + "cam_rec_done", model.keys.size()), OK);
		}
	}

	@Override
	protected void init() {
		layout();
		newBtn = button("part_new", this::newModel);
		idField = field(24, "aj_id_hint");
		idField.setFilter(s -> s.matches("[a-z0-9_]{0,24}"));
		idField.setResponder(s -> {
			if (!syncing) model.id = s;
		});
		startField = field(1024, "part_cmd_hint");
		startField.setResponder(s -> {
			if (!syncing) model.startCmd = s;
		});
		endField = field(1024, "part_cmd_hint");
		endField.setResponder(s -> {
			if (!syncing) model.endCmd = s;
		});
		nextField = field(24, "cam_next_hint");
		nextField.setFilter(s -> s.matches("[a-z0-9_]{0,24}"));
		nextField.setResponder(s -> {
			if (!syncing) model.next = s;
		});
		xField = numField(v -> key().x = v);
		yField = numField(v -> key().y = v);
		zField = numField(v -> key().z = v);
		yawField = numField(v -> key().yaw = v);
		pitchField = numField(v -> key().pitch = Mth.clamp(v, -90, 90));
		timeField = intField(v -> key().time = Mth.clamp(v, 1, CameraData.MAX_SEGMENT));
		holdField = intField(v -> key().hold = Mth.clamp(v, 0, CameraData.MAX_SEGMENT));
		recField = field(3, null);
		recField.setFilter(s -> s.matches("\\d{0,3}"));
		recField.setResponder(s -> {
			try {
				recEvery = Mth.clamp(Integer.parseInt(s), 1, 200);
			} catch (NumberFormatException ignored) {}
		});
		delKeyBtn = button("cam_del_key", this::deleteKey);
		setHereBtn = button("cam_set_here", this::setHere);
		gotoBtn = button("cam_goto", this::gotoKey);
		upBtn = button("cam_up", () -> moveKey(-1));
		downBtn = button("cam_down", () -> moveKey(1));
		addBtn = button("cam_add_here", this::addHere);
		recBtn = button("cam_record", this::record);
		showBtn = button("cam_show_on", this::toggleShow);
		genBtn = button("aj_generate", () -> generate(null));
		copyBtn = button("part_copy_call", this::copyCall);
		playBtn = button("part_play", this::playNow);
		stopBtn = button("part_stop", this::stopNow);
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

	private interface DoubleSetter {
		void set(double v);
	}

	private EditBox numField(DoubleSetter setter) {
		EditBox box = field(14, null);
		box.setFilter(s -> s.matches("-?[0-9.]{0,12}"));
		box.setResponder(s -> {
			if (syncing || key() == null) return;
			try {
				double v = Double.parseDouble(s);
				if (Double.isFinite(v)) setter.set(v);
			} catch (NumberFormatException ignored) {}
		});
		return box;
	}

	private EditBox intField(Consumer<Integer> setter) {
		EditBox box = field(4, null);
		box.setFilter(s -> s.matches("\\d{0,4}"));
		box.setResponder(s -> {
			if (syncing || key() == null) return;
			try {
				setter.accept(Integer.parseInt(s));
			} catch (NumberFormatException ignored) {}
		});
		return box;
	}

	private Button button(String key, Runnable action) {
		return this.addRenderableWidget(Button.builder(Component.translatable(K + key), b -> action.run()).bounds(0, 0, 40, FIELD_H).build());
	}

	private CameraData.Key key() {
		return sel >= 0 && sel < model.keys.size() ? model.keys.get(sel) : null;
	}

	private void layout() {
		panelW = Mth.clamp(this.width - 16, 460, 600);
		panelH = Mth.clamp(this.height - 8, 250, 320);
		leftPos = (this.width - panelW) / 2;
		topPos = Math.max(4, (this.height - panelH) / 2);
		bodyY = topPos + UiTheme.HEADER_H + 6;
		bodyH = panelH - UiTheme.HEADER_H - FOOTER_H - 10;
		step = bodyH < 210 ? 18 : 20;
		listX = leftPos + PAD;
		madeTop = bodyY + step + 12;
		madeRows = Math.max(3, (bodyY + bodyH - madeTop) / ROW_H);
		colA = listX + LIST_W + 8;
		int inner = leftPos + panelW - PAD - colA;
		colAW = (int) (inner * 0.52);
		colB = colA + colAW + 10;
		colBW = leftPos + panelW - PAD - colB;
		footerY = topPos + panelH - FOOTER_H + 3;
		keysTop = rowY(5) + 12;
		keyRows = Math.max(2, (bodyY + bodyH - 2 - keysTop) / ROW_H);
	}

	private int rowY(int r) {
		return bodyY + step * r;
	}

	private void put(AbstractWidget w, int x, int y, int width) {
		w.setPosition(x, y);
		w.setWidth(Math.max(8, width));
	}

	private int widest(String... keys) {
		int w = 0;
		for (String k : keys) w = Math.max(w, font.width(I18n.get(K + k)));
		return w;
	}

	private void placeWidgets() {
		put(newBtn, listX, bodyY, LIST_W);
		int a1 = colA + colAW;
		fieldA = colA + widest("part_l_id", "cam_l_path", "part_l_start", "part_l_end", "cam_l_next") + 6;
		put(idField, fieldA, rowY(0), a1 - fieldA);
		pathX = fieldA;
		pathW = widest("cam_path_0", "cam_path_1") + 12;
		endW = widest("cam_end_0", "cam_end_1") + 12;
		endX = a1 - endW;
		put(startField, fieldA, rowY(2), a1 - fieldA);
		put(endField, fieldA, rowY(3), a1 - fieldA);
		put(nextField, fieldA, rowY(4), a1 - fieldA);

		int b1 = colB + colBW;
		int delW = widest("cam_del_key") + 12;
		put(delKeyBtn, b1 - delW, rowY(0), delW);
		int third = colBW / 3;
		put(xField, colB + 9, rowY(1), third - 12);
		put(yField, colB + third + 9, rowY(1), third - 12);
		put(zField, colB + 2 * third + 9, rowY(1), b1 - (colB + 2 * third + 9));
		fieldB = colB + widest("cam_l_yaw", "cam_l_time", "cam_l_ease") + 4;
		int half = colBW / 2;
		int lb = widest("cam_l_pitch", "cam_l_hold") + 4;
		put(yawField, fieldB, rowY(2), colB + half - 4 - fieldB);
		put(pitchField, colB + half + lb, rowY(2), b1 - (colB + half + lb));
		int unit = font.width(I18n.get(K + "aj_unit_tick")) + 3;
		put(timeField, fieldB, rowY(3), colB + half - 4 - unit - fieldB);
		put(holdField, colB + half + lb, rowY(3), b1 - unit - (colB + half + lb));
		easeX = fieldB;
		easeW = Math.min(b1 - fieldB, widest("cam_ease_0", "cam_ease_1", "cam_ease_2", "cam_ease_3") + 14);
		put(setHereBtn, colB, rowY(5), half - 2);
		put(gotoBtn, colB + half + 2, rowY(5), colBW - half - 2);
		put(upBtn, colB, rowY(6), half - 2);
		put(downBtn, colB + half + 2, rowY(6), colBW - half - 2);
		put(addBtn, colB, rowY(7), half - 2);
		int everyW = font.width(I18n.get(K + "cam_l_every")) + 4;
		int recW = colBW - half - 2 - everyW - 26 - unit;
		put(recBtn, colB + half + 2, rowY(7), recW);
		put(recField, colB + half + 2 + recW + everyW, rowY(7), 24);
		put(showBtn, colB, rowY(8), colBW);

		int bx = leftPos + panelW - PAD;
		for (Button b : List.of(genBtn, stopBtn, playBtn, copyBtn)) {
			int w = font.width(b.getMessage()) + 14;
			b.setHeight(20);
			put(b, bx - w, footerY, w);
			bx -= w + 4;
		}
	}

	private static String num(double v) {
		String s = new BigDecimal(String.format(Locale.ROOT, "%.2f", v)).stripTrailingZeros().toPlainString();
		return "-0".equals(s) ? "0" : s;
	}

	private static void setText(EditBox box, String text) {
		if (box.getValue().equals(text)) return;
		box.setValue(text);
		box.moveCursorToStart(false);
	}

	private void syncAll() {
		sel = Mth.clamp(sel, 0, Math.max(0, model.keys.size() - 1));
		syncing = true;
		setText(idField, model.id);
		setText(startField, model.startCmd);
		setText(endField, model.endCmd);
		setText(nextField, model.next);
		setText(recField, String.valueOf(recEvery));
		CameraData.Key k = key();
		if (k != null) {
			setText(xField, num(k.x));
			setText(yField, num(k.y));
			setText(zField, num(k.z));
			setText(yawField, num(k.yaw));
			setText(pitchField, num(k.pitch));
			setText(timeField, String.valueOf(k.time));
			setText(holdField, String.valueOf(k.hold));
		}
		syncing = false;
		boolean has = k != null;
		for (AbstractWidget w : List.of(delKeyBtn, xField, yField, zField, yawField, pitchField, holdField, setHereBtn, gotoBtn, upBtn, downBtn)) w.visible = has;
		timeField.visible = has && sel > 0;
		upBtn.active = sel > 0;
		downBtn.active = sel < model.keys.size() - 1;
		addBtn.active = model.keys.size() < CameraData.MAX_KEYS;
		recBtn.active = model.keys.size() < CameraData.MAX_KEYS;
		if (CameraTool.showing()) CameraTool.show(model);
		showBtn.setMessage(Component.translatable(K + (CameraTool.showing() ? "cam_show_on" : "cam_show_off")));
		keyScroll = Mth.clamp(keyScroll, 0, Math.max(0, model.keys.size() - keyRows));
	}

	private void reveal() {
		if (sel < keyScroll) keyScroll = sel;
		if (sel >= keyScroll + keyRows) keyScroll = sel - keyRows + 1;
	}

	private void newModel() {
		confirmDelete = null;
		model = new CameraData();
		for (int i = 1; i < 1000; i++) {
			if (!made.contains("cam_" + i)) {
				model.id = "cam_" + i;
				break;
			}
		}
		draft = model;
		generatedJson = null;
		sel = 0;
		keyScroll = 0;
		setStatus(Component.empty(), OK);
		syncAll();
	}

	private void addHere() {
		CameraData.Key k = CameraTool.here(Minecraft.getInstance());
		if (k == null || model.keys.size() >= CameraData.MAX_KEYS) return;
		int at = model.keys.isEmpty() ? 0 : sel + 1;
		model.keys.add(at, k);
		sel = at;
		reveal();
		setFocused(null);
		syncAll();
	}

	private void setHere() {
		CameraData.Key k = key();
		CameraData.Key here = CameraTool.here(Minecraft.getInstance());
		if (k == null || here == null) return;
		k.x = here.x;
		k.y = here.y;
		k.z = here.z;
		k.yaw = here.yaw;
		k.pitch = here.pitch;
		setFocused(null);
		syncAll();
	}

	private void gotoKey() {
		CameraData.Key k = key();
		if (k == null || !canCommand()) return;
		EditorAccess.sendCommands(List.of("tp @s " + num(k.x) + " " + num(k.y - 1.62) + " " + num(k.z) + " " + num(k.yaw) + " " + num(k.pitch)));
	}

	private void moveKey(int dir) {
		int to = sel + dir;
		if (key() == null || to < 0 || to >= model.keys.size()) return;
		CameraData.Key k = model.keys.remove(sel);
		model.keys.add(to, k);
		sel = to;
		reveal();
		syncAll();
	}

	private void deleteKey() {
		if (key() == null) return;
		model.keys.remove(sel);
		sel = Math.max(0, sel - 1);
		setFocused(null);
		syncAll();
	}

	private void record() {
		CameraTool.startRecording(model, recEvery);
		if (this.minecraft != null) {
			this.minecraft.setScreen(null);
			if (this.minecraft.player != null) this.minecraft.player.displayClientMessage(Component.translatable(K + "cam_rec_start"), false);
		}
	}

	private void toggleShow() {
		CameraTool.show(CameraTool.showing() ? null : model);
		syncAll();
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

	private void generate(Runnable then) {
		if (!ready()) return;
		String bad = CameraPack.problem(model);
		if (bad != null) {
			error(K + bad);
			return;
		}
		confirmDelete = null;
		String json = model.toJson();
		Set<String> ids = new TreeSet<>(made);
		ids.add(model.id);
		Map<String, String> files = new LinkedHashMap<>(CameraPack.globalFiles(ids));
		files.putAll(CameraPack.effectFiles(model));
		files.put(CameraPack.projectFile(model.id), json);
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
		token = "bjcam#" + (++tokenSeq);
		String stalePrefix = CameraPack.effectDir(model.id) + "/";
		for (String old : knownFiles) {
			if (old.startsWith(stalePrefix) && old.endsWith(".mcfunction") && !files.containsKey(old)) DatapackNet.send(DatapackOps.WRITE, old, "");
		}
		for (Map.Entry<String, String> e : files.entrySet()) DatapackNet.send(DatapackOps.WRITE, e.getKey(), e.getValue());
		DatapackNet.send(DatapackOps.RELOAD, token, CameraPack.PACK);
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
		knownFiles.addAll(CameraPack.effectFiles(model).keySet());
		setStatus(Component.translatable(K + "aj_generated", pendingId), OK);
		if (then != null) then.run();
	}

	private void whenGenerated(Runnable action) {
		if (!ready()) return;
		if (model.toJson().equals(generatedJson) && made.contains(model.id)) action.run();
		else generate(action);
	}

	private void copyCall() {
		String id = model.id;
		whenGenerated(() -> {
			GiveCommands.copy("/" + CameraPack.callCommand(id));
			setStatus(Component.translatable(K + "copied"), OK);
		});
	}

	private void playNow() {
		if (!canCommand()) return;
		String id = model.id;
		whenGenerated(() -> {
			if (this.minecraft != null) this.minecraft.setScreen(null);
			EditorAccess.sendCommands(List.of(CameraPack.callCommand(id)));
		});
	}

	private void stopNow() {
		if (!canCommand() || !made.contains(model.id)) return;
		if (EditorAccess.sendCommands(List.of(CameraPack.stopCommand(model.id)))) setStatus(Component.translatable(K + "part_stopped", model.id), OK);
	}

	private void loadModel(String id) {
		if (busy) {
			error(K + "aj_busy");
			return;
		}
		confirmDelete = null;
		loadingId = id;
		loadingPath = CameraPack.projectFile(id);
		DatapackNet.send(DatapackOps.READ, loadingPath, "");
	}

	private void deleteModel(String id) {
		if (!ready()) return;
		if (!id.equals(confirmDelete)) {
			confirmDelete = id;
			error(K + "cam_delete_confirm", id);
			return;
		}
		confirmDelete = null;
		if (EditorAccess.commandProblem() == null) EditorAccess.sendCommands(List.of(CameraPack.stopCommand(id)));
		List<String> rest = new ArrayList<>(made);
		rest.remove(id);
		deletingId = id;
		if (rest.isEmpty()) {
			DatapackNet.send(DatapackOps.DELETE, CameraPack.PACK, "");
		} else {
			for (Map.Entry<String, String> e : CameraPack.globalFiles(rest).entrySet()) DatapackNet.send(DatapackOps.WRITE, e.getKey(), e.getValue());
			DatapackNet.send(DatapackOps.DELETE, CameraPack.effectDir(id), "");
			DatapackNet.send(DatapackOps.DELETE, CameraPack.mainFile(id), "");
			DatapackNet.send(DatapackOps.DELETE, CameraPack.projectFile(id), "");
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
			made = CameraPack.ids(extra);
			knownFiles.clear();
			String filePrefix = "F\t" + CameraPack.PACK + "/";
			for (String line : extra.split("\n")) {
				if (line.startsWith(filePrefix)) knownFiles.add(line.substring(2));
			}
			listed = true;
			if (!made.contains(model.id)) generatedJson = null;
			madeScroll = Mth.clamp(madeScroll, 0, Math.max(0, made.size() - madeRows));
		} else if (kind == DatapackOps.KIND_FILE) {
			if (!path.equals(loadingPath)) return;
			loadingPath = null;
			CameraData loaded = CameraData.fromJson(extra);
			if (loaded == null) {
				error(K + "aj_load_failed", loadingId);
				return;
			}
			model = loaded;
			draft = model;
			sel = 0;
			keyScroll = 0;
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

	private void label(GuiGraphics g, String key, int x, int y) {
		g.drawString(font, I18n.get(K + key), x, y + 4, UiTheme.cLabel(), false);
	}

	private void drawCycleBox(GuiGraphics g, int x, int y, int w, String text, int mouseX, int mouseY) {
		UiTheme.drawButton(g, font, Component.empty(), x, y, w, FIELD_H, hit(mouseX, mouseY, x, y, w, FIELD_H), true);
		int textW = Math.min(font.width(text), w - 8);
		UiTheme.clipLabel(g, font, text, x + (w - textW) / 2, y + 4, Math.max(8, w - 8), UiTheme.cButtonText());
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		UiTheme.drawHeader(g, font, this.title, leftPos, topPos, panelW);
		int fy = topPos + panelH - FOOTER_H;
		g.fill(leftPos + 1, fy, leftPos + panelW - 1, fy + 1, 0xFF2B2C2D);
		drawLeftRail(g, mouseX, mouseY);
		drawColA(g, mouseX, mouseY);
		drawColB(g, mouseX, mouseY);
		String text = status.getString();
		int color = statusColor;
		if (text.isEmpty()) {
			color = UiTheme.cMuted();
			text = I18n.get(K + "cam_hint");
		}
		UiTheme.clipLabel(g, font, text, listX, footerY + 6, copyBtn.getX() - 8 - listX, color);
		if (hit(mouseX, mouseY, pathX, rowY(1), pathW, FIELD_H) || hit(mouseX, mouseY, endX, rowY(1), endW, FIELD_H)
			|| key() != null && hit(mouseX, mouseY, easeX, rowY(4), easeW, FIELD_H)) {
			g.setComponentTooltipForNextFrame(font, List.of(Component.translatable(K + "aj_tip_cycle")), mouseX, mouseY);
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

	private void drawColA(GuiGraphics g, int mouseX, int mouseY) {
		label(g, "part_l_id", colA, rowY(0));
		label(g, "cam_l_path", colA, rowY(1));
		drawCycleBox(g, pathX, rowY(1), pathW, I18n.get(K + "cam_path_" + model.path), mouseX, mouseY);
		String el = I18n.get(K + "cam_l_end");
		g.drawString(font, el, endX - font.width(el) - 4, rowY(1) + 4, UiTheme.cLabel(), false);
		drawCycleBox(g, endX, rowY(1), endW, I18n.get(K + "cam_end_" + model.end), mouseX, mouseY);
		label(g, "part_l_start", colA, rowY(2));
		label(g, "part_l_end", colA, rowY(3));
		label(g, "cam_l_next", colA, rowY(4));
		int ticks = model.totalTicks();
		String info = I18n.get(K + "cam_keys_info", model.keys.size(), ticks, num(ticks / 20.0));
		UiTheme.clipLabel(g, font, info, colA, rowY(5) + 2, colAW, ticks > CameraData.MAX_TICKS ? ERR : UiTheme.cMuted());
		int x1 = colA + colAW;
		int h = keyRows * ROW_H;
		g.fill(colA, keysTop, x1, keysTop + h, UiTheme.cInputBg());
		if (model.keys.isEmpty()) {
			UiTheme.clipLabel(g, font, I18n.get(K + "cam_no_keys_hint"), colA + 4, keysTop + 2, colAW - 8, UiTheme.cMuted());
			return;
		}
		for (int i = 0; i < keyRows && i + keyScroll < model.keys.size(); i++) {
			int idx = i + keyScroll;
			CameraData.Key k = model.keys.get(idx);
			int y = keysTop + i * ROW_H;
			if (idx == sel) g.fill(colA, y, x1, y + ROW_H, 0xFF21262D);
			else if (hit(mouseX, mouseY, colA, y, colAW, ROW_H)) g.fill(colA, y, x1, y + ROW_H, 0xFF191A1B);
			String head = (idx + 1) + "";
			g.drawString(font, head, colA + 3, y + 2, UiTheme.cMuted(), false);
			String body = num(k.x) + " " + num(k.y) + " " + num(k.z);
			String tail = idx == 0 ? "" : k.time + "t";
			int tw = font.width(tail);
			UiTheme.clipLabel(g, font, body, colA + 20, y + 2, colAW - 28 - tw, UiTheme.cLabel());
			g.drawString(font, tail, x1 - tw - 5, y + 2, UiTheme.cMuted(), false);
		}
		UiTheme.drawThinScrollBar(g, x1 - 3, keysTop, h, keyScroll, Math.max(0, model.keys.size() - keyRows));
	}

	private void drawColB(GuiGraphics g, int mouseX, int mouseY) {
		CameraData.Key k = key();
		int b1 = colB + colBW;
		String unit = I18n.get(K + "aj_unit_tick");
		if (k != null) {
			UiTheme.clipLabel(g, font, I18n.get(K + "cam_key_n", sel + 1), colB, rowY(0) + 4, delKeyBtn.getX() - 4 - colB, UiTheme.cLabel());
			g.drawString(font, "X", xField.getX() - 8, rowY(1) + 4, UiTheme.cMuted(), false);
			g.drawString(font, "Y", yField.getX() - 8, rowY(1) + 4, UiTheme.cMuted(), false);
			g.drawString(font, "Z", zField.getX() - 8, rowY(1) + 4, UiTheme.cMuted(), false);
			label(g, "cam_l_yaw", colB, rowY(2));
			String pl = I18n.get(K + "cam_l_pitch");
			g.drawString(font, pl, pitchField.getX() - font.width(pl) - 4, rowY(2) + 4, UiTheme.cLabel(), false);
			if (sel > 0) {
				label(g, "cam_l_time", colB, rowY(3));
				g.drawString(font, unit, timeField.getX() + timeField.getWidth() + 3, rowY(3) + 4, UiTheme.cMuted(), false);
			} else {
				UiTheme.clipLabel(g, font, I18n.get(K + "cam_first_hint"), colB, rowY(3) + 4, holdField.getX() - colB - 40, UiTheme.cMuted());
			}
			String hl = I18n.get(K + "cam_l_hold");
			g.drawString(font, hl, holdField.getX() - font.width(hl) - 4, rowY(3) + 4, UiTheme.cLabel(), false);
			g.drawString(font, unit, holdField.getX() + holdField.getWidth() + 3, rowY(3) + 4, UiTheme.cMuted(), false);
			if (sel > 0) {
				label(g, "cam_l_ease", colB, rowY(4));
				drawCycleBox(g, easeX, rowY(4), easeW, I18n.get(K + "cam_ease_" + k.ease), mouseX, mouseY);
			}
		} else {
			UiTheme.clipLabel(g, font, I18n.get(K + "cam_pick_hint"), colB, rowY(0) + 4, colBW, UiTheme.cMuted());
		}
		String every = I18n.get(K + "cam_l_every");
		g.drawString(font, every, recField.getX() - font.width(every) - 2, rowY(7) + 4, UiTheme.cLabel(), false);
		g.drawString(font, unit, recField.getX() + recField.getWidth() + 3, rowY(7) + 4, UiTheme.cMuted(), false);
		String id = CameraData.validId(model.id) ? model.id : "<id>";
		int y = rowY(9) + 2;
		int maxY = bodyY + bodyH;
		String[] lines = {
			I18n.get(K + "cam_call_hint"), "  execute as @p run " + CameraPack.callCommand(id),
			I18n.get(K + "part_stop_hint"), "  " + CameraPack.stopCommand(id)
		};
		for (int i = 0; i < lines.length && y + 9 <= maxY; i++, y += 11) {
			UiTheme.clipLabel(g, font, lines[i], colB, y, b1 - colB, i % 2 == 0 ? UiTheme.cMuted() : UiTheme.cLabel());
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		int button = event.button();
		if (button == 0 || button == 1) {
			int dir = button == 0 ? 1 : -1;
			if (hit(mx, my, pathX, rowY(1), pathW, FIELD_H)) {
				UiTheme.playClick();
				model.path = Math.floorMod(model.path + dir, CameraData.PATH_COUNT);
				return true;
			}
			if (hit(mx, my, endX, rowY(1), endW, FIELD_H)) {
				UiTheme.playClick();
				model.end = Math.floorMod(model.end + dir, CameraData.END_COUNT);
				return true;
			}
			CameraData.Key k = key();
			if (k != null && sel > 0 && hit(mx, my, easeX, rowY(4), easeW, FIELD_H)) {
				UiTheme.playClick();
				k.ease = Math.floorMod(k.ease + dir, CameraData.EASE_COUNT);
				return true;
			}
		}
		if (button == 0 && hit(mx, my, colA, keysTop, colAW, keyRows * ROW_H)) {
			int idx = (int) ((my - keysTop) / ROW_H) + keyScroll;
			if (idx >= 0 && idx < model.keys.size()) {
				UiTheme.playClick();
				sel = idx;
				setFocused(null);
				syncAll();
			}
			return true;
		}
		if (button == 0 && hit(mx, my, listX, madeTop, LIST_W, madeRows * ROW_H)) {
			int idx = (int) ((my - madeTop) / ROW_H) + madeScroll;
			if (idx >= 0 && idx < made.size()) {
				UiTheme.playClick();
				if (mx >= listX + LIST_W - 14) deleteModel(made.get(idx));
				else loadModel(made.get(idx));
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		int d = scrollY > 0 ? -1 : 1;
		if (hit(mx, my, colA, keysTop, colAW, keyRows * ROW_H)) {
			keyScroll = Mth.clamp(keyScroll + d, 0, Math.max(0, model.keys.size() - keyRows));
			return true;
		}
		if (hit(mx, my, listX, madeTop, LIST_W, madeRows * ROW_H)) {
			madeScroll = Mth.clamp(madeScroll + d, 0, Math.max(0, made.size() - madeRows));
			return true;
		}
		return super.mouseScrolled(mx, my, scrollX, scrollY);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
