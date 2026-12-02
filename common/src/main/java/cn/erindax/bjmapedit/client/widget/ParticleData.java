package cn.erindax.bjmapedit.client.widget;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

public final class ParticleData {
	public static final int MAX_LAYERS = 8;

	public static final int AT_FEET = 0;
	public static final int AT_EYES = 1;
	public static final int AT_FIXED = 2;
	public static final int ANCHOR_COUNT = 3;

	public static final int SHAPE_SPREAD = 0;
	public static final int SHAPE_BURST = 1;
	public static final int SHAPE_LINE = 2;
	public static final int SHAPE_RING = 3;
	public static final int SHAPE_SPHERE = 4;
	public static final int SHAPE_HELIX = 5;
	public static final int SHAPE_PILLAR = 6;
	public static final int SHAPE_CUBE = 7;
	public static final int SHAPE_STAR = 8;
	public static final int SHAPE_FOUNTAIN = 9;
	public static final int SHAPE_POINTS = 10;
	public static final int SHAPE_COMMANDS = 11;
	public static final int SHAPE_COUNT = 12;

	public static final int ANIM_NONE = 0;
	public static final int ANIM_GROW = 1;
	public static final int ANIM_SHRINK = 2;
	public static final int ANIM_SPIN = 3;
	public static final int ANIM_DRAW = 4;
	public static final int ANIM_TRAIL = 5;
	public static final int ANIM_COUNT = 6;

	public static final int FACE_WORLD = 0;
	public static final int FACE_YAW = 1;
	public static final int FACE_FULL = 2;
	public static final int FACE_COUNT = 3;

	public static final int TEMPLATE_COUNT = 9;

	public static final String NUM_PAT = "-?[0-9.]{0,8}";
	public static final String DIGITS_5 = "\\d{0,5}";
	public static final String HEX_PAT = "#?[0-9a-fA-F]{0,6}";
	private static final String ID = "[a-z0-9_]{1,24}";

	private static final String[][] SHAPE_DEFAULTS = {
		{},
		{"40", "0.3", "0.2"},
		{"8", "4"},
		{"2", "24", "0"},
		{"1.5", "60"},
		{"1", "3", "3", "60"},
		{"0.6", "6", "8", "0.3"},
		{"2", "4"},
		{"2", "5", "4", "0"},
		{"30", "0.5", "25"},
		{},
		{}
	};

	public String id = "fx_1";
	public int anchor = AT_FEET;
	public String fx = "0";
	public String fy = "0";
	public String fz = "0";
	public boolean follow = false;
	public boolean loop = false;
	public String startCmd = "";
	public String endCmd = "";
	public final List<Layer> layers = new ArrayList<>();

	public ParticleData() {
		layers.add(new Layer());
	}

	public static final class Layer {
		public String particle = "minecraft:end_rod";
		public String color = "#FF4040";
		public String color2 = "#4080FF";
		public String size = "1";
		public String block = "minecraft:stone";
		public String item = "minecraft:diamond";
		public String opts = "";
		public int shape = SHAPE_RING;
		public int anim = ANIM_NONE;
		public final String[] params = {"2", "24", "0", "0"};
		public String spin = "15";
		public String ox = "0";
		public String oy = "0";
		public String oz = "0";
		public int face = FACE_WORLD;
		public String sx = "0";
		public String sy = "0";
		public String sz = "0";
		public String count = "1";
		public String speed = "0";
		public boolean force = true;
		public String delay = "0";
		public String duration = "1";
		public String interval = "1";
		public String text = "";

		public void applyShapeDefaults(int next) {
			shape = Math.floorMod(next, SHAPE_COUNT);
			String[] d = SHAPE_DEFAULTS[shape];
			for (int i = 0; i < params.length; i++) params[i] = i < d.length ? d[i] : "0";
			if (!animatable(shape)) anim = ANIM_NONE;
			if (shape == SHAPE_SPREAD) {
				sx = "0.5";
				sy = "0.5";
				sz = "0.5";
				count = "20";
				speed = "0.02";
			} else {
				sx = "0";
				sy = "0";
				sz = "0";
				count = "1";
				speed = "0";
			}
		}

