package cn.erindax.bjmapedit.client.widget;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class CameraPack {
	public static final String PACK = "bjcam";
	public static final String PROJECT_DIR = PACK + "/data/" + PACK + "/bjmapedit";
	private static final String DATA = PACK + "/data/";
	private static final String FN = DATA + PACK + "/functions/";
	private static final String META = "{\n  \"pack\": {\n    \"pack_format\": 15,\n    \"description\": \"BJ-MapEdit Cameras\"\n  }\n}\n";
	private static final String CAM = "@e[type=minecraft:armor_stand,tag=bjcam.cam]";
	private static final String HOME = "@e[type=minecraft:marker,tag=bjcam.home]";
	private static final String MINE = " if score @s bjcam.id = #pid bjcam if score @s bjcam.s = #sid bjcam";
	private static final String WHO = "@a[tag=bjcam.cur,limit=1]";
	private static final int WAIT = 200;
	private static final int CHUNK = 20;
	private static final int GROUP = 400;

	private CameraPack() {}

	public static String projectFile(String id) {
		return PROJECT_DIR + "/" + id + ".json";
	}

	public static String effectDir(String id) {
		return FN + id;
	}

	public static String mainFile(String id) {
		return FN + id + ".mcfunction";
	}

	public static String callCommand(String id) {
		return "function " + PACK + ":" + id;
	}

	public static String stopCommand(String id) {
		return "function " + PACK + ":" + id + "/stop";
	}

	public static List<String> ids(String tree) {
		Set<String> ids = new TreeSet<>();
		if (tree == null) return new ArrayList<>();
		String prefix = "F\t" + PROJECT_DIR + "/";
		for (String line : tree.split("\n")) {
			if (!line.startsWith(prefix) || !line.endsWith(".json")) continue;
			String id = line.substring(prefix.length(), line.length() - 5);
			if (CameraData.validId(id)) ids.add(id);
		}
		return new ArrayList<>(ids);
	}

	public static String problem(CameraData d) {
		if (!CameraData.validId(d.id)) return "prop_bad_id";
		if (d.keys.isEmpty()) return "cam_no_keys";
		if (d.totalTicks() > CameraData.MAX_TICKS) return "cam_too_long";
		for (CameraData.Key k : d.keys) {
			if (Math.abs(k.x) > 3.0E7 || Math.abs(k.z) > 3.0E7 || Math.abs(k.y) > 4096 || Math.abs(k.pitch) > 90) return "cam_bad_key";
		}
		if (ParticlePack.cleanCommand(d.startCmd) == null) return "part_bad_start";
		if (ParticlePack.cleanCommand(d.endCmd) == null) return "part_bad_end";
		if (!d.next.isEmpty() && (!CameraData.validId(d.next) || d.next.equals(d.id))) return "cam_bad_next";
		return null;
	}

	private static String n(double v) {
		if (Math.abs(v) < 0.0005) return "0";
		String s = new BigDecimal(String.format(Locale.ROOT, "%.3f", v)).stripTrailingZeros().toPlainString();
		return "-0".equals(s) ? "0" : s;
	}

	private static String pos(double v) {
		String s = n(v);
		return s.indexOf('.') < 0 ? s + ".0" : s;
	}

	private static String tp(CameraData.Frame f) {
		return pos(f.x()) + " " + pos(f.y()) + " " + pos(f.z()) + " " + n(f.yaw()) + " " + n(f.pitch());
	}

	public static Map<String, String> globalFiles(Collection<String> ids) {
		Map<String, String> out = new LinkedHashMap<>();
		StringBuilder runs = new StringBuilder();
		StringBuilder untags = new StringBuilder();
		for (String id : new TreeSet<>(ids)) {
			if (runs.length() > 0) {
				runs.append(',');
				untags.append(',');
			}
			runs.append("{\"id\":\"bjcam:").append(id).append("/z/run_chk\",\"required\":false}");
			untags.append("{\"id\":\"bjcam:").append(id).append("/z/untag\",\"required\":false}");
		}
		out.put(PACK + "/pack.mcmeta", META);
		out.put(DATA + "minecraft/tags/functions/load.json", "{\"values\":[\"bjcam:z/load\"]}\n");
		out.put(DATA + "minecraft/tags/functions/tick.json", "{\"values\":[\"bjcam:z/tick\"]}\n");
		out.put(DATA + PACK + "/tags/functions/run.json", "{\"values\":[" + runs + "]}\n");
		out.put(DATA + PACK + "/tags/functions/untag.json", "{\"values\":[" + untags + "]}\n");
		out.put(FN + "z/load.mcfunction",
			"scoreboard objectives add bjcam dummy\n"
				+ "scoreboard objectives add bjcam.id dummy\n"
				+ "scoreboard objectives add bjcam.t dummy\n"
				+ "scoreboard objectives add bjcam.gm dummy\n"
				+ "scoreboard objectives add bjcam.s dummy\n"
				+ "scoreboard objectives add bjcam.hx dummy\n"
				+ "scoreboard objectives add bjcam.hy dummy\n"
				+ "scoreboard objectives add bjcam.hz dummy\n"
				+ "scoreboard objectives add bjcam.hr dummy\n"
				+ "scoreboard objectives add bjcam.hp dummy\n");
		out.put(FN + "z/tick.mcfunction", "execute as @a[tag=bjcam.on] run function #bjcam:run\n");
		out.put(FN + "z/assign.mcfunction",
			"scoreboard players add #next bjcam.id 1\n"
				+ "scoreboard players operation @s bjcam.id = #next bjcam.id\n");
		out.put(FN + "z/begin.mcfunction",
			"execute store result score @s bjcam.gm run data get entity @s playerGameType\n"
				+ "execute store result score @s bjcam.hx run data get entity @s Pos[0] 100\n"
				+ "execute store result score @s bjcam.hy run data get entity @s Pos[1] 100\n"
				+ "execute store result score @s bjcam.hz run data get entity @s Pos[2] 100\n"
				+ "execute store result score @s bjcam.hr run data get entity @s Rotation[0] 100\n"
				+ "execute store result score @s bjcam.hp run data get entity @s Rotation[1] 100\n"
				+ "scoreboard players add @s bjcam.hy 1\n"
				+ "scoreboard players add #seq bjcam 1\n"
				+ "scoreboard players operation @s bjcam.s = #seq bjcam\n"
				+ "scoreboard players operation #sid bjcam = @s bjcam.s\n"
				+ "execute at @s summon minecraft:marker run function bjcam:z/home\n"
				+ "tag @s add bjcam.on\n"
				+ "gamemode spectator @s\n");
		out.put(FN + "z/home.mcfunction",
			"tp @s ~ ~ ~ ~ ~\n"
				+ "tag @s add bjcam.home\n"
				+ "scoreboard players operation @s bjcam.id = #pid bjcam\n"
				+ "scoreboard players operation @s bjcam.s = #sid bjcam\n");
		out.put(FN + "z/back.mcfunction",
			"execute store result entity @s Pos[0] double 0.01 run scoreboard players get " + WHO + " bjcam.hx\n"
				+ "execute store result entity @s Pos[1] double 0.01 run scoreboard players get " + WHO + " bjcam.hy\n"
				+ "execute store result entity @s Pos[2] double 0.01 run scoreboard players get " + WHO + " bjcam.hz\n"
				+ "execute store result entity @s Rotation[0] float 0.01 run scoreboard players get " + WHO + " bjcam.hr\n"
				+ "execute store result entity @s Rotation[1] float 0.01 run scoreboard players get " + WHO + " bjcam.hp\n"
				+ "execute at @s rotated as @s run tp " + WHO + " ~ ~ ~ ~ ~\n"
				+ "kill @s\n");
		out.put(FN + "z/sweep.mcfunction",
			"execute as " + CAM + " if score @s bjcam.id = #pid bjcam unless score @s bjcam.s = #sid bjcam run kill @s\n"
				+ "execute as " + HOME + " if score @s bjcam.id = #pid bjcam unless score @s bjcam.s = #sid bjcam run kill @s\n");
		out.put(FN + "z/cam.mcfunction",
			"tp @s ~ ~ ~ ~ ~\n"
				+ "tag @s add bjcam.cam\n"
				+ "data merge entity @s {Invisible:1b,Marker:1b,NoGravity:1b,Invulnerable:1b,Silent:1b}\n"
				+ "scoreboard players operation @s bjcam.id = #pid bjcam\n"
				+ "scoreboard players operation @s bjcam.s = #sid bjcam\n");
		out.put(FN + "z/swap.mcfunction",
			"execute as " + CAM + MINE + " run kill @s\n"
				+ "function #bjcam:untag\n");
		out.put(FN + "z/release.mcfunction",
			"scoreboard players operation #pid bjcam = @s bjcam.id\n"
				+ "scoreboard players operation #sid bjcam = @s bjcam.s\n"
				+ "tag @s add bjcam.cur\n"
				+ "spectate\n"
				+ "execute if score @s bjcam.gm matches 0 run gamemode survival @s\n"
				+ "execute if score @s bjcam.gm matches 1 run gamemode creative @s\n"
				+ "execute if score @s bjcam.gm matches 2 run gamemode adventure @s\n"
				+ "execute if score @s bjcam.gm matches 3 run gamemode spectator @s\n"
				+ "scoreboard players set #home bjcam 0\n"
				+ "execute unless entity @s[tag=bjcam.stay] as " + HOME + MINE + " run scoreboard players set #home bjcam 1\n"
				+ "execute if score #home bjcam matches 1 as " + HOME + MINE + " run tp " + WHO + " @s\n"
				+ "execute unless entity @s[tag=bjcam.stay] if score #home bjcam matches 0 at @s summon minecraft:marker run function bjcam:z/back\n"
				+ "execute if entity @s[tag=bjcam.stay] as " + CAM + MINE + " at @s positioned ~ ~-1.62 ~ run tp @a[tag=bjcam.cur,limit=1] ~ ~ ~ ~ ~\n"
				+ "execute as " + HOME + MINE + " run kill @s\n"
				+ "execute as " + CAM + MINE + " run kill @s\n"
				+ "function #bjcam:untag\n"
				+ "tag @s remove bjcam.cur\n"
				+ "tag @s remove bjcam.stay\n"
				+ "tag @s remove bjcam.on\n");
		out.put(FN + "stop_all.mcfunction", "execute as @a[tag=bjcam.on] run function bjcam:z/release\n");
		return out;
	}

	public static Map<String, String> effectFiles(CameraData d) {
		Map<String, String> out = new LinkedHashMap<>();
		String id = d.id;
		String dir = FN + id + "/";
		String fn = PACK + ":" + id + "/z/";
		List<CameraData.Frame> frames = d.bake();
		int total = frames.size();
		CameraData.Frame first = frames.get(0);
		String start = ParticlePack.cleanCommand(d.startCmd);
		String end = ParticlePack.cleanCommand(d.endCmd);

		StringBuilder main = new StringBuilder();
		main.append("execute unless score @s bjcam.id matches 1.. run function bjcam:z/assign\n");
		main.append("scoreboard players operation #pid bjcam = @s bjcam.id\n");
		main.append("scoreboard players operation #sid bjcam = @s bjcam.s\n");
		main.append("execute if entity @s[tag=bjcam.on] run function bjcam:z/swap\n");
		main.append("execute unless entity @s[tag=bjcam.on] run function bjcam:z/begin\n");
		main.append("execute positioned ").append(pos(first.x())).append(' ').append(pos(first.y())).append(' ').append(pos(first.z()))
			.append(" rotated ").append(n(first.yaw())).append(' ').append(n(first.pitch())).append(" summon minecraft:armor_stand run function bjcam:z/cam\n");
		main.append("tag @s add bjcam.p.").append(id).append('\n');
		main.append("scoreboard players set @s bjcam.t ").append(-WAIT).append('\n');
		if (start != null && !start.isEmpty()) main.append("execute at @s run ").append(start).append('\n');
		main.append("tp @s ").append(pos(first.x())).append(' ').append(pos(first.y() - 1.62)).append(' ').append(pos(first.z()))
			.append(' ').append(n(first.yaw())).append(' ').append(n(first.pitch())).append('\n');
		out.put(dir + "z/go.mcfunction", main.toString());
		out.put(mainFile(id), "execute if entity @s[type=minecraft:player] run function " + fn + "go\n");

		String loaded = (long) Math.floor(first.x()) + " 0 " + (long) Math.floor(first.z());
		out.put(dir + "z/untag.mcfunction", "tag @s remove bjcam.p." + id + "\n");
		out.put(dir + "z/run_chk.mcfunction", "execute if entity @s[tag=bjcam.p." + id + "] run function " + fn + "run\n");
		out.put(dir + "z/run.mcfunction",
			"scoreboard players operation #pid bjcam = @s bjcam.id\n"
				+ "scoreboard players operation #sid bjcam = @s bjcam.s\n"
				+ "function bjcam:z/sweep\n"
				+ "execute if score @s bjcam.t matches ..-1 if loaded " + loaded + " run scoreboard players set @s bjcam.t 0\n"
				+ "execute if score @s bjcam.t matches ..-1 run scoreboard players add @s bjcam.t 1\n"
				+ "execute if score @s bjcam.t matches 0.. run function " + fn + "play\n");
		out.put(dir + "z/play.mcfunction",
			"scoreboard players operation #t bjcam = @s bjcam.t\n"
				+ "tag @s add bjcam.cur\n"
				+ "execute as " + CAM + MINE + " run function " + fn + "frame\n"
				+ "tag @s remove bjcam.cur\n"
				+ "scoreboard players add @s bjcam.t 1\n"
				+ "execute if score @s bjcam.t matches " + total + ".. run function " + fn + "end\n");

		StringBuilder frame = new StringBuilder();
		for (int g = 0; g * GROUP < total; g++) {
			int g0 = g * GROUP;
			int g1 = Math.min(total, g0 + GROUP) - 1;
			StringBuilder group = new StringBuilder();
			for (int c = g0; c <= g1; c += CHUNK) {
				int c1 = Math.min(g1, c + CHUNK - 1);
				StringBuilder chunk = new StringBuilder();
				for (int t = c; t <= c1; t++) {
					chunk.append("execute if score #t bjcam matches ").append(t).append(" run tp @s ").append(tp(frames.get(t))).append('\n');
				}
				String name = "c" + (c / CHUNK);
				out.put(dir + "z/" + name + ".mcfunction", chunk.toString());
				group.append("execute if score #t bjcam matches ").append(c).append("..").append(c1).append(" run function ").append(fn).append(name).append('\n');
			}
			out.put(dir + "z/g" + g + ".mcfunction", group.toString());
			frame.append("execute if score #t bjcam matches ").append(g0).append("..").append(g1).append(" run function ").append(fn).append('g').append(g).append('\n');
		}
		frame.append("execute if score #t bjcam matches 1.. run spectate @s @a[tag=bjcam.cur,limit=1]\n");
		out.put(dir + "z/frame.mcfunction", frame.toString());

		StringBuilder fin = new StringBuilder();
		fin.append("tag @s remove bjcam.p.").append(id).append('\n');
		String endLine = end != null && !end.isEmpty() ? "execute at @s run " + end + "\n" : "";
		if (!d.next.isEmpty()) {
			fin.append(endLine);
			fin.append("function bjcam:").append(d.next).append('\n');
			fin.append("execute if entity @s[tag=bjcam.on] if score @s bjcam.t matches ").append(total).append(".. run function bjcam:z/release\n");
		} else {
			if (d.end == CameraData.END_STAY) fin.append("tag @s add bjcam.stay\n");
			fin.append("function bjcam:z/release\n");
			fin.append(endLine);
		}
		out.put(dir + "z/end.mcfunction", fin.toString());
		out.put(dir + "stop.mcfunction", "execute as @a[tag=bjcam.p." + id + "] run function bjcam:z/release\n");
		return out;
	}
}
