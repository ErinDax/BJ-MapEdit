package cn.erindax.bjmapedit.client.screen;

import net.minecraft.locale.Language;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import cn.erindax.bjmapedit.client.widget.GameRuleTemplateStore;
import cn.erindax.bjmapedit.client.widget.TemplateDrag;
import cn.erindax.bjmapedit.client.widget.TemplateOrg;
import cn.erindax.bjmapedit.client.widget.RenameDeleteMenu;
import cn.erindax.bjmapedit.client.widget.TemplateRailUi;
import cn.erindax.bjmapedit.client.widget.UiTheme;
import cn.erindax.bjmapedit.client.DatapackNet;
import cn.erindax.bjmapedit.client.EditorAccess;
import cn.erindax.bjmapedit.networking.DatapackOps;
import cn.erindax.bjmapedit.networking.payload.DatapackOpResultPayload;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelResource;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GameRuleEditorScreen extends Screen {

	private int WIDTH = 500;
	private int HEIGHT = 400;
	private static final int FOOTER_H = 30;
	private static final int NAME_X = 12;
	private static final int ROW_H = 22;
	private static final int VALUE_W = 64;
	private static final int TEMPLATE_ROW_H = 22;
	private int CONTENT_TOP = 30;
	private int CONTENT_BOTTOM;
	private int templateRailX = 8;
	private int templateRailW = 148;
	private int templateScroll;
	private int templateMaxScroll;
	private boolean draggingTemplateScroll;
	private double templateScrollGrab;
	private int selectedTemplate = -1;
	private String selectedFolder = "";
	private static int sessionSelectedTemplate = -1;
	private static String sessionSelectedFolder = "";
	private static final Set<String> collapsedFolders = new HashSet<>();
	private static Map<String, String> sessionValues;
	private static String sessionWorld;
	private static final Style INVALID = Style.EMPTY.withColor(0xF85149);
	private Map<String, String> baseline = new HashMap<>();
	private final Set<String> touched = new HashSet<>();
	private final Set<String> sentBeforeReply = new HashSet<>();
	private boolean rulesPending;
	private boolean opened;
	private EditBox templateRenameBox;
	private int renamingTemplate = -1;
	private String renamingFolder = "";
	private final TemplateDrag templateDrag = new TemplateDrag();
	private final RenameDeleteMenu templateMenu = new RenameDeleteMenu();
	private TemplateOrg.Row templateMenuRow;
	private int refreshX, refreshY;


	private int leftPos;
	private int topPos;
	private int scrollOffset;
	private int maxScroll;
	private boolean draggingScroll;
	private double scrollGrabOffset;

	private Button applyBtn;
	private Button saveBtn;
	private final List<GameRuleEntry> entries = new ArrayList<>();

	private static class GameRuleEntry {
		final GameRule<?> rule;
		final String name;
		boolean isBoolean;
		int min = Integer.MIN_VALUE;
		int max = Integer.MAX_VALUE;
		AbstractWidget valueWidget;
		Button copyBtn;
		int y;

		GameRuleEntry(GameRule<?> rule) {
			this.rule = rule;
			this.name = rule.id();
		}
	}

	public GameRuleEditorScreen() {
		super(Component.translatable("screen.bj_mapedit.gamerule_title"));
	}

	@Override
	protected void init() {
		boolean first = !opened;
		opened = true;
		super.init();
		layoutPanel();

		Map<String, String> snap = captureValues();
		int snapScroll = scrollOffset;
		buildEntries(snap);
		if (first) baseline = captureValues();
		scrollOffset = snapScroll;
		if (first && sessionValues != null && worldKey().equals(sessionWorld)) {
			applyValueMap(sessionValues, false);
			selectedTemplate = sessionSelectedTemplate;
			selectedFolder = sessionSelectedFolder;
		}
		if (first && EditorAccess.isRemoteWorld() && EditorAccess.canSendDatapack()) {
			rulesPending = true;
			DatapackNet.send(DatapackOps.RULES, "", "");
		}

		applyBtn = this.addRenderableWidget(Button.builder(
			Component.translatable("screen.bj_mapedit.apply_gamerules"),
			b -> applyRules()
		).bounds(0, 0, 70, 20).build());
		saveBtn = this.addRenderableWidget(Button.builder(
			Component.translatable("screen.bj_mapedit.save_template"),
			b -> saveTemplate()
		).bounds(0, 0, 70, 20).build());

		templateRenameBox = new EditBox(font, 0, -1000, 80, 16, Component.empty());
		templateRenameBox.setMaxLength(24);
		templateRenameBox.visible = false;
		this.addRenderableWidget(templateRenameBox);

		repositionAll();
	}

	private void layoutPanel() {
		int margin = 8;
		int gap = 8;
		int availW = Math.max(32, this.width - margin * 2);
		int availH = Math.max(32, this.height - margin * 2);
		templateRailW = Mth.clamp(availW * 20 / 100, 112, 220);
		if (availW < 420) {
			templateRailW = Mth.clamp(availW * 26 / 100, 88, 140);
		}
		WIDTH = Math.max(8, availW - templateRailW - gap);
		HEIGHT = availH;
		templateRailX = margin;
		leftPos = margin + templateRailW + gap;
		topPos = margin;
		CONTENT_TOP = UiTheme.HEADER_H + 8;
		CONTENT_BOTTOM = HEIGHT - FOOTER_H - 4;
		updateTemplateScroll();
		layoutRefreshIcon();
	}

	private void layoutRefreshIcon() {
		refreshX = UiTheme.headerIconX(leftPos, WIDTH);
		refreshY = UiTheme.headerIconY(topPos);
	}

	private Map<String, String> captureValues() {
		Map<String, String> snap = new HashMap<>();
		for (GameRuleEntry entry : entries) {
			String value = currentValue(entry);
			if (value != null) snap.put(entry.name, value);
		}
		return snap;
	}

	private Map<String, String> editedValues() {
		Map<String, String> edits = new HashMap<>();
		for (GameRuleEntry entry : entries) {
			String value = currentValue(entry);
			if (value != null && isEdit(entry, value)) edits.put(entry.name, value);
		}
		return edits;
	}

	private boolean isEdit(GameRuleEntry entry, String value) {
		return !value.equals(baseline.get(entry.name)) || rulesPending && touched.contains(entry.name);
	}

	private static String intValue(GameRuleEntry entry, String raw) {
		try {
			int value = Integer.parseInt(raw.strip());
			return value >= entry.min && value <= entry.max ? String.valueOf(value) : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private String currentValue(GameRuleEntry entry) {
		if (entry.valueWidget instanceof Checkbox cb) {
			return String.valueOf(cb.selected());
		}
		if (entry.valueWidget instanceof EditBox eb) {
			return eb.getValue();
		}
		return null;
	}

	private void buildEntries(Map<String, String> snap) {
		entries.clear();

		GameRules rules = defaultRules();
		rules.visitGameRuleTypes(new GameRuleTypeVisitor() {
			@Override
			public void visitBoolean(GameRule<Boolean> rule) {
				GameRuleEntry entry = new GameRuleEntry(rule);
				entry.isBoolean = true;
				entries.add(entry);
			}

			@Override
			public void visitInteger(GameRule<Integer> rule) {
				GameRuleEntry entry = new GameRuleEntry(rule);
				entry.isBoolean = false;
				if (rule.argument() instanceof IntegerArgumentType range) {
					entry.min = range.getMinimum();
					entry.max = range.getMaximum();
				}
				entries.add(entry);
			}
		});

		entries.sort(Comparator.comparing(e -> e.name));

		Minecraft mc = Minecraft.getInstance();
		if (mc.getSingleplayerServer() != null) rules = mc.getSingleplayerServer().overworld().getGameRules();

		for (GameRuleEntry entry : entries) {
			String snapped = snap.get(entry.name);
			AbstractWidget widget;
			if (entry.isBoolean) {
				boolean currentVal = Boolean.parseBoolean(snapped != null ? snapped : rules.getAsString(entry.rule));
				widget = Checkbox.builder(Component.empty(), font)
					.pos(0, 0)
					.selected(currentVal)
					.build();
			} else {
				String currentVal = snapped != null ? snapped : rules.getAsString(entry.rule);
				EditBox field = new EditBox(font, 0, 0, VALUE_W, 16, Component.empty());
				field.setValue(currentVal);
				field.addFormatter((text, pos) -> FormattedCharSequence.forward(text, intValue(entry, field.getValue()) == null ? INVALID : Style.EMPTY));
				widget = field;
			}
			entry.valueWidget = widget;
			this.addRenderableWidget(widget);

			Button copyBtn = Button.builder(Component.translatable("screen.bj_mapedit.copy"), b -> copyRuleCommand(entry))
				.bounds(0, 0, 72, 16).build();
			entry.copyBtn = copyBtn;
			this.addRenderableWidget(copyBtn);
		}
	}

	private void copyRuleCommand(GameRuleEntry entry) {
		String value;
		if (entry.isBoolean) {
			Checkbox cb = (Checkbox) entry.valueWidget;
			value = String.valueOf(cb.selected());
		} else {
			EditBox eb = (EditBox) entry.valueWidget;
			value = intValue(entry, eb.getValue());
			if (value == null) value = baseline.get(entry.name);
			if (value == null) return;
		}
		String cmd = "/gamerule " + entry.name + " " + value;
		Minecraft.getInstance().keyboardHandler.setClipboard(cmd);
		if (Minecraft.getInstance().player != null) {
			Minecraft.getInstance().player.sendOverlayMessage(
				Component.translatable("screen.bj_mapedit.copied"));
		}
	}

	private void applyRules() {
		if (Minecraft.getInstance().player == null) return;
		List<String> commands = new ArrayList<>();
		Map<String, String> sent = new HashMap<>();
		for (GameRuleEntry entry : entries) {
			if (entry.valueWidget == null) continue;
			String value;
			if (entry.isBoolean) {
				value = String.valueOf(((Checkbox) entry.valueWidget).selected());
			} else {
				value = intValue(entry, ((EditBox) entry.valueWidget).getValue());
				if (value == null) continue;
			}
			if (!isEdit(entry, value)) continue;
			commands.add("gamerule " + entry.name + " " + value);
			sent.put(entry.name, value);
		}
		if (!commands.isEmpty() && EditorAccess.sendCommands(commands)) {
			baseline.putAll(sent);
			touched.removeAll(sent.keySet());
			if (rulesPending) sentBeforeReply.addAll(sent.keySet());
		}
	}

	private void resetFields() {
		applyValueMap(null, true);
		selectedTemplate = -1;
		selectedFolder = "";
		sessionSelectedTemplate = -1;
		sessionSelectedFolder = "";
		sessionValues = editedValues();
		sessionWorld = worldKey();
		scrollOffset = 0;
		repositionAll();
	}

	private static String worldKey() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getSingleplayerServer() != null) {
			return "local:" + mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
		}
		var server = mc.getCurrentServer();
		return "remote:" + (server != null ? server.ip : "");
	}

	public void handleNet(DatapackOpResultPayload payload) {
		if (payload == null || !rulesPending || !"".equals(payload.path())) return;
		if (payload.kind() == DatapackOps.KIND_ERR) {
			rulesPending = false;
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null && payload.extra() != null && !payload.extra().isEmpty()) {
				mc.player.sendOverlayMessage(Component.translatable(payload.extra()));
			}
			return;
		}
		if (payload.kind() != DatapackOps.KIND_RULES || payload.extra() == null) return;
		Map<String, String> remote = new HashMap<>();
		for (String line : payload.extra().split("\n")) {
			int eq = line.indexOf('=');
			if (eq > 0) remote.put(line.substring(0, eq), line.substring(eq + 1));
		}
		for (GameRuleEntry entry : entries) {
			String value = remote.get(entry.name);
			if (value == null || sentBeforeReply.contains(entry.name)) continue;
			String current = currentValue(entry);
			if (current != null && !isEdit(entry, current)) setEntryValue(entry, value);
			baseline.put(entry.name, value);
		}
		rulesPending = false;
	}

	private void saveTemplate() {
		commitTemplateRename();
		GameRuleTemplateStore.Entry entry = new GameRuleTemplateStore.Entry();
		entry.name = defaultTemplateName();
		entry.values = captureValues();
		entry.folder = TemplateOrg.norm(selectedFolder);
		GameRuleTemplateStore.add(entry);
		if (!entry.folder.isEmpty()) collapsedFolders.remove(entry.folder);
		selectedTemplate = GameRuleTemplateStore.all().size() - 1;
		templateScroll = TemplateRailUi.scrollToTemplate(templateRows(), selectedTemplate, templateScroll, templateListH(), TEMPLATE_ROW_H);
		updateTemplateScroll();
	}

	private void loadTemplate(int index) {
		GameRuleTemplateStore.Entry entry = GameRuleTemplateStore.get(index);
		if (entry == null) return;
		selectedTemplate = index;
		selectedFolder = TemplateOrg.norm(entry.folder);
		applyValueMap(entry.values, true);
		scrollOffset = 0;
		repositionAll();
	}

	private static String legacyName(String id) {
		StringBuilder sb = new StringBuilder(id.length());
		boolean upper = false;
		for (char c : id.toCharArray()) {
			if (c == '_') {
				upper = true;
			} else {
				sb.append(upper ? Character.toUpperCase(c) : c);
				upper = false;
			}
		}
		return sb.toString();
	}

	private static GameRules defaultRules() {
		Minecraft mc = Minecraft.getInstance();
		return new GameRules(mc.level != null ? mc.level.enabledFeatures() : FeatureFlags.DEFAULT_FLAGS);
	}

	private void applyValueMap(Map<String, String> values, boolean missingUseDefault) {
		GameRules defaults = defaultRules();
		for (GameRuleEntry entry : entries) {
			String v = values != null ? values.get(entry.name) : null;
			if (v == null && missingUseDefault) v = defaultValue(entry, defaults);
			if (v == null) continue;
			setEntryValue(entry, v);
			touched.add(entry.name);
		}
	}

	private String defaultValue(GameRuleEntry entry, GameRules defaults) {
		return defaults.getAsString(entry.rule);
	}

	private void setEntryValue(GameRuleEntry entry, String value) {
		if (entry.valueWidget instanceof Checkbox cb) {
			boolean want = Boolean.parseBoolean(value);
			if (cb.selected() != want) cb.onPress(new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
		} else if (entry.valueWidget instanceof EditBox eb) {
			eb.setValue(value);
		}
	}

	private String defaultTemplateName() {
		String name = I18n.get("screen.bj_mapedit.gamerule_default");
		int n = 2;
		while (templateNameTaken(name)) {
			name = I18n.get("screen.bj_mapedit.gamerule_default") + n++;
		}
		return name;
	}

	private boolean templateNameTaken(String name) {
		String folder = TemplateOrg.norm(selectedFolder);
		for (GameRuleTemplateStore.Entry e : GameRuleTemplateStore.all()) {
			if (TemplateOrg.folderEq(e.folder, folder) && e.name != null && e.name.equals(name)) return true;
		}
		return false;
	}

	private void repositionAll() {
		layoutPanel();
		if (applyBtn == null || saveBtn == null) return;
		int copyW = Math.max(52, this.font.width(Component.translatable("screen.bj_mapedit.copy")) + 16);
		int valueW = VALUE_W;
		int pad = 12;
		int bar = 8;
		int copyX = leftPos + WIDTH - pad - copyW - bar;
		int valueX = copyX - 8 - valueW;
		int y = topPos + CONTENT_TOP + 2 - scrollOffset;
		int totalHeight = 0;

		for (GameRuleEntry entry : entries) {
			entry.y = y;
			if (entry.valueWidget != null) {
				entry.valueWidget.setX(valueX);
				entry.valueWidget.setY(y + 3);
				if (entry.valueWidget instanceof EditBox eb) {
					eb.setWidth(valueW);
				}
			}
			if (entry.copyBtn != null) {
				entry.copyBtn.setX(copyX);
				entry.copyBtn.setY(y + 3);
				entry.copyBtn.setWidth(copyW);
				entry.copyBtn.setHeight(16);
			}
			y += ROW_H;
			totalHeight += ROW_H;
		}

		maxScroll = Math.max(0, totalHeight + 8 - (CONTENT_BOTTOM - CONTENT_TOP));
		scrollOffset = Mth.clamp(scrollOffset, 0, maxScroll);

		int btnH = 20;
		int footerY = topPos + HEIGHT - FOOTER_H + (FOOTER_H - btnH) / 2;
		int saveW = Math.max(72, this.font.width(saveBtn.getMessage()) + 22);
		int applyW = Math.max(72, this.font.width(applyBtn.getMessage()) + 22);
		applyBtn.setPosition(leftPos + 8, footerY);
		applyBtn.setWidth(applyW);
		applyBtn.setHeight(btnH);
		saveBtn.setPosition(leftPos + WIDTH - pad - saveW, footerY);
		saveBtn.setWidth(saveW);
		saveBtn.setHeight(btnH);
		syncTemplateRenameBox();
	}

	private boolean handleFooterClick(double mx, double my, int button) {
		if (!UiTheme.inFooterBar(mx, my, leftPos, topPos, WIDTH, HEIGHT, FOOTER_H)) return false;
		if (UiTheme.clickWidgets(mx, my, button, applyBtn, saveBtn)) return true;
		if (button == InputConstants.MOUSE_BUTTON_LEFT) setFocused(null);
		return true;
	}

	private int nameMaxW() {
		int copyW = Math.max(52, this.font.width(Component.translatable("screen.bj_mapedit.copy")) + 16);
		int copyX = leftPos + WIDTH - 12 - copyW - 8;
		int valueX = copyX - 8 - VALUE_W;
		return Math.max(40, valueX - (leftPos + NAME_X) - 8);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (inTemplateRail(mouseX, mouseY)) {
			templateScroll = Mth.clamp(templateScroll - (int) (scrollY * 20), 0, templateMaxScroll);
			syncTemplateRenameBox();
			return true;
		}
		if (mouseX >= leftPos && mouseX < leftPos + WIDTH
			&& mouseY >= topPos + CONTENT_TOP && mouseY < topPos + CONTENT_BOTTOM) {
			scrollOffset = Mth.clamp(scrollOffset - (int) (scrollY * 20), 0, maxScroll);
			repositionAll();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		UiTheme.drawPanel(g, leftPos, topPos, WIDTH, HEIGHT);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		UiTheme.drawHeader(g, font, this.title, leftPos, topPos, WIDTH);
		layoutRefreshIcon();
		boolean refreshHover = UiTheme.hitIcon(refreshX, refreshY, mouseX, mouseY);
		UiTheme.drawRefreshIcon(g, refreshX, refreshY, refreshHover);
		drawTemplateRail(g, mouseX, mouseY);
		int fy = topPos + HEIGHT - FOOTER_H;
		g.fill(leftPos + 1, fy, leftPos + WIDTH - 1, topPos + HEIGHT - 1, 0xFF191A1B);
		g.fill(leftPos + 1, fy, leftPos + WIDTH - 1, fy + 1, 0xFF2B2C2D);

		g.enableScissor(leftPos + 1, topPos + CONTENT_TOP - 2, leftPos + WIDTH - 1, topPos + CONTENT_BOTTOM + 2);
		for (var child : this.children()) {
			if (child instanceof AbstractWidget w && w != applyBtn && w != saveBtn && w != templateRenameBox
				&& w.getY() < topPos + HEIGHT - FOOTER_H) {
				w.extractRenderState(g, mouseX, mouseY, partialTick);
			}
		}
		int labelW = nameMaxW();
		for (GameRuleEntry entry : entries) {
			int wy = entry.y;
			if (wy + ROW_H > topPos + CONTENT_TOP && wy < topPos + CONTENT_BOTTOM) {
				String key = entry.rule.getDescriptionId();
				String legacyKey = "gamerule." + legacyName(entry.name);
				String shown = Language.getInstance().has(key) ? I18n.get(key) : Language.getInstance().has(legacyKey) ? I18n.get(legacyKey) : entry.name;
				UiTheme.clipLabel(g, font, shown, leftPos + NAME_X, wy + 6, labelW, UiTheme.cLabel());
			}
		}
		g.disableScissor();

		if (saveBtn != null) saveBtn.extractRenderState(g, mouseX, mouseY, partialTick);
		if (applyBtn != null) applyBtn.extractRenderState(g, mouseX, mouseY, partialTick);
		UiTheme.drawThinScrollBar(g, leftPos + WIDTH - 8, topPos + CONTENT_TOP, CONTENT_BOTTOM - CONTENT_TOP, scrollOffset, maxScroll);
		templateMenu.draw(g, font, mouseX, mouseY);
		if (refreshHover) {
			g.setTooltipForNextFrame(font, Component.translatable("screen.bj_mapedit.reset"), mouseX, mouseY);
		}
	}

	@Override
	public void removed() {
		if (!entries.isEmpty()) {
			sessionValues = editedValues();
			sessionWorld = worldKey();
			sessionSelectedTemplate = selectedTemplate;
			sessionSelectedFolder = selectedFolder;
		}
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mouseX = event.x();
		double mouseY = event.y();
		int button = event.button();
		if (button == InputConstants.MOUSE_BUTTON_LEFT && UiTheme.consumeRefreshClick(refreshX, refreshY, mouseX, mouseY, this::resetFields)) {
			return true;
		}
		if (handleTemplateMenuClick(mouseX, mouseY)) return true;
		if (button == InputConstants.MOUSE_BUTTON_LEFT) {
			UiTheme.ScrollClick tsc = UiTheme.clickBar(templateScrollBarX(), templateListTop(), templateListH(), templateScroll, templateMaxScroll, mouseX, mouseY);
			if (tsc != null) {
				draggingTemplateScroll = true;
				templateScrollGrab = tsc.grab;
				if (tsc.scroll != templateScroll) {
					templateScroll = tsc.scroll;
					syncTemplateRenameBox();
				}
				return true;
			}
		}
		if (handleTemplateRailClick(mouseX, mouseY, button)) return true;
		if (button == InputConstants.MOUSE_BUTTON_LEFT) {
			UiTheme.ScrollClick sc = UiTheme.clickBar(leftPos + WIDTH - 8, topPos + CONTENT_TOP, CONTENT_BOTTOM - CONTENT_TOP, scrollOffset, maxScroll, mouseX, mouseY);
			if (sc != null) {
				draggingScroll = true;
				scrollGrabOffset = sc.grab;
				if (sc.scroll != scrollOffset) {
					scrollOffset = sc.scroll;
					repositionAll();
				}
				return true;
			}
		}
		if (handleFooterClick(mouseX, mouseY, button)) return true;
		boolean result = (inRuleList(mouseX, mouseY) || !overRuleWidget(mouseX, mouseY)) && super.mouseClicked(event, doubleClick);
		if (button == InputConstants.MOUSE_BUTTON_LEFT && !result) setFocused(null);
		return result;
	}

	private boolean inRuleList(double mouseX, double mouseY) {
		return mouseX >= leftPos && mouseX < leftPos + WIDTH
			&& mouseY >= topPos + CONTENT_TOP && mouseY < topPos + CONTENT_BOTTOM;
	}

	private boolean overRuleWidget(double mouseX, double mouseY) {
		for (GameRuleEntry entry : entries) {
			if (entry.valueWidget != null && entry.valueWidget.isMouseOver(mouseX, mouseY)) return true;
			if (entry.copyBtn != null && entry.copyBtn.isMouseOver(mouseX, mouseY)) return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
		double mouseX = event.x();
		double mouseY = event.y();
		int button = event.button();
		if (draggingTemplateScroll && button == InputConstants.MOUSE_BUTTON_LEFT) {
			int next = UiTheme.scrollAtGrab(templateListTop(), templateListH(), templateMaxScroll, mouseY, templateScrollGrab);
			if (next != templateScroll) {
				templateScroll = next;
				syncTemplateRenameBox();
			}
			return true;
		}
		if (draggingScroll && button == InputConstants.MOUSE_BUTTON_LEFT) {
			int next = UiTheme.scrollAtGrab(topPos + CONTENT_TOP, CONTENT_BOTTOM - CONTENT_TOP, maxScroll, mouseY, scrollGrabOffset);
			if (next != scrollOffset) {
				scrollOffset = next;
				repositionAll();
			}
			return true;
		}
		if (button == InputConstants.MOUSE_BUTTON_LEFT && updateTemplateDrag(mouseX, mouseY)) return true;
		return super.mouseDragged(event, deltaX, deltaY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		int button = event.button();
		if (button == InputConstants.MOUSE_BUTTON_LEFT) {
			boolean moved = finishTemplateDrag();
			draggingScroll = false;
			draggingTemplateScroll = false;
			if (moved) return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int keyCode = event.key();
		if (templateMenu.isOpen() && keyCode == InputConstants.KEY_ESCAPE) {
			templateMenu.close();
			templateMenuRow = null;
			return true;
		}
		if (isRenamingTemplate() && templateRenameBox != null && templateRenameBox.visible) {
			if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) {
				commitTemplateRename();
				return true;
			}
			if (keyCode == InputConstants.KEY_ESCAPE) {
				cancelTemplateRename();
				return true;
			}
		}
		return super.keyPressed(event);
	}

	private boolean inTemplateRail(double mouseX, double mouseY) {
		return mouseX >= templateRailX && mouseX < templateRailX + templateRailW
			&& mouseY >= topPos && mouseY < topPos + HEIGHT;
	}

	private int templateListTop() {
		return topPos + UiTheme.HEADER_H + 6;
	}

	private int templateListBottom() {
		return topPos + HEIGHT - 8;
	}

	private int templateListH() {
		return Math.max(0, templateListBottom() - templateListTop());
	}

	private List<TemplateOrg.Row> templateRows() {
		return GameRuleTemplateStore.rows(collapsedFolders);
	}

	private boolean isRenamingTemplate() {
		return renamingTemplate >= 0 || !renamingFolder.isEmpty();
	}

	private void updateTemplateScroll() {
		int content = templateRows().size() * TEMPLATE_ROW_H;
		templateMaxScroll = Math.max(0, content - templateListH());
		templateScroll = Mth.clamp(templateScroll, 0, templateMaxScroll);
	}

	private int templateScrollBarX() {
		return templateRailX + templateRailW - 5;
	}

	private int templateActionRight() {
		return templateRailX + templateRailW - 8 - (templateMaxScroll > 0 ? 6 : 0);
	}

	private int templateRowY(int index) {
		return templateListTop() + index * TEMPLATE_ROW_H - templateScroll;
	}

	private int templateIndexAt(double mouseY) {
		return TemplateRailUi.indexAt(mouseY, templateListTop(), templateListBottom(), templateScroll, TEMPLATE_ROW_H, templateRows().size());
	}

	private void drawTemplateRail(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int hx = mouseX;
		int hy = mouseY;
		if (templateMenu.covers(mouseX, mouseY)) {
			hx = -10000;
			hy = -10000;
		}
		int x = templateRailX;
		int w = templateRailW;
		updateTemplateScroll();
		UiTheme.drawPanel(g, x, topPos, w, HEIGHT);
		boolean hasSel = TemplateOrg.hasSel(selectedTemplate, selectedFolder);
		TemplateRailUi.drawHeader(g, font, Component.translatable("screen.bj_mapedit.rule_templates").getString(), x, w, topPos, hx, hy, hasSel);
		TemplateRailUi.drawRows(
			g, font, x, w, templateListTop(), templateListBottom(), TEMPLATE_ROW_H, templateScroll,
			templateRows(), selectedTemplate, selectedFolder, renamingTemplate, renamingFolder, templateRenameBox,
			templateActionRight(), hx, hy,
			templateDrag.active ? templateDrag.hoverFolder : null,
			templateDrag.active ? templateDrag.storeIndex : -1
		);
		UiTheme.drawThinScrollBar(g, templateScrollBarX(), templateListTop(), templateListH(), templateScroll, templateMaxScroll);
		TemplateRailUi.drawDragOverlay(g, font, templateDrag, hx, hy, x, w, topPos);
	}

	private boolean handleTemplateMenuClick(double mouseX, double mouseY) {
		RenameDeleteMenu.Action a = templateMenu.pick(mouseX, mouseY);
		TemplateOrg.Row row = templateMenuRow;
		if (a == RenameDeleteMenu.Action.RENAME && row != null) {
			templateMenuRow = null;
			if (row.folder) startFolderRename(row.folderName);
			else startTemplateRename(row.storeIndex);
			return true;
		}
		if (a == RenameDeleteMenu.Action.DELETE && row != null) {
			templateMenuRow = null;
			if (row.folder) deleteTemplateFolder(row.folderName);
			else deleteTemplate(row.storeIndex);
			return true;
		}
		if (a == RenameDeleteMenu.Action.DISMISS) templateMenuRow = null;
		return false;
	}

	private boolean handleTemplateRailClick(double mouseX, double mouseY, int button) {
		if (!inTemplateRail(mouseX, mouseY)) {
			if (isRenamingTemplate()) commitTemplateRename();
			return false;
		}
		if (UiTheme.hitScrollBar(templateScrollBarX(), templateListTop(), templateListH(), mouseX, mouseY)) {
			return false;
		}
		boolean hasSel = TemplateOrg.hasSel(selectedTemplate, selectedFolder);
		if (mouseY >= topPos && mouseY < topPos + UiTheme.HEADER_H) {
			if (button == InputConstants.MOUSE_BUTTON_LEFT && UiTheme.hitNewFolder(templateRailX, templateRailW, topPos, font, mouseX, mouseY, hasSel)) {
				createTemplateFolder();
				return true;
			}
			if (isRenamingTemplate()) commitTemplateRename();
			return true;
		}
		if (isRenamingTemplate() && templateRenameBox != null && templateRenameBox.visible
			&& templateRenameBox.isMouseOver(mouseX, mouseY)) {
			return false;
		}
		List<TemplateOrg.Row> rows = templateRows();
		int idx = templateIndexAt(mouseY);
		if (idx < 0) {
			commitTemplateRename();
			setFocused(null);
			return true;
		}
		TemplateOrg.Row row = rows.get(idx);
		if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
			if (isRenamingTemplate()) commitTemplateRename();
			templateMenuRow = row;
			templateMenu.show(font, (int) mouseX, (int) mouseY, this.width, this.height);
			return true;
		}
		if (button != InputConstants.MOUSE_BUTTON_LEFT) return true;
		if (row.folder ? TemplateOrg.folderEq(renamingFolder, row.folderName) : renamingTemplate == row.storeIndex) {
			return true;
		}
		commitTemplateRename();
		if (row.folder) {
			clickTemplateFolder(row.folderName);
		} else {
			templateDrag.press(row.storeIndex, row.folderName, row.name, row.storeIndex == selectedTemplate, mouseX, mouseY);
		}
		setFocused(null);
		return true;
	}

	private boolean updateTemplateDrag(double mouseX, double mouseY) {
		if (!templateDrag.move(mouseX, mouseY)) return false;
		templateDrag.hoverFolder = TemplateRailUi.dropTarget(
			mouseX, mouseY, templateRailX, templateRailW, topPos, HEIGHT,
			templateListTop(), templateListBottom(), templateScroll, TEMPLATE_ROW_H, templateRows()
		);
		return true;
	}

	private boolean finishTemplateDrag() {
		if (!templateDrag.busy()) return false;
		int index = templateDrag.storeIndex;
		boolean click = templateDrag.wasClick();
		if (templateDrag.shouldMove()) {
			GameRuleTemplateStore.moveToFolder(index, templateDrag.hoverFolder);
			selectedFolder = TemplateOrg.norm(templateDrag.hoverFolder);
			if (!selectedFolder.isEmpty()) collapsedFolders.remove(selectedFolder);
			updateTemplateScroll();
		} else if (click) {
			loadTemplate(index);
		}
		templateDrag.reset();
		return true;
	}


	private void createTemplateFolder() {
		commitTemplateRename();
		String name = GameRuleTemplateStore.addFolder();
		collapsedFolders.remove(name);
		selectedFolder = name;
		selectedTemplate = -1;
		updateTemplateScroll();
	}

	private void clickTemplateFolder(String name) {
		String folder = TemplateOrg.norm(name);
		selectedTemplate = -1;
		selectedFolder = folder;
		if (!collapsedFolders.add(folder)) collapsedFolders.remove(folder);
	}

	private void deleteTemplateFolder(String name) {
		if (TemplateOrg.folderEq(renamingFolder, name)) cancelTemplateRename();
		else commitTemplateRename();
		GameRuleTemplateStore.Entry kept = selectedTemplate >= 0 ? GameRuleTemplateStore.get(selectedTemplate) : null;
		GameRuleTemplateStore.removeFolder(name);
		collapsedFolders.remove(TemplateOrg.norm(name));
		if (TemplateOrg.folderEq(selectedFolder, name)) {
			selectedFolder = "";
			selectedTemplate = -1;
		} else if (kept != null) {
			selectedTemplate = GameRuleTemplateStore.all().indexOf(kept);
		}
		updateTemplateScroll();
	}

	private void deleteTemplate(int index) {
		if (renamingTemplate == index) cancelTemplateRename();
		else commitTemplateRename();
		GameRuleTemplateStore.remove(index);
		if (selectedTemplate == index) selectedTemplate = -1;
		else if (selectedTemplate > index) selectedTemplate--;
		updateTemplateScroll();
	}

	private void startFolderRename(String name) {
		if (templateRenameBox == null) return;
		if (isRenamingTemplate() && !TemplateOrg.folderEq(renamingFolder, name)) {
			commitTemplateRename();
		}
		renamingTemplate = -1;
		renamingFolder = TemplateOrg.norm(name);
		templateRenameBox.setValue(renamingFolder);
		templateRenameBox.visible = true;
		syncTemplateRenameBox();
		setFocused(templateRenameBox);
		templateRenameBox.setFocused(true);
		templateRenameBox.moveCursorToEnd(false);
		setHighlightPos(templateRenameBox, 0);
	}

	private void startTemplateRename(int index) {
		GameRuleTemplateStore.Entry entry = GameRuleTemplateStore.get(index);
		if (entry == null || templateRenameBox == null) return;
		if (isRenamingTemplate() && renamingTemplate != index) {
			commitTemplateRename();
		}
		renamingFolder = "";
		renamingTemplate = index;
		templateRenameBox.setValue(entry.name == null ? "" : entry.name);
		templateRenameBox.visible = true;
		syncTemplateRenameBox();
		setFocused(templateRenameBox);
		templateRenameBox.setFocused(true);
		templateRenameBox.moveCursorToEnd(false);
		setHighlightPos(templateRenameBox, 0);
	}

	private void syncTemplateRenameBox() {
		List<TemplateOrg.Row> rows = templateRows();
		int rowIdx = TemplateRailUi.renamingRow(rows, renamingTemplate, renamingFolder);
		if (templateRenameBox == null || rowIdx < 0) {
			if (templateRenameBox != null) {
				templateRenameBox.visible = false;
				templateRenameBox.setY(-1000);
			}
			return;
		}
		int x = TemplateOrg.rowNameX(templateRailX, rows.get(rowIdx).depth);
		int y = templateRowY(rowIdx) + 3;
		int w = Math.max(24, templateActionRight() - x - 4);
		templateRenameBox.setX(x);
		templateRenameBox.setY(y);
		templateRenameBox.setWidth(w);
		templateRenameBox.visible = true;
	}

	private void commitTemplateRename() {
		if (templateRenameBox == null) return;
		if (!renamingFolder.isEmpty()) {
			String from = renamingFolder;
			String to = templateRenameBox.getValue();
			if (TemplateRailUi.rejectTakenFolder(GameRuleTemplateStore.folders(), from, to)) {
				cancelTemplateRename();
				return;
			}
			GameRuleTemplateStore.renameFolder(from, to);
			String normTo = TemplateOrg.norm(to);
			if (!normTo.isEmpty() && !TemplateOrg.folderEq(from, normTo)) {
				TemplateOrg.renameCollapsed(collapsedFolders, from, normTo);
				if (TemplateOrg.folderEq(selectedFolder, from)) selectedFolder = normTo;
			}
			cancelTemplateRename();
			return;
		}
		if (renamingTemplate < 0) return;
		GameRuleTemplateStore.rename(renamingTemplate, templateRenameBox.getValue());
		cancelTemplateRename();
	}

	private void cancelTemplateRename() {
		renamingTemplate = -1;
		renamingFolder = "";
		if (templateRenameBox != null) {
			templateRenameBox.visible = false;
			templateRenameBox.setY(-1000);
			if (templateRenameBox.isFocused()) setFocused(null);
		}
	}

	private static void setHighlightPos(EditBox box, int pos) {
		box.setHighlightPos(pos);
	}
}