		public Layer copy() {
			Layer l = new Layer();
			l.particle = particle;
			l.color = color;
			l.color2 = color2;
			l.size = size;
			l.block = block;
			l.item = item;
			l.opts = opts;
			l.shape = shape;
			l.anim = anim;
			System.arraycopy(params, 0, l.params, 0, params.length);
			l.spin = spin;
			l.ox = ox;
			l.oy = oy;
			l.oz = oz;
			l.face = face;
			l.sx = sx;
			l.sy = sy;
			l.sz = sz;
			l.count = count;
			l.speed = speed;
			l.force = force;
			l.delay = delay;
			l.duration = duration;
			l.interval = interval;
			l.text = text;
			return l;
		}
	}

	public static boolean validId(String id) {
		return id != null && id.matches(ID) && !id.equals("z");
	}

	public static int paramCount(int shape) {
		return SHAPE_DEFAULTS[Math.floorMod(shape, SHAPE_COUNT)].length;
	}

	public static boolean velocity(int shape) {
		return shape == SHAPE_BURST || shape == SHAPE_FOUNTAIN;
	}

	public static boolean usesText(int shape) {
		return shape == SHAPE_POINTS || shape == SHAPE_COMMANDS;
	}

	public static boolean animatable(int shape) {
		return shape != SHAPE_SPREAD && !velocity(shape) && shape != SHAPE_COMMANDS;
	}

	public static boolean usesParticle(int shape) {
		return shape != SHAPE_COMMANDS;
	}

	public static boolean usesSpread(int shape) {
		return usesParticle(shape) && !velocity(shape);
	}

