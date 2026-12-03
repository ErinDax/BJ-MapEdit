package cn.erindax.bjmapedit.client.widget;

import java.util.ArrayList;
import java.util.List;

public final class ParticleShapes {
	public static final int MAX_POINTS = 400;
	public static final int MAX_ANIM_POINTS = 300;
	public static final int MAX_FRAMES = 60;
	public static final int MAX_ANIM_LINES = 12000;
	public static final int MAX_TICKS = 72000;
	public static final int MAX_SPRITES = 64;
	public static final int MAX_SPRITES_TOTAL = 1024;
	public static final int MAX_LIFE = 600;
	private static final int HARD_LIMIT = 2000;
	private static final double GOLDEN = Math.PI * (3.0 - Math.sqrt(5.0));
	private static final double[][][] RANGES = {
		{},
		{{1, 400}, {0, 5}, {0, 16}},
		{{0.1, 128}, {0.1, 16}},
		{{0.05, 64}, {1, 400}, {-90, 90}},
		{{0.05, 64}, {1, 400}},
		{{0.05, 64}, {0, 64}, {0.1, 50}, {2, 400}},
		{{0.05, 64}, {0, 64}, {1, 64}, {0.05, 16}},
		{{0.1, 64}, {0.1, 16}},
		{{0.05, 64}, {3, 12}, {0.1, 16}, {-90, 90}},
		{{1, 400}, {0, 5}, {0, 90}},
		{},
		{}
	};

	public record Pt(double a, double b, double c, double va, double vb, double vc) {
		Pt(double a, double b, double c) {
			this(a, b, c, 0, 0, 0);
		}
	}

	private ParticleShapes() {}

