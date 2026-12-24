package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import net.minecraft.network.chat.Component;

public final class WholeType extends SettingType<Integer> {
	public final int min;
	public final int max;

	public WholeType(int min, int max) {
		super("whole");
		this.min = min;
		this.max = max;
	}

	@Override
	public Integer parse(String text) throws RefusedException {
		int value;

		try {
			value = Integer.parseInt(text.trim());
		} catch (NumberFormatException e) {
			throw this.refuse(text);
		}

		if (value < this.min || value > this.max) {
			throw this.refuse(text);
		}

		return value;
	}

	@Override
	public String format(Integer value) {
		return Integer.toString(value);
	}

	@Override
	public Component describe() {
		return Text.tr("type.whole", "a whole number from %s to %s", this.min, this.max);
	}

	@Override
	public JsonElement toJson(Integer value) {
		return new JsonPrimitive(value);
	}
}
