package com.forsakenblank.omen.lives;

import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.log.LifeEntry;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Entries of the life log in words. People are only named the way others saw them. */
public final class LifeTexts {
	private static final int HALVES_PER_HEART = 2;

	private LifeTexts() {
	}

	public static Component describe(LifeEntry entry) {
		Component target = person(entry.target());
		Component cause = person(entry.cause());
		int amount = Math.abs(entry.amount());
		boolean gained = entry.amount() > 0;

		if (entry.hearts()) {
			Component hearts = Text.plain(hearts(amount));
			MutableComponent text = entry.kind() == LifeEntry.Kind.UNDO
				? Text.tr("lifelog.hearts_undo", "%s undid a heart change of %s", cause, target)
				: gained ? Text.tr("lifelog.hearts_more", "%s gained %s max hearts", target, hearts)
				: Text.tr("lifelog.hearts_less", "%s lost %s max hearts", target, hearts);
			return entry.kind() != LifeEntry.Kind.UNDO && !entry.cause().isNobody() ? text.append(Text.tr("lifelog.by", ", by %s", cause)) : text;
		}

		return switch (entry.kind()) {
			case DEATH -> entry.cause().isNobody()
				? Text.tr("lifelog.death", "%s died and lost a life", target)
				: Text.tr("lifelog.killed", "%s lost a life, killed by %s", target, cause);
			case GIFT -> Text.tr("lifelog.gift", "%s gave a life to %s", cause, target);
			case UNDO -> Text.tr("lifelog.undo", "%s undid a change to the lives of %s", cause, target);
			case BAN_OVER -> Text.tr("lifelog.ban_over", "%s got %s lives when the ban ended", target, amount);
			case GIVE, TAKE, SET, RESET, CHANGE -> gained
				? Text.tr("lifelog.given", "%s got %s lives, by %s", target, amount, cause)
				: Text.tr("lifelog.taken", "%s lost %s lives, by %s", target, amount, cause);
		};
	}

	/** If the real names differ from what {@link #describe} says. */
	public static boolean hidden(LifeEntry entry) {
		return entry.target().hidden() || entry.cause().hidden();
	}

	/** The real people, for those who may reveal them. */
	public static Component reveal(LifeEntry entry) {
		MutableComponent text = Component.empty();

		if (entry.target().hidden()) {
			text.append(Text.tr("lifelog.real", "%s was really %s. ", Text.value(entry.target().shown()), Text.value(entry.target().name())));
		}

		if (entry.cause().hidden()) {
			text.append(Text.tr("lifelog.real", "%s was really %s. ", Text.value(entry.cause().shown()), Text.value(entry.cause().name())));
		}

		return text;
	}

	private static Component person(LifeEntry.Person person) {
		MutableComponent name = Text.value(person.shown());
		return person.look().isEmpty() ? name : name.append(Text.muted(Text.plain(" (" + person.look() + ")")));
	}

	private static String hearts(int halves) {
		return halves % HALVES_PER_HEART == 0 ? String.valueOf(halves / HALVES_PER_HEART) : String.valueOf(halves / (double) HALVES_PER_HEART);
	}
}
