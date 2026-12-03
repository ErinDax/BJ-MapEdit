package cn.erindax.bjmapedit.client.widget;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SpritePack {
	public static final String PACK = "bjmapedit_fx";
	public static final Item ITEM = Items.LEATHER_HORSE_ARMOR;
	public static final int MAX_FRAMES = 16;
	private static final String VERSION = "1";
	private static final int BUILTIN_CMD = 7300000;
	private static final int USER_CMD = 7400000;
	private static final int MAX_SIZE = 256;

	public record Sprite(String key, int frames, int cmd, int mode, boolean builtin) {}

	public record Tex(ResourceLocation base, ResourceLocation core, int w, int h) {}

	private static List<String> userKeys;
	private static final Map<String, List<Tex>> TEX = new HashMap<>();
	private static int texSeq;

	private SpritePack() {}

	public static Path dir() {
		return ResourcePacks.root().resolve(PACK);
	}

	public static String ns() {
		return ResourcePacks.namespace(PACK);
	}

	private static Path fxDir() {
		return dir().resolve("assets").resolve(ns()).resolve("textures").resolve("item").resolve("fx");
	}

	private static Path modelPath(String name) {
		return dir().resolve("assets").resolve(ns()).resolve("models").resolve("item").resolve("fx").resolve(name + ".json");
	}

	private static String texId(String name) {
		return ns() + ":item/fx/" + name;
	}

	public static String modelId(String key, int frame) {
		return texId(key + "_" + frame);
	}

	public static List<String> keys() {
		List<String> out = new ArrayList<>();
		for (PixelSprites.Def d : PixelSprites.BUILTIN) out.add(d.key());
		out.addAll(userKeys());
		return out;
	}

	public static synchronized List<String> userKeys() {
		if (userKeys == null) userKeys = scanUser();
		return userKeys;
	}

	public static synchronized void refresh() {
		userKeys = null;
		TextureManager tm = Minecraft.getInstance().getTextureManager();
		TEX.entrySet().removeIf(e -> {
			if (PixelSprites.def(e.getKey()) != null) return false;
			for (Tex t : e.getValue()) {
				tm.release(t.base());
				if (t.core() != null) tm.release(t.core());
			}
			return true;
		});
	}

	private static List<String> scanUser() {
		List<String> out = new ArrayList<>();
		Path d = fxDir();
		if (!Files.isDirectory(d)) return out;
		try (DirectoryStream<Path> s = Files.newDirectoryStream(d, "u_*_0.png")) {
			for (Path p : s) {
				String n = p.getFileName().toString();
				out.add(n.substring(0, n.length() - 6));
			}
		} catch (IOException ignored) {}
		out.sort(null);
		return out;
	}

	private static int userFrames(String key) {
		int n = 0;
		while (n < MAX_FRAMES && Files.isRegularFile(fxDir().resolve(key + "_" + n + ".png"))) n++;
		return n;
	}

	public static String label(String key) {
		if (PixelSprites.def(key) != null) return I18n.get("screen.bj_mapedit.part_spr_" + key);
		return key != null && key.startsWith("u_") ? key.substring(2) : String.valueOf(key);
	}

	public static Sprite sprite(String key) {
		if (key == null) return null;
		int idx = PixelSprites.index(key);
		if (idx >= 0) {
			PixelSprites.Def d = PixelSprites.BUILTIN.get(idx);
			return new Sprite(key, d.frames(), BUILTIN_CMD + idx * 100, d.mode(), true);
		}
		if (!key.startsWith("u_") || !userKeys().contains(key)) return null;
		int frames = userFrames(key);
		if (frames == 0) return null;
		String first = modelId(key, 0);
		for (ItemModels.Mapping m : ItemModels.read(dir(), ITEM)) {
			if (first.equals(m.model())) return new Sprite(key, frames, m.cmd(), frames > 1 ? ParticleData.FRAMES_LOOP : ParticleData.FRAMES_ONCE, false);
		}
		return null;
	}

	public static boolean enabled() {
		return Minecraft.getInstance().getResourcePackRepository().getSelectedIds().contains("file/" + PACK);
	}

	public static boolean needed(ParticleData d) {
		for (ParticleData.Layer l : d.layers) {
			if (l.render == ParticleData.RENDER_SPRITE) return true;
		}
		return false;
	}

	public static boolean prepare(ParticleData d) throws IOException {
		if (!needed(d)) return false;
		boolean changed = ensureBuiltins();
		return changed || !enabled();
	}

	private static boolean ensurePack() throws IOException {
		Path root = dir();
		Path meta = root.resolve("pack.mcmeta");
		if (Files.isRegularFile(meta)) return false;
		Files.createDirectories(root);
		Files.writeString(meta, ResourcePacks.packMcmeta(), StandardCharsets.UTF_8);
		return true;
	}

	public static synchronized boolean ensureBuiltins() throws IOException {
		boolean fresh = ensurePack();
		Path root = dir();
		Path marker = root.resolve("bjmapedit_fx.txt");
		if (!fresh && Files.isRegularFile(marker) && VERSION.equals(Files.readString(marker, StandardCharsets.UTF_8).trim()) && builtinsMapped()) return false;
		for (int i = 0; i < PixelSprites.BUILTIN.size(); i++) {
			PixelSprites.Def d = PixelSprites.BUILTIN.get(i);
			List<PixelSprites.Frame> frames = PixelSprites.frames(d.key());
			for (int f = 0; f < frames.size(); f++) {
				PixelSprites.Frame fr = frames.get(f);
				String name = d.key() + "_" + f;
				ShopGuiArt.writePng(fxDir().resolve(name + ".png"), fr.w(), fr.h(), fr.base());
				boolean core = fr.core() != null;
				if (core) ShopGuiArt.writePng(fxDir().resolve(name + "c.png"), fr.w(), fr.h(), fr.core());
				writeModel(name, core);
				ItemModels.put(root, ITEM, BUILTIN_CMD + i * 100 + f, modelId(d.key(), f), tints());
			}
		}
		Files.writeString(marker, VERSION + "\n", StandardCharsets.UTF_8);
		return true;
	}

	private static boolean builtinsMapped() {
		int want = 0;
		for (PixelSprites.Def d : PixelSprites.BUILTIN) want += d.frames();
		int got = 0;
		for (ItemModels.Mapping m : ItemModels.read(dir(), ITEM)) {
			if (m.cmd() >= BUILTIN_CMD && m.cmd() < USER_CMD && m.model().startsWith(ns() + ":item/fx/")) got++;
		}
		return got >= want && Files.isRegularFile(modelPath("orb_0"));
	}

	private static JsonArray tints() {
		JsonObject dye = new JsonObject();
		dye.addProperty("type", "minecraft:dye");
		dye.addProperty("default", -1);
		JsonArray a = new JsonArray();
		a.add(dye);
		return a;
	}

	private static JsonArray nums(double... v) {
		JsonArray a = new JsonArray();
		for (double d : v) {
			if (d == Math.rint(d)) a.add((int) d);
			else a.add(d);
		}
		return a;
	}

	private static JsonObject face(String tex, boolean tint) {
		JsonObject o = new JsonObject();
		o.add("uv", nums(0, 0, 16, 16));
		o.addProperty("texture", tex);
		if (tint) o.addProperty("tintindex", 0);
		return o;
	}

	private static JsonObject plane(double z, boolean north, boolean south, String tex, boolean tint) {
		JsonObject el = new JsonObject();
		el.add("from", nums(0, 0, z));
		el.add("to", nums(16, 16, z));
		el.addProperty("shade", false);
		JsonObject faces = new JsonObject();
		if (north) faces.add("north", face(tex, tint));
		if (south) faces.add("south", face(tex, tint));
		el.add("faces", faces);
		return el;
	}

	private static void writeModel(String name, boolean core) throws IOException {
		JsonObject model = new JsonObject();
		JsonObject textures = new JsonObject();
		textures.addProperty("b", texId(name));
		if (core) textures.addProperty("c", texId(name + "c"));
		textures.addProperty("particle", texId(name));
		model.add("textures", textures);
		JsonArray elements = new JsonArray();
		elements.add(plane(8, true, true, "#b", true));
		if (core) {
			elements.add(plane(7.95, true, false, "#c", false));
			elements.add(plane(8.05, false, true, "#c", false));
		}
		model.add("elements", elements);
		Path file = modelPath(name);
		Files.createDirectories(file.getParent());
		Files.writeString(file, model + "\n", StandardCharsets.UTF_8);
	}

	public static String importSprite(Path file) throws IOException {
		ItemModels.checkPng(file);
		ShopGuiArt.Img img = ShopGuiArt.readImage(file);
		int w = img.w();
		int h = img.h();
		int frames = 1;
		int fw = w;
		int fh = h;
		if (h > w && h % w == 0) {
			frames = h / w;
			fh = w;
		} else if (w > h && w % h == 0) {
			frames = w / h;
			fw = h;
		}
		if (frames > MAX_FRAMES) throw new IOException(I18n.get("screen.bj_mapedit.part_px_import_frames", MAX_FRAMES));
		if (fw > MAX_SIZE || fh > MAX_SIZE) throw new IOException(I18n.get("screen.bj_mapedit.part_px_import_size", MAX_SIZE));
		ensureBuiltins();
		String stem = file.getFileName().toString();
		int dot = stem.lastIndexOf('.');
		if (dot > 0) stem = stem.substring(0, dot);
		String clean = ResourcePacks.resourceName(stem).replace('/', '_').replace('-', '_').replace('.', '_').toLowerCase(Locale.ROOT);
		if (clean.isEmpty()) clean = "sprite";
		if (clean.length() > 20) clean = clean.substring(0, 20);
		String key = "u_" + clean;
		for (int i = 2; Files.exists(fxDir().resolve(key + "_0.png")) && i < 1000; i++) key = "u_" + clean + "_" + i;
		int start = USER_CMD;
		for (ItemModels.Mapping m : ItemModels.read(dir(), ITEM)) {
			if (m.cmd() >= start) start = m.cmd() + 1;
		}
		for (int f = 0; f < frames; f++) {
			int[] px = new int[fw * fh];
			int ox = fw == w ? 0 : f * fw;
			int oy = fh == h ? 0 : f * fh;
			for (int y = 0; y < fh; y++) System.arraycopy(img.pixels(), (oy + y) * w + ox, px, y * fw, fw);
			String name = key + "_" + f;
			ShopGuiArt.writePng(fxDir().resolve(name + ".png"), fw, fh, px);
			writeModel(name, false);
			ItemModels.put(dir(), ITEM, start + f, modelId(key, f), tints());
		}
		refresh();
		return key;
	}

	public static synchronized List<Tex> textures(String key) {
		List<Tex> hit = TEX.get(key);
		if (hit != null) return hit;
		List<Tex> out = new ArrayList<>();
		if (PixelSprites.def(key) != null) {
			for (PixelSprites.Frame fr : PixelSprites.frames(key)) {
				ResourceLocation core = fr.core() == null ? null : register(fr.w(), fr.h(), fr.core());
				out.add(new Tex(register(fr.w(), fr.h(), fr.base()), core, fr.w(), fr.h()));
			}
		} else if (key != null && userKeys().contains(key)) {
			int n = userFrames(key);
			for (int f = 0; f < n; f++) {
				try {
					ShopGuiArt.Img img = ShopGuiArt.readImage(fxDir().resolve(key + "_" + f + ".png"));
					out.add(new Tex(register(img.w(), img.h(), img.pixels()), null, img.w(), img.h()));
				} catch (IOException e) {
					break;
				}
			}
		}
		TEX.put(key, out);
		return out;
	}

	private static ResourceLocation register(int w, int h, int[] argb) {
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath("bj_mapedit", "fx_preview/" + texSeq++);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(ShopGuiArt.toNative(w, h, argb)));
		return id;
	}
}
