package cn.erindax.bjmapedit.client.widget;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.joml.Vector3f;

public final class StructWand {
	public static final int MAX_SIDE = 64;
	private static final String K = "screen.bj_mapedit.";
	private static final double RANGE = 160.0;
	private static final DustParticleOptions EDGE = new DustParticleOptions(new Vector3f(1.0F, 0.82F, 0.2F), 1.0F);
	private static final DustParticleOptions CORNER_A = new DustParticleOptions(new Vector3f(0.3F, 1.0F, 0.4F), 1.6F);
	private static final DustParticleOptions CORNER_B = new DustParticleOptions(new Vector3f(0.3F, 0.7F, 1.0F), 1.6F);

	private static BlockPos a;
	private static BlockPos b;
	private static String dim = "";
	private static int revision;
	private static boolean armed = true;
	private static int ticks;

	private StructWand() {}

	public static BlockPos a() {
		return a;
	}

	public static BlockPos b() {
		return b;
	}

	public static String dim() {
		return dim;
	}

	public static int revision() {
		return revision;
	}

	public static void set(BlockPos first, BlockPos second, String dimension) {
		a = first;
		b = second;
		dim = dimension == null ? "" : dimension;
	}

	public static void clear() {
		a = null;
		b = null;
		revision++;
	}

	public static boolean isWand(ItemStack stack) {
		if (stack == null || !stack.is(Items.GOLDEN_AXE)) return false;
		CompoundTag tag = stack.getTag();
		return tag != null && tag.getCompound("bjstruct").getBoolean("wand");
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
		ItemStack stack = new ItemStack(Items.GOLDEN_AXE);
		Style plain = Style.EMPTY.withItalic(false);
		stack.setHoverName(Component.literal(I18n.get(K + "struct_wand_name")).withStyle(plain.withColor(ChatFormatting.GOLD)));
		ListTag lore = new ListTag();
		lore.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(I18n.get(K + "struct_wand_lore_1")).withStyle(plain.withColor(ChatFormatting.GRAY)))));
		lore.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(I18n.get(K + "struct_wand_lore_2")).withStyle(plain.withColor(ChatFormatting.GRAY)))));
		stack.getOrCreateTagElement("display").put("Lore", lore);
		CompoundTag tag = stack.getOrCreateTag();
		ListTag glint = new ListTag();
		glint.add(new CompoundTag());
		tag.put("Enchantments", glint);
		tag.putBoolean("Unbreakable", true);
		tag.putInt("HideFlags", ItemStack.TooltipPart.ENCHANTMENTS.getMask() | ItemStack.TooltipPart.UNBREAKABLE.getMask() | ItemStack.TooltipPart.ADDITIONAL.getMask());
		CompoundTag mark = new CompoundTag();
		mark.putBoolean("wand", true);
		tag.put("bjstruct", mark);
		return stack;
	}

	public static String giveCommand() {
		return "give @s " + GiveCommands.item(wandStack()) + " 1";
	}

	public static String clearCommand() {
		return "clear @s minecraft:golden_axe{bjstruct:{wand:1b}}";
	}

	public static int[] size() {
		if (a == null || b == null) return null;
		return new int[]{Math.abs(a.getX() - b.getX()) + 1, Math.abs(a.getY() - b.getY()) + 1, Math.abs(a.getZ() - b.getZ()) + 1};
	}

	private static void say(Minecraft mc, Component text) {
		if (mc.player != null) mc.player.displayClientMessage(text, true);
	}

	public static boolean onUse(Minecraft mc) {
		if (mc.player == null || mc.level == null || mc.screen != null || !holding(mc)) return false;
		if (!armed) return true;
		armed = false;
		if (mc.player.isShiftKeyDown()) {
			clear();
			say(mc, Component.translatable(K + "struct_wand_cleared").withStyle(ChatFormatting.YELLOW));
			return true;
		}
		HitResult hit = mc.player.pick(RANGE, 1.0F, false);
		if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
			say(mc, Component.translatable(K + "struct_wand_miss").withStyle(ChatFormatting.RED));
			return true;
		}
		BlockPos pos = block.getBlockPos().immutable();
		String here = mc.level.dimension().location().toString();
		if (a == null || b != null || !here.equals(dim)) {
			a = pos;
			b = null;
			dim = here;
			say(mc, Component.translatable(K + "struct_wand_a", pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GREEN));
		} else {
			b = pos;
			int[] s = size();
			boolean big = s[0] > MAX_SIDE || s[1] > MAX_SIDE || s[2] > MAX_SIDE;
			say(mc, Component.translatable(K + (big ? "struct_wand_b_big" : "struct_wand_b"), pos.getX(), pos.getY(), pos.getZ(), s[0], s[1], s[2], MAX_SIDE)
				.withStyle(big ? ChatFormatting.RED : ChatFormatting.AQUA));
		}
		revision++;
		return true;
	}

	public static void tick(Minecraft mc) {
		if (!mc.options.keyUse.isDown()) armed = true;
		if (mc.player == null || mc.level == null || a == null) return;
		if (!holding(mc) || !mc.level.dimension().location().toString().equals(dim)) return;
		if (++ticks % 6 != 0) return;
		corner(mc, a, CORNER_A);
		if (b == null) return;
		corner(mc, b, CORNER_B);
		double x0 = Math.min(a.getX(), b.getX());
		double y0 = Math.min(a.getY(), b.getY());
		double z0 = Math.min(a.getZ(), b.getZ());
		double x1 = Math.max(a.getX(), b.getX()) + 1;
		double y1 = Math.max(a.getY(), b.getY()) + 1;
		double z1 = Math.max(a.getZ(), b.getZ()) + 1;
		double total = 4 * ((x1 - x0) + (y1 - y0) + (z1 - z0));
		double step = Math.max(0.5, total / 480.0);
		for (double y : new double[]{y0, y1}) {
			for (double z : new double[]{z0, z1}) line(mc, x0, y, z, x1, y, z, step);
			for (double x : new double[]{x0, x1}) line(mc, x, y, z0, x, y, z1, step);
		}
		for (double x : new double[]{x0, x1}) {
			for (double z : new double[]{z0, z1}) line(mc, x, y0, z, x, y1, z, step);
		}
	}

	private static void line(Minecraft mc, double x0, double y0, double z0, double x1, double y1, double z1, double step) {
		double len = Math.max(Math.abs(x1 - x0), Math.max(Math.abs(y1 - y0), Math.abs(z1 - z0)));
		int n = Math.max(1, (int) Math.ceil(len / step));
		for (int i = 0; i <= n; i++) {
			double t = (double) i / n;
			mc.level.addParticle(EDGE, x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, z0 + (z1 - z0) * t, 0, 0, 0);
		}
	}

	private static void corner(Minecraft mc, BlockPos p, DustParticleOptions color) {
		for (int i = 0; i < 8; i++) {
			mc.level.addParticle(color, p.getX() + ((i & 1) == 0 ? 0.05 : 0.95), p.getY() + ((i & 2) == 0 ? 0.05 : 0.95), p.getZ() + ((i & 4) == 0 ? 0.05 : 0.95), 0, 0, 0);
		}
	}
}
