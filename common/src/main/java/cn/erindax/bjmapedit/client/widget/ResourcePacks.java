package cn.erindax.bjmapedit.client.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDLProperties;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

public final class ResourcePacks {
	private static final Set<String> TEXT_EXTS = Set.of(
		"json", "mcmeta", "mcfunction", "txt", "properties", "lang", "fsh", "vsh", "glsl", "md", "jem", "jpm"
	);

	private ResourcePacks() {}

	public static Path root() {
		return Minecraft.getInstance().getResourcePackDirectory();
	}

	public static String packMcmeta() {
		return "{\n  \"pack\": {\n    \"min_format\": [97, 1],\n    \"max_format\": 97,\n    \"description\": \"BJ-MapEdit\"\n  }\n}\n";
	}

	public static List<String> folderPacks() {
		List<String> out = new ArrayList<>();
		Path root = root();
		if (!Files.isDirectory(root)) return out;
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(root)) {
			for (Path p : stream) {
				if (Files.isDirectory(p) && Files.isRegularFile(p.resolve("pack.mcmeta"))) out.add(p.getFileName().toString());
			}
		} catch (IOException ignored) {}
		out.sort(String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	public static String namespace(String folder) {
		String s = folder == null ? "" : folder.toLowerCase(Locale.ROOT);
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			boolean ok = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.';
			sb.append(ok ? c : '_');
		}
		String ns = sb.toString();
		return ns.isEmpty() || ns.equals("minecraft") ? "custom" : ns;
	}

	public static String resourceName(String raw) {
		String s = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT).replace('\\', '/');
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			boolean ok = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || c == '/';
			sb.append(ok ? c : '_');
		}
		List<String> parts = new ArrayList<>();
		for (String part : sb.toString().split("/")) {
			if (!part.isEmpty() && !part.equals(".") && !part.equals("..")) parts.add(part);
		}
		return String.join("/", parts);
	}

	public static String createPack(String baseName) throws IOException {
		Path root = root();
		Files.createDirectories(root);
		String base = resourceName(baseName).replace('/', '_');
		if (base.isEmpty()) base = "new_resourcepack";
		String name = base;
		for (int i = 1; Files.exists(root.resolve(name)) && i < 1000; i++) name = base + "_" + i;
		Path pack = root.resolve(name);
		Files.createDirectories(pack);
		Files.writeString(pack.resolve("pack.mcmeta"), packMcmeta(), StandardCharsets.UTF_8);
		Path assets = pack.resolve("assets").resolve(namespace(name));
		Files.createDirectories(assets.resolve("models").resolve("item"));
		Files.createDirectories(assets.resolve("textures").resolve("item"));
		return name;
	}

	public static boolean isText(Path path) {
		if (path == null) return false;
		String name = path.getFileName().toString();
		int dot = name.lastIndexOf('.');
		return dot < 0 || TEXT_EXTS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
	}

	public static String packOf(Path root, Path path) {
		if (root == null || path == null) return null;
		try {
			Path rel = root.toAbsolutePath().normalize().relativize(path.toAbsolutePath().normalize());
			if (rel.toString().isEmpty() || rel.startsWith("..")) return null;
			return rel.getName(0).toString();
		} catch (Exception e) {
			return null;
		}
	}

	public static void enableAndReload(String folder) {
		Minecraft mc = Minecraft.getInstance();
		var repo = mc.getResourcePackRepository();
		repo.reload();
		String id = folder == null ? null : "file/" + folder;
		boolean added = id != null && repo.getAvailableIds().contains(id) && !repo.getSelectedIds().contains(id) && repo.addPack(id);
		if (added) {
			mc.options.updateResourcePacks(repo);
		} else {
			mc.reloadResourcePacks();
		}
	}

	public static void notify(Component message) {
		var player = Minecraft.getInstance().player;
		if (player != null) player.sendOverlayMessage(message);
	}

	public static void chooseFile(String title, String pattern, String description, Consumer<Path> onChosen) {
		chooseFiles(title, new String[]{pattern}, description, onChosen);
	}

	public static void chooseImage(String title, String description, Consumer<Path> onChosen) {
		chooseFiles(title, new String[]{"*.png", "*.jpg", "*.jpeg"}, description, onChosen);
	}

	public static void chooseFiles(String title, String[] patterns, String description, Consumer<Path> onChosen) {
		showDialog(SDLDialog.SDL_FILEDIALOG_OPENFILE, title, patterns, description, null, onChosen);
	}

	public static void savePng(String title, String defaultName, String description, Consumer<Path> onChosen) {
		showDialog(SDLDialog.SDL_FILEDIALOG_SAVEFILE, title, new String[]{"*.png"}, description, defaultName == null ? "gui.png" : defaultName, picked -> {
			String name = picked.toString();
			onChosen.accept(name.toLowerCase(Locale.ROOT).endsWith(".png") ? picked : Path.of(name + ".png"));
		});
	}

	private static void showDialog(int kind, String title, String[] patterns, String description, String location, Consumer<Path> onChosen) {
		Minecraft mc = Minecraft.getInstance();
		List<String> exts = new ArrayList<>();
		for (String p : patterns) exts.add(p.startsWith("*.") ? p.substring(2) : p);
		ByteBuffer name = MemoryUtil.memUTF8(description);
		ByteBuffer pattern = MemoryUtil.memUTF8(String.join(";", exts));
		SDL_DialogFileFilter.Buffer filters = SDL_DialogFileFilter.calloc(1);
		filters.get(0).set(name, pattern);
		int props = SDLProperties.SDL_CreateProperties();
		SDL_DialogFileCallback[] callback = new SDL_DialogFileCallback[1];
		Runnable release = () -> {
			if (callback[0] != null) callback[0].free();
			SDLProperties.SDL_DestroyProperties(props);
			filters.free();
			MemoryUtil.memFree(name);
			MemoryUtil.memFree(pattern);
		};
		try {
			SDLProperties.SDL_SetPointerProperty(props, SDLDialog.SDL_PROP_FILE_DIALOG_FILTERS_POINTER, filters.address());
			SDLProperties.SDL_SetNumberProperty(props, SDLDialog.SDL_PROP_FILE_DIALOG_NFILTERS_NUMBER, 1);
			SDLProperties.SDL_SetPointerProperty(props, SDLDialog.SDL_PROP_FILE_DIALOG_WINDOW_POINTER, mc.getWindow().handle());
			SDLProperties.SDL_SetStringProperty(props, SDLDialog.SDL_PROP_FILE_DIALOG_TITLE_STRING, title);
			if (location != null) SDLProperties.SDL_SetStringProperty(props, SDLDialog.SDL_PROP_FILE_DIALOG_LOCATION_STRING, location);
			callback[0] = SDL_DialogFileCallback.create((userdata, filelist, filter) -> {
				long first = filelist == 0L ? 0L : MemoryUtil.memGetAddress(filelist);
				String picked = first == 0L ? null : MemoryUtil.memUTF8(first);
				mc.schedule(() -> {
					release.run();
					if (picked != null && !picked.isBlank()) onChosen.accept(Path.of(picked));
				});
			});
			SDLDialog.SDL_ShowFileDialogWithProperties(kind, callback[0], 0L, props);
		} catch (Throwable t) {
			release.run();
		}
	}
}
