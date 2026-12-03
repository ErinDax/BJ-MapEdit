package cn.erindax.bjmapedit.client.widget;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

public final class CameraData {
	public static final int PATH_LINE = 0;
	public static final int PATH_SMOOTH = 1;
	public static final int PATH_COUNT = 2;

	public static final int EASE_LINEAR = 0;
	public static final int EASE_BOTH = 1;
	public static final int EASE_IN = 2;
	public static final int EASE_OUT = 3;
	public static final int EASE_COUNT = 4;

	public static final int END_BACK = 0;
	public static final int END_STAY = 1;
	public static final int END_COUNT = 2;

	public static final int MAX_KEYS = 200;
	public static final int MAX_TICKS = 12000;
	public static final int MAX_SEGMENT = 2400;
	private static final String ID = "[a-z0-9_]{1,24}";

	public String id = "cam_1";
	public int path = PATH_SMOOTH;
	public int end = END_BACK;
	public String startCmd = "";
	public String endCmd = "";
	public String next = "";
	public final List<Key> keys = new ArrayList<>();

	public static final class Key {
		public double x;
		public double y;
		public double z;
		public double yaw;
		public double pitch;
		public int time = 40;
		public int hold = 0;
		public int ease = EASE_BOTH;

		public Key() {}

		public Key(double x, double y, double z, double yaw, double pitch) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.yaw = yaw;
			this.pitch = pitch;
		}

