package cn.erindax.bjmapedit.client.widget;

import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ParticleArgument;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class ParticlePack {
	public static final String PACK = "bjpt";
	public static final String PROJECT_DIR = PACK + "/data/" + PACK + "/bjmapedit";
	public static final int KIND_BAD = -1;
	public static final int KIND_NONE = 0;
	public static final int KIND_DUST = 1;
	public static final int KIND_TRANSITION = 2;
	public static final int KIND_COLOR = 3;
	public static final int KIND_BLOCK = 4;
	public static final int KIND_ITEM = 5;
	public static final int KIND_OTHER = 6;
	private static final String DATA = PACK + "/data/";
	private static final String FN = DATA + PACK + "/functions/";
	private static final String META = "{\n  \"pack\": {\n    \"pack_format\": 15,\n    \"description\": \"BJ-MapEdit Particles\"\n  }\n}\n";
	private static final String OWNER = "as @e[scores={bjpt.id=1..}] if score @s bjpt.id = #oid bjpt ";
	private static final int CHUNK_FRAMES = 8;
	private static final int CHUNK_LINES = 2500;
	private static final int MAX_CMDS = 64;

	public record Issue(String key, int layer) {}

	private ParticlePack() {}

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
			if (ParticleData.validId(id)) ids.add(id);
		}
		return new ArrayList<>(ids);
	}

	public static int kind(String particle) {
		ResourceLocation id = ResourceLocation.tryParse(particle == null ? "" : particle.trim());
		if (id == null || !BuiltInRegistries.PARTICLE_TYPE.containsKey(id)) return KIND_BAD;
		ParticleType<?> type = BuiltInRegistries.PARTICLE_TYPE.get(id);
		if (type instanceof SimpleParticleType) return KIND_NONE;
		if (type == ParticleTypes.DUST) return KIND_DUST;
		if (type == ParticleTypes.DUST_COLOR_TRANSITION) return KIND_TRANSITION;
		if (type == ParticleTypes.BLOCK || type == ParticleTypes.FALLING_DUST || type == ParticleTypes.BLOCK_MARKER) return KIND_BLOCK;
		if (type == ParticleTypes.ITEM) return KIND_ITEM;
		return KIND_OTHER;
	}

	private static HolderLookup<ParticleType<?>> registries() {
		return BuiltInRegistries.PARTICLE_TYPE.asLookup();
	}

	private static String fl(double v) {
		String s = new BigDecimal(String.format(Locale.ROOT, "%.3f", v)).stripTrailingZeros().toPlainString();
		return "-0".equals(s) ? "0" : s;
	}

	private static String vec(int rgb) {
		return fl(((rgb >> 16) & 0xFF) / 255.0) + " " + fl(((rgb >> 8) & 0xFF) / 255.0) + " " + fl((rgb & 0xFF) / 255.0);
	}

	private static String blockArg(String raw) {
		String s = raw == null ? "" : raw.trim();
		if (s.isEmpty()) return null;
		try {
			BlockState state = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), s, false).blockState();
			return BlockStateParser.serialize(state);
		} catch (CommandSyntaxException e) {
			return null;
		}
	}

	private static String options(ParticleData.Layer l, int kind) {
		switch (kind) {
			case KIND_DUST -> {
				Integer rgb = DisplayPack.parseRgb(l.color);
				Double size = ParticleShapes.num(l.size, 0.01, 4);
				if (rgb == null || size == null) return null;
				return " " + vec(rgb) + " " + fl(size);
			}
			case KIND_TRANSITION -> {
				Integer from = DisplayPack.parseRgb(l.color);
				Integer to = DisplayPack.parseRgb(l.color2);
				Double size = ParticleShapes.num(l.size, 0.01, 4);
				if (from == null || to == null || size == null) return null;
				return " " + vec(from) + " " + fl(size) + " " + vec(to);
			}
			case KIND_BLOCK -> {
				String state = blockArg(l.block);
				return state == null ? null : " " + state;
			}
			case KIND_ITEM -> {
				String item = DisplayPack.validItem(l.item);
				return item == null ? null : " " + item;
			}
			case KIND_OTHER -> {
				String opts = l.opts == null ? "" : l.opts.trim();
				return opts.isEmpty() ? "" : " " + opts;
			}
			default -> {
				return "";
			}
		}
	}

	public static String particleArg(ParticleData.Layer l) {
		int kind = kind(l.particle);
		if (kind == KIND_BAD) return null;
		String opts = options(l, kind);
		if (opts == null) return null;
		String arg = new ResourceLocation(l.particle.trim()) + opts;
		HolderLookup<ParticleType<?>> regs = registries();
		if (regs == null) return arg;
		try {
			StringReader reader = new StringReader(arg);
			ParticleArgument.readParticle(reader, regs);
			return reader.canRead() ? null : arg;
		} catch (Exception e) {
			return null;
		}
	}

	public static ParticleOptions parsed(ParticleData.Layer l) {
		String arg = particleArg(l);
		HolderLookup<ParticleType<?>> regs = registries();
		if (arg == null || regs == null) return null;
		try {
			return ParticleArgument.readParticle(new StringReader(arg), regs);
		} catch (Exception e) {
			return null;
		}
	}

	public static String cleanCommand(String raw) {
		String s = raw == null ? "" : raw.trim();
		if (s.startsWith("/")) s = s.substring(1).trim();
		if (s.isEmpty()) return "";
		if (s.startsWith("#") || s.startsWith("$") || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) return null;
		ClientPacketListener conn = Minecraft.getInstance().getConnection();
		if (conn != null && conn.getCommands().getRoot().getChild("function") != null) {
			ParseResults<SharedSuggestionProvider> res = conn.getCommands().parse(s, conn.getSuggestionsProvider());
			if (!res.getExceptions().isEmpty() || res.getReader().canRead()) return null;
		}
		return s;
	}

	public static int totalTicks(ParticleData d) {
		int total = 1;
		for (ParticleData.Layer l : d.layers) {
			int delay = ParticleShapes.delay(l);
			int dur = ParticleShapes.duration(l);
			if (delay < 0 || dur < 1) continue;
			total = Math.max(total, delay + dur);
		}
		return total;
	}

	public static boolean timed(ParticleData d) {
		return d.loop || totalTicks(d) > 1;
	}

	private static boolean bad(String raw, double min, double max) {
		return ParticleShapes.num(raw, min, max) == null;
	}

	public static Issue problem(ParticleData d) {
		if (!ParticleData.validId(d.id)) return new Issue("prop_bad_id", -1);
		if (d.layers.isEmpty()) return new Issue("part_no_layers", -1);
		if (d.anchor == ParticleData.AT_FIXED && (bad(d.fx, -3.0E7, 3.0E7) || bad(d.fy, -2048, 2048) || bad(d.fz, -3.0E7, 3.0E7))) {
			return new Issue("part_bad_fixed", -1);
		}
		if (cleanCommand(d.startCmd) == null) return new Issue("part_bad_start", -1);
		if (cleanCommand(d.endCmd) == null) return new Issue("part_bad_end", -1);
		for (int k = 0; k < d.layers.size(); k++) {
			String key = layerProblem(d.layers.get(k));
			if (key != null) return new Issue(key, k);
		}
		return null;
	}

	private static String layerProblem(ParticleData.Layer l) {
		if (ParticleData.usesParticle(l.shape)) {
			int kind = kind(l.particle);
			if (kind == KIND_BAD) return "part_bad_particle";
			if ((kind == KIND_DUST || kind == KIND_TRANSITION || kind == KIND_COLOR) && DisplayPack.parseRgb(l.color) == null) return "part_bad_color";
			if (kind == KIND_TRANSITION && DisplayPack.parseRgb(l.color2) == null) return "part_bad_color";
			if ((kind == KIND_DUST || kind == KIND_TRANSITION) && bad(l.size, 0.01, 4)) return "part_bad_size";
			if (kind == KIND_BLOCK && blockArg(l.block) == null) return "part_bad_block";
			if (kind == KIND_ITEM && DisplayPack.validItem(l.item) == null) return "prop_bad_item";
			if (particleArg(l) == null) return "part_bad_opts";
		}
		if (bad(l.ox, -64, 64) || bad(l.oy, -64, 64) || bad(l.oz, -64, 64)) return "part_bad_offset";
		if (ParticleData.usesSpread(l.shape)) {
			if (bad(l.sx, 0, 64) || bad(l.sy, 0, 64) || bad(l.sz, 0, 64)) return "part_bad_spread";
			if (ParticleShapes.intVal(l.count, 0, 1000) < 0) return "part_bad_count";
			if (bad(l.speed, 0, 10)) return "part_bad_speed";
		}
		if (ParticleShapes.delay(l) < 0 || ParticleShapes.duration(l) < 1 || ParticleShapes.interval(l) < 1) return "part_bad_time";
		if (l.shape == ParticleData.SHAPE_COMMANDS) {
			List<String> cmds = ParticleShapes.commandLines(l.text);
			if (cmds.isEmpty()) return "part_no_cmds";
			if (cmds.size() > MAX_CMDS) return "part_too_many_cmds";
			for (String c : cmds) {
				String clean = cleanCommand(c);
				if (clean == null || clean.isEmpty()) return "part_bad_cmd";
			}
			return null;
		}
		if (ParticleShapes.params(l) == null && !ParticleData.usesText(l.shape)) return "part_bad_param";
		if (l.anim == ParticleData.ANIM_SPIN && bad(l.spin, -360, 360)) return "part_bad_spin";
		List<ParticleShapes.Pt> base = ParticleShapes.base(l);
		if (base == null) return l.shape == ParticleData.SHAPE_POINTS ? "part_bad_points" : "part_too_many";
		if (base.isEmpty()) return "part_bad_points";
		if (!ParticleShapes.animated(l)) return base.size() > ParticleShapes.MAX_POINTS ? "part_too_many" : null;
		int frames = ParticleShapes.frames(l);
		if (frames > ParticleShapes.MAX_FRAMES) return "part_too_many_frames";
		int lines = 0;
		for (int f = 0; f < frames; f++) {
			int n = ParticleShapes.frame(l, base, f, frames).size();
			if (n > ParticleShapes.MAX_ANIM_POINTS) return "part_too_many";
			lines += n;
		}
		return lines > ParticleShapes.MAX_ANIM_LINES ? "part_too_many" : null;
	}

	private static String n(double v) {
		if (Math.abs(v) < 0.0005) return "0";
		String s = new BigDecimal(String.format(Locale.ROOT, "%.3f", v)).stripTrailingZeros().toPlainString();
		return "-0".equals(s) ? "0" : s;
	}

	private static String rel(double v) {
		String s = n(v);
		return "0".equals(s) ? "" : s;
	}

	private static String pos(double a, double b, double c, boolean local) {
		if (local) return "^" + rel(-a) + " ^" + rel(b) + " ^" + rel(c);
		return "~" + rel(a) + " ~" + rel(b) + " ~" + rel(c);
	}

	private static double val(String raw) {
		Double v = ParticleShapes.num(raw, -3.0E7, 3.0E7);
		return v == null ? 0 : v;
	}

	public static String anchorPrefix(ParticleData d) {
		return switch (d.anchor) {
			case ParticleData.AT_EYES -> "anchored eyes positioned ^ ^ ^ ";
			case ParticleData.AT_FIXED -> "positioned " + n(val(d.fx)) + " " + n(val(d.fy)) + " " + n(val(d.fz)) + " ";
			default -> "";
		};
	}

	private static String layerPrefix(ParticleData.Layer l) {
		double ox = val(l.ox);
		double oy = val(l.oy);
		double oz = val(l.oz);
		boolean moved = !"0".equals(n(ox)) || !"0".equals(n(oy)) || !"0".equals(n(oz));
		StringBuilder sb = new StringBuilder();
		if (l.face == ParticleData.FACE_YAW) sb.append("rotated ~ 0 ");
		if (moved) sb.append("positioned ").append(pos(ox, oy, oz, l.face != ParticleData.FACE_WORLD)).append(' ');
		return sb.toString();
	}

	private static String exec(String prefix, String command) {
		return prefix.isEmpty() ? command : "execute " + prefix + "run " + command;
	}

	private static List<String> pointLines(ParticleData.Layer l, String arg, List<ParticleShapes.Pt> pts) {
		List<String> out = new ArrayList<>(pts.size());
		String mode = l.force ? "force" : "normal";
		if (ParticleData.velocity(l.shape)) {
			double[] p = ParticleShapes.params(l);
			String speed = n(p == null ? 0 : p[1]);
			for (ParticleShapes.Pt pt : pts) {
				out.add("particle " + arg + " " + pos(pt.a(), pt.b(), pt.c(), false) + " " + n(pt.va()) + " " + n(pt.vb()) + " " + n(pt.vc()) + " " + speed + " 0 " + mode);
			}
			return out;
		}
		boolean local = l.face != ParticleData.FACE_WORLD;
		String tail = " " + n(val(l.sx)) + " " + n(val(l.sy)) + " " + n(val(l.sz)) + " " + n(val(l.speed)) + " " + Math.max(0, ParticleShapes.intVal(l.count, 0, 1000)) + " " + mode;
		for (ParticleShapes.Pt pt : pts) out.add("particle " + arg + " " + pos(pt.a(), pt.b(), pt.c(), local) + tail);
		return out;
	}

	private static String staticBody(ParticleData.Layer l) {
		StringBuilder sb = new StringBuilder();
		if (l.shape == ParticleData.SHAPE_COMMANDS) {
			sb.append("scoreboard players set #ok bjpt 1\n");
			for (String c : ParticleShapes.commandLines(l.text)) sb.append(cleanCommand(c)).append('\n');
			return sb.toString();
		}
		String arg = particleArg(l);
		List<ParticleShapes.Pt> base = ParticleShapes.base(l);
		if (arg == null || base == null) return "";
		for (String line : pointLines(l, arg, base)) sb.append(line).append('\n');
		return sb.toString();
	}

	private static void ownerCall(StringBuilder sb, String cond, String prefix, String target) {
		sb.append("scoreboard players operation #oid bjpt = @s bjpt.oid\n");
		sb.append("scoreboard players set #ok bjpt 0\n");
		sb.append("execute ").append(cond).append(prefix).append("if score #oid bjpt matches 1.. ").append(OWNER).append("run function ").append(target).append('\n');
		sb.append("execute ").append(cond).append(prefix).append("if score #ok bjpt matches 0 run function ").append(target).append('\n');
	}

	private static void timedLayer(Map<String, String> out, String dir, String fn, StringBuilder emit, ParticleData.Layer l, int k) {
		int delay = ParticleShapes.delay(l);
		int end = delay + ParticleShapes.duration(l) - 1;
		int iv = ParticleShapes.interval(l);
		String range = delay == end ? String.valueOf(delay) : delay + ".." + end;
		String prefix = layerPrefix(l);
		String name = "l" + k;
		boolean cmds = l.shape == ParticleData.SHAPE_COMMANDS;
		if (!ParticleShapes.animated(l)) {
			out.put(dir + "z/" + name + "_0.mcfunction", staticBody(l));
			String target = fn + name + "_0";
			if (iv == 1) {
				String cond = "if score @s bjpt.t matches " + range + " ";
				if (cmds) ownerCall(emit, cond, prefix, target);
				else emit.append("execute ").append(cond).append(prefix).append("run function ").append(target).append('\n');
				return;
			}
			StringBuilder tick = frameCalc(delay, iv);
			if (cmds) ownerCall(tick, "if score #m bjpt matches 0 ", prefix, target);
			else tick.append("execute if score #m bjpt matches 0 ").append(prefix).append("run function ").append(target).append('\n');
			out.put(dir + "z/" + name + ".mcfunction", tick.toString());
			emit.append("execute if score @s bjpt.t matches ").append(range).append(" run function ").append(fn).append(name).append('\n');
			return;
		}
		String arg = particleArg(l);
		List<ParticleShapes.Pt> base = ParticleShapes.base(l);
		int frames = ParticleShapes.frames(l);
		StringBuilder tick = frameCalc(delay, iv);
		String gate = iv > 1 ? "if score #m bjpt matches 0 " : "";
		int chunk = 0;
		int first = 0;
		int lines = 0;
		List<List<String>> pending = new ArrayList<>();
		for (int f = 0; f <= frames; f++) {
			List<String> frameLines = f < frames ? pointLines(l, arg, ParticleShapes.frame(l, base, f, frames)) : null;
			boolean flush = !pending.isEmpty() && (frameLines == null || pending.size() >= CHUNK_FRAMES || lines + frameLines.size() > CHUNK_LINES);
			if (flush) {
				boolean single = pending.size() == 1;
				StringBuilder body = new StringBuilder();
				for (int i = 0; i < pending.size(); i++) {
					String cond = single ? "" : "execute if score #f bjpt matches " + (first + i) + " run ";
					for (String line : pending.get(i)) body.append(cond).append(line).append('\n');
				}
				int last = first + pending.size() - 1;
				String fr = first == last ? String.valueOf(first) : first + ".." + last;
				out.put(dir + "z/" + name + "_" + chunk + ".mcfunction", body.toString());
				tick.append("execute ").append(gate).append("if score #f bjpt matches ").append(fr).append(' ').append(prefix).append("run function ").append(fn).append(name).append('_').append(chunk).append('\n');
				chunk++;
				first = f;
				lines = 0;
				pending.clear();
			}
			if (frameLines == null) break;
			pending.add(frameLines);
			lines += frameLines.size();
		}
		out.put(dir + "z/" + name + ".mcfunction", tick.toString());
		emit.append("execute if score @s bjpt.t matches ").append(range).append(" run function ").append(fn).append(name).append('\n');
	}

	private static StringBuilder frameCalc(int delay, int iv) {
		StringBuilder sb = new StringBuilder("scoreboard players operation #f bjpt = @s bjpt.t\n");
		if (delay > 0) sb.append("scoreboard players remove #f bjpt ").append(delay).append('\n');
		if (iv > 1) {
			sb.append("scoreboard players operation #m bjpt = #f bjpt\n");
			sb.append("scoreboard players set #iv bjpt ").append(iv).append('\n');
			sb.append("scoreboard players operation #m bjpt %= #iv bjpt\n");
			sb.append("scoreboard players operation #f bjpt /= #iv bjpt\n");
		}
		return sb;
	}

	public static Map<String, String> globalFiles(Collection<String> ids) {
		Map<String, String> out = new LinkedHashMap<>();
		StringBuilder runs = new StringBuilder();
		for (String id : new TreeSet<>(ids)) {
			if (runs.length() > 0) runs.append(',');
			runs.append("{\"id\":\"bjpt:").append(id).append("/z/run_chk\",\"required\":false}");
		}
		out.put(PACK + "/pack.mcmeta", META);
		out.put(DATA + "minecraft/tags/functions/load.json", "{\"values\":[\"bjpt:z/load\"]}\n");
		out.put(DATA + "minecraft/tags/functions/tick.json", "{\"values\":[\"bjpt:z/tick\"]}\n");
		out.put(DATA + PACK + "/tags/functions/run.json", "{\"values\":[" + runs + "]}\n");
		out.put(FN + "z/load.mcfunction",
			"scoreboard objectives add bjpt dummy\n"
				+ "scoreboard objectives add bjpt.t dummy\n"
				+ "scoreboard objectives add bjpt.id dummy\n"
				+ "scoreboard objectives add bjpt.oid dummy\n");
		out.put(FN + "z/tick.mcfunction",
			"execute as @e[type=minecraft:marker,tag=bjpt.run,tag=!bjpt.new] run function #bjpt:run\n"
				+ "tag @e[type=minecraft:marker,tag=bjpt.new] remove bjpt.new\n");
		out.put(FN + "z/assign.mcfunction",
			"scoreboard players add #next bjpt.id 1\n"
				+ "scoreboard players operation @s bjpt.id = #next bjpt.id\n");
		out.put(FN + "z/follow.mcfunction", "execute at @s run tp @e[type=minecraft:marker,tag=bjpt.cur,limit=1] ~ ~ ~ ~ ~\n");
		out.put(FN + "z/follow_eyes.mcfunction", "execute at @s anchored eyes positioned ^ ^ ^ run tp @e[type=minecraft:marker,tag=bjpt.cur,limit=1] ~ ~ ~ ~ ~\n");
		out.put(FN + "stop_all.mcfunction", "kill @e[type=minecraft:marker,tag=bjpt.run]\n");
		return out;
	}

	public static Map<String, String> effectFiles(ParticleData d) {
		Map<String, String> out = new LinkedHashMap<>();
		String id = d.id;
		String dir = FN + id + "/";
		String fn = PACK + ":" + id + "/z/";
		String anchor = anchorPrefix(d);
		String start = cleanCommand(d.startCmd);
		String end = cleanCommand(d.endCmd);
		StringBuilder main = new StringBuilder();
		if (start != null && !start.isEmpty()) main.append(exec(anchor, start)).append('\n');
		if (!timed(d)) {
			for (int k = 0; k < d.layers.size(); k++) {
				ParticleData.Layer l = d.layers.get(k);
				out.put(dir + "z/l" + k + "_0.mcfunction", staticBody(l));
				main.append(exec(anchor + layerPrefix(l), "function " + fn + "l" + k + "_0")).append('\n');
			}
			if (end != null && !end.isEmpty()) main.append(exec(anchor, end)).append('\n');
		} else {
			int total = totalTicks(d);
			StringBuilder emit = new StringBuilder();
			for (int k = 0; k < d.layers.size(); k++) timedLayer(out, dir, fn, emit, d.layers.get(k), k);
			out.put(dir + "z/emit.mcfunction", emit.toString());
			main.append("scoreboard players set #oid bjpt 0\n")
				.append("execute if entity @s unless score @s bjpt.id matches 1.. run function bjpt:z/assign\n")
				.append("execute if entity @s run scoreboard players operation #oid bjpt = @s bjpt.id\n")
				.append("execute ").append(anchor).append("summon minecraft:marker run function ").append(fn).append("init\n");
			out.put(dir + "z/init.mcfunction",
				"tp @s ~ ~ ~ ~ ~\n"
					+ "tag @s add bjpt.run\n"
					+ "tag @s add bjpt.new\n"
					+ "tag @s add bjpt.e." + id + "\n"
					+ "scoreboard players operation @s bjpt.oid = #oid bjpt\n"
					+ "scoreboard players set @s bjpt.t 0\n"
					+ "function " + fn + "run\n");
			StringBuilder run = new StringBuilder();
			if (d.follow && d.anchor != ParticleData.AT_FIXED) {
				run.append("tag @s add bjpt.cur\n")
					.append("scoreboard players operation #oid bjpt = @s bjpt.oid\n")
					.append("execute if score #oid bjpt matches 1.. ").append(OWNER).append("run function bjpt:z/")
					.append(d.anchor == ParticleData.AT_EYES ? "follow_eyes" : "follow").append('\n')
					.append("tag @s remove bjpt.cur\n");
			}
			run.append("execute at @s run function ").append(fn).append("emit\n");
			run.append("scoreboard players add @s bjpt.t 1\n");
			if (d.loop) run.append("execute if score @s bjpt.t matches ").append(total).append(".. run scoreboard players set @s bjpt.t 0\n");
			else run.append("execute if score @s bjpt.t matches ").append(total).append(".. run function ").append(fn).append("end\n");
			out.put(dir + "z/run.mcfunction", run.toString());
			StringBuilder fin = new StringBuilder();
			if (end != null && !end.isEmpty()) {
				out.put(dir + "z/end_cmd.mcfunction", "scoreboard players set #ok bjpt 1\n" + end + "\n");
				fin.append("scoreboard players operation #oid bjpt = @s bjpt.oid\n")
					.append("scoreboard players set #ok bjpt 0\n")
					.append("execute at @s if score #oid bjpt matches 1.. ").append(OWNER).append("run function ").append(fn).append("end_cmd\n")
					.append("execute if score #ok bjpt matches 0 at @s run function ").append(fn).append("end_cmd\n");
			}
			fin.append("kill @s\n");
			out.put(dir + "z/end.mcfunction", fin.toString());
			out.put(dir + "z/run_chk.mcfunction", "execute if entity @s[tag=bjpt.e." + id + "] run function " + fn + "run\n");
		}
		out.put(mainFile(id), main.toString());
		out.put(dir + "stop.mcfunction", "kill @e[type=minecraft:marker,tag=bjpt.e." + id + "]\n");
		return out;
	}
}
