package cn.erindax.bjmapedit.client.widget;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class PixelSprites {
	public record Def(String key, int size, int frames, int mode, boolean core) {}

	public record Frame(int w, int h, int[] base, int[] core) {}

	public static final List<Def> BUILTIN = List.of(
		new Def("slash", 32, 6, ParticleData.FRAMES_ONCE, true),
		new Def("ring", 32, 1, ParticleData.FRAMES_ONCE, true),
		new Def("puff", 16, 5, ParticleData.FRAMES_ONCE, false),
		new Def("splat", 16, 4, ParticleData.FRAMES_RANDOM, false),
		new Def("spark", 16, 4, ParticleData.FRAMES_LOOP, true),
		new Def("burst", 32, 5, ParticleData.FRAMES_ONCE, true),
		new Def("crack", 32, 3, ParticleData.FRAMES_RANDOM, false),
		new Def("orb", 16, 1, ParticleData.FRAMES_ONCE, true)
	);
	private static final Map<String, List<Frame>> CACHE = new HashMap<>();

	private PixelSprites() {}

	private static double noise(int x, int y) {
		int h = (x + 1) * 0x27d4eb2d ^ (y + 7) * 0x165667b1;
		h = (h ^ (h >>> 15)) * 0x85ebca6b;
		h = (h ^ (h >>> 13)) * 0xc2b2ae35;
		h ^= h >>> 16;
		return (h & 0xFFFF) / 65536.0;
	}

	public static Def def(String key) {
		for (Def d : BUILTIN) {
			if (d.key.equals(key)) return d;
		}
		return null;
	}

	public static int index(String key) {
		for (int i = 0; i < BUILTIN.size(); i++) {
			if (BUILTIN.get(i).key.equals(key)) return i;
		}
		return -1;
	}

	public static synchronized List<Frame> frames(String key) {
		List<Frame> hit = CACHE.get(key);
		if (hit != null) return hit;
		List<Frame> made = make(key);
		CACHE.put(key, made);
		return made;
	}

	private static List<Frame> make(String key) {
		Def d = def(key);
		if (d == null) return List.of();
		List<Frame> out = new ArrayList<>();
		for (int f = 0; f < d.frames; f++) {
			Canvas c = new Canvas(d.size);
			switch (key) {
				case "slash" -> slash(c, f);
				case "ring" -> ring(c);
				case "puff" -> puff(c, f);
				case "splat" -> splat(c, f);
				case "spark" -> spark(c, f);
				case "burst" -> burst(c, f);
				case "crack" -> crack(c, f);
				default -> orb(c);
			}
			out.add(c.frame(d.core));
		}
		return List.copyOf(out);
	}

	private static final class Canvas {
		final int s;
		final int[] base;
		final int[] core;
		boolean anyCore;

		Canvas(int s) {
			this.s = s;
			base = new int[s * s];
			core = new int[s * s];
		}

		void put(int x, int y, int gray, int alpha) {
			if (x < 0 || y < 0 || x >= s || y >= s) return;
			int i = y * s + x;
			int old = base[i] >>> 24;
			if (alpha < old) return;
			if (alpha == old && gray <= (base[i] & 0xFF)) return;
			base[i] = (alpha << 24) | (gray << 16) | (gray << 8) | gray;
		}

		void core(int x, int y) {
			if (x < 0 || y < 0 || x >= s || y >= s) return;
			core[y * s + x] = 0xFFFFFFFF;
			anyCore = true;
		}

		void disc(double cx, double cy, double r, int gray, int alpha) {
			int x0 = (int) Math.floor(cx - r - 1);
			int x1 = (int) Math.ceil(cx + r + 1);
			int y0 = (int) Math.floor(cy - r - 1);
			int y1 = (int) Math.ceil(cy + r + 1);
			boolean any = false;
			for (int y = y0; y <= y1; y++) {
				for (int x = x0; x <= x1; x++) {
					if (Math.hypot(x + 0.5 - cx, y + 0.5 - cy) <= r) {
						put(x, y, gray, alpha);
						any = true;
					}
				}
			}
			if (!any) put((int) Math.floor(cx), (int) Math.floor(cy), gray, alpha);
		}

		Frame frame(boolean withCore) {
			return new Frame(s, s, base, withCore && anyCore ? core : null);
		}
	}

	private static void slash(Canvas c, int f) {
		double[][] p = {{115, 160, 3}, {60, 165, 6}, {5, 165, 8.5}, {-25, 120, 7.5}, {-35, 60, 5}, {-40, 10, 3}};
		double lo = p[f][0];
		double hi = p[f][1];
		double t = p[f][2];
		double cx = 16;
		double cy = 19;
		double outer = 13.5;
		for (int y = 0; y < c.s; y++) {
			for (int x = 0; x < c.s; x++) {
				double dx = x + 0.5 - cx;
				double dy = cy - (y + 0.5);
				double r = Math.hypot(dx, dy);
				double th = Math.toDegrees(Math.atan2(dy, dx));
				if (th < lo || th > hi) continue;
				double u = (th - lo) / (hi - lo);
				double thick = t * Math.pow(Math.sin(Math.PI * u), 0.6) * (1.0 - 0.3 * u) + 0.6;
				if (r > outer) continue;
				if (r < outer - thick) {
					if (thick > 2.5 && r >= outer - thick - 2.2) c.put(x, y, 255, r >= outer - thick - 1.1 ? 150 : 80);
					continue;
				}
				double depth = (outer - r) / thick;
				c.put(x, y, depth < 0.55 ? 255 : 200, 255);
				if (depth < 0.3 && thick > 1.6) c.core(x, y);
			}
		}
	}

	private static void ring(Canvas c) {
		for (int y = 0; y < c.s; y++) {
			for (int x = 0; x < c.s; x++) {
				double r = Math.hypot(x + 0.5 - 16, y + 0.5 - 16);
				if (r >= 14.2 && r <= 15.6) {
					c.put(x, y, 255, 255);
					if (r >= 14.6 && r <= 15.3) c.core(x, y);
				} else if (r >= 13.0 && r < 14.2) {
					c.put(x, y, 225, 255);
				} else if (r >= 11.6 && r < 13.0) {
					c.put(x, y, 205, 130);
				}
			}
		}
	}

	private static void puff(Canvas c, int f) {
		double[] grow = {0.55, 0.8, 1.0, 1.1, 1.15};
		double[] gone = {0, 0, 0.2, 0.5, 0.78};
		double[][] blobs = {{8, 9.5, 4}, {5, 8.5, 3}, {11, 8.5, 3}, {8, 6, 3.2}, {6, 11, 2.4}, {10.5, 11, 2.4}};
		double g = grow[f];
		for (int y = 0; y < c.s; y++) {
			for (int x = 0; x < c.s; x++) {
				double px = x + 0.5;
				double py = y + 0.5;
				boolean in = false;
				for (double[] b : blobs) {
					double bx = 8 + (b[0] - 8) * g;
					double by = 8.5 + (b[1] - 8.5) * g;
					if (Math.hypot(px - bx, py - by) <= b[2] * g) {
						in = true;
						break;
					}
				}
				if (!in || noise(x, y) < gone[f]) continue;
				double s = (px - 8) + (py - 8);
				c.put(x, y, s < -2 ? 255 : s < 3 ? 228 : 196, f >= 4 ? 210 : 255);
			}
		}
	}

	private static void splat(Canvas c, int f) {
		Random rnd = new Random(1234L + f * 7919L);
		double cx = 8 + rnd.nextDouble() * 1.5 - 0.75;
		double cy = 8 + rnd.nextDouble() * 1.5 - 0.75;
		double main = 2.4 + rnd.nextDouble() * 1.2;
		c.disc(cx, cy, main, 255, 255);
		int drops = 4 + rnd.nextInt(4);
		for (int i = 0; i < drops; i++) {
			double ang = rnd.nextDouble() * Math.PI * 2;
			double dist = Math.min(6.8, main + 1.5 + rnd.nextDouble() * 3.5);
			double r = 0.6 + rnd.nextDouble();
			c.disc(cx + Math.cos(ang) * dist, cy + Math.sin(ang) * dist, r, 235, 255);
			if (rnd.nextBoolean()) {
				for (double s = 0; s < 0.7; s += 0.1) {
					double d = main + (dist - main) * s;
					c.put((int) Math.floor(cx + Math.cos(ang) * d), (int) Math.floor(cy + Math.sin(ang) * d), 235, 255);
				}
			}
		}
	}

	private static void spark(Canvas c, int f) {
		int[] lens = {2, 5, 7, 4};
		int len = lens[f];
		int cx = 7;
		int cy = 7;
		int diamond = len >= 5 ? 2 : 1;
		for (int dy = -diamond; dy <= diamond; dy++) {
			for (int dx = -diamond; dx <= diamond; dx++) {
				int m = Math.abs(dx) + Math.abs(dy);
				if (m > diamond) continue;
				c.put(cx + dx, cy + dy, m <= 1 ? 255 : 230, 255);
				if (m <= 1) c.core(cx + dx, cy + dy);
			}
		}
		for (int k = 1; k <= len; k++) {
			int alpha = k == len ? 170 : 255;
			c.put(cx + k, cy, 255, alpha);
			c.put(cx - k, cy, 255, alpha);
			c.put(cx, cy + k, 255, alpha);
			c.put(cx, cy - k, 255, alpha);
			if (k <= len / 2) {
				c.core(cx + k, cy);
				c.core(cx - k, cy);
				c.core(cx, cy + k);
				c.core(cx, cy - k);
			}
		}
		if (f == 2) {
			for (int k = 1; k <= 2; k++) {
				c.put(cx + k, cy + k, 230, 200);
				c.put(cx - k, cy + k, 230, 200);
				c.put(cx + k, cy - k, 230, 200);
				c.put(cx - k, cy - k, 230, 200);
			}
		}
	}

	private static void burst(Canvas c, int f) {
		double[][] p = {{0, 7, 3.2, 5}, {2, 12, 3, 3.5}, {5, 15, 2.6, 0}, {9, 15.5, 1.8, 0}, {12, 15.5, 1.1, 0}};
		double rin = p[f][0];
		double rout = p[f][1];
		double w = p[f][2];
		double flash = p[f][3];
		for (int y = 0; y < c.s; y++) {
			for (int x = 0; x < c.s; x++) {
				double dx = x + 0.5 - 16;
				double dy = y + 0.5 - 16;
				double r = Math.hypot(dx, dy);
				if (r <= flash) {
					c.put(x, y, 255, 255);
					if (r <= flash * 0.7) c.core(x, y);
				}
				double th = Math.atan2(dy, dx);
				for (int i = 0; i < 8; i++) {
					double ang = Math.PI / 4 * i;
					double ro = i % 2 == 0 ? rout : rin + (rout - rin) * 0.7;
					double delta = th - ang;
					double cos = Math.cos(delta);
					if (cos <= 0) continue;
					double along = r * cos;
					double perp = Math.abs(r * Math.sin(delta));
					if (along < rin || along > ro) continue;
					double taper = 1 - (along - rin) / (ro - rin + 0.001) * 0.65;
					double half = w / 2 * taper + 0.35;
					if (perp > half) continue;
					c.put(x, y, 255, 255);
					if (perp <= half * 0.45) c.core(x, y);
				}
			}
		}
	}

	private static void crack(Canvas c, int f) {
		Random rnd = new Random(777L + f * 104729L);
		c.disc(16, 16, 3.4, 210, 200);
		c.disc(16, 16, 2.2, 255, 255);
		int n = 5 + rnd.nextInt(3);
		double start = rnd.nextDouble() * Math.PI * 2;
		for (int b = 0; b < n; b++) {
			double ang = start + b * Math.PI * 2 / n + (rnd.nextDouble() - 0.5) * 0.6;
			int len = 9 + rnd.nextInt(6);
			walk(c, rnd, 16, 16, ang, len, true);
		}
	}

	private static void walk(Canvas c, Random rnd, double x, double y, double ang, int len, boolean branch) {
		for (int s = 0; s < len; s++) {
			ang += (rnd.nextDouble() - 0.5) * 0.6;
			x += Math.cos(ang);
			y += Math.sin(ang);
			if (x < 0 || y < 0 || x >= c.s || y >= c.s) return;
			c.put((int) Math.floor(x), (int) Math.floor(y), 255, 255);
			if (s < 4) c.put((int) Math.floor(x + Math.cos(ang + Math.PI / 2) * 0.8), (int) Math.floor(y + Math.sin(ang + Math.PI / 2) * 0.8), 255, 255);
			if (branch && s == len / 2 && rnd.nextBoolean()) {
				walk(c, rnd, x, y, ang + (rnd.nextBoolean() ? 0.7 : -0.7), 3 + rnd.nextInt(3), false);
			}
		}
	}

	private static void orb(Canvas c) {
		for (int y = 0; y < c.s; y++) {
			for (int x = 0; x < c.s; x++) {
				double r = Math.hypot(x + 0.5 - 8, y + 0.5 - 8);
				if (r <= 1.7) {
					c.put(x, y, 255, 255);
					c.core(x, y);
				} else if (r <= 3.6) {
					c.put(x, y, 255, 255);
				} else if (r <= 5.0) {
					c.put(x, y, 255, 150);
				} else if (r <= 6.4) {
					c.put(x, y, 255, 70);
				}
			}
		}
	}
}
