package com.forsakenblank.omen.feature;

import com.forsakenblank.omen.permission.Levels;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.item.Item;

import org.jspecify.annotations.Nullable;

/** The description of a feature. Commands, permissions, settings pages and the UI are all made from it. */
public final class FeatureInfo {
	final String id;
	final String name;
	final Item icon;
	final List<FeatureOption<?>> options = new ArrayList<>();
	String description = "";
	int levels = 1;
	int defaultLevel = 1;
	boolean needsClient;
	boolean debuffs = true;
	@Nullable String command;

	private FeatureInfo(String id, String name, Item icon) {
		if (!id.matches("[a-z0-9_]+") || id.equals("all")) {
			throw new IllegalArgumentException("Bad feature ID " + id);
		}

		this.id = id;
		this.name = name;
		this.icon = icon;
	}

	public static FeatureInfo of(String id, String name, Item icon) {
		return new FeatureInfo(id, name, icon);
	}

	public FeatureInfo describe(String description) {
		this.description = description;
		return this;
	}

	/** @param defaultLevel the level that is used when none is given */
	public FeatureInfo levels(int levels, int defaultLevel) {
		if (levels < 1 || levels > Levels.MAX || defaultLevel < 1 || defaultLevel > levels) {
			throw new IllegalArgumentException("Bad levels for " + this.id);
		}

		this.levels = levels;
		this.defaultLevel = defaultLevel;
		return this;
	}

	/** Only works for players who have Omen on their own game. */
	public FeatureInfo needsClient() {
		this.needsClient = true;
		return this;
	}

	/** Leaves out the debuff settings, for things that are never activated. */
	public FeatureInfo noDebuffs() {
		this.debuffs = false;
		return this;
	}

	/** A short command such as {@code /cloak}, next to {@code /omen use cloak}. */
	public FeatureInfo command(String command) {
		this.command = command;
		return this;
	}

	/** Something that can be typed after the level, in this order. */
	public FeatureInfo option(FeatureOption<?> option) {
		this.options.add(option);
		return this;
	}
}