	public void applyTemplate(int index) {
		layers.clear();
		follow = false;
		loop = false;
		startCmd = "";
		endCmd = "";
		anchor = AT_FEET;
		switch (Math.floorMod(index, TEMPLATE_COUNT)) {
			case 0 -> {
				Layer a = layer("minecraft:flame", SHAPE_BURST, "48", "0.25", "0.2");
				a.oy = "1";
				Layer b = layer("minecraft:large_smoke", SHAPE_SPREAD);
				b.oy = "1";
				b.sx = "0.6";
				b.sy = "0.6";
				b.sz = "0.6";
				b.count = "24";
				b.speed = "0.02";
				Layer c = layer("minecraft:lava", SHAPE_SPREAD);
				c.oy = "1";
				c.sx = "0.4";
				c.sy = "0.3";
				c.sz = "0.4";
				c.count = "10";
				c.speed = "0";
				layers.add(a);
				layers.add(b);
				layers.add(c);
			}
			case 1 -> {
				Layer a = layer("minecraft:cloud", SHAPE_RING, "5", "48", "0");
				a.anim = ANIM_GROW;
				a.oy = "0.2";
				a.duration = "10";
				Layer b = layer("minecraft:explosion", SHAPE_SPREAD);
				b.oy = "0.5";
				b.sx = "0";
				b.sy = "0";
				b.sz = "0";
				b.count = "1";
				b.speed = "0";
				layers.add(a);
				layers.add(b);
			}
			case 2 -> {
				follow = true;
				Layer a = layer("minecraft:happy_villager", SHAPE_RING, "1.2", "16", "0");
				a.anim = ANIM_SPIN;
				a.spin = "20";
				a.oy = "0.1";
				a.duration = "40";
				a.interval = "4";
				Layer b = layer("minecraft:heart", SHAPE_SPREAD);
				b.oy = "2";
				b.sx = "0.4";
				b.sy = "0.2";
				b.sz = "0.4";
				b.count = "2";
				b.speed = "0";
				b.duration = "40";
				b.interval = "10";
				layers.add(a);
				layers.add(b);
			}
			case 3 -> {
				Layer a = layer("minecraft:dust", SHAPE_RING, "2.5", "60", "0");
				a.color = "#B050FF";
				a.oy = "0.05";
				a.duration = "60";
				a.interval = "5";
				Layer b = layer("minecraft:dust", SHAPE_STAR, "2.3", "5", "5", "0");
				b.color = "#FFD040";
				b.anim = ANIM_SPIN;
				b.spin = "6";
				b.oy = "0.05";
				b.duration = "60";
				b.interval = "5";
				Layer c = layer("minecraft:enchant", SHAPE_SPREAD);
				c.oy = "0.5";
				c.sx = "1.5";
				c.sy = "0.2";
				c.sz = "1.5";
				c.count = "6";
				c.speed = "0.5";
				c.duration = "60";
				c.interval = "5";
				layers.add(a);
				layers.add(b);
				layers.add(c);
			}
			case 4 -> {
				Layer a = layer("minecraft:end_rod", SHAPE_PILLAR, "0.4", "10", "6", "0.4");
				a.duration = "6";
				a.interval = "2";
				Layer b = layer("minecraft:electric_spark", SHAPE_BURST, "30", "0.5", "0.2");
				b.oy = "0.3";
				Layer c = layer("minecraft:flash", SHAPE_SPREAD);
				c.color = "#FFFFFF";
				c.oy = "1";
				c.sx = "0";
				c.sy = "0";
				c.sz = "0";
				c.count = "1";
				c.speed = "0";
				layers.add(a);
				layers.add(b);
				layers.add(c);
			}
			case 5 -> {
				Layer a = layer("minecraft:soul_fire_flame", SHAPE_HELIX, "1", "3", "3", "60");
				a.anim = ANIM_DRAW;
				a.duration = "20";
				Layer b = layer("minecraft:soul", SHAPE_SPREAD);
				b.oy = "3";
				b.sx = "0.3";
				b.sy = "0.3";
				b.sz = "0.3";
				b.count = "12";
				b.speed = "0.03";
				b.delay = "20";
				layers.add(a);
				layers.add(b);
			}
			case 6 -> {
				anchor = AT_EYES;
				Layer a = layer("minecraft:end_rod", SHAPE_LINE, "12", "4");
				a.anim = ANIM_TRAIL;
				a.face = FACE_FULL;
				a.duration = "10";
				Layer b = layer("minecraft:electric_spark", SHAPE_LINE, "12", "1");
				b.face = FACE_FULL;
				b.sx = "0.1";
				b.sy = "0.1";
				b.sz = "0.1";
				b.duration = "10";
				b.interval = "2";
				layers.add(a);
				layers.add(b);
			}
			case 7 -> {
				Layer a = layer("minecraft:portal", SHAPE_SPHERE, "1.5", "80");
				a.anim = ANIM_SHRINK;
				a.oy = "1";
				a.duration = "20";
				a.interval = "2";
				Layer b = layer("minecraft:reverse_portal", SHAPE_SPREAD);
				b.oy = "1";
				b.sx = "0.4";
				b.sy = "1";
				b.sz = "0.4";
				b.count = "40";
				b.speed = "0.05";
				b.delay = "20";
				layers.add(a);
				layers.add(b);
			}
			default -> {
				Layer a = layer("minecraft:firework", SHAPE_BURST, "60", "0.35", "0.2");
				a.oy = "3";
				Layer b = layer("minecraft:dust_color_transition", SHAPE_SPHERE, "2", "50");
				b.color = "#FF4040";
				b.color2 = "#FFD040";
				b.size = "1.2";
				b.oy = "3";
				b.delay = "2";
				layers.add(a);
				layers.add(b);
			}
		}
	}

	private static Layer layer(String particle, int shape, String... params) {
		Layer l = new Layer();
		l.applyShapeDefaults(shape);
		l.particle = particle;
		for (int i = 0; i < params.length && i < l.params.length; i++) l.params[i] = params[i];
		return l;
	}

