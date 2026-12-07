package cn.erindax.bjmapedit.client.widget;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.regex.Pattern;

public final class SnbtHighlight {
	public static final int KEY = color(ChatFormatting.AQUA);
	public static final int STRING = color(ChatFormatting.GREEN);
	public static final int NUMBER = color(ChatFormatting.GOLD);
	public static final int TYPE = color(ChatFormatting.RED);
	public static final int PUNCT = 0xFFFFFF;
	public static final int PLAIN = 0xE0E0E0;
	private static final int MODE_JSON = 0;
	private static final int MODE_COMMAND = 1;
	private static final int MODE_SNBT = 2;
	private static final Pattern JSON_NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?([eE][-+]?\\d+)?");
	private static final Pattern SNBT_NUMBER = Pattern.compile("[-+]?(\\d+\\.?\\d*|\\.\\d+)([eE][-+]?\\d+)?[bBsSlLfFdD]?");

	private SnbtHighlight() {}

	private static int color(ChatFormatting f) {
		TextColor c = TextColor.fromLegacyFormat(f);
		return c == null ? PUNCT : c.getValue();
	}

	public static void json(String line, List<FormattedCharSequence> out) {
		runs(line, colors(line, MODE_JSON, PLAIN), 0, line.length(), out);
	}

	public static void command(String rest, int commandColor, List<FormattedCharSequence> out) {
		runs(rest, colors(rest, MODE_COMMAND, commandColor), 0, rest.length(), out);
	}

	public static void attach(EditBox box) {
		String[] lastValue = {null};
		int[][] lastColors = {null};
		box.addFormatter((text, offset) -> {
			String value = box.getValue();
			if (offset < 0 || offset + text.length() > value.length() || !value.startsWith(text, offset)) {
				return FormattedCharSequence.forward(text, Style.EMPTY);
			}
			if (!value.equals(lastValue[0])) {
				lastValue[0] = value;
				lastColors[0] = colors(value, MODE_SNBT, PLAIN);
			}
			List<FormattedCharSequence> out = new ArrayList<>();
			runs(value, lastColors[0], offset, offset + text.length(), out);
			return FormattedCharSequence.composite(out);
		});
	}

	private static void runs(String s, int[] colors, int from, int to, List<FormattedCharSequence> out) {
		int i = from;
		while (i < to) {
			int j = i + 1;
			while (j < to && colors[j] == colors[i]) j++;
			String text = s.substring(i, j);
			Style style = Style.EMPTY.withColor(colors[i] & 0xFFFFFF);
			out.add(sink -> StringDecomposer.iterateFormatted(text, style, sink));
			i = j;
		}
	}

	private static boolean blank(char c) {
		return c == ' ' || c == '\t';
	}

	private static boolean stop(char c, boolean compound) {
		if (blank(c)) return true;
		switch (c) {
			case '{', '}', '[', ']', ',', ';', '"', '\'' -> {
				return true;
			}
			case ':' -> {
				return compound;
			}
			case '=' -> {
				return !compound;
			}
			default -> {
				return false;
			}
		}
	}

	private static char next(String s, int from) {
		for (int i = from; i < s.length(); i++) {
			char c = s.charAt(i);
			if (!blank(c)) return c;
		}
		return 0;
	}

	private static int stringEnd(String s, int start, char quote) {
		for (int i = start + 1; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '\\') {
				i++;
			} else if (c == quote) {
				return i;
			}
		}
		return s.length() - 1;
	}

	private static int[] colors(String s, int mode, int topColor) {
		int n = s.length();
		int[] out = new int[n];
		Arrays.fill(out, PLAIN);
		boolean json = mode == MODE_JSON;
		Deque<Character> stack = new ArrayDeque<>();
		int base = 0;
		if (mode == MODE_SNBT) {
			stack.push('{');
			base = 1;
		}
		boolean value = false;
		int i = 0;
		while (i < n) {
			char c = s.charAt(i);
			if (blank(c)) {
				i++;
				continue;
			}
			char top = stack.isEmpty() ? 0 : stack.peek();
			boolean compound = json || top == '{';
			boolean nested = json || top != 0;
			if (c == '{' || c == '[') {
				stack.push(c);
				value = false;
				out[i++] = PUNCT;
				continue;
			}
			if (c == '}' || c == ']') {
				if (stack.size() > base) stack.pop();
				value = false;
				out[i++] = PUNCT;
				continue;
			}
			if (c == ',' || c == ';') {
				value = false;
				out[i++] = PUNCT;
				continue;
			}
			if (c == ':' && compound || c == '=' && !compound) {
				value = true;
				out[i++] = PUNCT;
				continue;
			}
			if (c == '"' || c == '\'') {
				int end = stringEnd(s, i, c);
				char after = next(s, end + 1);
				boolean key = nested && !value && (compound ? after == ':' : after == '=');
				Arrays.fill(out, i, end + 1, key ? KEY : STRING);
				i = end + 1;
				continue;
			}
			int j = i;
			while (j < n && !stop(s.charAt(j), compound)) j++;
			if (j == i) {
				out[i++] = PUNCT;
				continue;
			}
			String tok = s.substring(i, j);
			char after = next(s, j);
			if (!nested) {
				Arrays.fill(out, i, j, topColor);
			} else if (!value && (compound ? after == ':' : after == '=')) {
				Arrays.fill(out, i, j, KEY);
			} else if (json) {
				boolean literal = JSON_NUMBER.matcher(tok).matches() || tok.equals("true") || tok.equals("false") || tok.equals("null");
				Arrays.fill(out, i, j, literal ? NUMBER : PLAIN);
			} else {
				valueToken(out, i, tok, top, after);
			}
			i = j;
		}
		return out;
	}

	private static void valueToken(int[] out, int at, String tok, char top, char after) {
		int end = at + tok.length();
		if (top == '[' && after == ';' && (tok.equals("B") || tok.equals("I") || tok.equals("L"))) {
			Arrays.fill(out, at, end, TYPE);
			return;
		}
		if (SNBT_NUMBER.matcher(tok).matches()) {
			char last = tok.charAt(tok.length() - 1);
			if ("bBsSlLfFdD".indexOf(last) >= 0) {
				Arrays.fill(out, at, end - 1, NUMBER);
				out[end - 1] = TYPE;
			} else {
				Arrays.fill(out, at, end, NUMBER);
			}
			return;
		}
		Arrays.fill(out, at, end, tok.equals("true") || tok.equals("false") ? NUMBER : STRING);
	}
}
