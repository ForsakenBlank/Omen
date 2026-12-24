package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.Text;

import java.util.function.Consumer;

import net.minecraft.network.chat.Component;

/** The definition of one setting. Its values are kept by {@link SettingService}. */
public final class Setting<T> {
	private final SettingGroup group;
	private final String key;
	private final SettingType<T> type;
	private final T defaultValue;
	private final String name;
	private final String description;
	private final boolean gameWide;
	private final Consumer<OmenServer> onChange;

	private Setting(SettingGroup group, Builder<T> builder) {
		this.group = group;
		this.key = builder.key;
		this.type = builder.type;
		this.defaultValue = builder.defaultValue;
		this.name = builder.name;
		this.description = builder.description;
		this.gameWide = builder.gameWide;
		this.onChange = builder.onChange;
	}

	public static <T> Builder<T> of(String key, SettingType<T> type, T defaultValue) {
		return new Builder<>(key, type, defaultValue);
	}

	/** The full ID, such as {@code client_mode.mode}. */
	public String id() {
		return this.group.page().id() + "." + this.key;
	}

	/** The part of the ID after the page. */
	public String key() {
		return this.key;
	}

	public SettingGroup group() {
		return this.group;
	}

	public SettingPage page() {
		return this.group.page();
	}

	public SettingType<T> type() {
		return this.type;
	}

	public T defaultValue() {
		return this.defaultValue;
	}

	public Component name() {
		return Text.tr("setting." + this.id(), this.name);
	}

	public Component description() {
		return Text.tr("setting." + this.id() + ".description", this.description);
	}

	/** Changes the game for everyone, so it cannot differ per role or player. */
	public boolean gameWide() {
		return this.gameWide;
	}

	void changed(OmenServer omen) {
		this.onChange.accept(omen);
	}

	@Override
	public String toString() {
		return this.id();
	}

	public static final class Builder<T> {
		private final String key;
		private final SettingType<T> type;
		private final T defaultValue;
		private String name;
		private String description = "";
		private boolean gameWide;
		private Consumer<OmenServer> onChange = omen -> { };

		private Builder(String key, SettingType<T> type, T defaultValue) {
			this.key = key;
			this.type = type;
			this.defaultValue = defaultValue;
			this.name = key;
		}

		public Builder<T> name(String name) {
			this.name = name;
			return this;
		}

		public Builder<T> describe(String description) {
			this.description = description;
			return this;
		}

		public Builder<T> gameWide() {
			this.gameWide = true;
			return this;
		}

		/** Runs on the server thread after the value changed for anyone. */
		public Builder<T> onChange(Consumer<OmenServer> onChange) {
			this.onChange = onChange;
			return this;
		}

		Setting<T> build(SettingGroup group) {
			return new Setting<>(group, this);
		}
	}
}
