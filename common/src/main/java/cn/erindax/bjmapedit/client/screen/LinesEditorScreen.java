package cn.erindax.bjmapedit.client.screen;

import cn.erindax.bjmapedit.client.widget.UiTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.function.Consumer;

public class LinesEditorScreen extends Screen {
	private static final String K = "screen.bj_mapedit.";
	private static final int PAD = 8;
	private static final int FOOTER_H = 26;

	private final Screen parent;
	private final Consumer<String> onDone;
	private final String hintKey;
	private String value;
	private MultiLineEditBox box;
	private int leftPos;
	private int topPos;
	private int panelW;
	private int panelH;
	private int hintH;

	public LinesEditorScreen(Screen parent, Component title, String value, String hintKey, Consumer<String> onDone) {
		super(title);
		this.parent = parent;
		this.value = value == null ? "" : value;
		this.hintKey = hintKey;
		this.onDone = onDone;
	}

	@Override
	protected void init() {
		panelW = Mth.clamp(this.width - 24, 300, 520);
		panelH = Mth.clamp(this.height - 16, 180, 340);
		leftPos = (this.width - panelW) / 2;
		topPos = (this.height - panelH) / 2;
		List<FormattedCharSequence> hint = font.split(Component.translatable(K + hintKey), panelW - PAD * 2);
		hintH = Math.min(3, hint.size()) * 11 + 4;
		int boxY = topPos + UiTheme.HEADER_H + 6 + hintH;
		int boxH = topPos + panelH - FOOTER_H - 6 - boxY;
		if (box != null) value = box.getValue();
		box = MultiLineEditBox.builder()
			.setX(leftPos + PAD)
			.setY(boxY)
			.setPlaceholder(Component.empty())
			.build(font, panelW - PAD * 2, boxH, Component.empty());
		box.setCharacterLimit(16000);
		box.setValue(value);
		this.addRenderableWidget(box);
		int footY = topPos + panelH - FOOTER_H + 3;
		int bw = 70;
		this.addRenderableWidget(Button.builder(Component.translatable(K + "done"), b -> finish(true))
			.bounds(leftPos + panelW - PAD - bw, footY, bw, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable(K + "part_cancel"), b -> finish(false))
			.bounds(leftPos + panelW - PAD - bw * 2 - 4, footY, bw, 20).build());
		setInitialFocus(box);
	}

	private void finish(boolean save) {
		if (save) onDone.accept(box.getValue().replace("\r", ""));
		if (this.minecraft != null) this.minecraft.gui.setScreen(parent);
	}

	@Override
	public void onClose() {
		finish(false);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		UiTheme.drawPanel(g, leftPos, topPos, panelW, panelH);
		UiTheme.drawInputWell(g, box.getX(), box.getY(), box.getWidth(), box.getHeight(), box.isFocused());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		UiTheme.drawHeader(g, font, this.title, leftPos, topPos, panelW);
		List<FormattedCharSequence> hint = font.split(Component.translatable(K + hintKey), panelW - PAD * 2);
		int y = topPos + UiTheme.HEADER_H + 5;
		for (int i = 0; i < hint.size() && i < 3; i++) g.text(font, hint.get(i), leftPos + PAD, y + i * 11, UiTheme.cMuted(), false);
		int lines = box.getValue().isEmpty() ? 0 : box.getValue().split("\n", -1).length;
		g.text(font, I18n.get(K + "part_lines_n", lines), leftPos + PAD, topPos + panelH - FOOTER_H + 9, UiTheme.cMuted(), false);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
