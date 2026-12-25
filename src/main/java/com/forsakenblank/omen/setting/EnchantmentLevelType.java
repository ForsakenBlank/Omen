package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.Locale;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** An enchantment with its level on an item, typed as "sharpness 3". */
public final class EnchantmentLevelType extends SettingType<EnchantmentLevel> {
	private static final EnchantmentLevelType INSTANCE = new EnchantmentLevelType();
	/** 255 is the highest level that Minecraft can save. */
	static final WholeType LEVEL = new WholeType(1, 255);
	private static final int MOST = 64;
	public static final ListType<EnchantmentLevel> LIST = new ListType<>("enchantment_level_list", INSTANCE, MOST, EnchantmentLevel::enchantment);

	private EnchantmentLevelType() {
		super("enchantment_level");
	}

	@Override
	public EnchantmentLevel parse(String text) throws RefusedException {
		String[] parts = text.trim().toLowerCase(Locale.ROOT).split("\\s+");
		Identifier id = parts.length == 2 ? Identifier.tryParse(parts[0]) : null;

		if (id == null) {
			throw this.refuse(text);
		}

		return new EnchantmentLevel(id, LEVEL.parse(parts[1]));
	}

	@Override
	public String format(EnchantmentLevel value) {
		return value.enchantment() + " " + value.count();
	}

	@Override
	public Component describe() {
		return Text.tr("type.enchantment_level", "an enchantment and its level, such as sharpness 3");
	}
}
