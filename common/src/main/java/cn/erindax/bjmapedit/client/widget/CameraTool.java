package cn.erindax.bjmapedit.client.widget;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.lang.ref.WeakReference;
import java.util.List;

public final class CameraTool {
	private static final String K = "screen.bj_mapedit.";
	private static final DustParticleOptions PATH = new DustParticleOptions(new Vector3f(1.0F, 0.62F, 0.15F), 0.8F);
	private static final DustParticleOptions KEY = new DustParticleOptions(new Vector3f(0.3F, 1.0F, 0.4F), 1.6F);
	private static final DustParticleOptions AIM = new DustParticleOptions(new Vector3f(1.0F, 1.0F, 0.2F), 2.4F);
	private static final DustParticleOptions MARK = new DustParticleOptions(new Vector3f(1.0F, 0.2F, 0.2F), 2.4F);
	private static final DustParticleOptions LOOK = new DustParticleOptions(new Vector3f(0.35F, 0.7F, 1.0F), 0.7F);

	private static CameraData draft;
	private static WeakReference<Object> draftOwner = new WeakReference<>(null);
	private static CameraData shown;
	private static String bakedJson;
	private static List<CameraData.Frame> baked = List.of();
	private static boolean recording;
	private static int marked = -1;
	private static boolean armed = true;
	private static int tick;

	private CameraTool() {}

	public static boolean draftStale() {
		return draft == null || draftOwner.get() != Minecraft.getInstance().getConnection();
	}

	public static CameraData draft() {
		if (draftStale()) {
			draft = new CameraData();
			draftOwner = new WeakReference<>(Minecraft.getInstance().getConnection());
			marked = -1;
			recording = false;
		}
		return draft;
	}

	public static void setDraft(CameraData d) {
		draft = d;
		draftOwner = new WeakReference<>(Minecraft.getInstance().getConnection());
		marked = -1;
		if (shown != null) shown = d;
	}

	public static void show(CameraData d) {
		shown = d;
	}

	public static boolean showing() {
		return shown != null;
	}

	public static boolean recording() {
		return recording;
	}

	public static CameraData.Key here(Minecraft mc) {
		if (mc.player == null) return null;
		Vec3 eye = mc.player.getEyePosition();
		return new CameraData.Key(round(eye.x), round(eye.y), round(eye.z), round(mc.player.getYRot()), round(mc.player.getXRot()));
	}

	private static double round(double v) {
		return Math.round(v * 100) / 100.0;
	}

	public static boolean isWand(ItemStack stack) {
		if (stack == null || !stack.is(Items.SPYGLASS)) return false;
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data != null && data.copyTag().getCompound("bjcam").getBoolean("wand");
	}

	public static boolean holding(Minecraft mc) {
		return mc.player != null && (isWand(mc.player.getMainHandItem()) || isWand(mc.player.getOffhandItem()));
	}

