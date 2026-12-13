package cn.erindax.bjmapedit.client.widget;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class EntityAttrs {
	private EntityAttrs() {}

	public record Attr(String id, String label, double def, double min, double max) {}

	private static final List<String> FIRST = List.of(
		"max_health", "movement_speed", "armor", "armor_toughness", "attack_damage", "attack_knockback",
		"attack_speed", "knockback_resistance", "follow_range", "scale", "step_height", "jump_strength",
		"gravity", "safe_fall_distance", "fall_damage_multiplier", "flying_speed"
	);

	public static String maxHealthId() {
		return "minecraft:generic.max_health";
	}

	@SuppressWarnings("unchecked")
	public static List<Attr> forType(EntityType<?> type) {
		List<Attr> out = new ArrayList<>();
		if (type == null) return out;
		AttributeSupplier sup;
		try {
			if (!DefaultAttributes.hasSupplier(type)) return out;
			sup = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
		} catch (Throwable e) {
			return out;
		}
		for (Attribute a : BuiltInRegistries.ATTRIBUTE) {
			try {
				Holder<Attribute> h = BuiltInRegistries.ATTRIBUTE.wrapAsHolder(a);
				if (!sup.hasAttribute(h)) continue;
				var key = BuiltInRegistries.ATTRIBUTE.getKey(a);
				if (key == null) continue;
				double min = Double.NEGATIVE_INFINITY;
				double max = Double.POSITIVE_INFINITY;
				if (a instanceof RangedAttribute r) {
					min = r.getMinValue();
					max = r.getMaxValue();
				}
				out.add(new Attr(key.toString(), Component.translatable(a.getDescriptionId()).getString(), sup.getBaseValue(h), min, max));
			} catch (Throwable ignored) {
			}
		}
		out.sort(Comparator.comparingInt((Attr x) -> rank(x.id())).thenComparing(Attr::id));
		return out;
	}

	private static int rank(String id) {
		String s = id.substring(id.indexOf(':') + 1);
		s = s.substring(s.lastIndexOf('.') + 1);
		int i = FIRST.indexOf(s);
		return i < 0 ? FIRST.size() : i;
	}

	public static String toNbt(Map<String, Double> values) {
		StringBuilder sb = new StringBuilder("attributes:[");
		boolean first = true;
		for (Map.Entry<String, Double> e : values.entrySet()) {
			if (!first) sb.append(",");
			first = false;
			sb.append("{id:\"").append(e.getKey()).append("\",base:").append(BigDecimal.valueOf(e.getValue()).toPlainString()).append("d}");
		}
		return sb.append("]").toString();
	}

	public static String fmt(double v) {
		if (Double.isNaN(v)) return "?";
		if (Double.isInfinite(v) || Math.abs(v) >= 1.0E15) return v > 0 ? "∞" : "-∞";
		String s = BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
		return s.equals("-0") ? "0" : s;
	}
}
