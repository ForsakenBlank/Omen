package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;

public final class TextType extends SettingType<String> {
	public final int maxLength;

	public TextType(int maxLength) {
		super("text");
		this.maxLength = maxLength;
	}

	@Override
	public String parse(String text) throws RefusedException {
		if (text.length() > this.maxLength || !text.equals(StringUtil.filterText(text))) {
			throw this.refuse(text);
		}

		return text;
	}

	@Override
	public String format(String value) {
		return value;
	}

	@Override
	public Component describe() {
		return Text.tr("type.text", "text of at most %s characters", this.maxLength);
	}
}
