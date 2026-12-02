package cn.erindax.bjmapedit.client.widget;

import com.mojang.brigadier.StringReader;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.arguments.item.ItemPredicateArgument;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public final class ShopCompat {
	public static final String META = "{\n  \"pack\": {\n    \"min_format\": [94, 1],\n    \"max_format\": [94, 1],\n    \"description\": \"BJ-MapEdit Shops\"\n  }\n}\n";
	public static final String FUNCTIONS = "function";
	public static final String FUNCTION_TAGS = "tags/function";
	public static final String BLOCK_TAGS = "tags/block";
	public static final String BOXES = "{\n  \"values\": [\n    \"minecraft:chest\",\n    \"minecraft:trapped_chest\",\n    \"minecraft:barrel\",\n    \"#minecraft:shulker_boxes\",\n    \"minecraft:ender_chest\"\n  ]\n}\n";
	public static final String BIG = "{\n  \"values\": [\n    \"minecraft:chest\",\n    \"minecraft:trapped_chest\"\n  ]\n}\n";
	public static final String ICON_NBT = "components:{\"minecraft:custom_data\":{bjshop:{}}}";
	public static final String RETURNED_ITEM = "{Item:{id:\"minecraft:stone\",count:1},Tags:[\"bjshop.ret\"]}";
	public static final String CLEAR_NAME = "execute if data block ~ ~ ~ CustomName run data modify block ~ ~ ~ CustomName set value \"\"";
	public static final String DROPPED = "execute as @e[type=minecraft:item] if items entity @s contents *[minecraft:custom_data~{bjshop:{}}] run function bjshop:dropped";

	private ShopCompat() {}

	public static String anyIcon() {
		return "*[minecraft:custom_data~{bjshop:{}}]";
	}

	public static String shopIcon(String shop) {
		return "*[minecraft:custom_data~{bjshop:{s:\"" + shop + "\"}}]";
	}

	public static String pageIcon(String shop, int page) {
		return "*[minecraft:custom_data~{bjshop:{s:\"" + shop + "\",p:" + page + "}}]";
	}

	public static String slotIcon(String shop, int page, int slot, ItemStack icon) {
		return "*[minecraft:custom_data~{bjshop:{s:\"" + shop + "\",p:" + page + ",i:" + slot + "}}]";
	}

	public static String occupied(int slot) {
		return "if items block ~ ~ ~ container." + slot + " *";
	}

	public static String missing(int slot, String icon) {
		return "unless items block ~ ~ ~ container." + slot + " " + icon;
	}

	public static String enderOccupied(int slot) {
		return "if data entity @s EnderItems[{Slot:" + slot + "b}]";
	}

	public static String enderMissing(int slot, String icon) {
		int split = icon.indexOf('{');
		return "unless data entity @s EnderItems[{Slot:" + slot + "b,tag:" + icon.substring(split) + "}]";
	}

	public static String enderIcon(int slot) {
		return "if data entity @s EnderItems[{Slot:" + slot + "b,tag:{bjshop:{}}}]";
	}

	public static void globalFiles(Collection<String> shops, Map<String, String> out) {
	}

	public static void shopFiles(String shop, List<ItemStack> icons, Map<String, String> out) {
	}

	public static ItemStack icon(ItemStack item, int count, List<Component> lore, String shop, int page, int slot) {
		ItemStack stack = item.copyWithCount(count);
		if (!lore.isEmpty()) {
			List<Component> lines = new ArrayList<>(stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
			lines.addAll(lore);
			stack.set(DataComponents.LORE, new ItemLore(lines));
		}
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
			CompoundTag mark = new CompoundTag();
			mark.putString("s", shop);
			mark.putInt("p", page);
			mark.putInt("i", slot);
			tag.put("bjshop", mark);
		});
		return stack;
	}

	public static ItemStack withGlint(ItemStack item) {
		ItemStack copy = item.copy();
		copy.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return copy;
	}

	public static ItemStack filler() {
		ItemStack stack = new ItemStack(Items.GRAY_STAINED_GLASS_PANE);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
		return stack;
	}

	public static ItemStack blankIcon(int cmd, String shop, int page, int slot) {
		ItemStack stack = new ItemStack(Items.LIGHT_GRAY_STAINED_GLASS_PANE);
		stack.set(DataComponents.MAX_STACK_SIZE, 1);
		stack.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(true, new LinkedHashSet<>()));
		if (cmd > 0) stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of((float) cmd), List.of(), List.of(), List.of()));
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
			CompoundTag mark = new CompoundTag();
			mark.putString("s", shop);
			mark.putInt("p", page);
			mark.putInt("i", slot);
			tag.put("bjshop", mark);
		});
		return stack;
	}

	public static Component customTitleComponent(ShopData shop) {
		Identifier fontId = shop.guiFont == null || shop.guiFont.isBlank() ? null : Identifier.tryParse(shop.guiFont);
		if (fontId == null) {
			return shop.title.isBlank() ? null : SectionText.toComponent(shop.title, Style.EMPTY);
		}
		MutableComponent out = Component.empty();
		out.append(Component.literal("\uE000\uE001\uE002").withStyle(Style.EMPTY.withFont(new FontDescription.Resource(fontId)).withColor(0xFFFFFF).withItalic(false)));
		if (!shop.title.isBlank()) {
			out.append(SectionText.toComponent(shop.title, Style.EMPTY.withFont(FontDescription.DEFAULT).withColor(0x404040).withItalic(false)));
		}
		return out;
	}

	public static boolean sameItem(ItemStack a, ItemStack b) {
		return ItemStack.isSameItemSameComponents(a, b);
	}

	public static String itemArg(ItemStack stack) {
		return GiveCommands.item(stack, null, true);
	}

	public static String payArg(ItemStack stack, boolean strict) {
		if (!strict) return GiveCommands.item(stack, null);
		String arg = GiveCommands.strict(stack);
		return arg != null && matches(arg, stack) ? arg : null;
	}

	private static boolean matches(String predicate, ItemStack stack) {
		var connection = Minecraft.getInstance().getConnection();
		if (connection == null) return true;
		try {
			CommandBuildContext context = CommandBuildContext.simple(connection.registryAccess(), connection.enabledFeatures());
			return ItemPredicateArgument.itemPredicate(context).parse(new StringReader(predicate)).test(stack);
		} catch (Exception e) {
			return false;
		}
	}

	public static String textArg(Component text) {
		Minecraft mc = Minecraft.getInstance();
		RegistryAccess regs = mc.level != null ? mc.level.registryAccess() : RegistryAccess.EMPTY;
		return ComponentSerialization.CODEC.encodeStart(regs.createSerializationContext(NbtOps.INSTANCE), text).getOrThrow().toString();
	}

	public static String nameNbt(Component text) {
		return textArg(text);
	}

	public static String stackSnbt(ItemStack stack) {
		Minecraft mc = Minecraft.getInstance();
		if (stack == null || stack.isEmpty() || mc.level == null) return "";
		try {
			return GiveCommands.snbt(ItemStack.CODEC.encodeStart(mc.level.registryAccess().createSerializationContext(NbtOps.INSTANCE), stack.copyWithCount(1)).getOrThrow());
		} catch (RuntimeException e) {
			return "";
		}
	}

	public static ItemStack stackFromSnbt(String snbt) {
		Minecraft mc = Minecraft.getInstance();
		if (snbt == null || snbt.isEmpty() || mc.level == null) return ItemStack.EMPTY;
		try {
			return ItemStack.CODEC.parse(mc.level.registryAccess().createSerializationContext(NbtOps.INSTANCE), TagParser.parseCompoundFully(snbt)).result().orElse(ItemStack.EMPTY);
		} catch (Exception e) {
			return ItemStack.EMPTY;
		}
	}
}
