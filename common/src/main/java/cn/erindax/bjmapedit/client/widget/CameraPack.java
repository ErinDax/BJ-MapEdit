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
	private static final String META = "{\n  \"pack\": {\n    \"pack_format\": 48,\n    \"description\": \"BJ-MapEdit Cameras\"\n  }\n}\n";
	private static final String CAM = "@e[type=minecraft:item_display,tag=bjcam.cam]";
	private static final String HOME = "@e[type=minecraft:marker,tag=bjcam.home]";
	private static final String MINE = " if score @s bjcam.id = #pid bjcam if score @s bjcam.s = #sid bjcam";
	private static final String WHO = "@a[tag=bjcam.cur,limit=1]";
	private static final int WAIT = 200;
	private static final int CHUNK = 20;
	private static final int GROUP = 400;
	private static final int SMOOTH = 5;
	private static final double GRID = 360.0 / 256.0;
	private static final double EPS = 0.001;
	private static final int SETTLE = 10;
	private static final double YAW_LIMIT = 240;
	private static final int LEAD = 3;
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

	private static String pos(double v) {
		String s = n(v);
		return s.indexOf('.') < 0 ? s + ".0" : s;
	}

	private static String tp(CameraData.Frame f) {
		return pos(f.x()) + " " + pos(f.y()) + " " + pos(f.z()) + " " + n(f.yaw()) + " " + n(f.pitch());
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

	private record Plan(CameraData.Frame start, List<CameraData.Frame> sent, CameraData.Frame last, Map<Integer, CameraData.Frame> spawns, Map<Integer, CameraData.Frame> twins, Set<Integer> swaps) {}

	private static void settle(double[] v, long lo, long hi) {
		int n = v.length;
		List<int[]> runs = new ArrayList<>();
		for (int i = 0; i < n; ) {
			int j = i;
			while (j + 1 < n && Math.abs(v[j + 1] - v[i]) < 1.0E-6) j++;
			if (j > i) runs.add(new int[] {i, j});
			i = j + 1;
		}
		if (runs.isEmpty()) return;
		double[] shift = new double[runs.size()];
		double[] fix = new double[n];
		for (int r = 0; r < runs.size(); r++) {
			int[] run = runs.get(r);
			long k = Math.max(lo, Math.min(hi, Math.round(v[run[0]] / GRID)));
			shift[r] = k * GRID - v[run[0]];
			for (int t = run[0]; t <= run[1]; t++) fix[t] = shift[r];
		}
		for (int r = 0; r <= runs.size(); r++) {
			int a = r == 0 ? 0 : runs.get(r - 1)[1] + 1;
			int b = r == runs.size() ? n - 1 : runs.get(r)[0] - 1;
			if (a > b) continue;
			double left = r > 0 ? shift[r - 1] : 0;
			double right = r < runs.size() ? shift[r] : 0;
			int gap = b - a + 1;
			for (int t = a; t <= b; t++) {
				if (r > 0 && r < runs.size() && gap <= 2 * SETTLE) {
					fix[t] = left + (right - left) * (t - a + 1) / (gap + 1);
				} else {
					fix[t] = left * Math.max(0, 1 - (t - a + 1) / (SETTLE + 1.0)) + right * Math.max(0, 1 - (b - t + 1) / (SETTLE + 1.0));
				}
			}
		}
		for (int t = 0; t < n; t++) v[t] += fix[t];
	}

	private static final class Track {
		private double x;
		private double y;
		private double z;
		private double yaw;
		private double pitch;

		private Track(double x, double y, double z, double yaw, double pitch) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.yaw = yaw;
			this.pitch = pitch;
		}

		private CameraData.Frame pose() {
			return new CameraData.Frame(x, y, z, (float) wrap(yaw + EPS), (float) (pitch + EPS));
		}

		private CameraData.Frame step(CameraData.Frame f, double fyaw, double fpitch) {
			double tx = milli(x + SMOOTH * (f.x() - x));
			double ty = milli(y + SMOOTH * (f.y() - y));
			double tz = milli(z + SMOOTH * (f.z() - z));
			x += (tx - x) / SMOOTH;
			y += (ty - y) / SMOOTH;
			z += (tz - z) / SMOOTH;
			double move = Math.max(-170, Math.min(170, SMOOTH * wrap(fyaw - yaw)));
			double qyaw = Math.round((yaw + move) / GRID) * GRID;
			yaw += wrap(qyaw - yaw) / SMOOTH;
			double qpitch = Math.max(-64, Math.min(63, Math.round((pitch + SMOOTH * (fpitch - pitch)) / GRID))) * GRID;
			pitch += (qpitch - pitch) / SMOOTH;
			return new CameraData.Frame(tx, ty, tz, (float) wrap(qyaw + EPS), (float) (qpitch + EPS));
		}
	}

	private static Plan shape(List<CameraData.Frame> frames) {
		int count = frames.size();
		double[] yaw = new double[count];
		double[] pitch = new double[count];
		yaw[0] = frames.get(0).yaw();
		pitch[0] = frames.get(0).pitch();
		for (int t = 1; t < count; t++) {
			yaw[t] = yaw[t - 1] + wrap(frames.get(t).yaw() - frames.get(t - 1).yaw());
			pitch[t] = frames.get(t).pitch();
		}
		settle(yaw, Long.MIN_VALUE, Long.MAX_VALUE);
		settle(pitch, -64, 63);
		CameraData.Frame f0 = frames.get(0);
		Track cam = new Track(f0.x(), f0.y(), f0.z(), Math.floor(yaw[0] / GRID) * GRID, Math.max(-64, Math.min(63, Math.floor(pitch[0] / GRID))) * GRID);
		CameraData.Frame start = cam.pose();
		List<CameraData.Frame> out = new ArrayList<>(count);
		Map<Integer, CameraData.Frame> spawns = new LinkedHashMap<>();
		Map<Integer, CameraData.Frame> twins = new LinkedHashMap<>();
		Set<Integer> swaps = new TreeSet<>();
		Track next = null;
		int swapAt = -1;
		for (int t = 0; t < count; t++) {
			CameraData.Frame f = frames.get(t);
			if (next == null && t + LEAD < count && Math.abs(cam.yaw) > YAW_LIMIT) {
				next = new Track(milli(cam.x), milli(cam.y), milli(cam.z), Math.round(wrap(cam.yaw) / GRID) * GRID, Math.max(-64, Math.min(63, Math.round(cam.pitch / GRID))) * GRID);
				spawns.put(t, next.pose());
				swapAt = t + LEAD;
			} else if (next != null && t == swapAt) {
				cam = next;
				next = null;
				swaps.add(t);
			} else if (next != null) {
				twins.put(t, next.step(f, yaw[t], pitch[t]));
			}
			out.add(cam.step(f, yaw[t], pitch[t]));
		}
		CameraData.Frame end = frames.get(count - 1);
		return new Plan(start, out, new CameraData.Frame(end.x(), end.y(), end.z(), (float) wrap(yaw[count - 1]), (float) pitch[count - 1]), spawns, twins, swaps);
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
			"execute as " + ANY + " if score @s bjcam.id = #pid bjcam unless score @s bjcam.s = #sid bjcam run kill @s\n"
				+ "execute as " + HOME + " if score @s bjcam.id = #pid bjcam unless score @s bjcam.s = #sid bjcam run kill @s\n"
				+ "kill @e[type=minecraft:item_display,tag=bjcam.fresh]\n");
		out.put(FN + "z/cam.mcfunction",
			"tp @s ~ ~ ~ ~ ~\n"
				+ "data merge entity @s {teleport_duration:" + SMOOTH + ",view_range:0f,Tags:[\"bjcam.cam\",\"bjcam.any\"]}\n"
				+ "scoreboard players operation @s bjcam.id = #pid bjcam\n"
				+ "scoreboard players operation @s bjcam.s = #sid bjcam\n");
		out.put(FN + "z/nx.mcfunction",
			"tp @s ~ ~ ~ ~ ~\n"
				+ "data merge entity @s {teleport_duration:" + SMOOTH + ",view_range:0f,Tags:[\"bjcam.nx\",\"bjcam.any\"]}\n"
				+ "scoreboard players operation @s bjcam.id = #pid bjcam\n"
				+ "scoreboard players operation @s bjcam.s = #sid bjcam\n");
		out.put(FN + "z/swap.mcfunction",
			"execute as " + CAM + MINE + " run kill @s\n"
				+ "execute as " + ANY + MINE + " run kill @s\n"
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
		Plan plan = shape(frames);
		List<CameraData.Frame> sent = plan.sent();
		int total = frames.size();
		CameraData.Frame first = plan.start();
		String start = ParticlePack.cleanCommand(d.startCmd);
		String end = ParticlePack.cleanCommand(d.endCmd);

		StringBuilder main = new StringBuilder();
		main.append("execute unless entity @s[type=minecraft:player] run return fail\n");
		main.append("execute unless score @s bjcam.id matches 1.. run function bjcam:z/assign\n");
		main.append("scoreboard players operation #pid bjcam = @s bjcam.id\n");
		main.append("scoreboard players operation #sid bjcam = @s bjcam.s\n");
		main.append("execute if entity @s[tag=bjcam.on] run function bjcam:z/swap\n");
		main.append("execute unless entity @s[tag=bjcam.on] run function bjcam:z/begin\n");
		main.append("execute positioned ").append(pos(first.x())).append(' ').append(pos(first.y())).append(' ').append(pos(first.z()))
			.append(" rotated ").append(n(first.yaw())).append(' ').append(n(first.pitch())).append(" summon minecraft:item_display run function bjcam:z/cam\n");
		main.append("tag @s add bjcam.p.").append(id).append('\n');
		main.append("scoreboard players set @s bjcam.t ").append(-WAIT).append('\n');
		if (start != null && !start.isEmpty()) main.append("execute at @s run ").append(start).append('\n');
		main.append("tp @s ").append(pos(first.x())).append(' ').append(pos(first.y() - 1.62)).append(' ').append(pos(first.z()))
			.append(' ').append(n(first.yaw())).append(' ').append(n(first.pitch())).append('\n');
		out.put(mainFile(id), main.toString());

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
				+ (plan.swaps().isEmpty() ? "" : "execute as @e[type=minecraft:item_display,tag=bjcam.old]" + MINE + " run kill @s\n")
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
					CameraData.Frame s = plan.spawns().get(t);
					if (s != null) {
						chunk.append(at).append("positioned ").append(pos(s.x())).append(' ').append(pos(s.y())).append(' ').append(pos(s.z()))
							.append(" rotated ").append(n(s.yaw())).append(' ').append(n(s.pitch())).append(" summon minecraft:item_display run function bjcam:z/nx\n");
					}
					CameraData.Frame w = plan.twins().get(t);
					if (w != null) {
						chunk.append(at).append("as @e[type=minecraft:item_display,tag=bjcam.nx]").append(MINE).append(" run tp @s ").append(tp(w)).append('\n');
					}
					if (plan.swaps().contains(t)) {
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
				fin.append("execute as ").append(CAM).append(MINE).append(" run tp @s ").append(tp(plan.last())).append('\n');
			}
			fin.append("function bjcam:z/release\n");
			fin.append(endLine);
		}
		out.put(dir + "z/end.mcfunction", fin.toString());
		out.put(dir + "stop.mcfunction", "execute as @a[tag=bjcam.p." + id + "] run function bjcam:z/release\n");
		return out;
	}
}