	public static Double num(String raw, double min, double max) {
		try {
			double v = Double.parseDouble(raw == null ? "" : raw.trim());
			if (Double.isNaN(v) || Double.isInfinite(v) || v < min || v > max) return null;
			return v;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	public static int intVal(String raw, int min, int max) {
		String s = raw == null ? "" : raw.trim();
		if (!s.matches("\\d{1,6}")) return -1;
		int v = Integer.parseInt(s);
		return v < min || v > max ? -1 : v;
	}

	public static double[] params(ParticleData.Layer l) {
		double[][] r = RANGES[l.shape];
		double[] out = new double[r.length];
		for (int i = 0; i < r.length; i++) {
			Double v = num(l.params[i], r[i][0], r[i][1]);
			if (v == null) return null;
			out[i] = v;
		}
		return out;
	}

	public static int delay(ParticleData.Layer l) {
		return intVal(l.delay, 0, MAX_TICKS);
	}

	public static int duration(ParticleData.Layer l) {
		return intVal(l.duration, 1, MAX_TICKS);
	}

	public static int interval(ParticleData.Layer l) {
		return intVal(l.interval, 1, MAX_TICKS);
	}

	public static int frames(ParticleData.Layer l) {
		int d = duration(l);
		int i = interval(l);
		if (d < 1 || i < 1) return 1;
		return (d + i - 1) / i;
	}

	public static boolean animated(ParticleData.Layer l) {
		return l.anim != ParticleData.ANIM_NONE && ParticleData.animatable(l.shape) && frames(l) > 1;
	}

	public static List<Pt> base(ParticleData.Layer l) {
		if (l.shape == ParticleData.SHAPE_POINTS) return customPoints(l.text);
		if (l.shape == ParticleData.SHAPE_COMMANDS) return List.of();
		double[] p = params(l);
		if (p == null) return null;
		List<Pt> out = new ArrayList<>();
		switch (l.shape) {
			case ParticleData.SHAPE_SPREAD -> out.add(new Pt(0, 0, 0));
			case ParticleData.SHAPE_BURST -> {
				int n = (int) Math.round(p[0]);
				for (int i = 0; i < n; i++) {
					double[] d = sphereDir(i, n);
					out.add(new Pt(d[0] * p[2], d[1] * p[2], d[2] * p[2], d[0], d[1], d[2]));
				}
			}
			case ParticleData.SHAPE_LINE -> {
				int n = (int) Math.floor(p[0] * p[1]) + 1;
				if (n > HARD_LIMIT) return null;
				for (int i = 0; i < n; i++) out.add(new Pt(0, 0, n == 1 ? 0 : p[0] * i / (n - 1)));
			}
			case ParticleData.SHAPE_RING -> {
				int n = (int) Math.round(p[1]);
				for (int i = 0; i < n; i++) {
					double ang = Math.PI * 2 * i / n;
					out.add(tilt(new Pt(Math.sin(ang) * p[0], 0, Math.cos(ang) * p[0]), p[2]));
				}
			}
			case ParticleData.SHAPE_SPHERE -> {
				int n = (int) Math.round(p[1]);
				for (int i = 0; i < n; i++) {
					double[] d = sphereDir(i, n);
					out.add(new Pt(d[0] * p[0], d[1] * p[0], d[2] * p[0]));
				}
			}
			case ParticleData.SHAPE_HELIX -> {
				int n = (int) Math.round(p[3]);
				for (int i = 0; i < n; i++) {
					double t = n == 1 ? 0 : (double) i / (n - 1);
					double ang = Math.PI * 2 * p[2] * t;
					out.add(new Pt(Math.sin(ang) * p[0], p[1] * t, Math.cos(ang) * p[0]));
				}
			}
			case ParticleData.SHAPE_PILLAR -> {
				int rings = (int) Math.floor(p[1] / p[3]) + 1;
				int per = (int) Math.round(p[2]);
				if ((long) rings * per > HARD_LIMIT) return null;
				for (int r = 0; r < rings; r++) {
					double h = r * p[3];
					for (int i = 0; i < per; i++) {
						double ang = Math.PI * 2 * i / per + r * 0.35;
						out.add(new Pt(Math.sin(ang) * p[0], h, Math.cos(ang) * p[0]));
					}
				}
			}
			case ParticleData.SHAPE_CUBE -> {
				double s = p[0] / 2;
				int seg = Math.max(1, (int) Math.round(p[0] * p[1]));
				if ((long) seg * 12 > HARD_LIMIT) return null;
				double[][] v = {
					{-s, 0, -s}, {s, 0, -s}, {s, 0, s}, {-s, 0, s},
					{-s, p[0], -s}, {s, p[0], -s}, {s, p[0], s}, {-s, p[0], s}
				};
				int[][] edges = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {0, 4}, {1, 5}, {2, 6}, {3, 7}, {4, 5}, {5, 6}, {6, 7}, {7, 4}};
				for (int[] e : edges) {
					for (int i = 0; i < seg; i++) {
						double t = (double) i / seg;
						double[] a = v[e[0]];
						double[] b = v[e[1]];
						out.add(new Pt(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t));
					}
				}
			}
			case ParticleData.SHAPE_STAR -> {
				int k = (int) Math.round(p[1]);
				int step = 1;
				for (int s = (k - 1) / 2; s >= 2; s--) {
					if (gcd(k, s) == 1) {
						step = s;
						break;
					}
				}
				double[][] tips = new double[k][];
				for (int i = 0; i < k; i++) {
					double ang = Math.PI * 2 * i / k;
					tips[i] = new double[]{Math.sin(ang) * p[0], Math.cos(ang) * p[0]};
				}
				List<double[]> path = new ArrayList<>();
				int cur = 0;
				for (int i = 0; i <= k; i++) {
					path.add(tips[cur]);
					cur = (cur + step) % k;
				}
				for (int i = 0; i + 1 < path.size(); i++) {
					double[] a = path.get(i);
					double[] b = path.get(i + 1);
					double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
					int seg = Math.max(1, (int) Math.round(len * p[2]));
					if (out.size() + seg > HARD_LIMIT) return null;
					for (int j = 0; j < seg; j++) {
						double t = (double) j / seg;
						out.add(tilt(new Pt(a[0] + (b[0] - a[0]) * t, 0, a[1] + (b[1] - a[1]) * t), p[3]));
					}
				}
			}
			case ParticleData.SHAPE_FOUNTAIN -> {
				int n = (int) Math.round(p[0]);
				double cone = Math.toRadians(p[2]);
				for (int i = 0; i < n; i++) {
					double polar = cone * Math.sqrt((i + 0.5) / n);
					double az = i * GOLDEN;
					double sp = Math.sin(polar);
					out.add(new Pt(0, 0, 0, sp * Math.sin(az), Math.cos(polar), sp * Math.cos(az)));
				}
			}
			default -> {
			}
		}
		return out;
	}

	public static List<Pt> frame(ParticleData.Layer l, List<Pt> base, int f, int frames) {
		if (base == null) return null;
		if (!animated(l)) return base;
		int n = base.size();
		switch (l.anim) {
			case ParticleData.ANIM_GROW, ParticleData.ANIM_SHRINK -> {
				double k = l.anim == ParticleData.ANIM_GROW ? (f + 1.0) / frames : (double) (frames - f) / frames;
				List<Pt> out = new ArrayList<>(n);
				for (Pt p : base) out.add(new Pt(p.a * k, p.b * k, p.c * k));
				return out;
			}
			case ParticleData.ANIM_SPIN -> {
				Double deg = num(l.spin, -360, 360);
				double ang = Math.toRadians((deg == null ? 0 : deg) * f);
				double cos = Math.cos(ang);
				double sin = Math.sin(ang);
				List<Pt> out = new ArrayList<>(n);
				for (Pt p : base) out.add(new Pt(p.a * cos - p.c * sin, p.b, p.a * sin + p.c * cos));
				return out;
			}
			case ParticleData.ANIM_DRAW -> {
				int end = (int) Math.ceil(n * (f + 1.0) / frames);
				return base.subList(0, Math.min(n, end));
			}
			case ParticleData.ANIM_TRAIL -> {
				int end = Math.min(n, (int) Math.ceil(n * (f + 1.0) / frames));
				int width = Math.max(1, (int) Math.ceil(n / 5.0));
				return base.subList(Math.max(0, end - width), end);
			}
			default -> {
				return base;
			}
		}
	}

	public static boolean spriteAnimated(ParticleData.Layer l) {
		return frames(l) > 1 && (l.shape == ParticleData.SHAPE_SPREAD || animated(l));
	}

	public static List<Pt> spritePoints(ParticleData.Layer l, int f, int frames) {
		if (l.shape == ParticleData.SHAPE_SPREAD) {
			int n = intVal(l.count, 1, MAX_SPRITES);
			Double sx = num(l.sx, 0, 64);
			Double sy = num(l.sy, 0, 64);
			Double sz = num(l.sz, 0, 64);
			if (n < 1 || sx == null || sy == null || sz == null) return null;
			java.util.Random r = new java.util.Random(9157L * (f + 1) + n * 31L);
			List<Pt> out = new ArrayList<>(n);
			for (int i = 0; i < n; i++) {
				double a = (r.nextDouble() * 2 - 1) * sx;
				double b = (r.nextDouble() * 2 - 1) * sy;
				double c = (r.nextDouble() * 2 - 1) * sz;
				out.add(new Pt(a, b, c));
			}
			return out;
		}
		List<Pt> base = base(l);
		if (base == null || !animated(l)) return base;
		if (l.anim == ParticleData.ANIM_DRAW || l.anim == ParticleData.ANIM_TRAIL) {
			int n = base.size();
			int end = Math.min(n, (int) Math.ceil(n * (f + 1.0) / frames));
			int start = f == 0 ? 0 : Math.min(end, (int) Math.ceil(n * (double) f / frames));
			return base.subList(start, end);
		}
		return frame(l, base, f, frames);
	}

	public static int variant(int f, int i, int count) {
		if (count <= 1) return 0;
		int h = (f + 1) * 0x45d9f3b ^ (i + 7) * 0x119de1f3;
		h ^= h >>> 16;
		h *= 0x7feb352d;
		h ^= h >>> 15;
		return Math.floorMod(h, count);
	}

	public static double[] outward(Pt p) {
		double len = Math.sqrt(p.a * p.a + p.b * p.b + p.c * p.c);
		if (len < 1.0E-6) return null;
		return new double[]{p.a / len, p.b / len, p.c / len};
	}

	public static List<Pt> customPoints(String text) {
		List<Pt> out = new ArrayList<>();
		if (text == null) return out;
		for (String raw : text.split("\n")) {
			String line = raw.trim();
			if (line.isEmpty() || line.startsWith("#")) continue;
			String[] parts = line.split("[\\s,]+");
			if (parts.length != 3) return null;
			Double a = num(parts[0], -64, 64);
			Double b = num(parts[1], -64, 64);
			Double c = num(parts[2], -64, 64);
			if (a == null || b == null || c == null) return null;
			if (out.size() >= HARD_LIMIT) return null;
			out.add(new Pt(a, b, c));
		}
		return out;
	}

	public static List<String> commandLines(String text) {
		List<String> out = new ArrayList<>();
		if (text == null) return out;
		for (String raw : text.split("\n")) {
			String line = raw.trim();
			if (line.startsWith("/")) line = line.substring(1).trim();
			if (line.isEmpty() || line.startsWith("#")) continue;
			out.add(line);
		}
		return out;
	}

	private static int gcd(int a, int b) {
		return b == 0 ? a : gcd(b, a % b);
	}

	private static double[] sphereDir(int i, int n) {
		double y = n == 1 ? 1 : 1 - 2 * (i + 0.5) / n;
		double r = Math.sqrt(Math.max(0, 1 - y * y));
		double az = i * GOLDEN;
		return new double[]{Math.sin(az) * r, y, Math.cos(az) * r};
	}

	private static Pt tilt(Pt p, double deg) {
		if (deg == 0) return p;
		double ang = Math.toRadians(deg);
		double cos = Math.cos(ang);
		double sin = Math.sin(ang);
		return new Pt(p.a, p.b * cos + p.c * sin, -p.b * sin + p.c * cos);
	}
}
