package cn.erindax.bjmapedit.client.widget;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
public final class FnCompat {
	private static final Pattern KEY = Pattern.compile("^(.*/data/([^/]+)/functions/)(.+)\\.mcfunction$");
	private static final String GUARD_HEAD = "execute ";
	private static final String GUARD_TAIL = " run return 0";
	private static final String HOLDER = "#bjrt";
	private FnCompat() {}
	public static Map<String, String> lowerReturns(Map<String, String> files, String objective) {
		Map<String, String> out = new LinkedHashMap<>();
		for (Map.Entry<String, String> e : files.entrySet()) {
			Matcher m = KEY.matcher(e.getKey());
			if (!m.matches() || !e.getValue().contains(GUARD_TAIL)) {
				out.put(e.getKey(), e.getValue());
				continue;
			}
			split(out, files, m.group(1), m.group(2), m.group(3), e.getValue(), objective);
		}
		return out;
	}
	private static boolean isGuard(String line) {
		return line.startsWith(GUARD_HEAD) && line.endsWith(GUARD_TAIL) && line.length() > GUARD_HEAD.length() + GUARD_TAIL.length();
	}
	private static void split(Map<String, String> out, Map<String, String> files, String prefix, String ns, String path, String text, String objective) {
		List<String> lines = new ArrayList<>(List.of(text.split("\n", -1)));
		while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) lines.remove(lines.size() - 1);
		String name = path;
		StringBuilder cur = new StringBuilder();
		int part = 0;
		for (int i = 0; i < lines.size(); i++) {
			String line = lines.get(i);
			if (!isGuard(line)) {
				cur.append(line).append('\n');
				continue;
			}
			if (i == lines.size() - 1) continue;
			String conds = line.substring(GUARD_HEAD.length(), line.length() - GUARD_TAIL.length());
			String next;
			do {
				part++;
				next = path + "_r" + part;
			} while (files.containsKey(prefix + next + ".mcfunction") || out.containsKey(prefix + next + ".mcfunction"));
			cur.append("scoreboard players set ").append(HOLDER).append(' ').append(objective).append(" 0\n");
			cur.append("execute ").append(conds).append(" run scoreboard players set ").append(HOLDER).append(' ').append(objective).append(" 1\n");
			cur.append("execute if score ").append(HOLDER).append(' ').append(objective).append(" matches 0 run function ").append(ns).append(':').append(next).append('\n');
			out.put(prefix + name + ".mcfunction", cur.toString());
			name = next;
			cur = new StringBuilder();
		}
		out.put(prefix + name + ".mcfunction", cur.toString());
	}
}