		public Key copy() {
			Key k = new Key(x, y, z, yaw, pitch);
			k.time = time;
			k.hold = hold;
			k.ease = ease;
			return k;
		}
	}

	public record Frame(double x, double y, double z, float yaw, float pitch) {}

	public static boolean validId(String id) {
		return id != null && id.matches(ID) && !id.equals("z");
	}

	public int totalTicks() {
		if (keys.isEmpty()) return 0;
		long total = 1;
		for (int i = 0; i < keys.size(); i++) {
			Key k = keys.get(i);
			total += Math.max(0, k.hold);
			if (i > 0) total += Math.max(1, k.time);
		}
		return (int) Math.min(Integer.MAX_VALUE, total);
	}

	private static double ease(int mode, double t) {
		return switch (mode) {
			case EASE_BOTH -> t * t * (3 - 2 * t);
			case EASE_IN -> t * t;
			case EASE_OUT -> 1 - (1 - t) * (1 - t);
			default -> t;
		};
	}

	private static double wrap(double deg) {
		double d = deg % 360;
		if (d >= 180) d -= 360;
		if (d < -180) d += 360;
		return d;
	}

	private static double spline(double p0, double p1, double p2, double p3, double t) {
		double t2 = t * t;
		double t3 = t2 * t;
		return 0.5 * (2 * p1 + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (-p0 + 3 * p1 - 3 * p2 + p3) * t3);
	}

	public List<Frame> bake() {
		List<Frame> out = new ArrayList<>();
		int n = keys.size();
		if (n == 0) return out;
		double[] yaw = new double[n];
		yaw[0] = keys.get(0).yaw;
		for (int i = 1; i < n; i++) yaw[i] = yaw[i - 1] + wrap(keys.get(i).yaw - keys.get(i - 1).yaw);
		Key first = keys.get(0);
		out.add(new Frame(first.x, first.y, first.z, (float) wrap(yaw[0]), (float) first.pitch));
		for (int h = 0; h < first.hold; h++) out.add(out.get(out.size() - 1));
		for (int i = 0; i + 1 < n; i++) {
			Key a = keys.get(i);
			Key b = keys.get(i + 1);
			Key pa = keys.get(Math.max(0, i - 1));
			Key nb = keys.get(Math.min(n - 1, i + 2));
			double ya = yaw[i];
			double yb = yaw[i + 1];
			double ypa = yaw[Math.max(0, i - 1)];
			double ynb = yaw[Math.min(n - 1, i + 2)];
			int steps = Math.max(1, b.time);
			for (int s = 1; s <= steps; s++) {
				double t = ease(b.ease, (double) s / steps);
				double x;
				double y;
				double z;
				double yw;
				double pt;
				if (path == PATH_SMOOTH) {
					x = spline(pa.x, a.x, b.x, nb.x, t);
					y = spline(pa.y, a.y, b.y, nb.y, t);
					z = spline(pa.z, a.z, b.z, nb.z, t);
					yw = spline(ypa, ya, yb, ynb, t);
					pt = spline(pa.pitch, a.pitch, b.pitch, nb.pitch, t);
				} else {
					x = a.x + (b.x - a.x) * t;
					y = a.y + (b.y - a.y) * t;
					z = a.z + (b.z - a.z) * t;
					yw = ya + (yb - ya) * t;
					pt = a.pitch + (b.pitch - a.pitch) * t;
				}
				out.add(new Frame(x, y, z, (float) wrap(yw), (float) Math.max(-90, Math.min(90, pt))));
			}
			for (int h = 0; h < b.hold; h++) out.add(out.get(out.size() - 1));
		}
		return out;
	}

	public String toJson() {
		JsonObject o = new JsonObject();
		o.addProperty("id", id);
		o.addProperty("path", path);
		o.addProperty("end", end);
		o.addProperty("startCmd", startCmd);
		o.addProperty("endCmd", endCmd);
		o.addProperty("next", next);
		JsonArray arr = new JsonArray();
		for (Key k : keys) {
			JsonObject e = new JsonObject();
			e.addProperty("x", k.x);
			e.addProperty("y", k.y);
			e.addProperty("z", k.z);
			e.addProperty("yaw", k.yaw);
			e.addProperty("pitch", k.pitch);
			e.addProperty("time", k.time);
			e.addProperty("hold", k.hold);
			e.addProperty("ease", k.ease);
			arr.add(e);
		}
		o.add("keys", arr);
		return o.toString();
	}

	public static CameraData fromJson(String json) {
		try {
			JsonObject o = JsonParser.parseString(json).getAsJsonObject();
			CameraData d = new CameraData();
			d.id = str(o, "id");
			if (!validId(d.id)) return null;
			d.path = clamp(num(o, "path", PATH_SMOOTH), PATH_COUNT);
			d.end = clamp(num(o, "end", END_BACK), END_COUNT);
			d.startCmd = str(o, "startCmd");
			d.endCmd = str(o, "endCmd");
			d.next = str(o, "next");
			JsonElement arr = o.get("keys");
			if (arr != null && arr.isJsonArray()) {
				for (JsonElement el : arr.getAsJsonArray()) {
					if (!el.isJsonObject() || d.keys.size() >= MAX_KEYS) continue;
					JsonObject e = el.getAsJsonObject();
					Key k = new Key(dbl(e, "x"), dbl(e, "y"), dbl(e, "z"), dbl(e, "yaw"), dbl(e, "pitch"));
					k.time = Math.max(1, Math.min(MAX_SEGMENT, num(e, "time", 40)));
					k.hold = Math.max(0, Math.min(MAX_SEGMENT, num(e, "hold", 0)));
					k.ease = clamp(num(e, "ease", EASE_BOTH), EASE_COUNT);
					d.keys.add(k);
				}
			}
			return d;
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static int clamp(int v, int count) {
		return Math.max(0, Math.min(count - 1, v));
	}

	private static String str(JsonObject o, String key) {
		JsonElement e = o.get(key);
		return e != null && e.isJsonPrimitive() ? e.getAsString() : "";
	}

	private static double dbl(JsonObject o, String key) {
		JsonElement e = o.get(key);
		if (e == null || !e.isJsonPrimitive()) return 0;
		try {
			double v = e.getAsDouble();
			return Double.isFinite(v) ? v : 0;
		} catch (RuntimeException ex) {
			return 0;
		}
	}

	private static int num(JsonObject o, String key, int def) {
		JsonElement e = o.get(key);
		if (e == null || !e.isJsonPrimitive()) return def;
		try {
			return e.getAsInt();
		} catch (RuntimeException ex) {
			return def;
		}
	}
}
