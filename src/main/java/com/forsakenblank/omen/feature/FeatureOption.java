package com.forsakenblank.omen.feature;

import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.SettingType;

import net.minecraft.network.chat.Component;

/** Something a feature is told when it is used, such as a target. */
public record FeatureOption<T>(String id, String label, SettingType<T> type, boolean required) {
	public Component displayName() {
		return Text.tr("option." + this.id, this.label);
	}
}