	public static boolean hasWand(Minecraft mc) {
		if (mc.player == null) return false;
		var inv = mc.player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (isWand(inv.getItem(i))) return true;
		}
		return false;
	}

	public static ItemStack wandStack() {
		ItemStack stack = new ItemStack(Items.SPYGLASS);
		Style plain = Style.EMPTY.withItalic(false);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(I18n.get(K + "cam_wand_name")).withStyle(plain.withColor(ChatFormatting.AQUA)));
		stack.set(DataComponents.LORE, new ItemLore(List.of(
			Component.literal(I18n.get(K + "cam_wand_lore_1")).withStyle(plain.withColor(ChatFormatting.GRAY)),
			Component.literal(I18n.get(K + "cam_wand_lore_2")).withStyle(plain.withColor(ChatFormatting.GRAY)),
			Component.literal(I18n.get(K + "cam_wand_lore_3")).withStyle(plain.withColor(ChatFormatting.GRAY)))));
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		stack.set(DataComponents.HIDE_ADDITIONAL_TOOLTIP, Unit.INSTANCE);
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
			CompoundTag mark = new CompoundTag();
			mark.putBoolean("wand", true);
			tag.put("bjcam", mark);
		});
		return stack;
	}

	public static String giveCommand() {
		return "give @s " + GiveCommands.item(wandStack(), null, true) + " 1";
	}

	private static void say(Minecraft mc, String key, ChatFormatting color, Object... args) {
		if (mc.player != null) mc.player.displayClientMessage(Component.translatable(K + key, args).withStyle(color), true);
	}

	private static int aimed(Minecraft mc, CameraData d) {
		Vec3 eye = mc.player.getEyePosition();
		Vec3 dir = mc.player.getViewVector(1.0F);
		int best = -1;
		double bestScore = Double.MAX_VALUE;
		for (int i = 0; i < d.keys.size(); i++) {
			CameraData.Key k = d.keys.get(i);
			Vec3 v = new Vec3(k.x - eye.x, k.y - eye.y, k.z - eye.z);
			double t = v.dot(dir);
			if (t < 0.8 || t > 64) continue;
			double perp = v.subtract(dir.scale(t)).length();
			if (perp > Math.max(0.35, t * 0.03)) continue;
			double score = perp / t;
			if (score < bestScore) {
				bestScore = score;
				best = i;
			}
		}
		return best;
	}

	private static void overwrite(CameraData.Key k, CameraData.Key here) {
		k.x = here.x;
		k.y = here.y;
		k.z = here.z;
		k.yaw = here.yaw;
		k.pitch = here.pitch;
	}

	public static boolean onUse(Minecraft mc) {
		if (mc.player == null || mc.level == null || mc.screen != null || !holding(mc)) return false;
		if (!armed) return true;
		armed = false;
		CameraData d = draft();
		if (marked >= d.keys.size()) marked = -1;
		if (mc.player.isShiftKeyDown() && marked >= 0) {
			marked = -1;
			say(mc, "cam_wand_unmarked", ChatFormatting.YELLOW);
			return true;
		}
		int aim = aimed(mc, d);
		if (aim >= 0 && aim != marked) {
			marked = aim;
			say(mc, "cam_wand_marked", ChatFormatting.GOLD, aim + 1);
			return true;
		}
		CameraData.Key here = here(mc);
		if (marked >= 0) {
			overwrite(d.keys.get(marked), here);
			say(mc, "cam_wand_redone", ChatFormatting.GREEN, marked + 1);
			marked = -1;
			return true;
		}
		if (!recording) {
			say(mc, "cam_wand_idle", ChatFormatting.GRAY);
			return true;
		}
		if (d.keys.size() >= CameraData.MAX_KEYS) {
			say(mc, "cam_rec_full", ChatFormatting.RED, CameraData.MAX_KEYS);
			return true;
		}
		d.keys.add(here);
		say(mc, "cam_wand_added", ChatFormatting.GREEN, d.keys.size());
		return true;
	}

	public static boolean onDrop(Minecraft mc) {
		if (mc.player == null || mc.screen != null || !isWand(mc.player.getMainHandItem())) return false;
		CameraData d = draft();
		recording = !recording;
		marked = -1;
		if (recording) say(mc, "cam_wand_rec_start", ChatFormatting.AQUA);
		else say(mc, "cam_wand_rec_stop", ChatFormatting.AQUA, d.keys.size());
		return true;
	}

	public static void tick(Minecraft mc) {
		if (!mc.options.keyUse.isDown()) armed = true;
		if (mc.player == null || mc.level == null) {
			recording = false;
			return;
		}
		tick++;
		boolean hold = holding(mc);
		CameraData d = hold ? draft() : shown;
		if (d == null) return;
		if (marked >= d.keys.size()) marked = -1;
		int aim = hold ? aimed(mc, d) : -1;
		if (hold && mc.screen == null && tick % 10 == 0) {
			if (marked >= 0) say(mc, "cam_wand_hud_marked", ChatFormatting.GOLD, marked + 1);
			else if (aim >= 0) say(mc, "cam_wand_hud_aim", ChatFormatting.YELLOW, aim + 1);
			else if (recording) say(mc, "cam_wand_hud_rec", ChatFormatting.AQUA, d.keys.size());
			else say(mc, "cam_wand_hud_idle", ChatFormatting.GRAY, d.keys.size());
		}
		if (tick % 4 != 0) return;
		String json = d.toJson();
		if (!json.equals(bakedJson)) {
			bakedJson = json;
			baked = d.totalTicks() <= CameraData.MAX_TICKS ? d.bake() : List.of();
		}
		Vec3 me = mc.player.position();
		int stride = Math.max(2, baked.size() / 500);
		for (int i = 0; i < baked.size(); i += stride) {
			CameraData.Frame f = baked.get(i);
			if (me.distanceToSqr(f.x(), f.y(), f.z()) > 96 * 96) continue;
			mc.level.addAlwaysVisibleParticle(PATH, true, f.x(), f.y(), f.z(), 0, 0, 0);
		}
		for (int i = 0; i < d.keys.size(); i++) {
			CameraData.Key k = d.keys.get(i);
			if (me.distanceToSqr(k.x, k.y, k.z) > 96 * 96) continue;
			DustParticleOptions dot = i == marked ? MARK : i == aim ? AIM : KEY;
			mc.level.addAlwaysVisibleParticle(dot, true, k.x, k.y, k.z, 0, 0, 0);
			Vec3 dir = Vec3.directionFromRotation((float) k.pitch, (float) k.yaw);
			for (int s = 1; s <= 4; s++) {
				double dd = s * 0.3;
				mc.level.addAlwaysVisibleParticle(LOOK, true, k.x + dir.x * dd, k.y + dir.y * dd, k.z + dir.z * dd, 0, 0, 0);
			}
		}
	}
}
