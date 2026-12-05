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
	private static final String FN = DATA + PACK + "/function/";
	private static final String META = "{\n  \"pack\": {\n    \"min_format\": [94, 1],\n    \"max_format\": [94, 1],\n    \"description\": \"BJ-MapEdit Cameras\"\n  }\n}\n";
	private static final String CAM = "@e[type=minecraft:item_display,tag=bjcam.cam]";
	private static final String HOME = "@e[type=minecraft:marker,tag=bjcam.home]";
	private static final String MINE = " if score @s bjcam.id = #pid bjcam";
	private static final int CHUNK = 20;
	private static final int GROUP = 400;
	private static final int SMOOTH = 5;
	private static final double GRID = 360.0 / 256.0;
	private static final double YAW_LIMIT = 270;
	private static final String ANY = "@e[type=minecraft:item_display,tag=bjcam.any]";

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

	private static String tp(CameraData.Frame f) {
		return n(f.x()) + " " + n(f.y()) + " " + n(f.z()) + " " + n(f.yaw()) + " " + n(f.pitch());
	}

	private static double wrap(double deg) {
		double d = deg % 360;
		if (d >= 180) d -= 360;
		if (d < -180) d += 360;
		return d;
	}

	private static double milli(double v) {
		return Math.round(v * 1000) / 1000.0;
	}

	private static List<CameraData.Frame> shape(List<CameraData.Frame> frames, Map<Integer, CameraData.Frame> spawns) {
		List<CameraData.Frame> out = new ArrayList<>(frames.size());
		CameraData.Frame f0 = frames.get(0);
		double cx = f0.x();
		double cy = f0.y();
		double cz = f0.z();
		double cyaw = Math.floor(f0.yaw() / GRID) * GRID;
		double cpitch = Math.floor(f0.pitch() / GRID) * GRID;
		for (int t = 0; t < frames.size(); t++) {
			CameraData.Frame f = frames.get(t);
			if (t >= 2 && Math.abs(cyaw) > YAW_LIMIT) {
				cx = milli(cx);
				cy = milli(cy);
				cz = milli(cz);
				cyaw = Math.round(wrap(cyaw) / GRID) * GRID;
				cpitch = Math.max(-64, Math.min(63, Math.round(cpitch / GRID))) * GRID;
				spawns.put(t, new CameraData.Frame(cx, cy, cz, (float) wrap(cyaw + GRID / 2), (float) (cpitch + GRID / 2)));
			}
			double tx = milli(cx + SMOOTH * (f.x() - cx));
			double ty = milli(cy + SMOOTH * (f.y() - cy));
			double tz = milli(cz + SMOOTH * (f.z() - cz));
			cx += (tx - cx) / SMOOTH;
			cy += (ty - cy) / SMOOTH;
			cz += (tz - cz) / SMOOTH;
			double step = Math.max(-170, Math.min(170, SMOOTH * wrap(f.yaw() - cyaw)));
			double qyaw = Math.round((cyaw + step) / GRID) * GRID;
			cyaw += wrap(qyaw - cyaw) / SMOOTH;
			long kp = Math.round((cpitch + SMOOTH * (f.pitch() - cpitch)) / GRID);
			kp = Math.max(-64, Math.min(63, kp));
			double qpitch = kp * GRID;
			cpitch += (qpitch - cpitch) / SMOOTH;
			out.add(new CameraData.Frame(tx, ty, tz, (float) wrap(qyaw + GRID / 2), (float) (qpitch + GRID / 2)));
		}
		return out;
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
		out.put(DATA + "minecraft/tags/function/load.json", "{\"values\":[\"bjcam:z/load\"]}\n");
		out.put(DATA + "minecraft/tags/function/tick.json", "{\"values\":[\"bjcam:z/tick\"]}\n");
		out.put(DATA + PACK + "/tags/function/run.json", "{\"values\":[" + runs + "]}\n");
		out.put(DATA + PACK + "/tags/function/untag.json", "{\"values\":[" + untags + "]}\n");
		out.put(FN + "z/load.mcfunction",
			"scoreboard objectives add bjcam dummy\n"
				+ "scoreboard objectives add bjcam.id dummy\n"
				+ "scoreboard objectives add bjcam.t dummy\n"
				+ "scoreboard objectives add bjcam.gm dummy\n");
		out.put(FN + "z/tick.mcfunction", "execute as @a[tag=bjcam.on] run function #bjcam:run\n");
		out.put(FN + "z/assign.mcfunction",
			"scoreboard players add #next bjcam.id 1\n"
				+ "scoreboard players operation @s bjcam.id = #next bjcam.id\n");
		out.put(FN + "z/begin.mcfunction",
			"execute store result score @s bjcam.gm run data get entity @s playerGameType\n"
				+ "execute at @s summon minecraft:marker run function bjcam:z/home\n"
				+ "tag @s add bjcam.on\n"
				+ "gamemode spectator @s\n");
		out.put(FN + "z/home.mcfunction",
			"tp @s ~ ~ ~ ~ ~\n"
				+ "tag @s add bjcam.home\n"
				+ "scoreboard players operation @s bjcam.id = #pid bjcam\n");
		out.put(FN + "z/cam.mcfunction",
			"tag @s remove bjcam.fresh\n"
				+ "scoreboard players operation @s bjcam.id = #pid bjcam\n");
		out.put(FN + "z/swap.mcfunction",
			"execute as " + CAM + MINE + " run kill @s\n"
				+ "execute as " + ANY + MINE + " run kill @s\n"
				+ "function #bjcam:untag\n");
		out.put(FN + "z/release.mcfunction",
			"scoreboard players operation #pid bjcam = @s bjcam.id\n"
				+ "tag @s add bjcam.cur\n"
				+ "spectate\n"
				+ "execute if score @s bjcam.gm matches 0 run gamemode survival @s\n"
				+ "execute if score @s bjcam.gm matches 1 run gamemode creative @s\n"
				+ "execute if score @s bjcam.gm matches 2 run gamemode adventure @s\n"
				+ "execute if score @s bjcam.gm matches 3 run gamemode spectator @s\n"
				+ "execute unless entity @s[tag=bjcam.stay] as " + HOME + MINE + " run tp @a[tag=bjcam.cur,limit=1] @s\n"
				+ "execute if entity @s[tag=bjcam.stay] as " + CAM + MINE + " at @s positioned ~ ~-1.62 ~ run tp @a[tag=bjcam.cur,limit=1] ~ ~ ~ ~ ~\n"
				+ "execute as " + HOME + MINE + " run kill @s\n"
				+ "execute as " + CAM + MINE + " run kill @s\n"
				+ "execute as " + ANY + MINE + " run kill @s\n"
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
		Map<Integer, CameraData.Frame> spawns = new LinkedHashMap<>();
		List<CameraData.Frame> sent = shape(frames, spawns);
		int total = frames.size();
		CameraData.Frame first = frames.get(0);
		String start = ParticlePack.cleanCommand(d.startCmd);
		String end = ParticlePack.cleanCommand(d.endCmd);

		StringBuilder main = new StringBuilder();
		main.append("execute unless entity @s[type=minecraft:player] run return fail\n");
		main.append("execute unless score @s bjcam.id matches 1.. run function bjcam:z/assign\n");
		main.append("scoreboard players operation #pid bjcam = @s bjcam.id\n");
		main.append("execute if entity @s[tag=bjcam.on] run function bjcam:z/swap\n");
		main.append("execute unless entity @s[tag=bjcam.on] run function bjcam:z/begin\n");
		main.append("summon minecraft:item_display ").append(n(first.x())).append(' ').append(n(first.y())).append(' ').append(n(first.z()))
			.append(" {Rotation:[").append(n(first.yaw())).append("f,").append(n(first.pitch())).append("f],teleport_duration:").append(SMOOTH)
			.append(",view_range:0f,Tags:[\"bjcam.cam\",\"bjcam.any\",\"bjcam.fresh\"]}\n");
		main.append("execute as @e[type=minecraft:item_display,tag=bjcam.fresh] run function bjcam:z/cam\n");
		main.append("tag @s add bjcam.p.").append(id).append('\n');
		main.append("scoreboard players set @s bjcam.t 0\n");
		if (start != null && !start.isEmpty()) main.append("execute at @s run ").append(start).append('\n');
		out.put(mainFile(id), main.toString());

		out.put(dir + "z/untag.mcfunction", "tag @s remove bjcam.p." + id + "\n");
		out.put(dir + "z/run_chk.mcfunction", "execute if entity @s[tag=bjcam.p." + id + "] run function " + fn + "run\n");
		out.put(dir + "z/run.mcfunction",
			"scoreboard players operation #pid bjcam = @s bjcam.id\n"
				+ "scoreboard players operation #t bjcam = @s bjcam.t\n"
				+ "tag @s add bjcam.cur\n"
				+ "execute as " + CAM + MINE + " run function " + fn + "frame\n"
				+ (spawns.isEmpty() ? "" : "execute as @e[type=minecraft:item_display,tag=bjcam.old]" + MINE + " run kill @s\n")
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
					String at = "execute if score #t bjcam matches " + t + " ";
					CameraData.Frame s = spawns.get(t + 1);
					if (s != null) {
						chunk.append(at).append("run summon minecraft:item_display ").append(n(s.x())).append(' ').append(n(s.y())).append(' ').append(n(s.z()))
							.append(" {Rotation:[").append(n(s.yaw())).append("f,").append(n(s.pitch())).append("f],teleport_duration:").append(SMOOTH)
							.append(",view_range:0f,Tags:[\"bjcam.nx\",\"bjcam.any\"]}\n");
						chunk.append(at).append("as @e[type=minecraft:item_display,tag=bjcam.nx] unless score @s bjcam.id matches 1.. run scoreboard players operation @s bjcam.id = #pid bjcam\n");
					}
					if (spawns.containsKey(t)) {
						out.put(dir + "z/sw" + t + ".mcfunction",
							"tag @s remove bjcam.cam\n"
								+ "tag @s add bjcam.old\n"
								+ "execute as @e[type=minecraft:item_display,tag=bjcam.nx]" + MINE + " run function " + fn + "sw" + t + "b\n");
						out.put(dir + "z/sw" + t + "b.mcfunction",
							"tag @s remove bjcam.nx\n"
								+ "tag @s add bjcam.cam\n"
								+ "tp @s " + tp(sent.get(t)) + "\n"
								+ "spectate @s @a[tag=bjcam.cur,limit=1]\n");
						chunk.append(at).append("run function ").append(fn).append("sw").append(t).append('\n');
					} else {
						chunk.append(at).append("run tp @s ").append(tp(sent.get(t))).append('\n');
					}
				}
				String name = "c" + (c / CHUNK);
				out.put(dir + "z/" + name + ".mcfunction", chunk.toString());
				group.append("execute if score #t bjcam matches ").append(c).append("..").append(c1).append(" run function ").append(fn).append(name).append('\n');
			}
			out.put(dir + "z/g" + g + ".mcfunction", group.toString());
			frame.append("execute if score #t bjcam matches ").append(g0).append("..").append(g1).append(" run function ").append(fn).append('g').append(g).append('\n');
		}
		frame.append("execute if score #t bjcam matches 1.. if entity @s[tag=bjcam.cam] run spectate @s @a[tag=bjcam.cur,limit=1]\n");
		out.put(dir + "z/frame.mcfunction", frame.toString());

		StringBuilder fin = new StringBuilder();
		fin.append("tag @s remove bjcam.p.").append(id).append('\n');
		String endLine = end != null && !end.isEmpty() ? "execute at @s run " + end + "\n" : "";
		if (!d.next.isEmpty()) {
			fin.append(endLine);
			fin.append("function bjcam:").append(d.next).append('\n');
			fin.append("execute unless entity @s[tag=bjcam.on] run return 0\n");
			fin.append("execute if score @s bjcam.t matches ").append(total).append(".. run function bjcam:z/release\n");
		} else {
			if (d.end == CameraData.END_STAY) {
				fin.append("tag @s add bjcam.stay\n");
				fin.append("execute as ").append(CAM).append(MINE).append(" run tp @s ").append(tp(frames.get(total - 1))).append('\n');
			}
			fin.append("function bjcam:z/release\n");
			fin.append(endLine);
		}
		out.put(dir + "z/end.mcfunction", fin.toString());
		out.put(dir + "stop.mcfunction", "execute as @a[tag=bjcam.p." + id + "] run function bjcam:z/release\n");
		return out;
	}
}
