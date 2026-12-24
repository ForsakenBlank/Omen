package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.math.BigDecimal;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import net.minecraft.network.chat.Component;

public final class DecimalType extends SettingType<Double> {
	public final double min;
	public final double max;

	public DecimalType(double min, double max) {
		super("decimal");
		this.min = min;
		this.max = max;
	}

	@Override
	public Double parse(String text) throws RefusedException {
		double value;

		try {
			value = Double.parseDouble(text.trim().replace(',', '.'));
		} catch (NumberFormatException e) {
			throw this.refuse(text);
		}

		// Written this way around so that NaN is refused too.
		if (!(value >= this.min && value <= this.max)) {
			throw this.refuse(text);
		}

		return value;
	}

	@Override
	public String format(Double value) {
		BigDecimal decimal = BigDecimal.valueOf(value).stripTrailingZeros();
		return decimal.toPlainString();
	}

	@Override
	public Component describe() {
		return Text.tr("type.decimal", "a number from %s to %s", this.format(this.min), this.format(this.max));
	}

	@Override
	public JsonElement toJson(Double value) {
		return new JsonPrimitive(value);
	}
}
