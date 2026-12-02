package cn.erindax.bjmapedit.client.widget;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class StructPack {
	public static final String PACK = "bjstruct";
	public static final String PROJECT_DIR = PACK + "/data/" + PACK + "/bjmapedit";
	public static final int TAB_SELECT = 0;
	public static final int TAB_LOOT = 1;
	public static final int TAB_GEN = 2;
	private static final String DATA = PACK + "/data/" + PACK + "/";
	private static final String META = "{\n  \"pack\": {\n    \"pack_format\": 48,\n    \"description\": \"BJ-MapEdit Structures\"\n  }\n}\n";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	public record Issue(String key, int tab) {}

	private StructPack() {}

	public static String projectFile(String id) {
		return PROJECT_DIR + "/" + id + ".json";
	}

	public static String structureFile(String id) {
		return DATA + "structure/" + id + ".nbt";
	}

	public static String lootDir(String id) {
		return DATA + "loot_table/" + id;
	}

	public static List<String> worldgenFiles(String id) {
		return List.of(DATA + "worldgen/structure/" + id + ".json", DATA + "worldgen/structure_set/" + id + ".json", DATA + "worldgen/template_pool/" + id + ".json");
	}

	public static String placeCommand(String id) {
		return "place template " + PACK + ":" + id + " ~ ~ ~";
	}

	public static List<String> ids(String tree) {
		Set<String> ids = new TreeSet<>();
		if (tree == null) return new ArrayList<>();
		String prefix = "F\t" + PROJECT_DIR + "/";
		for (String line : tree.split("\n")) {
			if (!line.startsWith(prefix) || !line.endsWith(".json")) continue;
			String id = line.substring(prefix.length(), line.length() - 5);
			if (StructData.validId(id)) ids.add(id);
		}
		return new ArrayList<>(ids);
	}

	public static ItemStack stack(StructData.Entry e) {
		String raw = e.item == null ? "" : e.item.trim();
		if (raw.startsWith("{")) return ShopCompat.stackFromSnbt(raw);
		String id = DisplayPack.validItem(raw);
		return id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
	}

	public static int count(String raw) {
		String s = raw == null ? "" : raw.trim();
		if (!s.matches("\\d{1,3}")) return -1;
		int v = Integer.parseInt(s);
		return v < 1 || v > 64 ? -1 : v;
	}

	public static Double chance(String raw) {
		try {
			double v = Double.parseDouble(raw == null ? "" : raw.trim());
			return v > 0 && v <= 100 ? v : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Integer intIn(String raw, int min, int max) {
		String s = raw == null ? "" : raw.trim();
		if (!s.matches("-?\\d{1,8}")) return null;
		long v = Long.parseLong(s);
		return v < min || v > max ? null : (int) v;
	}

	private static Registry<Biome> biomes() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getConnection() != null) return mc.getConnection().registryAccess().registryOrThrow(Registries.BIOME);
		return mc.level == null ? null : mc.level.registryAccess().registryOrThrow(Registries.BIOME);
	}

	public static JsonElement biomeJson(StructData d) {
		String raw = d.biome == StructData.BIOME_CUSTOM ? d.biomeCustom : StructData.BIOMES[d.biome];
		Registry<Biome> reg = biomes();
		List<String> parts = new ArrayList<>();
		for (String p : raw.split(",")) {
			String t = p.trim();
			if (!t.isEmpty()) parts.add(t);
		}
		if (parts.isEmpty()) return null;
		if (parts.size() == 1 && parts.get(0).startsWith("#")) {
			ResourceLocation tag = ResourceLocation.tryParse(parts.get(0).substring(1));
			if (tag == null) return null;
			if (reg != null && reg.getTag(TagKey.create(Registries.BIOME, tag)).isEmpty()) return null;
			return new com.google.gson.JsonPrimitive("#" + tag);
		}
		JsonArray arr = new JsonArray();
		for (String p : parts) {
			ResourceLocation id = p.startsWith("#") ? null : ResourceLocation.tryParse(p);
			if (id == null) return null;
			if (reg != null && !reg.containsKey(id)) return null;
			arr.add(id.toString());
		}
		return arr.size() == 1 ? arr.get(0) : arr;
	}

	public static Issue problem(StructData d, boolean capture) {
		if (!StructData.validId(d.id)) return new Issue("prop_bad_id", TAB_SELECT);
		if (capture) {
			if (!d.complete()) return new Issue("struct_need_sel", TAB_SELECT);
			int[] s = d.size();
			if (s[0] > StructWand.MAX_SIDE || s[1] > StructWand.MAX_SIDE || s[2] > StructWand.MAX_SIDE) return new Issue("struct_too_big", TAB_SELECT);
		}
		for (StructData.Container c : d.containers) {
			for (StructData.Entry e : c.entries) {
				if (stack(e).isEmpty()) return new Issue("struct_bad_item", TAB_LOOT);
				int min = count(e.min);
				int max = count(e.max);
				if (min < 0 || max < 0 || max < min) return new Issue("struct_bad_count", TAB_LOOT);
				if (chance(e.chance) == null) return new Issue("struct_bad_chance", TAB_LOOT);
			}
		}
		if (d.gen) {
			Integer spacing = intIn(d.spacing, 2, 4096);
			Integer separation = intIn(d.separation, 0, 4095);
			if (spacing == null) return new Issue("struct_bad_spacing", TAB_GEN);
			if (separation == null || separation >= spacing) return new Issue("struct_bad_separation", TAB_GEN);
			if (biomeJson(d) == null) return new Issue("struct_bad_biome", TAB_GEN);
			boolean fixed = d.height == StructData.HEIGHT_FIXED;
			if (intIn(d.yOffset, fixed ? -64 : -64, fixed ? 319 : 64) == null) return new Issue("struct_bad_y", TAB_GEN);
		}
		return null;
	}

	public static List<StructData.Container> scan(StructData d) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || !d.complete() || !mc.level.dimension().location().toString().equals(d.dim)) return null;
		int x0 = d.minX();
		int y0 = d.minY();
		int z0 = d.minZ();
		int x1 = Math.max(d.ax, d.bx);
		int y1 = Math.max(d.ay, d.by);
		int z1 = Math.max(d.az, d.bz);
		List<StructData.Container> out = new ArrayList<>();
		for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
			for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
				LevelChunk chunk = mc.level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
				if (chunk == null) return null;
				for (Map.Entry<BlockPos, BlockEntity> e : chunk.getBlockEntities().entrySet()) {
					BlockPos p = e.getKey();
					if (p.getX() < x0 || p.getX() > x1 || p.getY() < y0 || p.getY() > y1 || p.getZ() < z0 || p.getZ() > z1) continue;
					if (!(e.getValue() instanceof RandomizableContainer)) continue;
					StructData.Container c = new StructData.Container();
					c.x = p.getX();
					c.y = p.getY();
					c.z = p.getZ();
					c.block = BuiltInRegistries.BLOCK.getKey(e.getValue().getBlockState().getBlock()).toString();
					out.add(c);
				}
			}
		}
		out.sort(Comparator.<StructData.Container>comparingInt(c -> c.y).thenComparingInt(c -> c.z).thenComparingInt(c -> c.x));
		return out;
	}

	public static String lootRef(String id, int index) {
		return PACK + ":" + id + "/c" + index;
	}

	private static String num(double v) {
		String s = String.format(Locale.ROOT, "%.4f", v);
		s = s.replaceAll("0+$", "");
		return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
	}

	public static String lootTable(StructData.Container c) {
		Minecraft mc = Minecraft.getInstance();
		JsonObject root = new JsonObject();
		root.addProperty("type", "minecraft:chest");
		JsonArray pools = new JsonArray();
		for (StructData.Entry e : c.entries) {
			ItemStack stack = stack(e);
			JsonObject entry = new JsonObject();
			entry.addProperty("type", "minecraft:item");
			entry.addProperty("name", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
			JsonArray functions = new JsonArray();
			int min = count(e.min);
			int max = count(e.max);
			if (min != 1 || max != 1) {
				JsonObject f = new JsonObject();
				f.addProperty("function", "minecraft:set_count");
				if (min == max) {
					f.addProperty("count", min);
				} else {
					JsonObject range = new JsonObject();
					range.addProperty("type", "minecraft:uniform");
					range.addProperty("min", min);
					range.addProperty("max", max);
					f.add("count", range);
				}
				functions.add(f);
			}
			DataComponentPatch patch = stack.getComponentsPatch();
			if (!patch.isEmpty() && mc.level != null) {
				JsonElement comps = DataComponentPatch.CODEC.encodeStart(mc.level.registryAccess().createSerializationContext(JsonOps.INSTANCE), patch).result().orElse(null);
				if (comps != null) {
					JsonObject f = new JsonObject();
					f.addProperty("function", "minecraft:set_components");
					f.add("components", comps);
					functions.add(f);
				}
			}
			if (!functions.isEmpty()) entry.add("functions", functions);
			JsonObject pool = new JsonObject();
			pool.addProperty("rolls", 1);
			JsonArray entries = new JsonArray();
			entries.add(entry);
			pool.add("entries", entries);
			double chance = chance(e.chance);
			if (chance < 100) {
				JsonObject cond = new JsonObject();
				cond.addProperty("condition", "minecraft:random_chance");
				cond.addProperty("chance", Double.parseDouble(num(chance / 100.0)));
				JsonArray conds = new JsonArray();
				conds.add(cond);
				pool.add("conditions", conds);
			}
			pools.add(pool);
		}
		root.add("pools", pools);
		return GSON.toJson(root) + "\n";
	}

	public static String spec(StructData d, boolean capture) {
		JsonObject o = new JsonObject();
		o.addProperty("capture", capture);
		o.addProperty("dim", d.dim);
		JsonArray from = new JsonArray();
		from.add(d.ax);
		from.add(d.ay);
		from.add(d.az);
		JsonArray to = new JsonArray();
		to.add(d.bx);
		to.add(d.by);
		to.add(d.bz);
		o.add("from", from);
		o.add("to", to);
		o.addProperty("entities", d.entities);
		JsonArray loot = new JsonArray();
		for (int i = 0; i < d.containers.size(); i++) {
			StructData.Container c = d.containers.get(i);
			if (c.entries.isEmpty()) continue;
			JsonObject l = new JsonObject();
			JsonArray pos = new JsonArray();
			pos.add(c.x - d.minX());
			pos.add(c.y - d.minY());
			pos.add(c.z - d.minZ());
			l.add("pos", pos);
			l.addProperty("table", lootRef(d.id, i));
			loot.add(l);
		}
		o.add("loot", loot);
		return d.id + "\n" + o;
	}

	public static Map<String, String> files(StructData d) {
		Map<String, String> out = new LinkedHashMap<>();
		out.put(PACK + "/pack.mcmeta", META);
		for (int i = 0; i < d.containers.size(); i++) {
			StructData.Container c = d.containers.get(i);
			if (!c.entries.isEmpty()) out.put(lootDir(d.id) + "/c" + i + ".json", lootTable(c));
		}
		if (d.gen) {
			List<String> wg = worldgenFiles(d.id);
			String ref = PACK + ":" + d.id;
			boolean fixed = d.height == StructData.HEIGHT_FIXED;
			int y = intIn(d.yOffset, -64, 319);
			JsonObject structure = new JsonObject();
			structure.addProperty("type", "minecraft:jigsaw");
			structure.add("biomes", biomeJson(d));
			structure.addProperty("step", fixed ? "underground_structures" : "surface_structures");
			structure.add("spawn_overrides", new JsonObject());
			structure.addProperty("terrain_adaptation", StructData.TERRAIN[d.terrain]);
			structure.addProperty("start_pool", ref);
			structure.addProperty("size", 1);
			JsonObject start = new JsonObject();
			start.addProperty("absolute", y);
			structure.add("start_height", start);
			if (!fixed) structure.addProperty("project_start_to_heightmap", "WORLD_SURFACE_WG");
			structure.addProperty("max_distance_from_center", 80);
			structure.addProperty("use_expansion_hack", false);
			out.put(wg.get(0), GSON.toJson(structure) + "\n");

			JsonObject set = new JsonObject();
			JsonArray structures = new JsonArray();
			JsonObject entry = new JsonObject();
			entry.addProperty("structure", ref);
			entry.addProperty("weight", 1);
			structures.add(entry);
			set.add("structures", structures);
			JsonObject placement = new JsonObject();
			placement.addProperty("type", "minecraft:random_spread");
			placement.addProperty("spacing", intIn(d.spacing, 2, 4096));
			placement.addProperty("separation", intIn(d.separation, 0, 4095));
			placement.addProperty("salt", 10000 + Math.floorMod(d.id.hashCode(), 1_000_000_000));
			set.add("placement", placement);
			out.put(wg.get(1), GSON.toJson(set) + "\n");

			JsonObject pool = new JsonObject();
			pool.addProperty("fallback", "minecraft:empty");
			JsonArray elements = new JsonArray();
			JsonObject el = new JsonObject();
			el.addProperty("weight", 1);
			JsonObject element = new JsonObject();
			element.addProperty("element_type", "minecraft:single_pool_element");
			element.addProperty("location", ref);
			element.addProperty("projection", "rigid");
			element.addProperty("processors", "minecraft:empty");
			el.add("element", element);
			elements.add(el);
			pool.add("elements", elements);
			out.put(wg.get(2), GSON.toJson(pool) + "\n");
		}
		out.put(projectFile(d.id), d.toJson());
		return out;
	}
}
