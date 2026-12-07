package cn.erindax.bjmapedit.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import cn.erindax.bjmapedit.BjMapEdit;
import cn.erindax.bjmapedit.client.mixin.AdventureModePredicateAccessor;
import cn.erindax.bjmapedit.client.mixin.MultiLineEditBoxAccessor;
import cn.erindax.bjmapedit.client.widget.GiveCommands;
import cn.erindax.bjmapedit.client.widget.ItemTemplateStore;
import cn.erindax.bjmapedit.client.widget.SafeIds;
import cn.erindax.bjmapedit.client.widget.SectionText;
import cn.erindax.bjmapedit.client.widget.SnbtHighlight;
import cn.erindax.bjmapedit.client.widget.SuggestionPopup;
import cn.erindax.bjmapedit.client.widget.TemplateDrag;
import cn.erindax.bjmapedit.client.widget.TemplateOrg;
import cn.erindax.bjmapedit.client.widget.RenameDeleteMenu;
import cn.erindax.bjmapedit.client.widget.TemplateRailUi;
import cn.erindax.bjmapedit.client.widget.UiTheme;
import cn.erindax.bjmapedit.client.EditorAccess;
import cn.erindax.bjmapedit.client.widget.ItemNames;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.advancements.predicates.BlockPredicate;
import net.minecraft.advancements.predicates.DataComponentMatchers;
import net.minecraft.world.item.AdventureModePredicate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public class ItemEditorScreen extends Screen {

	private int WIDTH = 540;
	private int HEIGHT = 430;
	private static final int LABEL_X = 12;
	private int INPUT_X = 100;
	private int INPUT_W = 200;
	private int RIGHT_X = 340;
	private static final int ROW_H = 20;
	private static final int FOOTER_H = 30;
	private static final int TEMPLATE_ROW_H = 22;
	private int loreBoxH = 72;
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
	private static final List<DataComponentType<?>> MISC_TOOLTIP_COMPONENTS = List.of(
		DataComponents.BANNER_PATTERNS, DataComponents.BEES, DataComponents.BLOCK_ENTITY_DATA, DataComponents.BLOCK_STATE,
		DataComponents.BUNDLE_CONTENTS, DataComponents.CHARGED_PROJECTILES, DataComponents.CONTAINER, DataComponents.CONTAINER_LOOT,
		DataComponents.FIREWORK_EXPLOSION, DataComponents.FIREWORKS, DataComponents.INSTRUMENT, DataComponents.MAP_ID,
		DataComponents.PAINTING_VARIANT, DataComponents.POT_DECORATIONS, DataComponents.POTION_CONTENTS,
		DataComponents.TROPICAL_FISH_PATTERN, DataComponents.WRITTEN_BOOK_CONTENT
	);
	private EditBox templateRenameBox;
	private int renamingTemplate = -1;
	private String renamingFolder = "";
	private final TemplateDrag templateDrag = new TemplateDrag();
	private final RenameDeleteMenu templateMenu = new RenameDeleteMenu();
	private TemplateOrg.Row templateMenuRow;
	private int CONTENT_TOP = 30;
	private int CONTENT_BOTTOM;

	private EditBox itemField;
	private EditBox itemNameField;
	private AbstractWidget itemNameTextEditorBtn;
	private MultiLineEditBox loreBox;
	private AbstractWidget loreEditorBtn;
	private EditBox maxStackField;
	private EditBox maxDamageField;
	private List<EditBox> customDataLineBoxes = new ArrayList<>();
	private List<AbstractWidget> customDataRemoveBtns = new ArrayList<>();
	private AbstractWidget addCustomDataLineBtn;
	private EditBox customModelDataField;
	private EditBox canPlaceOnField;
	private EditBox canBreakField;
	private EditBox enchantField;
	private EditBox attrField;

	private Checkbox unbreakableBox;
	private Checkbox hideEnchBox;
	private Checkbox hideAttrBox;
	private Checkbox hideUnbrBox;
	private Checkbox hideMiscBox;
	private boolean showMaxStack = true;
	private boolean showMaxDamage = true;
	private boolean showUnbreakable = true;

	private ItemStack previewStack = ItemStack.EMPTY;
	private ItemStack tipStack;
	private int tipWrap = -1;
	private boolean tipAdvanced;
	private List<ClientTooltipComponent> tipParts = List.of();
	private Button giveBtn;
	private Button copyBtn;
	private Button saveBtn;
	private Button useHeldBtn;
	private int refreshX, refreshY;
	private int previewFrameH = 140;
	private int previewTipScroll;
	private int previewTipMaxScroll;

	private static SavedState savedState = null;

	private record SavedState(
		String item, String itemName, String lore,
		String maxStack, String maxDamage, String customData,
		String customModelData, String canPlaceOn, String canBreak,
		String enchant, String attr,
		boolean unbreakable, boolean hideEnch, boolean hideAttr,
		boolean hideUnbr, boolean hideMisc
	) {}

	private record ItemSuggestion(Identifier id, String label) {}
	private record CdSuggestion(String key, String snbt, String label) {}
	private record EnchSuggestion(Identifier id, String label) {}

	private List<ItemSuggestion> itemSuggestions = new ArrayList<>();
	private int itemSuggestionIdx = -1;
	private List<CdSuggestion> customDataSuggestions = List.of();
	private int cdSuggestionIdx = -1;
	private List<Identifier> canPlaceOnSuggestions = new ArrayList<>();
	private int cpoSuggestionIdx = -1;
	private List<EnchSuggestion> enchantSuggestions = List.of();
	private int enchSuggestionIdx = -1;
	private int suggestionScroll;

	private int leftPos;
	private int topPos;
	private int scrollOffset;
	private int maxScroll;
	private boolean draggingScroll;
	private double scrollGrabOffset;
	private boolean restoring;
	private String pendingLoreText;
	private String pendingItemNameText;

	public ItemEditorScreen() {
		super(Component.translatable("screen.bj_mapedit.title"));
	}

	@Override
	protected void init() {
		super.init();
		tipStack = null;
		layoutPanel();
		Font font = this.font;

		boolean wasReinit = itemField != null;
		String snapItem = wasReinit ? itemField.getValue() : null;
		String snapItemName = wasReinit ? itemNameField.getValue() : null;
		String snapLore = wasReinit ? loreBox.getValue() : null;
		String snapMaxStack = wasReinit ? maxStackField.getValue() : null;
		String snapMaxDamage = wasReinit ? maxDamageField.getValue() : null;
		List<String> snapCustomData = wasReinit ? new ArrayList<>(customDataLineBoxes.stream().map(EditBox::getValue).toList()) : null;
		String snapModelData = wasReinit ? customModelDataField.getValue() : null;
		String snapCanPlaceOn = wasReinit ? canPlaceOnField.getValue() : null;
		String snapCanBreak = wasReinit ? canBreakField.getValue() : null;
		String snapEnchant = wasReinit ? enchantField.getValue() : null;
		String snapAttr = wasReinit ? attrField.getValue() : null;
		boolean snapUnbr = wasReinit && unbreakableBox.selected();
		boolean snapHideEnch = wasReinit && hideEnchBox.selected();
		boolean snapHideAttr = wasReinit && hideAttrBox.selected();
		boolean snapHideUnbr = wasReinit && hideUnbrBox.selected();
		boolean snapHideMisc = wasReinit && hideMiscBox.selected();
		int snapScroll = wasReinit ? scrollOffset : 0;

		itemField = new EditBox(font, leftPos + INPUT_X, 0, INPUT_W, 16,
			Component.translatable("screen.bj_mapedit.item"));
		itemField.setValue("diamond_sword");
		itemField.setResponder(s -> { updatePreview(); updateItemSuggestions(); });
		this.addRenderableWidget(itemField);

		itemNameField = new EditBox(font, leftPos + INPUT_X, 0, INPUT_W, 16,
			Component.translatable("screen.bj_mapedit.item_name"));
		itemNameField.setResponder(s -> updatePreview());
		this.addRenderableWidget(itemNameField);

		itemNameTextEditorBtn = Button.builder(Component.translatable("screen.bj_mapedit.edit_text"), b -> openItemNameTextEditor())
			.bounds(leftPos + INPUT_X, 0, 88, 16).build();
		this.addRenderableWidget(itemNameTextEditorBtn);

		loreBox = MultiLineEditBox.builder()
			.setX(leftPos + INPUT_X)
			.setY(0)
			.setPlaceholder(Component.empty())
			.build(font, INPUT_W, loreBoxH, Component.translatable("screen.bj_mapedit.lore"));
		loreBox.setCharacterLimit(32767);
		loreBox.setValueListener(s -> updatePreview());
		this.addRenderableWidget(loreBox);

		loreEditorBtn = Button.builder(Component.translatable("screen.bj_mapedit.edit_text"), b -> openLoreTextEditor())
			.bounds(leftPos + INPUT_X, 0, 88, 16).build();
		this.addRenderableWidget(loreEditorBtn);

		maxStackField = new EditBox(font, leftPos + INPUT_X, 0, INPUT_W, 16,
			Component.translatable("screen.bj_mapedit.max_stack_size"));
		maxStackField.setResponder(s -> updatePreview());
		this.addRenderableWidget(maxStackField);

		maxDamageField = new EditBox(font, leftPos + INPUT_X, 0, INPUT_W, 16,
			Component.translatable("screen.bj_mapedit.max_damage"));
		maxDamageField.setResponder(s -> updatePreview());
		this.addRenderableWidget(maxDamageField);

		clearCustomDataLines();
		createCustomDataLine("");

		addCustomDataLineBtn = Button.builder(Component.literal("+"), b -> addCustomDataLine())
			.bounds(leftPos + INPUT_X, 0, 20, 16).build();
		this.addRenderableWidget(addCustomDataLineBtn);

		customModelDataField = new EditBox(font, leftPos + INPUT_X, 0, INPUT_W, 16,
			Component.translatable("screen.bj_mapedit.custom_model_data"));
		customModelDataField.setResponder(s -> updatePreview());
		this.addRenderableWidget(customModelDataField);

		canPlaceOnField = new EditBox(font, leftPos + INPUT_X, 0, INPUT_W, 16,
			Component.translatable("screen.bj_mapedit.can_place_on"));
		canPlaceOnField.setResponder(s -> { updatePreview(); updateCanPlaceOnSuggestions(); });
		this.addRenderableWidget(canPlaceOnField);

		canBreakField = new EditBox(font, leftPos + INPUT_X, 0, INPUT_W, 16,
			Component.translatable("screen.bj_mapedit.can_break"));
		canBreakField.setResponder(s -> { updatePreview(); updateCanPlaceOnSuggestions(); });
		this.addRenderableWidget(canBreakField);

		enchantField = new EditBox(font, leftPos + INPUT_X, 0, INPUT_W, 16,
			Component.translatable("screen.bj_mapedit.enchantments_hint"));
		enchantField.setResponder(s -> { updatePreview(); updateEnchantSuggestions(); });
		this.addRenderableWidget(enchantField);

		attrField = new EditBox(font, leftPos + INPUT_X, 0, INPUT_W, 16,
			Component.translatable("screen.bj_mapedit.attributes_hint"));
		attrField.setResponder(s -> updatePreview());
		this.addRenderableWidget(attrField);

		unbreakableBox = Checkbox.builder(Component.translatable("screen.bj_mapedit.unbreakable"), font)
			.pos(leftPos + LABEL_X, 0)
			.onValueChange((box, val) -> updatePreview())
			.build();
		this.addRenderableWidget(unbreakableBox);

		hideEnchBox = Checkbox.builder(Component.translatable("screen.bj_mapedit.hide_enchantments"), font)
			.pos(leftPos + LABEL_X, 0)
			.onValueChange((box, val) -> updatePreview())
			.build();
		this.addRenderableWidget(hideEnchBox);

		hideAttrBox = Checkbox.builder(Component.translatable("screen.bj_mapedit.hide_attributes"), font)
			.pos(leftPos + LABEL_X, 0)
			.onValueChange((box, val) -> updatePreview())
			.build();
		this.addRenderableWidget(hideAttrBox);

		hideUnbrBox = Checkbox.builder(Component.translatable("screen.bj_mapedit.hide_unbreakable"), font)
			.pos(leftPos + LABEL_X, 0)
			.onValueChange((box, val) -> updatePreview())
			.build();
		this.addRenderableWidget(hideUnbrBox);

		hideMiscBox = Checkbox.builder(Component.translatable("screen.bj_mapedit.hide_misc"), font)
			.pos(leftPos + LABEL_X, 0)
			.onValueChange((box, val) -> updatePreview())
			.build();
		this.addRenderableWidget(hideMiscBox);

		repositionAllWidgets();

		giveBtn = this.addRenderableWidget(Button.builder(
			Component.translatable("screen.bj_mapedit.give"),
			b -> giveItem()
		).bounds(leftPos + RIGHT_X, topPos + 132, 132, 20).build());

		copyBtn = this.addRenderableWidget(Button.builder(
			Component.translatable("screen.bj_mapedit.copy"),
			b -> copyCommand()
		).bounds(leftPos + RIGHT_X, topPos + 156, 132, 20).build());

		saveBtn = this.addRenderableWidget(Button.builder(
			Component.translatable("screen.bj_mapedit.save_template"),
			b -> saveTemplate()
		).bounds(leftPos + RIGHT_X, topPos + 180, 132, 20).build());

		useHeldBtn = this.addRenderableWidget(Button.builder(
			Component.translatable("screen.bj_mapedit.use_held"),
			b -> useHeldItem()
		).bounds(leftPos + RIGHT_X, topPos + 228, 132, 20).build());

		templateRenameBox = new EditBox(font, 0, -1000, 80, 16, Component.empty());
		templateRenameBox.setMaxLength(24);
		templateRenameBox.visible = false;
		this.addRenderableWidget(templateRenameBox);
		layoutActionButtons();
		layoutFlagBoxes();

		if (wasReinit) {
			itemField.setValue(snapItem);
			itemNameField.setValue(snapItemName);
			if (snapLore != null) {
				setLoreValue(snapLore);
			}
			maxStackField.setValue(snapMaxStack);
			maxDamageField.setValue(snapMaxDamage);
			if (snapCustomData != null && !snapCustomData.isEmpty()) {
				clearCustomDataLines();
				for (String line : snapCustomData) createCustomDataLine(line);
			}
			customModelDataField.setValue(snapModelData);
			canPlaceOnField.setValue(snapCanPlaceOn);
			canBreakField.setValue(snapCanBreak);
			enchantField.setValue(snapEnchant);
			attrField.setValue(snapAttr);
			setCheckedIfNeeded(unbreakableBox, snapUnbr);
			setCheckedIfNeeded(hideEnchBox, snapHideEnch);
			setCheckedIfNeeded(hideAttrBox, snapHideAttr);
			setCheckedIfNeeded(hideUnbrBox, snapHideUnbr);
			setCheckedIfNeeded(hideMiscBox, snapHideMisc);
			scrollOffset = snapScroll;
		} else if (savedState != null) {
			restoreState();
			selectedTemplate = sessionSelectedTemplate;
			selectedFolder = sessionSelectedFolder;
		}

		if (pendingItemNameText != null) {
			itemNameField.setValue(pendingItemNameText);
			pendingItemNameText = null;
		}
		if (pendingLoreText != null) {
			setLoreValue(pendingLoreText);
			pendingLoreText = null;
		}

		updatePreview();
		repositionAllWidgets();
	}

	@Override
	public void added() {
		super.added();
		if (pendingItemNameText != null) {
			itemNameField.setValue(pendingItemNameText);
			pendingItemNameText = null;
		}
		if (pendingLoreText != null) {
			setLoreValue(pendingLoreText);
			pendingLoreText = null;
			repositionAllWidgets();
			updatePreview();
		}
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
		int labelW = 56;
		if (this.font != null) {
			labelW = Math.max(labelW, this.font.width(I18n.get("screen.bj_mapedit.custom_data")) + 10);
			labelW = Math.max(labelW, this.font.width(I18n.get("screen.bj_mapedit.can_place_on")) + 10);
		}
		INPUT_X = LABEL_X + labelW;
		int rightW = Math.max(96, (WIDTH - 20) * 36 / 100);
		if (WIDTH < 420) rightW = Math.max(84, WIDTH * 32 / 100);
		RIGHT_X = Math.max(INPUT_X + 56, WIDTH - rightW - 8);
		INPUT_W = Math.max(48, RIGHT_X - INPUT_X - 14);
		loreBoxH = Mth.clamp(HEIGHT * 16 / 100, 48, 140);
		updateTemplateScroll();
		layoutRefreshIcon();
	}

	private int templateRailX() {
		return templateRailX;
	}

	private void repositionAllWidgets() {
		if (itemField == null || loreBox == null || addCustomDataLineBtn == null) return;
		int y = topPos + CONTENT_TOP + 2 - scrollOffset;
		int totalHeight = 0;

		placeLeft(itemField, y); y += ROW_H; totalHeight += ROW_H;
		placeLeft(itemNameField, y); y += ROW_H; totalHeight += ROW_H;
		itemNameTextEditorBtn.setX(leftPos + INPUT_X); itemNameTextEditorBtn.setY(y); y += ROW_H; totalHeight += ROW_H;
		loreBox.setX(leftPos + INPUT_X);
		loreBox.setY(y);
		loreBox.setWidth(INPUT_W);
		loreBox.setHeight(loreBoxH);
		y += loreBoxH + 4; totalHeight += loreBoxH + 4;
		loreEditorBtn.setX(leftPos + INPUT_X);
		loreEditorBtn.setY(y); y += ROW_H; totalHeight += ROW_H;
		placeOptional(maxStackField, showMaxStack, y); y += ROW_H; totalHeight += ROW_H;
		placeOptional(maxDamageField, showMaxDamage, y); y += ROW_H; totalHeight += ROW_H;
		for (int i = 0; i < customDataLineBoxes.size(); i++) {
			customDataLineBoxes.get(i).setX(leftPos + INPUT_X);
			boolean cdMinus = customDataLineBoxes.size() > 1;
			customDataLineBoxes.get(i).setWidth(cdMinus ? INPUT_W - 20 : INPUT_W);
			customDataLineBoxes.get(i).setY(y);
			if (i < customDataRemoveBtns.size()) {
				customDataRemoveBtns.get(i).setX(leftPos + INPUT_X + INPUT_W - 18);
				customDataRemoveBtns.get(i).setY(y);
				customDataRemoveBtns.get(i).visible = customDataLineBoxes.size() > 1;
			}
			y += ROW_H; totalHeight += ROW_H;
		}
		addCustomDataLineBtn.setX(leftPos + INPUT_X); addCustomDataLineBtn.setY(y); y += ROW_H; totalHeight += ROW_H;
		placeLeft(customModelDataField, y); y += ROW_H; totalHeight += ROW_H;
		placeLeft(canPlaceOnField, y); y += ROW_H; totalHeight += ROW_H;
		placeLeft(canBreakField, y); y += ROW_H; totalHeight += ROW_H;
		placeLeft(enchantField, y); y += ROW_H; totalHeight += ROW_H;
		placeLeft(attrField, y); y += ROW_H; totalHeight += ROW_H;


		maxScroll = Math.max(0, totalHeight + 8 - (CONTENT_BOTTOM - CONTENT_TOP));
		scrollOffset = Mth.clamp(scrollOffset, 0, maxScroll);
	}


	private void placeLeft(net.minecraft.client.gui.components.AbstractWidget w, int y) {
		if (w == null) return;
		w.setX(leftPos + INPUT_X);
		w.setY(y);
		w.setWidth(INPUT_W);
	}

	private void placeOptional(net.minecraft.client.gui.components.AbstractWidget w, boolean show, int y) {
		if (w == null) return;
		w.visible = show;
		if (show) { w.setX(leftPos + INPUT_X); w.setWidth(INPUT_W); }
		w.setY(show ? y : -1000);
	}

	private void refreshFieldVisibility(ItemStack stack) {
		boolean damageable = stack.getMaxDamage() > 0;
		showMaxStack = true;
		showMaxDamage = damageable;
		showUnbreakable = damageable;
		if (maxStackField != null) maxStackField.visible = showMaxStack;
		if (maxDamageField != null) maxDamageField.visible = showMaxDamage;
		if (unbreakableBox != null) unbreakableBox.visible = true;
		if (hideEnchBox != null) hideEnchBox.visible = true;
		if (hideAttrBox != null) hideAttrBox.visible = true;
		if (hideUnbrBox != null) hideUnbrBox.visible = true;
		if (hideMiscBox != null) hideMiscBox.visible = true;
	}

	private void updatePreview() {
		if (restoring || itemField == null) return;
		boolean prevDmg = showMaxDamage;
		boolean prevUnbr = showUnbreakable;
		try {
			previewStack = buildItemStack();
		} catch (Exception ignored) {
			previewStack = ItemStack.EMPTY;
		}
		if (prevDmg != showMaxDamage || prevUnbr != showUnbreakable) {
			repositionAllWidgets();
		}
	}

	private ItemStack buildItemStack() {
		Identifier itemId = SafeIds.tryParseItem(itemField.getValue());
		if (itemId == null) return ItemStack.EMPTY;
		Optional<Holder.Reference<Item>> itemHolder = BuiltInRegistries.ITEM.get(itemId);
		if (itemHolder.isEmpty()) return ItemStack.EMPTY;
		ItemStack stack = new ItemStack(itemHolder.get());


		Item item = stack.getItem();

		refreshFieldVisibility(stack);

		String itemNameText = itemNameField.getValue().trim();
		if (!itemNameText.isEmpty()) {
			Component nameComp = SectionText.toComponent(itemNameText, Style.EMPTY.withItalic(false));
			stack.set(DataComponents.CUSTOM_NAME, nameComp);
		}

		String loreText = loreBox.getValue();
		String[] loreLineTexts = loreText.split("\n", -1);
		boolean anyLore = false;
		for (String line : loreLineTexts) {
			if (!line.trim().isEmpty()) { anyLore = true; break; }
		}
		if (anyLore) {
			List<Component> lines = new ArrayList<>();
			Style baseLoreStyle = Style.EMPTY.withItalic(false);
			for (String line : loreLineTexts) {
				if (!line.trim().isEmpty()) {
					lines.add(SectionText.toComponent(line, baseLoreStyle));
				} else {
					lines.add(Component.empty());
				}
			}
			stack.set(DataComponents.LORE, new ItemLore(lines));
		}

		String maxStackText = maxStackField.getValue().trim();
		if (!maxStackText.isEmpty()) {
			try {
				int val = Integer.parseInt(maxStackText);
				if (val >= 1 && val <= 99 && (val == 1 || !stack.has(DataComponents.MAX_DAMAGE))) {
					stack.set(DataComponents.MAX_STACK_SIZE, val);
				}
			} catch (NumberFormatException ignored) {}
		}

		String maxDamageText = maxDamageField.getValue().trim();
		if (!maxDamageText.isEmpty() && stack.getMaxDamage() > 0) {
			try {
				int val = Integer.parseInt(maxDamageText);
				if (val > 0) {
					stack.set(DataComponents.MAX_DAMAGE, val);
				}
			} catch (NumberFormatException ignored) {}
		}

		CompoundTag mergedCustomData = new CompoundTag();
		for (EditBox box : customDataLineBoxes) {
			CompoundTag tag = parseCustomDataLine(box.getValue());
			if (tag != null && !tag.isEmpty()) {
				mergedCustomData = mergedCustomData.merge(tag);
			}
		}
		if (!mergedCustomData.isEmpty()) {
			stack.set(DataComponents.CUSTOM_DATA, CustomData.of(mergedCustomData));
		}

		String modelDataText = customModelDataField.getValue().trim();
		if (!modelDataText.isEmpty()) {
			try {
				int val = Integer.parseInt(modelDataText);
				stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of((float) val), List.of(), List.of(), List.of()));
			} catch (NumberFormatException ignored) {}
		}

		AdventureModePredicate canPlaceOn = blockPredicate(canPlaceOnField.getValue());
		if (canPlaceOn != null) stack.set(DataComponents.CAN_PLACE_ON, canPlaceOn);
		AdventureModePredicate canBreak = blockPredicate(canBreakField.getValue());
		if (canBreak != null) stack.set(DataComponents.CAN_BREAK, canBreak);

		TooltipDisplay display = TooltipDisplay.DEFAULT;
		if (unbreakableBox.selected()) {
			stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
			if (hideUnbrBox.selected()) display = display.withHidden(DataComponents.UNBREAKABLE, true);
		}

		String enchantText = enchantField.getValue().trim();
		if (!enchantText.isEmpty() && this.minecraft.level != null) {
			Optional<Registry<Enchantment>> enchReg = this.minecraft.level.registryAccess().lookup(Registries.ENCHANTMENT);
			if (enchReg.isPresent()) {
				ItemEnchantments.Mutable enchBuilder = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
				for (String part : enchantText.split(",")) {
					Identifier enchId = parseEnchId(part);
					if (enchId == null) continue;
					Optional<Holder.Reference<Enchantment>> enchHolder = enchReg.get()
						.get(ResourceKey.create(Registries.ENCHANTMENT, enchId));
					if (enchHolder.isEmpty()) continue;
					int level = parseEnchLevel(part);
					if (level > 0) {
						enchBuilder.set(enchHolder.get(), Math.min(level, 255));
					}
				}
				ItemEnchantments ench = enchBuilder.toImmutable();
				if (!ench.isEmpty()) {
					DataComponentType<ItemEnchantments> enchType = enchantComponent(stack);
					stack.set(enchType, ench);
					if (hideEnchBox.selected()) display = display.withHidden(enchType, true);
				}
			}
		}

		String attrText = attrField.getValue().trim();
		if (!attrText.isEmpty()) {
			ItemAttributeModifiers.Builder attrBuilder = ItemAttributeModifiers.builder();
			int attrIndex = 0;
			for (String part : attrText.split(";")) {
				String[] all = part.trim().split(":");
				int k = attrAmountIndex(all);
				if (k > 0) {
					String[] segs = new String[all.length - k + 1];
					segs[0] = String.join(":", Arrays.copyOfRange(all, 0, k));
					System.arraycopy(all, k, segs, 1, all.length - k);
					Identifier attrId = Identifier.tryParse(segs[0].trim());
					if (attrId != null) {
						Optional<Holder.Reference<Attribute>> attrHolder = BuiltInRegistries.ATTRIBUTE.get(
							ResourceKey.create(Registries.ATTRIBUTE, attrId));
						if (attrHolder.isPresent()) {
							try {
								double amount = Double.parseDouble(segs[1].trim());
								if (!Double.isFinite(amount)) continue;
								AttributeModifier.Operation op = AttributeModifier.Operation.ADD_VALUE;
								if (segs.length >= 3) {
									String opStr = segs[2].trim().toLowerCase(Locale.ROOT);
									if (opStr.contains("multiplied_base") || opStr.contains("multiply_base")) {
										op = AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
									} else if (opStr.contains("multiplied_total") || opStr.contains("multiply_total")) {
										op = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
									}
								}
								EquipmentSlotGroup slot = EquipmentSlotGroup.ANY;
								if (segs.length >= 4) {
									String slotStr = segs[3].trim();
									for (EquipmentSlotGroup g : EquipmentSlotGroup.values()) {
										if (g.name().equalsIgnoreCase(slotStr)) slot = g;
									}
								}
								Identifier modifierId = BjMapEdit.id(("custom_attr_" + itemId + "_" +
									attrHolder.get().value().getDescriptionId() + "_" + slot.name() + "_" + attrIndex++)
									.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_"));
								AttributeModifier modifier = new AttributeModifier(modifierId, amount, op);
								attrBuilder.add(attrHolder.get(), modifier, slot);
							} catch (NumberFormatException ignored) {}
						}
					}
				}
			}
			ItemAttributeModifiers mods = attrBuilder.build();
			if (!mods.modifiers().isEmpty()) {
				stack.set(DataComponents.ATTRIBUTE_MODIFIERS, mods);
			}
		}
		if (hideAttrBox.selected()) display = display.withHidden(DataComponents.ATTRIBUTE_MODIFIERS, true);

		if (hideMiscBox.selected()) {
			for (DataComponentType<?> type : MISC_TOOLTIP_COMPONENTS) display = display.withHidden(type, true);
		}
		if (!display.equals(TooltipDisplay.DEFAULT)) {
			stack.set(DataComponents.TOOLTIP_DISPLAY, display);
		}

		return stack;
	}

	private void giveItem() {
		ItemStack stack = buildItemStack();
		if (stack.isEmpty()) {
			notifyPlayer(Component.translatable("screen.bj_mapedit.item_invalid"));
			return;
		}
		EditorAccess.giveItem(stack);
	}

	private static void notifyPlayer(Component message) {
		var player = Minecraft.getInstance().player;
		if (player != null) player.sendOverlayMessage(message);
	}

	private static DataComponentType<ItemEnchantments> enchantComponent(ItemStack stack) {
		return stack.getPrototype().has(DataComponents.STORED_ENCHANTMENTS) ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS;
	}

	private static AdventureModePredicate blockPredicate(String text) {
		String trimmed = text == null ? "" : text.trim();
		if (trimmed.isEmpty()) return null;
		List<BlockPredicate> predicates = new ArrayList<>();
		for (String part : trimmed.split(",")) {
			String entry = part.trim();
			if (entry.startsWith("#")) {
				Identifier tagId = Identifier.tryParse(entry.substring(1).trim());
				if (tagId == null) continue;
				BuiltInRegistries.BLOCK.get(TagKey.create(Registries.BLOCK, tagId))
					.ifPresent(tag -> {
						HolderSet<Block> holderSet = tag;
						predicates.add(new BlockPredicate(Optional.of(holderSet), Optional.empty(), Optional.empty(), DataComponentMatchers.ANY));
					});
				continue;
			}
			Identifier blockId = Identifier.tryParse(entry);
			if (blockId == null) continue;
			BuiltInRegistries.BLOCK.get(ResourceKey.create(Registries.BLOCK, blockId))
				.ifPresent(holder -> {
					HolderSet<Block> holderSet = HolderSet.direct(holder);
					predicates.add(new BlockPredicate(Optional.of(holderSet), Optional.empty(), Optional.empty(), DataComponentMatchers.ANY));
				});
		}
		return predicates.isEmpty() ? null : new AdventureModePredicate(predicates);
	}

	private static String blockIds(AdventureModePredicate predicate) {
		if (predicate == null) return "";
		List<String> ids = new ArrayList<>();
		for (BlockPredicate bp : ((AdventureModePredicateAccessor) (Object) predicate).mapedit$predicates()) {
			if (bp.blocks().isEmpty()) continue;
			Optional<TagKey<Block>> tag = bp.blocks().get().unwrapKey();
			if (tag.isPresent()) {
				ids.add("#" + tag.get().location());
				continue;
			}
			for (Holder<Block> h : bp.blocks().get()) {
				Identifier blkId = BuiltInRegistries.BLOCK.getKey(h.value());
				if (blkId != null) ids.add(blkId.toString());
			}
		}
		return String.join(",", ids);
	}

	private EditBox blockField() {
		return canBreakField != null && canBreakField.isFocused() ? canBreakField : canPlaceOnField;
	}

	private void useHeldItem() {
		if (Minecraft.getInstance().player == null) return;
		ItemStack held = Minecraft.getInstance().player.getMainHandItem();
		if (held.isEmpty()) {
			Minecraft.getInstance().player.sendOverlayMessage(Component.translatable("screen.bj_mapedit.held_empty"));
			return;
		}
		restoring = true;

		itemField.setValue(BuiltInRegistries.ITEM.getKey(held.getItem()).toString());

		Component customName = held.get(DataComponents.CUSTOM_NAME);
		itemNameField.setValue(customName != null ? componentToSectionText(customName) : "");

		ItemLore lore = held.get(DataComponents.LORE);
		if (lore != null && !lore.lines().isEmpty()) {
			List<String> heldLore = new ArrayList<>();
			for (Component line : lore.lines()) heldLore.add(componentToSectionText(line));
			setLoreValue(String.join("\n", heldLore));
		} else {
			setLoreValue("");
		}

		Integer maxStack = held.get(DataComponents.MAX_STACK_SIZE);
		maxStackField.setValue(maxStack != null ? String.valueOf(maxStack) : "");
		maxDamageField.setValue(held.getMaxDamage() > 0 ? String.valueOf(held.getMaxDamage()) : "");

		CustomData cd = held.get(DataComponents.CUSTOM_DATA);
		clearCustomDataLines();
		EditBox cdBox = createCustomDataLine(cd != null && !cd.copyTag().isEmpty() ? cd.copyTag().toString() : "");

		CustomModelData cmd = held.get(DataComponents.CUSTOM_MODEL_DATA);
		Float cmdValue = cmd != null ? cmd.getFloat(0) : null;
		customModelDataField.setValue(cmdValue != null ? String.valueOf(cmdValue.intValue()) : "");

		canPlaceOnField.setValue(blockIds(held.get(DataComponents.CAN_PLACE_ON)));
		canBreakField.setValue(blockIds(held.get(DataComponents.CAN_BREAK)));

		ItemEnchantments ench = held.get(enchantComponent(held));
		if (ench != null && !ench.isEmpty()) {
			List<String> parts = new ArrayList<>();
			for (var e : ench.entrySet()) {
				Identifier enchId = e.getKey().unwrapKey().map(rk -> rk.identifier()).orElse(null);
				if (enchId != null) parts.add(enchId + ":" + e.getIntValue());
			}
			enchantField.setValue(String.join(",", parts));
		} else {
			enchantField.setValue("");
		}

		ItemAttributeModifiers attrs = held.get(DataComponents.ATTRIBUTE_MODIFIERS);
		if (attrs != null && !attrs.modifiers().isEmpty()) {
			List<String> parts = new ArrayList<>();
			for (ItemAttributeModifiers.Entry e : attrs.modifiers()) {
				Identifier attrId = e.attribute().unwrapKey().map(rk -> rk.identifier()).orElse(null);
				if (attrId == null) continue;
				AttributeModifier mod = e.modifier();
				String opStr = switch (mod.operation()) {
					case ADD_VALUE -> "add_value";
					case ADD_MULTIPLIED_BASE -> "multiplied_base";
					case ADD_MULTIPLIED_TOTAL -> "multiplied_total";
				};
				parts.add(attrId + ":" + mod.amount() + ":" + opStr
					+ ":" + e.slot().name().toLowerCase(Locale.ROOT));
			}
			attrField.setValue(String.join(";", parts));
		} else {
			attrField.setValue("");
		}

		TooltipDisplay heldDisplay = held.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT);
		boolean unbr = held.has(DataComponents.UNBREAKABLE);
		setCheckedIfNeeded(unbreakableBox, unbr);
		setCheckedIfNeeded(hideUnbrBox, unbr && !heldDisplay.shows(DataComponents.UNBREAKABLE));
		boolean hasEnch = ench != null && !ench.isEmpty();
		setCheckedIfNeeded(hideEnchBox, hasEnch && !heldDisplay.shows(enchantComponent(held)));
		boolean hasAttr = attrs != null && !attrs.modifiers().isEmpty();
		setCheckedIfNeeded(hideAttrBox, hasAttr && !heldDisplay.shows(DataComponents.ATTRIBUTE_MODIFIERS));
		setCheckedIfNeeded(hideMiscBox, heldDisplay.hiddenComponents().containsAll(MISC_TOOLTIP_COMPONENTS));

		restoring = false;
		repositionAllWidgets();
		updatePreview();
	}

	private String componentToSectionText(Component comp) {
		return SectionText.fromComponent(comp, Style.EMPTY.withItalic(true));
	}

	private void copyCommand() {
		ItemStack stack = buildItemStack();
		if (stack.isEmpty()) {
			notifyPlayer(Component.translatable("screen.bj_mapedit.item_invalid"));
			return;
		}
		List<String> skipped = new ArrayList<>();
		GiveCommands.copy(GiveCommands.give(stack, skipped));
		if (!skipped.isEmpty()) {
			notifyPlayer(Component.translatable("screen.bj_mapedit.copied_partial", String.join(", ", skipped)));
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		AbstractWidget anchor = suggestionAnchor();
		if (anchor != null) {
			int total = suggestionCount(anchor);
			if (SuggestionPopup.maxScroll(total) > 0) {
				suggestionScroll = SuggestionPopup.scrollBy(suggestionScroll, total, scrollY);
				return true;
			}
		}
		int previewX = leftPos + RIGHT_X;
		int previewY = topPos + CONTENT_TOP;
		int previewW = Math.max(64, WIDTH - RIGHT_X - 8);
		if (previewTipMaxScroll > 0
			&& mouseX >= previewX && mouseX < previewX + previewW
			&& mouseY >= previewY && mouseY < previewY + previewFrameH) {
			previewTipScroll = Mth.clamp(previewTipScroll - (int) (scrollY * 10), 0, previewTipMaxScroll);
			return true;
		}
		if (inTemplateRail(mouseX, mouseY)) {
			if (templateMaxScroll > 0) {
				templateScroll = Mth.clamp(templateScroll - (int) (scrollY * 20), 0, templateMaxScroll);
				syncTemplateRenameBox();
			}
			return true;
		}
		if (loreBox != null && loreBox.isMouseOver(mouseX, mouseY)
			&& loreBox.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
			return true;
		}
		if (mouseX >= leftPos && mouseX < leftPos + INPUT_X + INPUT_W + 12
			&& mouseY >= topPos + CONTENT_TOP && mouseY < topPos + CONTENT_BOTTOM) {
			scrollOffset = Mth.clamp(scrollOffset - (int)(scrollY * 20), 0, maxScroll);
			repositionAllWidgets();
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

		g.enableScissor(leftPos, topPos + CONTENT_TOP - 2, leftPos + RIGHT_X - 8, topPos + CONTENT_BOTTOM + 2);
		for (var child : this.children()) {
			if (child instanceof AbstractWidget w && w != templateRenameBox && !isFooterWidget(w) && w.getX() < leftPos + RIGHT_X - 8 && !coversSuggestionList(w)) {
				if (w == loreBox) {
					UiTheme.drawInputWell(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), w.isFocused());
				}
				w.extractRenderState(g, mouseX, mouseY, partialTick);
					if (w == loreBox) UiTheme.strokeInputWell(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), w.isFocused());
			}
		}
		g.disableScissor();
		for (var child : this.children()) {
			if (child instanceof AbstractWidget w && w != templateRenameBox
				&& (isFooterWidget(w) || w.getX() >= leftPos + RIGHT_X - 8)) {
				w.extractRenderState(g, mouseX, mouseY, partialTick);
			}
		}

		drawLabel(g, itemField.getY(), I18n.get("screen.bj_mapedit.item"));
		drawLabel(g, itemNameField.getY(), I18n.get("screen.bj_mapedit.item_name"));
		if (loreBox != null) {
			drawLabel(g, loreBox.getY(), I18n.get("screen.bj_mapedit.lore"));
		}
		if (showMaxStack) {
			drawLabel(g, maxStackField.getY(), I18n.get("screen.bj_mapedit.max_stack_size"));
		}
		if (showMaxDamage) {
			drawLabel(g, maxDamageField.getY(), I18n.get("screen.bj_mapedit.max_damage"));
		}
		if (!customDataLineBoxes.isEmpty()) {
			drawLabel(g, customDataLineBoxes.get(0).getY(), I18n.get("screen.bj_mapedit.custom_data"));
		}
		drawLabel(g, customModelDataField.getY(), I18n.get("screen.bj_mapedit.custom_model_data"));
		drawLabel(g, canPlaceOnField.getY(), I18n.get("screen.bj_mapedit.can_place_on"));
		drawLabel(g, canBreakField.getY(), I18n.get("screen.bj_mapedit.can_break"));
		drawLabel(g, enchantField.getY(), I18n.get("screen.bj_mapedit.enchantments"));
		drawLabel(g, attrField.getY(), I18n.get("screen.bj_mapedit.attributes"));

		int frameX = leftPos + RIGHT_X;
		int frameY = topPos + CONTENT_TOP;
		int colW = Math.max(64, WIDTH - RIGHT_X - 8);
		List<ClientTooltipComponent> tipParts = previewTooltipParts(colW - 20);
		int tipInnerW = 0;
		int tipInnerH = 0;
		if (!tipParts.isEmpty()) {
			tipInnerH = tipParts.size() == 1 ? -2 : 0;
			for (ClientTooltipComponent part : tipParts) {
				tipInnerW = Math.max(tipInnerW, part.getWidth(font));
				tipInnerH += part.getHeight(font);
			}
			if (tipParts.size() > 1) {
				tipInnerH += 2;
			}
		}
		int frameW = colW;
		int itemAreaTop = 8;
		int itemPx = Mth.clamp(colW / 3, 32, 72);
		int itemGap = 6;
		int neededH = itemAreaTop + itemPx + itemGap + (tipParts.isEmpty() ? 0 : tipInnerH + 10) + 6;
		int maxFrameH = maxPreviewFrameH();
		int minFrameH = Math.min(78, maxFrameH);
		previewFrameH = Mth.clamp(neededH, minFrameH, maxFrameH);

		layoutActionButtons();
		layoutFlagBoxes();

		UiTheme.drawPreviewFrame(g, frameX, frameY, frameW, previewFrameH);
		int itemX = frameX + (frameW - itemPx) / 2;
		int itemY = frameY + itemAreaTop;
		if (!previewStack.isEmpty()) {
			float scale = itemPx / 16.0F;
			g.pose().pushMatrix();
			g.pose().translate((float) itemX, (float) itemY);
			g.pose().scale(scale, scale);
			g.item(previewStack, 0, 0);
			g.itemDecorations(font, previewStack, 0, 0);
			g.pose().popMatrix();
		}

		UiTheme.drawScrollBar(g, leftPos + INPUT_X + INPUT_W + 4, topPos + CONTENT_TOP, CONTENT_BOTTOM - CONTENT_TOP, scrollOffset, maxScroll);
		if (!previewStack.isEmpty() && !tipParts.isEmpty()) {
			int tipX = frameX + 8;
			int tipY = itemY + itemPx + itemGap;
			int clipBottom = frameY + previewFrameH - 4;
			int visibleH = Math.max(0, clipBottom - (tipY - 3));
			previewTipMaxScroll = Math.max(0, (tipInnerH + 6) - visibleH);
			previewTipScroll = Mth.clamp(previewTipScroll, 0, previewTipMaxScroll);
			g.enableScissor(frameX + 3, Math.max(frameY + 3, tipY - 3), frameX + frameW - 3, clipBottom);
			drawPinnedTooltip(g, tipParts, tipX, tipY - previewTipScroll, tipInnerW, tipInnerH);
			g.disableScissor();
		}
		UiTheme.pushOverlay(g);
		drawSuggestions(g, mouseX, mouseY);
		templateMenu.draw(g, font, mouseX, mouseY);
		if (refreshHover) {
			g.setTooltipForNextFrame(font, Component.translatable("screen.bj_mapedit.reset"), mouseX, mouseY);
		}
	}


	private int maxPreviewFrameH() {
		int flagsH = 5 * 18;
		return Math.max(56, HEIGHT - CONTENT_TOP - 8 - flagsH - FOOTER_H);
	}


	private void layoutFlagBoxes() {
		int x = leftPos + RIGHT_X;
		int colW = Math.max(64, WIDTH - RIGHT_X - 8);
		int y = topPos + CONTENT_TOP + previewFrameH + 6;
		int row = 18;
		Checkbox[] boxes = {unbreakableBox, hideEnchBox, hideAttrBox, hideUnbrBox, hideMiscBox};
		for (Checkbox box : boxes) {
			if (box == null) continue;
			box.setX(x);
			box.setY(y);
			box.setWidth(colW);
			box.setHeight(18);
			y += row;
		}
	}

	private void layoutActionButtons() {
		if (giveBtn == null) {
			return;
		}
		int btnH = 20;
		int footerY = topPos + HEIGHT - FOOTER_H + (FOOTER_H - btnH) / 2;
		int pad = 8;
		int gap = 6;
		int heldW = footerBtnW(useHeldBtn);
		int copyW = footerBtnW(copyBtn);
		int saveW = footerBtnW(saveBtn);
		int giveW = footerBtnW(giveBtn);
		int inner = Math.max(8, WIDTH - pad * 2);
		int need = heldW + copyW + giveW + saveW + gap * 3;
		if (need > inner) {
			float s = (float) (inner - gap * 3) / (heldW + copyW + giveW + saveW);
			heldW = Math.max(36, (int) (heldW * s));
			copyW = Math.max(36, (int) (copyW * s));
			giveW = Math.max(36, (int) (giveW * s));
			saveW = Math.max(36, (int) (saveW * s));
		}
		int x = leftPos + pad;
		useHeldBtn.setPosition(x, footerY);
		useHeldBtn.setWidth(heldW);
		useHeldBtn.setHeight(btnH);
		x += heldW + gap;
		copyBtn.setPosition(x, footerY);
		copyBtn.setWidth(copyW);
		copyBtn.setHeight(btnH);
		x += copyW + gap;
		giveBtn.setPosition(x, footerY);
		giveBtn.setWidth(giveW);
		giveBtn.setHeight(btnH);
		saveBtn.setPosition(leftPos + WIDTH - pad - saveW, footerY);
		saveBtn.setWidth(saveW);
		saveBtn.setHeight(btnH);
	}

	private int footerBtnW(Button b) {
		return Math.max(52, this.font.width(b.getMessage()) + 22);
	}

	private boolean isFooterWidget(AbstractWidget w) {
		return w == useHeldBtn || w == copyBtn || w == giveBtn || w == saveBtn;
	}

	private boolean handleFooterClick(double mx, double my, int button) {
		if (!UiTheme.inFooterBar(mx, my, leftPos, topPos, WIDTH, HEIGHT, FOOTER_H)) return false;
		if (UiTheme.clickWidgets(mx, my, button, useHeldBtn, copyBtn, giveBtn, saveBtn)) return true;
		if (button == InputConstants.MOUSE_BUTTON_LEFT) setFocused(null);
		return true;
	}


	private List<ClientTooltipComponent> previewTooltipParts(int wrapW) {
		boolean advanced = this.minecraft.options.advancedItemTooltips;
		if (previewStack == tipStack && wrapW == tipWrap && advanced == tipAdvanced) return tipParts;
		List<ClientTooltipComponent> parts = buildTooltipParts(wrapW);
		tipStack = previewStack;
		tipWrap = wrapW;
		tipAdvanced = advanced;
		tipParts = parts;
		return parts;
	}

	private List<ClientTooltipComponent> buildTooltipParts(int wrapW) {
		List<ClientTooltipComponent> parts = new ArrayList<>();
		if (previewStack.isEmpty()) {
			return parts;
		}
		int max = Math.max(8, wrapW);
		for (Component line : getTooltipFromItem(this.minecraft, previewStack)) {
			for (FormattedCharSequence seq : this.font.split(line, max)) {
				parts.add(ClientTooltipComponent.create(seq));
			}
		}
		previewStack.getTooltipImage().ifPresent(img -> {
			ClientTooltipComponent extra = ClientTooltipComponent.create(img);
			if (parts.isEmpty()) {
				parts.add(extra);
			} else {
				parts.add(Math.min(1, parts.size()), extra);
			}
		});
		return parts;
	}

	private void drawPinnedTooltip(GuiGraphicsExtractor g, List<ClientTooltipComponent> parts, int x, int y, int width, int height) {
		if (parts.isEmpty()) {
			return;
		}
		g.nextStratum();
		TooltipRenderUtil.extractTooltipBackground(g, x, y, width, height, null);
		int cy = y;
		for (int i = 0; i < parts.size(); i++) {
			ClientTooltipComponent part = parts.get(i);
			part.extractText(g, this.font, x, cy);
			cy += part.getHeight(this.font) + (i == 0 ? 2 : 0);
		}
		cy = y;
		for (int i = 0; i < parts.size(); i++) {
			ClientTooltipComponent part = parts.get(i);
			part.extractImage(this.font, x, cy, width, height, g);
			cy += part.getHeight(this.font) + (i == 0 ? 2 : 0);
		}
	}

	private SavedState captureState() {
		return new SavedState(
			itemField.getValue(), itemNameField.getValue(),
			loreBox.getValue(),
			maxStackField.getValue(), maxDamageField.getValue(),
			String.join("\n", customDataLineBoxes.stream().map(EditBox::getValue).toList()),
			customModelDataField.getValue(), canPlaceOnField.getValue(), canBreakField.getValue(),
			enchantField.getValue(), attrField.getValue(),
			unbreakableBox.selected(), hideEnchBox.selected(), hideAttrBox.selected(),
			hideUnbrBox.selected(), hideMiscBox.selected()
		);
	}

	private void saveTemplate() {
		commitTemplateRename();
		SavedState state = captureState();
		savedState = state;
		ItemTemplateStore.Entry entry = toTemplateEntry(defaultTemplateName(state), state);
		entry.folder = TemplateOrg.norm(selectedFolder);
		ItemTemplateStore.add(entry);
		if (!entry.folder.isEmpty()) collapsedFolders.remove(entry.folder);
		selectedTemplate = ItemTemplateStore.all().size() - 1;
		templateScroll = TemplateRailUi.scrollToTemplate(templateRows(), selectedTemplate, templateScroll, templateListH(), TEMPLATE_ROW_H);
		updateTemplateScroll();
	}

	private void loadTemplate(int index) {
		ItemTemplateStore.Entry entry = ItemTemplateStore.get(index);
		if (entry == null) return;
		selectedTemplate = index;
		selectedFolder = TemplateOrg.norm(entry.folder);
		savedState = fromTemplateEntry(entry);
		applyState(savedState);
	}

	private String defaultTemplateName(SavedState state) {
		String base = stripSectionCodes(state.itemName());
		if (base.isEmpty()) {
			String item = state.item() == null ? "" : state.item().trim();
			int colon = item.lastIndexOf(':');
			base = colon >= 0 ? item.substring(colon + 1) : item;
		}
		if (base.isEmpty()) base = I18n.get("screen.bj_mapedit.template_default");
		String name = base;
		int n = 2;
		while (templateNameTaken(name)) {
			name = base + n++;
		}
		return name;
	}

	private boolean templateNameTaken(String name) {
		String folder = TemplateOrg.norm(selectedFolder);
		for (ItemTemplateStore.Entry e : ItemTemplateStore.all()) {
			if (TemplateOrg.folderEq(e.folder, folder) && e.name != null && e.name.equals(name)) return true;
		}
		return false;
	}

	private static String stripSectionCodes(String text) {
		if (text == null || text.isEmpty()) return "";
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c == '\u00a7' && i + 1 < text.length()) {
				i++;
				continue;
			}
			out.append(c);
		}
		return out.toString().trim();
	}

	private static ItemTemplateStore.Entry toTemplateEntry(String name, SavedState state) {
		ItemTemplateStore.Entry e = new ItemTemplateStore.Entry();
		e.name = name;
		e.item = state.item();
		e.itemName = state.itemName();
		e.lore = state.lore();
		e.maxStack = state.maxStack();
		e.maxDamage = state.maxDamage();
		e.customData = state.customData();
		e.customModelData = state.customModelData();
		e.canPlaceOn = state.canPlaceOn();
		e.canBreak = state.canBreak();
		e.enchant = state.enchant();
		e.attr = state.attr();
		e.unbreakable = state.unbreakable();
		e.hideEnch = state.hideEnch();
		e.hideAttr = state.hideAttr();
		e.hideUnbr = state.hideUnbr();
		e.hideMisc = state.hideMisc();
		return e;
	}

	private static SavedState fromTemplateEntry(ItemTemplateStore.Entry e) {
		return new SavedState(
			nz(e.item), nz(e.itemName), nz(e.lore),
			nz(e.maxStack), nz(e.maxDamage), nz(e.customData),
			nz(e.customModelData), nz(e.canPlaceOn), nz(e.canBreak),
			nz(e.enchant), nz(e.attr),
			e.unbreakable, e.hideEnch, e.hideAttr, e.hideUnbr, e.hideMisc
		);
	}

	private static String nz(String s) {
		return s == null ? "" : s;
	}

	private void restoreState() {
		applyState(savedState);
	}

	private void applyState(SavedState state) {
		if (state == null) return;
		restoring = true;
		itemField.setValue(state.item());
		itemNameField.setValue(state.itemName());
		setLoreValue(state.lore() != null ? state.lore() : "");
		maxStackField.setValue(state.maxStack());
		maxDamageField.setValue(state.maxDamage());
		clearCustomDataLines();
		String savedCustomData = state.customData();
		if (savedCustomData != null && !savedCustomData.isEmpty()) {
			for (String line : savedCustomData.split("\\n", -1)) createCustomDataLine(line);
		}
		if (customDataLineBoxes.isEmpty()) createCustomDataLine("");
		customModelDataField.setValue(state.customModelData());
		canPlaceOnField.setValue(state.canPlaceOn());
		canBreakField.setValue(state.canBreak() == null ? "" : state.canBreak());
		enchantField.setValue(state.enchant());
		attrField.setValue(state.attr());

		setCheckedIfNeeded(unbreakableBox, state.unbreakable());
		setCheckedIfNeeded(hideEnchBox, state.hideEnch());
		setCheckedIfNeeded(hideAttrBox, state.hideAttr());
		setCheckedIfNeeded(hideUnbrBox, state.hideUnbr());
		setCheckedIfNeeded(hideMiscBox, state.hideMisc());
		restoring = false;
		repositionAllWidgets();
		updatePreview();
	}

	private void setCheckedIfNeeded(Checkbox box, boolean wantChecked) {
		if (box.selected() != wantChecked) {
			box.onPress(new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
		}
	}

	private void resetFields() {
		itemField.setValue("diamond_sword");
		itemNameField.setValue("");
		setLoreValue("");
		maxStackField.setValue("");
		maxDamageField.setValue("");
		clearCustomDataLines();
		createCustomDataLine("");
		customModelDataField.setValue("");
		canPlaceOnField.setValue("");
		canBreakField.setValue("");
		enchantField.setValue("");
		attrField.setValue("");
		setCheckedIfNeeded(unbreakableBox, false);
		setCheckedIfNeeded(hideEnchBox, false);
		setCheckedIfNeeded(hideAttrBox, false);
		setCheckedIfNeeded(hideUnbrBox, false);
		setCheckedIfNeeded(hideMiscBox, false);
		showMaxStack = true;
		showMaxDamage = true;
		showUnbreakable = true;
		savedState = null;
		sessionSelectedTemplate = -1;
		sessionSelectedFolder = "";
		selectedTemplate = -1;
		selectedFolder = "";
		scrollOffset = 0;
		repositionAllWidgets();
		updatePreview();
	}

	private static List<CdSuggestion> cdPresets() {
		return List.of(
			new CdSuggestion("id", "{id:1}", "id"),
			new CdSuggestion("name", "{name:\"\"}", I18n.get("screen.bj_mapedit.cd.name")),
			new CdSuggestion("type", "{type:\"\"}", I18n.get("screen.bj_mapedit.cd.type")),
			new CdSuggestion("data", "{data:{}}", I18n.get("screen.bj_mapedit.cd.data")),
			new CdSuggestion("value", "{value:0}", I18n.get("screen.bj_mapedit.cd.value")),
			new CdSuggestion("text", "{text:\"\"}", I18n.get("screen.bj_mapedit.cd.text")),
			new CdSuggestion("Tags", "{Tags:[]}", I18n.get("screen.bj_mapedit.cd.Tags"))
		);
	}

	private void updateItemSuggestions() {
		if (itemField == null || !itemField.isFocused()) {
			itemSuggestions = List.of();
			itemSuggestionIdx = -1;
			return;
		}
		String input = itemField.getValue().trim();
		Identifier exactId = SafeIds.tryParseItem(input);
		if (!input.isEmpty() && exactId != null && input.indexOf(':') >= 0 && BuiltInRegistries.ITEM.containsKey(exactId)) {
			itemSuggestions = List.of();
			itemSuggestionIdx = -1;
			return;
		}
		String lower = input.toLowerCase(Locale.ROOT);
		List<ItemSuggestion> found = new ArrayList<>();
		for (ItemNames.Entry e : ItemNames.all()) {
			if (input.isEmpty() || e.idLower().contains(lower) || e.nameLower().contains(lower)) {
				found.add(new ItemSuggestion(e.id(), e.name()));
			}
		}
		itemSuggestions = found;
		itemSuggestionIdx = itemSuggestions.isEmpty() ? -1 : 0;
		suggestionScroll = SuggestionPopup.clampScroll(suggestionScroll, itemSuggestions.size());
	}

	private void updateCustomDataSuggestions() {
		EditBox focused = getFocusedCustomDataBox();
		if (focused == null || !focused.isFocused()) {
			customDataSuggestions = List.of();
			cdSuggestionIdx = -1;
			return;
		}
		String input = focused.getValue().trim();
		String lower = input.toLowerCase(Locale.ROOT);
		String token = cdToken(input);
		String tokenLower = token.toLowerCase(Locale.ROOT);
		List<CdSuggestion> out = new ArrayList<>();
		for (CdSuggestion p : cdPresets()) {
			if (p.snbt().equals(input)) continue;
			if (input.isEmpty() || cdMatches(p, lower, tokenLower)) out.add(p);
		}
		if (out.size() < 8 && token.matches("[A-Za-z_][A-Za-z0-9_]*")) {
			for (String snbt : List.of("{" + token + ":1}", "{" + token + ":\"\"}", "{" + token + ":{}}")) {
				if (snbt.equals(input)) continue;
				boolean dup = false;
				for (CdSuggestion s : out) {
					if (s.snbt().equals(snbt)) {
						dup = true;
						break;
					}
				}
				if (!dup) out.add(new CdSuggestion(token, snbt, snbt));
				if (out.size() >= 8) break;
			}
		}
		customDataSuggestions = out;
		cdSuggestionIdx = out.isEmpty() ? -1 : 0;
		suggestionScroll = SuggestionPopup.clampScroll(suggestionScroll, customDataSuggestions.size());
	}

	private static String cdToken(String input) {
		String s = input.trim();
		if (s.startsWith("{")) s = s.substring(1);
		if (s.endsWith("}")) s = s.substring(0, Math.max(0, s.length() - 1));
		int cut = s.length();
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == ':' || c == '=' || c == ',' || c == ' ' || c == '"') {
				cut = i;
				break;
			}
		}
		return s.substring(0, cut).trim();
	}

	private static boolean cdMatches(CdSuggestion p, String lower, String tokenLower) {
		String snbt = p.snbt().toLowerCase(Locale.ROOT);
		String label = p.label().toLowerCase(Locale.ROOT);
		String key = p.key().toLowerCase(Locale.ROOT);
		if (snbt.contains(lower) || label.contains(lower) || key.contains(lower)) return true;
		return !tokenLower.isEmpty() && (key.contains(tokenLower) || label.contains(tokenLower) || snbt.contains(tokenLower));
	}

	private static CompoundTag parseCustomDataLine(String raw) {
		if (raw == null) return null;
		String text = raw.trim();
		if (text.isEmpty()) return null;
		CompoundTag tag = tryParseTag(text);
		if (tag != null) return tag;
		if (!text.startsWith("{")) {
			tag = tryParseTag("{" + text + "}");
			if (tag != null) return tag;
			int eq = text.indexOf('=');
			if (eq > 0) {
				tag = tryParseTag("{" + text.substring(0, eq) + ":" + text.substring(eq + 1) + "}");
				if (tag != null) return tag;
			}
		}
		return null;
	}

	private static CompoundTag tryParseTag(String text) {
		try {
			return TagParser.parseCompoundFully(text);
		} catch (Exception ignored) {
			return null;
		}
	}

	private boolean coversSuggestionList(AbstractWidget w) {
		AbstractWidget anchor = suggestionAnchor();
		if (anchor == null || w == anchor) return false;
		int sx = anchor.getX();
		int sy = suggestionListY(anchor, suggestionCount(anchor));
		int sw = anchor.getWidth();
		int sh = suggestionListHeight(anchor);
		return w.getX() < sx + sw && w.getX() + w.getWidth() > sx
			&& w.getY() < sy + sh && w.getY() + w.getHeight() > sy;
	}

	private AbstractWidget suggestionAnchor() {
		if (!itemSuggestions.isEmpty() && itemField.isFocused()) return itemField;
		EditBox cd = getFocusedCustomDataBox();
		if (cd != null && !customDataSuggestions.isEmpty() && cd.isFocused()) return cd;
		if (!canPlaceOnSuggestions.isEmpty() && blockField().isFocused()) return blockField();
		if (!enchantSuggestions.isEmpty() && enchantField.isFocused()) return enchantField;
		return null;
	}

	private int suggestionListHeight(AbstractWidget anchor) {
		return SuggestionPopup.boxH(suggestionCount(anchor));
	}

	private int suggestionCount(AbstractWidget anchor) {
		if (anchor == itemField) return itemSuggestions.size();
		if (anchor == canPlaceOnField || anchor == canBreakField) return canPlaceOnSuggestions.size();
		if (anchor == enchantField) return enchantSuggestions.size();
		return customDataSuggestions.size();
	}

	private int suggestionListY(AbstractWidget field, int total) {
		return SuggestionPopup.listY(field, total, topPos + CONTENT_BOTTOM);
	}

	private boolean pressSuggestionBar(double mouseX, double mouseY) {
		AbstractWidget anchor = suggestionAnchor();
		if (anchor == null) return false;
		int total = suggestionCount(anchor);
		int sx = anchor.getX();
		int sy = suggestionListY(anchor, total);
		Integer next = SuggestionPopup.pressBar(sx, sy, anchor.getWidth(), total, suggestionScroll, mouseX, mouseY);
		if (next == null) return false;
		suggestionScroll = next;
		return true;
	}

	private void drawSuggestions(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		drawItemSuggestions(g, mouseX, mouseY);
		drawCustomDataSuggestions(g, mouseX, mouseY);
		drawCPOSuggestions(g, mouseX, mouseY);
		drawEnchSuggestions(g, mouseX, mouseY);
	}

	private void drawItemSuggestions(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		if (itemSuggestions.isEmpty() || !itemField.isFocused()) return;
		int sx = itemField.getX();
		int sy = suggestionListY(itemField, itemSuggestions.size());
		SuggestionPopup.draw(g, font, sx, sy, itemField.getWidth(), itemSuggestions.size(), suggestionScroll, itemSuggestionIdx, mouseX, mouseY,
			i -> itemSuggestions.get(i).label());
	}

	private void drawCustomDataSuggestions(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		EditBox focused = getFocusedCustomDataBox();
		if (customDataSuggestions.isEmpty() || focused == null || !focused.isFocused()) return;
		int sx = focused.getX();
		int sy = suggestionListY(focused, customDataSuggestions.size());
		SuggestionPopup.draw(g, font, sx, sy, focused.getWidth(), customDataSuggestions.size(), suggestionScroll, cdSuggestionIdx, mouseX, mouseY,
			i -> customDataSuggestions.get(i).label());
	}

	private void drawCPOSuggestions(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		EditBox field = blockField();
		if (canPlaceOnSuggestions.isEmpty() || !field.isFocused()) return;
		int sx = field.getX();
		int sy = suggestionListY(field, canPlaceOnSuggestions.size());
		SuggestionPopup.draw(g, font, sx, sy, field.getWidth(), canPlaceOnSuggestions.size(), suggestionScroll, cpoSuggestionIdx, mouseX, mouseY,
			i -> canPlaceOnSuggestions.get(i).toString());
	}

	private void drawEnchSuggestions(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		if (enchantSuggestions.isEmpty() || !enchantField.isFocused()) return;
		int sx = enchantField.getX();
		int sy = suggestionListY(enchantField, enchantSuggestions.size());
		SuggestionPopup.draw(g, font, sx, sy, enchantField.getWidth(), enchantSuggestions.size(), suggestionScroll, enchSuggestionIdx, mouseX, mouseY,
			i -> enchantSuggestions.get(i).label());
	}

	private void layoutRefreshIcon() {
		refreshX = UiTheme.headerIconX(leftPos, WIDTH);
		refreshY = UiTheme.headerIconY(topPos);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mouseX = event.x();
		double mouseY = event.y();
		int button = event.button();
		if (button == InputConstants.MOUSE_BUTTON_LEFT && UiTheme.hitIcon(refreshX, refreshY, mouseX, mouseY)) {
			if (this.minecraft != null) {
				this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
			}
			resetFields();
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
		if (button == InputConstants.MOUSE_BUTTON_LEFT && pressSuggestionBar(mouseX, mouseY)) return true;
		if (button == InputConstants.MOUSE_BUTTON_LEFT) {
			if (tryItemSuggestionClick(mouseX, mouseY)) return true;
			if (tryCDSuggestionClick(mouseX, mouseY)) return true;
			if (tryCPOSuggestionClick(mouseX, mouseY)) return true;
			if (tryEnchSuggestionClick(mouseX, mouseY)) return true;
		}
		if (button == InputConstants.MOUSE_BUTTON_LEFT) {
			UiTheme.ScrollClick sc = UiTheme.clickBar(leftPos + INPUT_X + INPUT_W + 4, topPos + CONTENT_TOP, CONTENT_BOTTOM - CONTENT_TOP, scrollOffset, maxScroll, mouseX, mouseY);
			if (sc != null) {
				draggingScroll = true;
				scrollGrabOffset = sc.grab;
				if (sc.scroll != scrollOffset) {
					scrollOffset = sc.scroll;
					repositionAllWidgets();
				}
				return true;
			}
		}
		if (handleFooterClick(mouseX, mouseY, button)) return true;
		boolean loreWasFocused = loreBox != null && loreBox.isFocused();
		boolean result = super.mouseClicked(event, doubleClick);
		if (loreBox != null && loreBox.isFocused() && !loreWasFocused) {
			moveLoreCursorToEnd();
		}
		if (button == InputConstants.MOUSE_BUTTON_LEFT) refreshSuggestionsAfterClick(mouseX, mouseY);
		if (button == InputConstants.MOUSE_BUTTON_LEFT && !result) setFocused(null);
		return result;
	}

	private void refreshSuggestionsAfterClick(double mouseX, double mouseY) {
		if (SuggestionPopup.clickOpens(itemField, mouseX, mouseY)) updateItemSuggestions();
		else {
			itemSuggestions = List.of();
			itemSuggestionIdx = -1;
		}
		EditBox cd = getFocusedCustomDataBox();
		if (cd != null && SuggestionPopup.clickOpens(cd, mouseX, mouseY)) updateCustomDataSuggestions();
		else {
			customDataSuggestions = List.of();
			cdSuggestionIdx = -1;
		}
		if (SuggestionPopup.clickOpens(canPlaceOnField, mouseX, mouseY) || SuggestionPopup.clickOpens(canBreakField, mouseX, mouseY)) updateCanPlaceOnSuggestions();
		else {
			canPlaceOnSuggestions = List.of();
			cpoSuggestionIdx = -1;
		}
		if (SuggestionPopup.clickOpens(enchantField, mouseX, mouseY)) updateEnchantSuggestions();
		else {
			enchantSuggestions = List.of();
			enchSuggestionIdx = -1;
		}
	}

	private boolean tryItemSuggestionClick(double mouseX, double mouseY) {
		if (itemSuggestions.isEmpty() || !itemField.isFocused()) return false;
		int sx = itemField.getX();
		int sy = suggestionListY(itemField, itemSuggestions.size());
		int idx = SuggestionPopup.hitIndex(mouseX, mouseY, sx, sy, itemField.getWidth(), itemSuggestions.size(), suggestionScroll);
		if (idx < 0) return false;
		ItemSuggestion pick = itemSuggestions.get(idx);
		itemSuggestions = List.of();
		itemSuggestionIdx = -1;
		itemField.setValue(pick.id().toString());
		itemSuggestions = List.of();
		itemSuggestionIdx = -1;
		return true;
	}

	private boolean tryCDSuggestionClick(double mouseX, double mouseY) {
		EditBox focused = getFocusedCustomDataBox();
		if (customDataSuggestions.isEmpty() || focused == null || !focused.isFocused()) return false;
		int sx = focused.getX();
		int sy = suggestionListY(focused, customDataSuggestions.size());
		int idx = SuggestionPopup.hitIndex(mouseX, mouseY, sx, sy, focused.getWidth(), customDataSuggestions.size(), suggestionScroll);
		if (idx < 0) return false;
		applyCustomDataSuggestion(customDataSuggestions.get(idx).snbt());
		return true;
	}

	private boolean tryCPOSuggestionClick(double mouseX, double mouseY) {
		EditBox field = blockField();
		if (canPlaceOnSuggestions.isEmpty() || !field.isFocused()) return false;
		int sx = field.getX();
		int sy = suggestionListY(field, canPlaceOnSuggestions.size());
		int idx = SuggestionPopup.hitIndex(mouseX, mouseY, sx, sy, field.getWidth(), canPlaceOnSuggestions.size(), suggestionScroll);
		if (idx >= 0) {
			String cur = field.getValue();
			int cursorPos = field.getCursorPosition();
			String before = cur.substring(0, getCpoReplaceStart(cur, cursorPos));
			String replaceVal = canPlaceOnSuggestions.get(idx).toString();
			String after = "";
			int endPos = cur.indexOf(",", before.length());
			if (endPos >= 0) {
				after = cur.substring(endPos);
			}
			field.setValue(before + replaceVal + after);
			canPlaceOnSuggestions = List.of();
			cpoSuggestionIdx = -1;
			updatePreview();
			return true;
		}
		return false;
	}

	private boolean tryEnchSuggestionClick(double mouseX, double mouseY) {
		if (enchantSuggestions.isEmpty() || !enchantField.isFocused()) return false;
		int sx = enchantField.getX();
		int sy = suggestionListY(enchantField, enchantSuggestions.size());
		int idx = SuggestionPopup.hitIndex(mouseX, mouseY, sx, sy, enchantField.getWidth(), enchantSuggestions.size(), suggestionScroll);
		if (idx >= 0) {
			String cur = enchantField.getValue();
			int cursorPos = enchantField.getCursorPosition();
			String before = cur.substring(0, getEnchReplaceStart(cur, cursorPos));
			String replaceVal = enchInsertValue(enchantSuggestions.get(idx).id());
			String after = "";
			int endPos = cur.indexOf(",", before.length());
			if (endPos >= 0) {
				after = cur.substring(endPos);
			}
			enchantField.setValue(before + replaceVal + after);
			enchantSuggestions = List.of();
			enchSuggestionIdx = -1;
			updatePreview();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
		double mouseX = event.x();
		double mouseY = event.y();
		int button = event.button();
		if (SuggestionPopup.isDragging() && button == InputConstants.MOUSE_BUTTON_LEFT) {
			suggestionScroll = SuggestionPopup.dragTo(mouseY);
			return true;
		}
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
				repositionAllWidgets();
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
			SuggestionPopup.endDrag();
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
		if (!itemSuggestions.isEmpty() && itemField.isFocused()) {
			if (keyCode == InputConstants.KEY_TAB || keyCode == InputConstants.KEY_RETURN) {
				ItemSuggestion pick = itemSuggestions.get(Math.max(0, itemSuggestionIdx));
				itemSuggestions = List.of();
				itemSuggestionIdx = -1;
				itemField.setValue(pick.id().toString());
				itemSuggestions = List.of();
				itemSuggestionIdx = -1;
				return true;
			}
			if (keyCode == InputConstants.KEY_DOWN) {
				itemSuggestionIdx = Math.min(itemSuggestionIdx + 1, itemSuggestions.size() - 1);
				suggestionScroll = SuggestionPopup.keepVisible(itemSuggestionIdx, suggestionScroll, itemSuggestions.size());
				return true;
			}
			if (keyCode == InputConstants.KEY_UP) {
				itemSuggestionIdx = Math.max(0, itemSuggestionIdx - 1);
				suggestionScroll = SuggestionPopup.keepVisible(itemSuggestionIdx, suggestionScroll, itemSuggestions.size());
				return true;
			}
		}
		if (!customDataSuggestions.isEmpty()) {
			EditBox cdFocused = getFocusedCustomDataBox();
			if (cdFocused != null && cdFocused.isFocused()) {
				if (keyCode == InputConstants.KEY_TAB || keyCode == InputConstants.KEY_RETURN) {
					applyCustomDataSuggestion(customDataSuggestions.get(Math.max(0, cdSuggestionIdx)).snbt());
					return true;
				}
				if (keyCode == InputConstants.KEY_DOWN) {
					cdSuggestionIdx = Math.min(cdSuggestionIdx + 1, customDataSuggestions.size() - 1);
					suggestionScroll = SuggestionPopup.keepVisible(cdSuggestionIdx, suggestionScroll, customDataSuggestions.size());
					return true;
				}
				if (keyCode == InputConstants.KEY_UP) {
					cdSuggestionIdx = Math.max(0, cdSuggestionIdx - 1);
					suggestionScroll = SuggestionPopup.keepVisible(cdSuggestionIdx, suggestionScroll, customDataSuggestions.size());
					return true;
				}
			}
		}
		if (!canPlaceOnSuggestions.isEmpty() && blockField().isFocused()) {
			if (keyCode == InputConstants.KEY_TAB || keyCode == InputConstants.KEY_RETURN) {
				applyCPOSuggestion();
				return true;
			}
			if (keyCode == InputConstants.KEY_DOWN) {
				cpoSuggestionIdx = Math.min(cpoSuggestionIdx + 1, canPlaceOnSuggestions.size() - 1);
				suggestionScroll = SuggestionPopup.keepVisible(cpoSuggestionIdx, suggestionScroll, canPlaceOnSuggestions.size());
				return true;
			}
			if (keyCode == InputConstants.KEY_UP) {
				cpoSuggestionIdx = Math.max(0, cpoSuggestionIdx - 1);
				suggestionScroll = SuggestionPopup.keepVisible(cpoSuggestionIdx, suggestionScroll, canPlaceOnSuggestions.size());
				return true;
			}
		}
		if (!enchantSuggestions.isEmpty() && enchantField.isFocused()) {
			if (keyCode == InputConstants.KEY_TAB || keyCode == InputConstants.KEY_RETURN) {
				applyEnchSuggestion();
				return true;
			}
			if (keyCode == InputConstants.KEY_DOWN) {
				enchSuggestionIdx = Math.min(enchSuggestionIdx + 1, enchantSuggestions.size() - 1);
				suggestionScroll = SuggestionPopup.keepVisible(enchSuggestionIdx, suggestionScroll, enchantSuggestions.size());
				return true;
			}
			if (keyCode == InputConstants.KEY_UP) {
				enchSuggestionIdx = Math.max(0, enchSuggestionIdx - 1);
				suggestionScroll = SuggestionPopup.keepVisible(enchSuggestionIdx, suggestionScroll, enchantSuggestions.size());
				return true;
			}
		}
		if (keyCode == InputConstants.KEY_ESCAPE && itemField.isFocused() && !itemSuggestions.isEmpty()) {
			itemSuggestions = List.of();
			itemSuggestionIdx = -1;
			return true;
		}
		if (keyCode == InputConstants.KEY_ESCAPE) {
			EditBox cdFocused = getFocusedCustomDataBox();
			if (cdFocused != null && cdFocused.isFocused() && !customDataSuggestions.isEmpty()) {
				customDataSuggestions = List.of();
				cdSuggestionIdx = -1;
				return true;
			}
		}
		if (keyCode == InputConstants.KEY_ESCAPE && blockField().isFocused() && !canPlaceOnSuggestions.isEmpty()) {
			canPlaceOnSuggestions = List.of();
			cpoSuggestionIdx = -1;
			return true;
		}
		if (keyCode == InputConstants.KEY_ESCAPE && enchantField.isFocused() && !enchantSuggestions.isEmpty()) {
			enchantSuggestions = List.of();
			enchSuggestionIdx = -1;
			return true;
		}
		return super.keyPressed(event);
	}


	private void clearCustomDataLines() {
		for (EditBox box : customDataLineBoxes) this.removeWidget(box);
		for (AbstractWidget b : customDataRemoveBtns) this.removeWidget(b);
		customDataLineBoxes.clear();
		customDataRemoveBtns.clear();
	}


	private EditBox createCustomDataLine(String value) {
		EditBox box = new EditBox(font, leftPos + INPUT_X, 0, INPUT_W - 20, 16, Component.empty());
		SnbtHighlight.attach(box);
		if (value != null) box.setValue(value);
		box.setResponder(s -> { updatePreview(); updateCustomDataSuggestions(); });
		this.addRenderableWidget(box);
		customDataLineBoxes.add(box);
		Button minus = Button.builder(Component.literal("-"), b -> removeCustomDataLine(box))
			.bounds(leftPos + INPUT_X + INPUT_W - 18, 0, 18, 16).build();
		this.addRenderableWidget(minus);
		customDataRemoveBtns.add(minus);
		return box;
	}


	private void removeCustomDataLine(EditBox box) {
		int i = customDataLineBoxes.indexOf(box);
		if (i < 0) return;
		this.removeWidget(box);
		this.removeWidget(customDataRemoveBtns.remove(i));
		customDataLineBoxes.remove(i);
		repositionAllWidgets();
		updatePreview();
	}

	private void setLoreValue(String text) {
		if (loreBox == null) return;
		loreBox.setValue(text != null ? text : "");
		moveLoreCursorToEnd();
	}

	private void moveLoreCursorToEnd() {
		if (loreBox == null) return;
		MultiLineEditBoxAccessor box = (MultiLineEditBoxAccessor) loreBox;
		box.mapedit$textField().seekCursor(Whence.END, 0);
		box.mapedit$scrollToCursor();
	}

	private void openLoreTextEditor() {
		String currentText = loreBox.getValue();
		pendingLoreText = currentText;
		Minecraft.getInstance().gui.setScreen(new TextEditorScreen(this, currentText, newText -> {
			if (newText == null) return;
			pendingLoreText = newText;
		}));
	}

	private void openItemNameTextEditor() {
		String currentText = itemNameField.getValue();
		pendingItemNameText = currentText;
		Minecraft.getInstance().gui.setScreen(new TextEditorScreen(this, currentText, newText -> {
			if (newText != null) pendingItemNameText = newText;
		}));
	}

	private void addCustomDataLine() {
		createCustomDataLine("");
		repositionAllWidgets();
		updatePreview();
	}

	private EditBox getFocusedCustomDataBox() {
		for (EditBox box : customDataLineBoxes) {
			if (box.isFocused()) return box;
		}
		return null;
	}

	private void applyCustomDataSuggestion(String snbt) {
		EditBox focused = getFocusedCustomDataBox();
		if (focused == null || snbt == null) return;
		customDataSuggestions = List.of();
		cdSuggestionIdx = -1;
		focused.setValue(snbt);
		customDataSuggestions = List.of();
		cdSuggestionIdx = -1;
		updatePreview();
	}

	private static void setHighlightPos(EditBox box, int pos) {
		box.setHighlightPos(pos);
	}

	private void updateCanPlaceOnSuggestions() {
		EditBox field = blockField();
		if (field == null || !field.isFocused()) {
			canPlaceOnSuggestions = List.of();
			cpoSuggestionIdx = -1;
			return;
		}
		String input = field.getValue();
		String lastSegment = getCpoCurrentSegment(input);
		String lower = lastSegment.toLowerCase(Locale.ROOT);
		canPlaceOnSuggestions = BuiltInRegistries.BLOCK.keySet().stream()
			.filter(id -> lastSegment.isEmpty() || id.toString().toLowerCase(Locale.ROOT).contains(lower))
			.sorted(java.util.Comparator.comparing(Identifier::toString))
			.toList();
		cpoSuggestionIdx = canPlaceOnSuggestions.isEmpty() ? -1 : 0;
		suggestionScroll = SuggestionPopup.clampScroll(suggestionScroll, canPlaceOnSuggestions.size());
	}

	private void updateEnchantSuggestions() {
		if (enchantField == null || !enchantField.isFocused() || this.minecraft == null || this.minecraft.level == null) {
			enchantSuggestions = List.of();
			enchSuggestionIdx = -1;
			return;
		}
		String input = enchantField.getValue();
		String enchIdPart = getEnchCurrentIdPart(input);
		Optional<Registry<Enchantment>> enchReg = this.minecraft.level.registryAccess().lookup(Registries.ENCHANTMENT);
		if (enchReg.isEmpty()) {
			enchantSuggestions = List.of();
			enchSuggestionIdx = -1;
			return;
		}
		Identifier exactId = parseEnchId(enchIdPart);
		if (!enchIdPart.isEmpty() && exactId != null && isCompleteEnchSegment(enchIdPart, exactId)
			&& enchReg.get().get(ResourceKey.create(Registries.ENCHANTMENT, exactId)).isPresent()) {
			enchantSuggestions = List.of();
			enchSuggestionIdx = -1;
			return;
		}
		String q = enchQuery(enchIdPart).toLowerCase(Locale.ROOT);
		enchantSuggestions = enchReg.get().listElements()
			.map(h -> new EnchSuggestion(h.key().identifier(), h.value().description().getString()))
			.filter(s -> enchIdPart.isEmpty()
				|| s.id().toString().toLowerCase(Locale.ROOT).contains(q)
				|| s.id().getPath().toLowerCase(Locale.ROOT).contains(q)
				|| s.label().toLowerCase(Locale.ROOT).contains(q))
			.sorted(java.util.Comparator.comparing(s -> s.id().toString()))
			.toList();
		enchSuggestionIdx = enchantSuggestions.isEmpty() ? -1 : 0;
		suggestionScroll = SuggestionPopup.clampScroll(suggestionScroll, enchantSuggestions.size());
	}

	private static String enchQuery(String segment) {
		int last = segment.lastIndexOf(':');
		if (last >= 0 && segment.substring(last + 1).trim().matches("\\d+")) {
			return segment.substring(0, last).trim();
		}
		return segment.trim();
	}

	private static boolean isCompleteEnchSegment(String segment, Identifier id) {
		String s = segment.trim();
		int last = s.lastIndexOf(':');
		if (last >= 0 && s.substring(last + 1).trim().matches("\\d+")) {
			String idPart = s.substring(0, last).trim();
			return idPart.equalsIgnoreCase(id.toString()) || idPart.equalsIgnoreCase(id.getPath());
		}
		return s.equalsIgnoreCase(id.toString());
	}

	private static Identifier parseEnchId(String part) {
		if (part == null) return null;
		String s = part.trim();
		if (s.isEmpty()) return null;
		int last = s.lastIndexOf(':');
		if (last >= 0 && s.substring(last + 1).trim().matches("\\d+")) {
			return Identifier.tryParse(s.substring(0, last).trim());
		}
		return Identifier.tryParse(s);
	}

	private static int parseEnchLevel(String part) {
		if (part == null) return 1;
		String s = part.trim();
		int last = s.lastIndexOf(':');
		if (last >= 0 && s.substring(last + 1).trim().matches("\\d+")) {
			try {
				return Integer.parseInt(s.substring(last + 1).trim());
			} catch (NumberFormatException ignored) {
				return 255;
			}
		}
		return 1;
	}

	private String enchInsertValue(Identifier id) {
		String cur = enchantField.getValue();
		int cursorPos = enchantField.getCursorPosition();
		int start = getEnchReplaceStart(cur, cursorPos);
		int end = cur.indexOf(",", start);
		if (end < 0) end = cur.length();
		String segment = start < end ? cur.substring(start, end) : "";
		return id.toString() + ":" + parseEnchLevel(segment);
	}

	private static int attrAmountIndex(String[] segs) {
		for (int i = 1; i <= 2 && i < segs.length; i++) {
			try {
				Double.parseDouble(segs[i].trim());
				return i;
			} catch (NumberFormatException ignored) {
			}
		}
		return -1;
	}

	private String getCpoCurrentSegment(String input) {
		int cursorPos = blockField().getCursorPosition();
		cursorPos = Math.min(cursorPos, input.length());
		if (cursorPos <= 0) return input.trim();
		String beforeCursor = input.substring(0, cursorPos);
		int lastComma = beforeCursor.lastIndexOf(",");
		return lastComma >= 0 ? beforeCursor.substring(lastComma + 1).trim() : beforeCursor.trim();
	}

	private int getCpoReplaceStart(String input, int cursorPos) {
		if (cursorPos <= 0) return 0;
		String beforeCursor = input.substring(0, cursorPos);
		int lastComma = beforeCursor.lastIndexOf(",");
		return lastComma >= 0 ? lastComma + 1 : 0;
	}

	private String getEnchCurrentIdPart(String input) {
		int cursorPos = enchantField.getCursorPosition();
		cursorPos = Math.min(cursorPos, input.length());
		if (cursorPos <= 0) return input.trim();
		String beforeCursor = input.substring(0, cursorPos);
		int lastComma = beforeCursor.lastIndexOf(",");
		String segment = lastComma >= 0 ? beforeCursor.substring(lastComma + 1).trim() : beforeCursor.trim();
		int lastColon = segment.lastIndexOf(":");
		if (lastColon >= 0) {
			String afterColon = segment.substring(lastColon + 1);
			if (afterColon.matches("\\d+")) {
				return segment.substring(0, lastColon).trim();
			}
		}
		return segment;
	}

	private int getEnchReplaceStart(String input, int cursorPos) {
		if (cursorPos <= 0) return 0;
		String beforeCursor = input.substring(0, cursorPos);
		int lastComma = beforeCursor.lastIndexOf(",");
		return lastComma >= 0 ? lastComma + 1 : 0;
	}

	private void applyCPOSuggestion() {
		EditBox field = blockField();
		if (canPlaceOnSuggestions.isEmpty() || !field.isFocused()) return;
		String cur = field.getValue();
		int cursorPos = field.getCursorPosition();
		String before = cur.substring(0, getCpoReplaceStart(cur, cursorPos));
		String replaceVal = canPlaceOnSuggestions.get(Math.max(0, cpoSuggestionIdx)).toString();
		String after = "";
		int endPos = cur.indexOf(",", before.length());
		if (endPos >= 0) {
			after = cur.substring(endPos);
		}
		field.setValue(before + replaceVal + after);
		canPlaceOnSuggestions = List.of();
		cpoSuggestionIdx = -1;
		updatePreview();
	}

	private void applyEnchSuggestion() {
		if (enchantSuggestions.isEmpty() || !enchantField.isFocused()) return;
		String cur = enchantField.getValue();
		int cursorPos = enchantField.getCursorPosition();
		String before = cur.substring(0, getEnchReplaceStart(cur, cursorPos));
		String replaceVal = enchInsertValue(enchantSuggestions.get(Math.max(0, enchSuggestionIdx)).id());
		String after = "";
		int endPos = cur.indexOf(",", before.length());
		if (endPos >= 0) {
			after = cur.substring(endPos);
		}
		enchantField.setValue(before + replaceVal + after);
		enchantSuggestions = List.of();
		enchSuggestionIdx = -1;
		updatePreview();
	}

	private void drawLabel(GuiGraphicsExtractor g, int widgetY, String cnLabel) {
		if (widgetY + 10 > topPos + CONTENT_TOP && widgetY < topPos + CONTENT_BOTTOM) {
			UiTheme.label(g, font, cnLabel, leftPos + LABEL_X, widgetY + 4);
		}
	}

	private boolean inTemplateRail(double mouseX, double mouseY) {
		int x = templateRailX();
		return mouseX >= x && mouseX < x + templateRailW && mouseY >= topPos && mouseY < topPos + HEIGHT;
	}

	private int templateListTop() {
		return topPos + UiTheme.HEADER_H + 6;
	}

	private int templateListBottom() {
		return topPos + HEIGHT - 6;
	}

	private int templateListH() {
		return Math.max(0, templateListBottom() - templateListTop());
	}

	private List<TemplateOrg.Row> templateRows() {
		return ItemTemplateStore.rows(collapsedFolders);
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
		return templateRailX() + templateRailW - 5;
	}

	private int templateActionRight() {
		return templateRailX() + templateRailW - 8 - (templateMaxScroll > 0 ? 6 : 0);
	}

	private int templateRowY(int index) {
		return templateListTop() + index * TEMPLATE_ROW_H - templateScroll;
	}

	private int templateIndexAt(double mouseY) {
		if (mouseY < templateListTop() || mouseY >= templateListBottom()) return -1;
		return TemplateRailUi.indexAt(mouseY, templateListTop(), templateListBottom(), templateScroll, TEMPLATE_ROW_H, templateRows().size());
	}

	private void drawTemplateRail(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int hx = mouseX;
		int hy = mouseY;
		if (templateMenu.covers(mouseX, mouseY)) {
			hx = -10000;
			hy = -10000;
		}
		int x = templateRailX();
		int w = templateRailW;
		updateTemplateScroll();
		UiTheme.drawPanel(g, x, topPos, w, HEIGHT);
		boolean hasSel = TemplateOrg.hasSel(selectedTemplate, selectedFolder);
		TemplateRailUi.drawHeader(g, font, Component.translatable("screen.bj_mapedit.templates").getString(), x, w, topPos, hx, hy, hasSel);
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
			if (button == InputConstants.MOUSE_BUTTON_LEFT && UiTheme.hitNewFolder(templateRailX(), templateRailW, topPos, font, mouseX, mouseY, hasSel)) {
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
			mouseX, mouseY, templateRailX(), templateRailW, topPos, HEIGHT,
			templateListTop(), templateListBottom(), templateScroll, TEMPLATE_ROW_H, templateRows()
		);
		return true;
	}

	private boolean finishTemplateDrag() {
		if (!templateDrag.busy()) return false;
		int index = templateDrag.storeIndex;
		boolean click = templateDrag.wasClick();
		if (templateDrag.shouldMove()) {
			ItemTemplateStore.moveToFolder(index, templateDrag.hoverFolder);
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
		String name = ItemTemplateStore.addFolder();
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
		ItemTemplateStore.Entry kept = selectedTemplate >= 0 ? ItemTemplateStore.get(selectedTemplate) : null;
		ItemTemplateStore.removeFolder(name);
		collapsedFolders.remove(TemplateOrg.norm(name));
		if (TemplateOrg.folderEq(selectedFolder, name)) {
			selectedFolder = "";
			selectedTemplate = -1;
		} else if (kept != null) {
			selectedTemplate = ItemTemplateStore.all().indexOf(kept);
		}
		updateTemplateScroll();
	}

	private void deleteTemplate(int index) {
		if (renamingTemplate == index) cancelTemplateRename();
		else commitTemplateRename();
		ItemTemplateStore.remove(index);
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
		ItemTemplateStore.Entry entry = ItemTemplateStore.get(index);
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
		int x = TemplateOrg.rowNameX(templateRailX(), rows.get(rowIdx).depth);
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
			if (TemplateRailUi.rejectTakenFolder(ItemTemplateStore.folders(), from, to)) {
				cancelTemplateRename();
				return;
			}
			ItemTemplateStore.renameFolder(from, to);
			String normTo = TemplateOrg.norm(to);
			if (!normTo.isEmpty() && !TemplateOrg.folderEq(from, normTo)) {
				TemplateOrg.renameCollapsed(collapsedFolders, from, normTo);
				if (TemplateOrg.folderEq(selectedFolder, from)) selectedFolder = normTo;
			}
			cancelTemplateRename();
			return;
		}
		if (renamingTemplate < 0) return;
		ItemTemplateStore.rename(renamingTemplate, templateRenameBox.getValue());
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

	@Override
	public void removed() {
		if (itemField != null) {
			savedState = captureState();
			sessionSelectedTemplate = selectedTemplate;
			sessionSelectedFolder = selectedFolder;
		}
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
