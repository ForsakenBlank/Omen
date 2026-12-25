package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;

/** Several lines of text, typed with | in between. "none" is no line at all. */
public final class LinesType extends SettingType<List<String>> {
	private static final String EMPTY = "none";
	private static final String BETWEEN = "|";

	public final int maxLines;
	public final int maxLength;

	public LinesType(int maxLines, int maxLength) {
		super("lines");
		this.maxLines = maxLines;
		this.maxLength = maxLength;
	}

	@Override
	public List<String> parse(String text) throws RefusedException {
		if (text.isBlank() || text.trim().equalsIgnoreCase(EMPTY)) {
			return List.of();
		}

		List<String> lines = new ArrayList<>();

		for (String line : text.split("\\|", -1)) {
			lines.add(line.trim());
		}

		return this.check(lines);
	}

	public List<String> check(List<String> lines) throws RefusedException {
		if (lines.size() > this.maxLines) {
			throw this.refuse(this.format(lines));
		}

		for (String line : lines) {
			if (line.length() > this.maxLength || line.contains(BETWEEN) || !line.equals(StringUtil.filterText(line))) {
				throw this.refuse(line);
			}
		}

		return List.copyOf(lines);
	}

	/** The most that can be typed. */
	public int longest() {
		return this.maxLines * (this.maxLength + 3);
	}

	@Override
	public String format(List<String> value) {
		return value.isEmpty() ? EMPTY : String.join(" | ", value);
	}

	@Override
	public Component describe() {
		return Text.tr("type.lines", "none, or at most %s lines of text with | in between, each with at most %s characters", this.maxLines, this.maxLength);
	}

	@Override
	public JsonElement toJson(List<String> value) {
		JsonArray array = new JsonArray();
		value.forEach(array::add);
		return array;
	}

	@Override
	public List<String> fromJson(JsonElement json) throws RefusedException {
		if (!json.isJsonArray()) {
			throw this.refuse(json.toString());
		}

		List<String> lines = new ArrayList<>();
		json.getAsJsonArray().forEach(line -> lines.add(line.getAsString()));
		return this.check(lines);
	}
}
