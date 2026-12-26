package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * How many null members of which kind.
 *
 * @param soldiers the basic ones
 * @param styles   how many soldiers have each of the other styles. Those that are not in there are 0
 */
public record NullForce(int soldiers, int commanders, Map<NullStyle, Integer> styles) {
	/** Nobody at all. */
	public static final NullForce NOBODY = new NullForce(0, 0, Map.of());

	public NullForce {
		Map<NullStyle, Integer> all = new EnumMap<>(NullStyle.class);
		styles.forEach((style, count) -> {
			if (count > 0 && style != NullStyle.BASIC) {
				all.put(style, count);
			}
		});
		styles = Collections.unmodifiableMap(all);
	}

	public int of(NullStyle style) {
		return style == NullStyle.BASIC ? this.soldiers : this.styles.getOrDefault(style, 0);
	}

	/** Everyone who is no commander. */
	public int allSoldiers() {
		return this.soldiers + this.styled();
	}

	/** Those with a style that is not the basic one. */
	public int styled() {
		return this.styles.values().stream().mapToInt(Integer::intValue).sum();
	}

	public int size() {
		return this.allSoldiers() + this.commanders;
	}

	public NullForce withCommanders(int count) {
		return new NullForce(this.soldiers, count, this.styles);
	}

	/** The style of every soldier, as many as there is room for. Those with a style come first, one of each after the other. */
	List<NullStyle> line(int room) {
		List<NullStyle> line = new ArrayList<>();
		Map<NullStyle, Integer> left = new EnumMap<>(NullStyle.class);
		left.putAll(this.styles);

		while (!left.isEmpty() && line.size() < room) {
			for (NullStyle style : NullStyle.SPECIAL) {
				if (left.containsKey(style) && line.size() < room) {
					line.add(style);
					left.computeIfPresent(style, (key, count) -> count > 1 ? count - 1 : null);
				}
			}
		}

		for (int i = 0; i < this.soldiers && line.size() < room; i++) {
			line.add(NullStyle.BASIC);
		}

		return line;
	}

	/** Such as "10 Soldier, 2 Diver, 1 Commander". */
	public Component describe() {
		MutableComponent text = Component.empty();

		for (NullStyle style : NullStyle.values()) {
			append(text, this.of(style), style == NullStyle.BASIC ? NullRank.SOLDIER.displayName() : style.displayName());
		}

		append(text, this.commanders, NullRank.COMMANDER.displayName());
		return text.getSiblings().isEmpty() ? Text.tr("null.no_leader", "nobody") : text;
	}

	private static void append(MutableComponent text, int count, Component name) {
		if (count > 0) {
			text.append(text.getSiblings().isEmpty() ? "" : ", ").append(count + " ").append(name);
		}
	}

	/** For logs. */
	String note() {
		StringBuilder text = new StringBuilder(this.soldiers + " soldiers and " + this.commanders + " commanders");
		this.styles.forEach((style, count) -> text.append(", ").append(count).append(' ').append(style.id()));
		return text.toString();
	}

	/** @param styles as in {@link StyleAmountType#LIST}, such as "diver 2, archer 1" */
	public static NullForce read(int soldiers, int commanders, String styles) throws RefusedException {
		Map<NullStyle, Integer> all = new EnumMap<>(NullStyle.class);

		for (StyleAmountType.StyleAmount amount : StyleAmountType.LIST.parse(styles)) {
			all.put(amount.style(), amount.count());
		}

		return new NullForce(soldiers, commanders, all);
	}
}
