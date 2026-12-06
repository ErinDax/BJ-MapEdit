package cn.erindax.bjmapedit.networking;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class StructOps {
	public static final String PACK = "bjstruct";
	public static final int MAX_SIDE = 64;
	private static final String ID = "[a-z0-9_]{1,24}";

	private StructOps() {}

	public record Result(String error, String summary) {}

	private static int[] ints(JsonObject o, String key) {
		JsonArray a = o.getAsJsonArray(key);
		return new int[]{a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()};
	}

	private static String key(int x, int y, int z) {
		return x + "," + y + "," + z;
	}

	private static boolean chunksLoaded(ServerLevel level, BlockPos min, BlockPos max) {
		for (int cx = SectionPos.blockToSectionCoord(min.getX()); cx <= SectionPos.blockToSectionCoord(max.getX()); cx++) {
			for (int cz = SectionPos.blockToSectionCoord(min.getZ()); cz <= SectionPos.blockToSectionCoord(max.getZ()); cz++) {
				if (!level.getChunkSource().hasChunk(cx, cz)) return false;
			}
		}
		return true;
	}

	public static Result save(MinecraftServer server, ServerPlayer player, Path root, String id, String specText) throws IOException {
		if (id == null || !id.matches(ID)) return new Result("screen.bj_mapedit.prop_bad_id", "");
		JsonObject spec = JsonParser.parseString(specText).getAsJsonObject();
		Path file = DatapackOps.resolveIn(root, PACK + "/data/" + PACK + "/structure/" + id + ".nbt");
		if (file == null) return new Result("screen.bj_mapedit.file_op_failed", "");
		Map<String, String> loot = new HashMap<>();
		JsonElement lootEl = spec.get("loot");
		if (lootEl != null && lootEl.isJsonArray()) {
			for (JsonElement el : lootEl.getAsJsonArray()) {
				JsonObject o = el.getAsJsonObject();
				int[] p = ints(o, "pos");
				String table = o.get("table").getAsString();
				if (ResourceLocation.tryParse(table) != null) loot.put(key(p[0], p[1], p[2]), table);
			}
		}
		String owned = PACK + ":" + id + "/";
		CompoundTag tag;
		if (spec.get("capture").getAsBoolean()) {
			ResourceLocation dimId = ResourceLocation.tryParse(spec.get("dim").getAsString());
			ServerLevel level = dimId == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, dimId));
			if (level == null) return new Result("screen.bj_mapedit.struct_bad_dim", "");
			int[] a = ints(spec, "from");
			int[] b = ints(spec, "to");
			BlockPos min = new BlockPos(Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2]));
			BlockPos max = new BlockPos(Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.max(a[2], b[2]));
			Vec3i size = new Vec3i(max.getX() - min.getX() + 1, max.getY() - min.getY() + 1, max.getZ() - min.getZ() + 1);
			if (size.getX() > MAX_SIDE || size.getY() > MAX_SIDE || size.getZ() > MAX_SIDE) return new Result("screen.bj_mapedit.struct_too_big", "");
			if (!chunksLoaded(level, min, max)) return new Result("screen.bj_mapedit.struct_not_loaded", "");
			StructureTemplate template = new StructureTemplate();
			template.fillFromWorld(level, min, size, spec.get("entities").getAsBoolean(), Blocks.STRUCTURE_VOID);
			template.setAuthor(player.getGameProfile().getName());
			tag = template.save(new CompoundTag());
		} else {
			if (!Files.isRegularFile(file)) return new Result("screen.bj_mapedit.struct_missing", "");
			tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
		}
		int containers = 0;
		int blocks = 0;
		ListTag list = tag.getList("blocks", Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag block = list.getCompound(i);
			blocks++;
			if (!block.contains("nbt", Tag.TAG_COMPOUND)) continue;
			CompoundTag nbt = block.getCompound("nbt");
			if (!nbt.contains("Items", Tag.TAG_LIST) && !nbt.contains("LootTable", Tag.TAG_STRING)) continue;
			containers++;
			ListTag pos = block.getList("pos", Tag.TAG_INT);
			String table = loot.get(key(pos.getInt(0), pos.getInt(1), pos.getInt(2)));
			if (table != null) {
				nbt.putString("LootTable", table);
				nbt.remove("LootTableSeed");
			} else if (nbt.getString("LootTable").startsWith(owned)) {
				nbt.remove("LootTable");
				nbt.remove("LootTableSeed");
			}
		}
		Files.createDirectories(file.getParent());
		NbtIo.writeCompressed(tag, file);
		ListTag size = tag.getList("size", Tag.TAG_INT);
		JsonObject out = new JsonObject();
		JsonArray sz = new JsonArray();
		for (int i = 0; i < 3; i++) sz.add(size.getInt(i));
		out.add("size", sz);
		out.addProperty("blocks", blocks);
		out.addProperty("containers", containers);
		return new Result("", out.toString());
	}
}