	public String toJson() {
		JsonObject o = new JsonObject();
		o.addProperty("id", id);
		o.addProperty("anchor", anchor);
		o.addProperty("fx", fx);
		o.addProperty("fy", fy);
		o.addProperty("fz", fz);
		o.addProperty("follow", follow);
		o.addProperty("loop", loop);
		o.addProperty("startCmd", startCmd);
		o.addProperty("endCmd", endCmd);
		JsonArray arr = new JsonArray();
		for (Layer l : layers) {
			JsonObject e = new JsonObject();
			e.addProperty("particle", l.particle);
			e.addProperty("color", l.color);
			e.addProperty("color2", l.color2);
			e.addProperty("size", l.size);
			e.addProperty("block", l.block);
			e.addProperty("item", l.item);
			e.addProperty("opts", l.opts);
			e.addProperty("shape", l.shape);
			e.addProperty("anim", l.anim);
			JsonArray ps = new JsonArray();
			for (String p : l.params) ps.add(p);
			e.add("params", ps);
			e.addProperty("spin", l.spin);
			e.addProperty("ox", l.ox);
			e.addProperty("oy", l.oy);
			e.addProperty("oz", l.oz);
			e.addProperty("face", l.face);
			e.addProperty("sx", l.sx);
			e.addProperty("sy", l.sy);
			e.addProperty("sz", l.sz);
			e.addProperty("count", l.count);
			e.addProperty("speed", l.speed);
			e.addProperty("force", l.force);
			e.addProperty("delay", l.delay);
			e.addProperty("duration", l.duration);
			e.addProperty("interval", l.interval);
			e.addProperty("text", l.text);
			arr.add(e);
		}
		o.add("layers", arr);
		return o.toString();
	}

	public static ParticleData fromJson(String json) {
		try {
			JsonObject o = JsonParser.parseString(json).getAsJsonObject();
			ParticleData d = new ParticleData();
			d.layers.clear();
			d.id = str(o, "id", "");
			if (!validId(d.id)) return null;
			d.anchor = clamp(num(o, "anchor", AT_FEET), ANCHOR_COUNT);
			d.fx = str(o, "fx", "0");
			d.fy = str(o, "fy", "0");
			d.fz = str(o, "fz", "0");
			d.follow = flag(o, "follow", false);
			d.loop = flag(o, "loop", false);
			d.startCmd = str(o, "startCmd", "");
			d.endCmd = str(o, "endCmd", "");
			JsonElement arr = o.get("layers");
			if (arr != null && arr.isJsonArray()) {
				for (JsonElement el : arr.getAsJsonArray()) {
					if (d.layers.size() >= MAX_LAYERS || !el.isJsonObject()) continue;
					JsonObject e = el.getAsJsonObject();
					Layer l = new Layer();
					l.particle = str(e, "particle", l.particle);
					l.color = str(e, "color", l.color);
					l.color2 = str(e, "color2", l.color2);
					l.size = str(e, "size", l.size);
					l.block = str(e, "block", l.block);
					l.item = str(e, "item", l.item);
					l.opts = str(e, "opts", "");
					l.shape = clamp(num(e, "shape", SHAPE_RING), SHAPE_COUNT);
					l.anim = animatable(l.shape) ? clamp(num(e, "anim", ANIM_NONE), ANIM_COUNT) : ANIM_NONE;
					JsonElement ps = e.get("params");
					if (ps != null && ps.isJsonArray()) {
						JsonArray pa = ps.getAsJsonArray();
						for (int i = 0; i < l.params.length; i++) {
							l.params[i] = i < pa.size() && pa.get(i).isJsonPrimitive() ? pa.get(i).getAsString() : "0";
						}
					}
					l.spin = str(e, "spin", l.spin);
					l.ox = str(e, "ox", "0");
					l.oy = str(e, "oy", "0");
					l.oz = str(e, "oz", "0");
					l.face = clamp(num(e, "face", FACE_WORLD), FACE_COUNT);
					l.sx = str(e, "sx", "0");
					l.sy = str(e, "sy", "0");
					l.sz = str(e, "sz", "0");
					l.count = str(e, "count", "1");
					l.speed = str(e, "speed", "0");
					l.force = flag(e, "force", true);
					l.delay = str(e, "delay", "0");
					l.duration = str(e, "duration", "1");
					l.interval = str(e, "interval", "1");
					l.text = str(e, "text", "");
					d.layers.add(l);
				}
			}
			if (d.layers.isEmpty()) d.layers.add(new Layer());
			return d;
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static int clamp(int v, int count) {
		return Math.max(0, Math.min(count - 1, v));
	}

	private static String str(JsonObject o, String key, String def) {
		JsonElement e = o.get(key);
		return e != null && e.isJsonPrimitive() ? e.getAsString() : def;
	}

	private static boolean flag(JsonObject o, String key, boolean def) {
		JsonElement e = o.get(key);
		return e != null && e.isJsonPrimitive() ? e.getAsBoolean() : def;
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
