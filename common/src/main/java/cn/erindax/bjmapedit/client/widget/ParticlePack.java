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
	private static final int CHUNK_CHARS = 24000;
	private static final int MAX_CMDS = 64;
	private static final String PX_TYPE = "#bjpt:px";
	private static final String CMD_PATH = "item.tag.CustomModelData";
	private static final List<String> AXES = List.of("x", "y", "z");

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

	private static String nf(double v) {
		return fl(v) + "f";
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
			total = Math.max(total, delay + dur + (moves(l) ? 1 : 0));
		}
		return total;
	}

	private static boolean moves(ParticleData.Layer l) {
		return l.pixel() && l.move != ParticleData.MOVE_NONE;
	}

	public static boolean hasPixel(ParticleData d) {
		for (ParticleData.Layer l : d.layers) {
			if (l.pixel()) return true;
		}
		return false;
	}

	public static String killCommand(String id) {
		return "kill @e[type=minecraft:marker,tag=bjpt.e." + id + "]";
	}

	public static String killSpritesCommand(String id) {
		return "kill @e[type=" + PX_TYPE + ",tag=bjpt.x." + id + "]";
	}

	public static List<String> killSpriteCommands(String id) {
		return List.of("kill @e[type=minecraft:item_display,tag=bjpt.x." + id + "]", "kill @e[type=minecraft:text_display,tag=bjpt.x." + id + "]");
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

	private static String pixelProblem(ParticleData.Layer l) {
		if (!ParticleData.pixelShape(l.shape)) return "part_px_bad_shape";
		if (l.render == ParticleData.RENDER_SPRITE && SpritePack.sprite(l.sprite) == null) return "part_px_no_sprite";
		if (DisplayPack.parseRgb(l.color) == null) return "part_bad_color";
		if (l.render == ParticleData.RENDER_BLOCK && DisplayPack.parseRgb(l.color2) == null) return "part_bad_color";
		if (bad(l.ox, -64, 64) || bad(l.oy, -64, 64) || bad(l.oz, -64, 64)) return "part_bad_offset";
		if (ParticleShapes.intVal(l.life, 1, ParticleShapes.MAX_LIFE) < 1) return "part_px_bad_life";
		if (l.render == ParticleData.RENDER_SPRITE && ParticleShapes.intVal(l.frameTicks, 1, 100) < 1) return "part_px_bad_ft";
		if (bad(l.scale0, 0, 32) || bad(l.scale1, 0, 32)) return "part_px_bad_scale";
		if (bad(l.roll0, -3600, 3600) || bad(l.roll1, -3600, 3600)) return "part_px_bad_roll";
		if (l.move != ParticleData.MOVE_NONE && bad(l.moveDist, 0, 32)) return "part_px_bad_move";
		if (ParticleShapes.delay(l) < 0 || ParticleShapes.duration(l) < 1 || ParticleShapes.interval(l) < 1) return "part_bad_time";
		if (l.shape == ParticleData.SHAPE_SPREAD) {
			if (bad(l.sx, 0, 64) || bad(l.sy, 0, 64) || bad(l.sz, 0, 64)) return "part_bad_spread";
			if (ParticleShapes.intVal(l.count, 1, ParticleShapes.MAX_SPRITES) < 1) return "part_px_bad_count";
		} else {
			if (ParticleShapes.params(l) == null && !ParticleData.usesText(l.shape)) return "part_bad_param";
			if (l.anim == ParticleData.ANIM_SPIN && bad(l.spin, -360, 360)) return "part_bad_spin";
			List<ParticleShapes.Pt> base = ParticleShapes.base(l);
			if (base == null) return l.shape == ParticleData.SHAPE_POINTS ? "part_bad_points" : "part_px_too_many";
			if (base.isEmpty()) return "part_bad_points";
		}
		int frames = ParticleShapes.frames(l);
		boolean animated = ParticleShapes.spriteAnimated(l);
		if (animated && frames > ParticleShapes.MAX_FRAMES) return "part_too_many_frames";
		int total = 0;
		for (int f = 0; f < (animated ? frames : 1); f++) {
			List<ParticleShapes.Pt> pts = ParticleShapes.spritePoints(l, f, frames);
			if (pts == null || pts.size() > ParticleShapes.MAX_SPRITES) return "part_px_too_many";
			total += animated ? pts.size() : pts.size() * frames;
		}
		return total > ParticleShapes.MAX_SPRITES_TOTAL ? "part_px_too_many" : null;
	}

	private static String layerProblem(ParticleData.Layer l) {
		if (l.pixel()) return pixelProblem(l);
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

	private interface FrameLines {
		List<String> at(int f, int frames);
	}

	private static String join(List<String> lines) {
		StringBuilder sb = new StringBuilder();
		for (String line : lines) sb.append(line).append('\n');
		return sb.toString();
	}

	private static String entityType(ParticleData.Layer l) {
		return l.render == ParticleData.RENDER_BLOCK ? "minecraft:text_display" : "minecraft:item_display";
	}

	private static int spriteVariants(ParticleData.Layer l) {
		if (l.render != ParticleData.RENDER_SPRITE || l.frameMode != ParticleData.FRAMES_RANDOM) return 1;
		SpritePack.Sprite s = SpritePack.sprite(l.sprite);
		return s == null ? 1 : Math.max(1, s.frames());
	}

	private static List<String> spawnLines(ParticleData.Layer l, int k, String fn, List<ParticleShapes.Pt> pts, int f) {
		List<String> out = new ArrayList<>();
		if (pts == null) return out;
		boolean local = l.face != ParticleData.FACE_WORLD;
		int variants = spriteVariants(l);
		String head = " summon " + entityType(l) + " run function " + fn + "s" + k;
		for (int i = 0; i < pts.size(); i++) {
			ParticleShapes.Pt pt = pts.get(i);
			String tail = variants > 1 ? "v" + ParticleShapes.variant(f, i, variants) : "";
			out.add("execute positioned " + pos(pt.a(), pt.b(), pt.c(), local) + head + tail);
		}
		return out;
	}

	private static List<String> moveLines(ParticleData.Layer l, int k, String id, String fn, List<ParticleShapes.Pt> pts) {
		List<String> out = new ArrayList<>();
		if (pts == null) return out;
		boolean local = l.face != ParticleData.FACE_WORLD;
		double d = val(l.moveDist);
		String sel = "@e[type=" + entityType(l) + ",tag=bjpt.pm,tag=bjpt.x." + id + ",tag=bjpt.l" + k + ",distance=..2,sort=nearest,limit=1]";
		for (ParticleShapes.Pt pt : pts) {
			String from = "execute positioned " + pos(pt.a(), pt.b(), pt.c(), local) + " as " + sel;
			String to = switch (l.move) {
				case ParticleData.MOVE_UP -> "~ ~" + rel(d) + " ~";
				case ParticleData.MOVE_DOWN -> "~ ~" + rel(-d) + " ~";
				case ParticleData.MOVE_FORWARD -> "^ ^ ^" + rel(d);
				default -> {
					double[] dir = ParticleShapes.outward(pt);
					yield dir == null ? null : pos(dir[0] * d, dir[1] * d, dir[2] * d, local);
				}
			};
			if (to == null) out.add(from + " run tag @s remove bjpt.pm");
			else out.add(from + " positioned " + to + " run function " + fn + "q" + k);
		}
		return out;
	}

	private static double lerp(double a, double b, double t) {
		return a + (b - a) * t;
	}

	private static String transform(ParticleData.Layer l, double t) {
		double s = Math.max(0, lerp(val(l.scale0), val(l.scale1), t));
		double roll = Math.toRadians(lerp(val(l.roll0), val(l.roll1), t));
		double sin = Math.sin(roll / 2);
		double cos = Math.cos(roll / 2);
		String q = "[0f,0f," + nf(sin) + "," + nf(cos) + "]";
		if (l.render == ParticleData.RENDER_BLOCK) {
			double cx = 0.1 * s;
			double cy = 0.5 * s;
			double tx = -(cx * Math.cos(roll) - cy * Math.sin(roll));
			double ty = -(cx * Math.sin(roll) + cy * Math.cos(roll));
			return "{left_rotation:" + q + ",right_rotation:[0f,0f,0f,1f],translation:[" + nf(tx) + "," + nf(ty) + ",0f],scale:["
				+ nf(s / 0.125) + "," + nf(s / 0.275) + ",1f]}";
		}
		String sc = nf(s);
		return "{left_rotation:" + q + ",right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[" + sc + "," + sc + "," + sc + "]}";
	}

	public static int blockColor(ParticleData.Layer l, double t) {
		Integer a = DisplayPack.parseRgb(l.color);
		Integer b = DisplayPack.parseRgb(l.color2);
		int from = 0xFF000000 | (a == null ? 0xFFFFFF : a);
		int to = (l.fade ? 0 : 0xFF000000) | (b == null ? 0xFFFFFF : b);
		int out = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			int x = (from >>> shift) & 0xFF;
			int y = (to >>> shift) & 0xFF;
			out |= ((int) Math.round(lerp(x, y, t)) & 0xFF) << shift;
		}
		return out;
	}

	private static String initBody(ParticleData.Layer l, String id, int k, int cmd) {
		StringBuilder sb = new StringBuilder();
		switch (l.orient) {
			case ParticleData.ORIENT_UPRIGHT -> sb.append("tp @s ~ ~ ~ ~ 0\n");
			case ParticleData.ORIENT_FLAT -> sb.append("tp @s ~ ~ ~ ~ 90\n");
			case ParticleData.ORIENT_FACE -> sb.append("tp @s ~ ~ ~ ~ ~\n");
			default -> {
			}
		}
		int life = Math.max(1, ParticleShapes.intVal(l.life, 1, ParticleShapes.MAX_LIFE));
		String billboard = switch (l.orient) {
			case ParticleData.ORIENT_CAMERA -> "center";
			case ParticleData.ORIENT_UPRIGHT -> "vertical";
			default -> "fixed";
		};
		sb.append("data merge entity @s {Tags:[\"bjpt.px\",\"bjpt.new\",\"bjpt.x.").append(id).append("\",\"bjpt.l").append(k).append('"');
		if (moves(l)) sb.append(",\"bjpt.pm\"");
		sb.append("],billboard:\"").append(billboard).append("\",brightness:{sky:15,block:15},shadow_radius:0f,interpolation_duration:0");
		sb.append(",transformation:").append(transform(l, 0));
		if (l.render == ParticleData.RENDER_BLOCK) {
			sb.append(",text:'\" \"',line_width:200,default_background:0b,shadow:0b,see_through:0b,background:").append(blockColor(l, 0));
		} else {
			Integer rgb = DisplayPack.parseRgb(l.color);
			sb.append(",item:{id:\"").append(BuiltInRegistries.ITEM.getKey(SpritePack.ITEM))
				.append("\",Count:1b,tag:{CustomModelData:").append(cmd)
				.append(",display:{color:").append(rgb == null ? 0xFFFFFF : rgb).append("}}}");
		}
		sb.append("}\n");
		return sb.toString();
	}

	private static String tickBody(ParticleData.Layer l, String fn, int k, SpritePack.Sprite sprite, Map<String, String> out, String dir) {
		StringBuilder sb = new StringBuilder();
		int life = Math.max(1, ParticleShapes.intVal(l.life, 1, ParticleShapes.MAX_LIFE));
		if (moves(l)) sb.append("execute if entity @s[tag=bjpt.mv] run function bjpt:z/step\n");
		boolean block = l.render == ParticleData.RENDER_BLOCK;
		boolean change = !n(val(l.scale0)).equals(n(val(l.scale1))) || !n(val(l.roll0)).equals(n(val(l.roll1)))
			|| block && blockColor(l, 0) != blockColor(l, 1);
		if (change && life > 1) {
			double turn = Math.abs(val(l.roll1) - val(l.roll0));
			int seg = Math.max(1, (int) Math.ceil(turn / (block ? 45.0 : 120.0)));
			seg = Math.min(seg, life - 1);
			for (int j = 0; j < seg; j++) {
				int a = 1 + (int) Math.round((life - 1) * (double) j / seg);
				int b = 1 + (int) Math.round((life - 1) * (double) (j + 1) / seg);
				if (b <= a) continue;
				double t = (double) (b - 1) / (life - 1);
				sb.append("execute if score @s bjpt.t matches ").append(a).append(" run data merge entity @s {start_interpolation:0,interpolation_duration:")
					.append(b - a).append(",transformation:").append(transform(l, t));
				if (block) sb.append(",background:").append(blockColor(l, t));
				sb.append("}\n");
			}
		}
		if (!block && sprite != null && sprite.frames() > 1 && l.frameMode != ParticleData.FRAMES_RANDOM) {
			int ft = Math.max(1, ParticleShapes.intVal(l.frameTicks, 1, 100));
			int frames = sprite.frames();
			if (l.frameMode == ParticleData.FRAMES_ONCE) {
				for (int j = 1; j < frames && j * ft < life; j++) {
					sb.append("execute if score @s bjpt.t matches ").append(j * ft).append(" run data modify entity @s ").append(CMD_PATH)
						.append(" set value ").append(sprite.cmd() + j).append('\n');
				}
			} else if (frames * ft > 0) {
				StringBuilder fr = new StringBuilder();
				fr.append("scoreboard players operation #f bjpt /= #iv bjpt\n");
				fr.append("scoreboard players set #n bjpt ").append(frames).append('\n');
				fr.append("scoreboard players operation #f bjpt %= #n bjpt\n");
				for (int j = 0; j < frames; j++) {
					fr.append("execute if score #f bjpt matches ").append(j).append(" run data modify entity @s ").append(CMD_PATH)
						.append(" set value ").append(sprite.cmd() + j).append('\n');
				}
				out.put(dir + "z/p" + k + "f.mcfunction", fr.toString());
				sb.append("scoreboard players operation #f bjpt = @s bjpt.t\n");
				sb.append("scoreboard players set #iv bjpt ").append(ft).append('\n');
				sb.append("scoreboard players operation #m bjpt = #f bjpt\n");
				sb.append("scoreboard players operation #m bjpt %= #iv bjpt\n");
				sb.append("execute if score #m bjpt matches 0 run function ").append(fn).append('p').append(k).append("f\n");
			}
		}
		sb.append("execute if score @s bjpt.t matches ").append(life).append(".. run kill @s\n");
		return sb.toString();
	}

	private static void pixelFiles(Map<String, String> out, String dir, String fn, String id, ParticleData.Layer l, int k) {
		SpritePack.Sprite sprite = l.render == ParticleData.RENDER_SPRITE ? SpritePack.sprite(l.sprite) : null;
		int cmd = sprite == null ? 0 : sprite.cmd();
		int variants = spriteVariants(l);
		if (variants > 1) {
			for (int j = 0; j < variants; j++) out.put(dir + "z/s" + k + "v" + j + ".mcfunction", initBody(l, id, k, cmd + j));
		} else {
			out.put(dir + "z/s" + k + ".mcfunction", initBody(l, id, k, cmd));
		}
		out.put(dir + "z/p" + k + ".mcfunction", tickBody(l, fn, k, sprite, out, dir));
		if (moves(l)) {
			int life = Math.max(1, ParticleShapes.intVal(l.life, 1, ParticleShapes.MAX_LIFE));
			out.put(dir + "z/q" + k + ".mcfunction", "scoreboard players set #ms bjpt " + Math.max(1, life - 1) + "\nfunction bjpt:z/pm\n");
		}
	}

	private static void pixelPass(Map<String, String> out, String dir, String fn, StringBuilder emit, ParticleData.Layer l, String name, int shift, FrameLines lines) {
		int delay = ParticleShapes.delay(l) + shift;
		int end = delay + ParticleShapes.duration(l) - 1;
		int iv = ParticleShapes.interval(l);
		String range = delay == end ? String.valueOf(delay) : delay + ".." + end;
		String prefix = layerPrefix(l);
		if (!ParticleShapes.spriteAnimated(l)) {
			out.put(dir + "z/" + name + "_0.mcfunction", join(lines.at(0, 1)));
			String target = fn + name + "_0";
			if (iv == 1) {
				emit.append("execute if score @s bjpt.t matches ").append(range).append(' ').append(prefix).append("run function ").append(target).append('\n');
				return;
			}
			StringBuilder tick = frameCalc(delay, iv);
			tick.append("execute if score #m bjpt matches 0 ").append(prefix).append("run function ").append(target).append('\n');
			out.put(dir + "z/" + name + ".mcfunction", tick.toString());
			emit.append("execute if score @s bjpt.t matches ").append(range).append(" run function ").append(fn).append(name).append('\n');
			return;
		}
		int frames = ParticleShapes.frames(l);
		StringBuilder tick = frameCalc(delay, iv);
		String gate = iv > 1 ? "if score #m bjpt matches 0 " : "";
		int chunk = 0;
		int first = 0;
		int chars = 0;
		List<List<String>> pending = new ArrayList<>();
		for (int f = 0; f <= frames; f++) {
			List<String> frameLines = f < frames ? lines.at(f, frames) : null;
			int size = 0;
			if (frameLines != null) for (String s : frameLines) size += s.length() + 40;
			boolean flush = !pending.isEmpty() && (frameLines == null || pending.size() >= CHUNK_FRAMES || chars + size > CHUNK_CHARS);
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
				chars = 0;
				pending.clear();
			}
			if (frameLines == null) break;
			pending.add(frameLines);
			chars += size;
		}
		out.put(dir + "z/" + name + ".mcfunction", tick.toString());
		emit.append("execute if score @s bjpt.t matches ").append(range).append(" run function ").append(fn).append(name).append('\n');
	}

	private static String staticBody(ParticleData.Layer l, int k, String fn) {
		if (l.pixel()) return join(spawnLines(l, k, fn, ParticleShapes.spritePoints(l, 0, 1), 0));
		return staticBody(l);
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

	private static void timedLayer(Map<String, String> out, String dir, String fn, StringBuilder emit, ParticleData.Layer l, int k, String id) {
		if (l.pixel()) {
			pixelPass(out, dir, fn, emit, l, "l" + k, 0, (f, frames) -> spawnLines(l, k, fn, ParticleShapes.spritePoints(l, f, frames), f));
			if (moves(l)) pixelPass(out, dir, fn, emit, l, "m" + k, 1, (f, frames) -> moveLines(l, k, id, fn, ParticleShapes.spritePoints(l, f, frames)));
			return;
		}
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
		StringBuilder pxs = new StringBuilder();
		for (String id : new TreeSet<>(ids)) {
			if (runs.length() > 0) runs.append(',');
			runs.append("{\"id\":\"bjpt:").append(id).append("/z/run_chk\",\"required\":false}");
			if (pxs.length() > 0) pxs.append(',');
			pxs.append("{\"id\":\"bjpt:").append(id).append("/z/px_all\",\"required\":false}");
		}
		out.put(PACK + "/pack.mcmeta", META);
		out.put(DATA + "minecraft/tags/functions/load.json", "{\"values\":[\"bjpt:z/load\"]}\n");
		out.put(DATA + "minecraft/tags/functions/tick.json", "{\"values\":[\"bjpt:z/tick\"]}\n");
		out.put(DATA + PACK + "/tags/functions/run.json", "{\"values\":[" + runs + "]}\n");
		out.put(DATA + PACK + "/tags/functions/px.json", "{\"values\":[" + pxs + "]}\n");
		out.put(DATA + PACK + "/tags/entity_types/px.json", "{\"values\":[\"minecraft:item_display\",\"minecraft:text_display\"]}\n");
		StringBuilder pm = new StringBuilder();
		StringBuilder step = new StringBuilder();
		for (String a : AXES) pm.append("execute store result score @s bjpt.m").append(a).append(" run data get entity @s Pos[").append(AXES.indexOf(a)).append("] 1000\n");
		pm.append("tp @s ~ ~ ~\n");
		for (String a : AXES) {
			int i = AXES.indexOf(a);
			pm.append("execute store result score @s bjpt.d").append(a).append(" run data get entity @s Pos[").append(i).append("] 1000\n")
				.append("scoreboard players operation @s bjpt.d").append(a).append(" -= @s bjpt.m").append(a).append('\n')
				.append("scoreboard players operation @s bjpt.d").append(a).append(" /= #ms bjpt\n");
			step.append("scoreboard players operation @s bjpt.m").append(a).append(" += @s bjpt.d").append(a).append('\n');
		}
		step.append("data modify storage bjpt:tmp p set value [0.0d,0.0d,0.0d]\n");
		for (String a : AXES) step.append("execute store result storage bjpt:tmp p[").append(AXES.indexOf(a)).append("] double 0.001 run scoreboard players get @s bjpt.m").append(a).append('\n');
		step.append("data modify entity @s Pos set from storage bjpt:tmp p\n");
		pm.append("tag @s remove bjpt.pm\ntag @s add bjpt.mv\nfunction bjpt:z/step\n");
		out.put(FN + "z/pm.mcfunction", pm.toString());
		out.put(FN + "z/step.mcfunction", step.toString());
		out.put(FN + "z/load.mcfunction",
			"scoreboard objectives add bjpt dummy\n"
				+ "scoreboard objectives add bjpt.t dummy\n"
				+ "scoreboard objectives add bjpt.id dummy\n"
				+ "scoreboard objectives add bjpt.oid dummy\n"
				+ "scoreboard objectives add bjpt.mx dummy\n"
				+ "scoreboard objectives add bjpt.my dummy\n"
				+ "scoreboard objectives add bjpt.mz dummy\n"
				+ "scoreboard objectives add bjpt.dx dummy\n"
				+ "scoreboard objectives add bjpt.dy dummy\n"
				+ "scoreboard objectives add bjpt.dz dummy\n");
		out.put(FN + "z/tick.mcfunction",
			"function #bjpt:px\n"
				+ "execute as @e[type=minecraft:marker,tag=bjpt.run,tag=!bjpt.new] run function #bjpt:run\n"
				+ "tag @e[type=minecraft:marker,tag=bjpt.new] remove bjpt.new\n"
				+ "tag @e[type=" + PX_TYPE + ",tag=bjpt.new] remove bjpt.new\n");
		out.put(FN + "z/assign.mcfunction",
			"scoreboard players add #next bjpt.id 1\n"
				+ "scoreboard players operation @s bjpt.id = #next bjpt.id\n");
		out.put(FN + "z/follow.mcfunction", "execute at @s run tp @e[type=minecraft:marker,tag=bjpt.cur,limit=1] ~ ~ ~ ~ ~\n");
		out.put(FN + "z/follow_eyes.mcfunction", "execute at @s anchored eyes positioned ^ ^ ^ run tp @e[type=minecraft:marker,tag=bjpt.cur,limit=1] ~ ~ ~ ~ ~\n");
		out.put(FN + "stop_all.mcfunction", "kill @e[type=minecraft:marker,tag=bjpt.run]\nkill @e[type=" + PX_TYPE + ",tag=bjpt.px]\n");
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
		StringBuilder px = new StringBuilder("scoreboard players add @s bjpt.t 1\n");
		for (int k = 0; k < d.layers.size(); k++) {
			ParticleData.Layer l = d.layers.get(k);
			if (!l.pixel()) continue;
			pixelFiles(out, dir, fn, id, l, k);
			px.append("execute if entity @s[tag=bjpt.l").append(k).append("] run function ").append(fn).append('p').append(k).append('\n');
		}
		if (hasPixel(d)) {
			out.put(dir + "z/px.mcfunction", px.toString());
			out.put(dir + "z/px_all.mcfunction", "execute as @e[type=" + PX_TYPE + ",tag=bjpt.x." + id + ",tag=!bjpt.new] run function " + fn + "px\n");
		}
		if (!timed(d)) {
			for (int k = 0; k < d.layers.size(); k++) {
				ParticleData.Layer l = d.layers.get(k);
				out.put(dir + "z/l" + k + "_0.mcfunction", staticBody(l, k, fn));
				main.append(exec(anchor + layerPrefix(l), "function " + fn + "l" + k + "_0")).append('\n');
			}
			if (end != null && !end.isEmpty()) main.append(exec(anchor, end)).append('\n');
		} else {
			int total = totalTicks(d);
			StringBuilder emit = new StringBuilder();
			for (int k = 0; k < d.layers.size(); k++) timedLayer(out, dir, fn, emit, d.layers.get(k), k, id);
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
		out.put(dir + "stop.mcfunction", killCommand(id) + "\n" + (hasPixel(d) ? killSpritesCommand(id) + "\n" : ""));
		return out;
	}
}
