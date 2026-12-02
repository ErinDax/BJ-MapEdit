package cn.erindax.bjmapedit.client.widget;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

public final class StructData {
	public static final int MAX_ENTRIES = 27;
	public static final String[] BIOMES = {
		"#minecraft:is_overworld",
		"minecraft:plains",
		"minecraft:desert",
		"#minecraft:is_forest",
		"#minecraft:is_taiga",
		"#minecraft:is_jungle",
		"#minecraft:is_savanna",
		"#minecraft:is_badlands",
		"#minecraft:is_mountain",
		"minecraft:snowy_plains",
		"#minecraft:is_beach",
		"#minecraft:is_ocean",
		"#minecraft:is_nether",
		"#minecraft:is_end",
		""
	};
	public static final int BIOME_CUSTOM = BIOMES.length - 1;
	public static final String[] TERRAIN = {"none", "beard_thin", "beard_box", "bury", "encapsulate"};
	public static final int HEIGHT_SURFACE = 0;
	public static final int HEIGHT_FIXED = 1;
	public static final String INT_PAT = "-?\\d{0,4}";
	public static final String COORD_PAT = "-?\\d{0,8}";
	private static final String ID = "[a-z0-9_]{1,24}";

	public String id = "struct_1";
	public String dim = "";
	public boolean hasA;
	public boolean hasB;
	public int ax;
	public int ay;
	public int az;
	public int bx;
	public int by;
	public int bz;
	public boolean entities = false;
	public String savedSel = "";
	public final List<Container> containers = new ArrayList<>();
	public boolean gen = false;
	public int biome = 0;
	public String biomeCustom = "";
	public String spacing = "32";
	public String separation = "8";
	public int terrain = 1;
	public int height = HEIGHT_SURFACE;
	public String yOffset = "0";

	public static final class Container {
		public int x;
		public int y;
		public int z;
		public String block = "";
		public final List<Entry> entries = new ArrayList<>();
	}

	public static final class Entry {
		public String item = "minecraft:diamond";
		public String min = "1";
		public String max = "1";
		public String chance = "50";
	}

	public static boolean validId(String id) {
		return id != null && id.matches(ID);
	}

	public boolean complete() {
		return hasA && hasB;
	}

	public int minX() {
		return Math.min(ax, bx);
	}

	public int minY() {
		return Math.min(ay, by);
	}

	public int minZ() {
		return Math.min(az, bz);
	}

	public int[] size() {
		if (!complete()) return null;
		return new int[]{Math.abs(ax - bx) + 1, Math.abs(ay - by) + 1, Math.abs(az - bz) + 1};
	}

	public String selectionKey() {
		return complete() ? dim + "|" + minX() + "," + minY() + "," + minZ() + "|" + Math.max(ax, bx) + "," + Math.max(ay, by) + "," + Math.max(az, bz) : "";
	}

	public int lootCount() {
		int n = 0;
		for (Container c : containers) if (!c.entries.isEmpty()) n++;
		return n;
	}

	public String toJson() {
		JsonObject o = new JsonObject();
		o.addProperty("id", id);
		o.addProperty("dim", dim);
		o.addProperty("hasA", hasA);
		o.addProperty("hasB", hasB);
		o.add("a", vec(ax, ay, az));
		o.add("b", vec(bx, by, bz));
		o.addProperty("entities", entities);
		o.addProperty("savedSel", savedSel);
		JsonArray cs = new JsonArray();
		for (Container c : containers) {
			JsonObject co = new JsonObject();
			co.add("pos", vec(c.x, c.y, c.z));
			co.addProperty("block", c.block);
			JsonArray es = new JsonArray();
			for (Entry e : c.entries) {
				JsonObject eo = new JsonObject();
				eo.addProperty("item", e.item);
				eo.addProperty("min", e.min);
				eo.addProperty("max", e.max);
				eo.addProperty("chance", e.chance);
				es.add(eo);
			}
			co.add("entries", es);
			cs.add(co);
		}
		o.add("containers", cs);
		o.addProperty("gen", gen);
		o.addProperty("biome", biome);
		o.addProperty("biomeCustom", biomeCustom);
		o.addProperty("spacing", spacing);
		o.addProperty("separation", separation);
		o.addProperty("terrain", terrain);
		o.addProperty("height", height);
		o.addProperty("yOffset", yOffset);
		return o.toString();
	}

	private static JsonArray vec(int x, int y, int z) {
		JsonArray a = new JsonArray();
		a.add(x);
		a.add(y);
		a.add(z);
		return a;
	}

	public static StructData fromJson(String json) {
		try {
			JsonObject o = JsonParser.parseString(json).getAsJsonObject();
			StructData d = new StructData();
			d.id = o.get("id").getAsString();
			if (!validId(d.id)) return null;
			d.dim = str(o, "dim", "");
			d.hasA = flag(o, "hasA");
			d.hasB = flag(o, "hasB");
			if (o.has("a")) {
				JsonArray a = o.getAsJsonArray("a");
				d.ax = a.get(0).getAsInt();
				d.ay = a.get(1).getAsInt();
				d.az = a.get(2).getAsInt();
			}
			if (o.has("b")) {
				JsonArray b = o.getAsJsonArray("b");
				d.bx = b.get(0).getAsInt();
				d.by = b.get(1).getAsInt();
				d.bz = b.get(2).getAsInt();
			}
			d.entities = flag(o, "entities");
			d.savedSel = str(o, "savedSel", "");
			JsonElement cs = o.get("containers");
			if (cs != null && cs.isJsonArray()) {
				for (JsonElement el : cs.getAsJsonArray()) {
					JsonObject co = el.getAsJsonObject();
					Container c = new Container();
					JsonArray p = co.getAsJsonArray("pos");
					c.x = p.get(0).getAsInt();
					c.y = p.get(1).getAsInt();
					c.z = p.get(2).getAsInt();
					c.block = str(co, "block", "");
					JsonElement es = co.get("entries");
					if (es != null && es.isJsonArray()) {
						for (JsonElement ee : es.getAsJsonArray()) {
							if (c.entries.size() >= MAX_ENTRIES) break;
							JsonObject eo = ee.getAsJsonObject();
							Entry e = new Entry();
							e.item = str(eo, "item", e.item);
							e.min = str(eo, "min", "1");
							e.max = str(eo, "max", "1");
							e.chance = str(eo, "chance", "50");
							c.entries.add(e);
						}
					}
					d.containers.add(c);
				}
			}
			d.gen = flag(o, "gen");
			d.biome = Math.max(0, Math.min(BIOMES.length - 1, o.has("biome") ? o.get("biome").getAsInt() : 0));
			d.biomeCustom = str(o, "biomeCustom", "");
			d.spacing = str(o, "spacing", "32");
			d.separation = str(o, "separation", "8");
			d.terrain = Math.max(0, Math.min(TERRAIN.length - 1, o.has("terrain") ? o.get("terrain").getAsInt() : 1));
			d.height = o.has("height") && o.get("height").getAsInt() == HEIGHT_FIXED ? HEIGHT_FIXED : HEIGHT_SURFACE;
			d.yOffset = str(o, "yOffset", "0");
			return d;
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static String str(JsonObject o, String key, String def) {
		JsonElement e = o.get(key);
		return e != null && e.isJsonPrimitive() ? e.getAsString() : def;
	}

	private static boolean flag(JsonObject o, String key) {
		JsonElement e = o.get(key);
		return e != null && e.isJsonPrimitive() && e.getAsBoolean();
	}
}
