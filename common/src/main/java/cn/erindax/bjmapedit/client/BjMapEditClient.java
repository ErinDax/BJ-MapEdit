package cn.erindax.bjmapedit.client;

import net.minecraft.ChatFormatting;
import cn.erindax.bjmapedit.BjMapEdit;
import cn.erindax.bjmapedit.client.screen.BookEditorScreen;
import cn.erindax.bjmapedit.client.screen.DatapackEditorScreen;
import cn.erindax.bjmapedit.client.screen.EditorHubScreen;
import cn.erindax.bjmapedit.client.screen.EntityEditorScreen;
import cn.erindax.bjmapedit.client.screen.FrameStandEditorScreen;
import cn.erindax.bjmapedit.client.screen.GameRuleEditorScreen;
import cn.erindax.bjmapedit.client.screen.ItemEditorScreen;
import cn.erindax.bjmapedit.client.screen.ItemModelScreen;
import cn.erindax.bjmapedit.client.screen.AdvancementEditorScreen;
import cn.erindax.bjmapedit.client.screen.AjMobScreen;
import cn.erindax.bjmapedit.client.screen.ClockEditorScreen;
import cn.erindax.bjmapedit.client.screen.DisplayEditorScreen;
import cn.erindax.bjmapedit.client.screen.ParticleEditorScreen;
import cn.erindax.bjmapedit.client.screen.CameraEditorScreen;
import cn.erindax.bjmapedit.client.widget.CameraTool;
import cn.erindax.bjmapedit.client.screen.PropEditorScreen;
import cn.erindax.bjmapedit.client.screen.StructEditorScreen;
import cn.erindax.bjmapedit.client.widget.StructWand;
import cn.erindax.bjmapedit.client.screen.RecipeEditorScreen;
import cn.erindax.bjmapedit.client.screen.ShopEditorScreen;
import cn.erindax.bjmapedit.client.screen.VillagerEditorScreen;
import cn.erindax.bjmapedit.networking.DatapackOps;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class BjMapEditClient {

	public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(BjMapEdit.id("general"));
	private static boolean keysChecked;

	public static final KeyMapping OPEN_HUB = key("key.bj_mapedit.open_hub", InputConstants.KEY_NUMPAD8);
	public static final KeyMapping OPEN_ITEM_EDITOR = key("key.bj_mapedit.open", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_BOOK_EDITOR = key("key.bj_mapedit.open_book_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_GAMERULE_EDITOR = key("key.bj_mapedit.open_gamerule_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_FRAME_EDITOR = key("key.bj_mapedit.open_entity_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_ENTITY_EDITOR = key("key.bj_mapedit.open_entity_editor2", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_VILLAGER_EDITOR = key("key.bj_mapedit.open_villager_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_DATAPACK_EDITOR = key("key.bj_mapedit.open_datapack_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_RESOURCEPACK_EDITOR = key("key.bj_mapedit.open_resourcepack_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_RECIPE_EDITOR = key("key.bj_mapedit.open_recipe_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_ADVANCEMENT_EDITOR = key("key.bj_mapedit.open_advancement_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_SHOP_EDITOR = key("key.bj_mapedit.open_shop_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_AJ_EDITOR = key("key.bj_mapedit.open_aj_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_CLOCK_EDITOR = key("key.bj_mapedit.open_clock_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_PROP_EDITOR = key("key.bj_mapedit.open_prop_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_DISP_EDITOR = key("key.bj_mapedit.open_disp_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_PART_EDITOR = key("key.bj_mapedit.open_part_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_STRUCT_EDITOR = key("key.bj_mapedit.open_struct_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping OPEN_CAM_EDITOR = key("key.bj_mapedit.open_cam_editor", InputConstants.UNKNOWN.getValue());

	public static final List<KeyMapping> KEY_MAPPINGS = List.of(
		OPEN_HUB,
		OPEN_ITEM_EDITOR,
		OPEN_BOOK_EDITOR,
		OPEN_GAMERULE_EDITOR,
		OPEN_FRAME_EDITOR,
		OPEN_ENTITY_EDITOR,
		OPEN_VILLAGER_EDITOR,
		OPEN_DATAPACK_EDITOR,
		OPEN_RESOURCEPACK_EDITOR,
		OPEN_RECIPE_EDITOR,
		OPEN_ADVANCEMENT_EDITOR,
		OPEN_SHOP_EDITOR,
		OPEN_AJ_EDITOR,
		OPEN_CLOCK_EDITOR,
		OPEN_PROP_EDITOR,
		OPEN_DISP_EDITOR,
		OPEN_PART_EDITOR,
		OPEN_STRUCT_EDITOR,
		OPEN_CAM_EDITOR
	);

	private BjMapEditClient() {
	}

	private static KeyMapping key(String name, int keyCode) {
		return new KeyMapping(name, keyCode, CATEGORY);
	}

	private static void releaseOldHubKey() {
		if (keysChecked) return;
		keysChecked = true;
		Path marker = Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("bj_mapedit_hub_key_migrated");
		if (Files.exists(marker)) return;
		String hubKey = InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_NUMPAD8).getName();
		if (OPEN_HUB.isDefault() && hubKey.equals(OPEN_HUB.saveString())
			&& hubKey.equals(OPEN_RECIPE_EDITOR.saveString()) && !hasKeyModifier(OPEN_RECIPE_EDITOR)) {
			OPEN_RECIPE_EDITOR.setKey(InputConstants.UNKNOWN);
			KeyMapping.resetMapping();
			Minecraft.getInstance().options.save();
		}
		try {
			Files.createDirectories(marker.getParent());
			Files.writeString(marker, "", StandardCharsets.UTF_8);
		} catch (IOException ignored) {
		}
	}

	private static boolean hasKeyModifier(KeyMapping mapping) {
		try {
			Object modifier = KeyMapping.class.getMethod("getKeyModifier").invoke(mapping);
			return modifier instanceof Enum<?> value && !"NONE".equals(value.name());
		} catch (ReflectiveOperationException e) {
			return false;
		}
	}

	public static void tick() {
		StructWand.tick(Minecraft.getInstance());
		CameraTool.tick(Minecraft.getInstance());
		releaseOldHubKey();
		while (OPEN_HUB.consumeClick()) {
			openScreen(new EditorHubScreen());
		}
		while (OPEN_ITEM_EDITOR.consumeClick()) {
			openScreen(new ItemEditorScreen());
		}
		while (OPEN_BOOK_EDITOR.consumeClick()) {
			openScreen(new BookEditorScreen());
		}
		while (OPEN_GAMERULE_EDITOR.consumeClick()) {
			openScreen(new GameRuleEditorScreen());
		}
		while (OPEN_FRAME_EDITOR.consumeClick()) {
			openScreen(new FrameStandEditorScreen());
		}
		while (OPEN_ENTITY_EDITOR.consumeClick()) {
			openScreen(new EntityEditorScreen());
		}
		while (OPEN_VILLAGER_EDITOR.consumeClick()) {
			openScreen(new VillagerEditorScreen());
		}
		while (OPEN_DATAPACK_EDITOR.consumeClick()) {
			openScreen(new DatapackEditorScreen());
		}
		while (OPEN_RESOURCEPACK_EDITOR.consumeClick()) {
			openScreen(new ItemModelScreen(null, null));
		}
		while (OPEN_RECIPE_EDITOR.consumeClick()) {
			openScreen(new RecipeEditorScreen());
		}
		while (OPEN_ADVANCEMENT_EDITOR.consumeClick()) {
			openScreen(new AdvancementEditorScreen());
		}
		while (OPEN_SHOP_EDITOR.consumeClick()) {
			openScreen(new ShopEditorScreen());
		}
		while (OPEN_AJ_EDITOR.consumeClick()) {
			openScreen(new AjMobScreen());
		}
		while (OPEN_CLOCK_EDITOR.consumeClick()) {
			openScreen(new ClockEditorScreen());
		}
		while (OPEN_PROP_EDITOR.consumeClick()) {
			openScreen(new PropEditorScreen());
		}
		while (OPEN_DISP_EDITOR.consumeClick()) {
			openScreen(new DisplayEditorScreen());
		}
		while (OPEN_PART_EDITOR.consumeClick()) {
			openScreen(new ParticleEditorScreen());
		}
		while (OPEN_STRUCT_EDITOR.consumeClick()) {
			openScreen(new StructEditorScreen());
		}
		while (OPEN_CAM_EDITOR.consumeClick()) {
			openScreen(new CameraEditorScreen());
		}
	}

	public static <S> LiteralArgumentBuilder<S> command() {
		return LiteralArgumentBuilder.<S>literal("bjedit")
			.then(LiteralArgumentBuilder.<S>literal("datapack")
				.then(LiteralArgumentBuilder.<S>literal("create")
					.then(RequiredArgumentBuilder.<S, String>argument("name", StringArgumentType.word())
						.executes(ctx -> {
							createDatapack(StringArgumentType.getString(ctx, "name"));
							return 1;
						})
					)
				)
			);
	}

	private static void openScreen(Screen screen) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		if (!EditorAccess.canOpen()) {
			EditorAccess.denyOpen();
			return;
		}
		mc.gui.setScreen(screen);
	}

	private static void createDatapack(String rawName) {
		Minecraft mc = Minecraft.getInstance();
		if (!EditorAccess.canOpen()) {
			EditorAccess.denyOpen();
			return;
		}
		String name = DatapackOps.packName(rawName);
		if (name.isEmpty()) {
			if (mc.player != null) {
				mc.player.sendSystemMessage(Component.translatable("screen.bj_mapedit.name_invalid").withStyle(ChatFormatting.RED));
			}
			return;
		}
		IntegratedServer server = mc.getSingleplayerServer();
		if (server == null) {
			DatapackNet.send(DatapackOps.CREATE_PACK, name, "");
			return;
		}
		Path datapacksPath = server.getWorldPath(LevelResource.DATAPACK_DIR);
		Path packDir = datapacksPath.resolve(name);
		try {
			if (Files.exists(packDir)) {
				if (mc.player != null) {
					mc.player.sendSystemMessage(Component.translatable("screen.bj_mapedit.datapack_exists", name).withStyle(ChatFormatting.RED));
				}
				return;
			}
			Files.createDirectories(packDir);
			String mcmeta = "{\n  \"pack\": {\n    \"min_format\": [121, 0],\n    \"max_format\": 121,\n    \"description\": \"My Datapack\"\n  }\n}\n";
			Files.writeString(packDir.resolve("pack.mcmeta"), mcmeta, StandardCharsets.UTF_8);
			Path dataDir = packDir.resolve("data").resolve(name);
			Files.createDirectories(dataDir.resolve("function"));
			Files.createDirectories(dataDir.resolve("advancement"));
			Files.createDirectories(dataDir.resolve("recipe"));
			Files.createDirectories(dataDir.resolve("loot_table"));
			Path minecraftTagsFunc = packDir.resolve("data").resolve("minecraft").resolve("tags").resolve("function");
			Files.createDirectories(minecraftTagsFunc);
			String loadJson = "{\n  \"values\": [\n    \"" + name + ":load\"\n  ]\n}\n";
			String tickJson = "{\n  \"values\": [\n    \"" + name + ":tick\"\n  ]\n}\n";
			Files.writeString(minecraftTagsFunc.resolve("load.json"), loadJson, StandardCharsets.UTF_8);
			Files.writeString(minecraftTagsFunc.resolve("tick.json"), tickJson, StandardCharsets.UTF_8);
			Files.writeString(dataDir.resolve("function").resolve("load.mcfunction"), "# Load function\n", StandardCharsets.UTF_8);
			Files.writeString(dataDir.resolve("function").resolve("tick.mcfunction"), "# Tick function\n", StandardCharsets.UTF_8);

			if (mc.player != null) {
				mc.player.sendSystemMessage(Component.translatable("screen.bj_mapedit.datapack_created", name).withStyle(ChatFormatting.GREEN));
			}
		} catch (IOException e) {
			if (mc.player != null) {
				mc.player.sendSystemMessage(Component.translatable("screen.bj_mapedit.datapack_create_failed", e.getMessage()).withStyle(ChatFormatting.RED));
			}
		}
	}
}
