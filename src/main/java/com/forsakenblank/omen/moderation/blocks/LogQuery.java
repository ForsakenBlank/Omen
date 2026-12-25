package com.forsakenblank.omen.moderation.blocks;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.log.BlockEntry;
import com.forsakenblank.omen.log.LogArea;
import com.forsakenblank.omen.moderation.ModerationSettings;
import com.forsakenblank.omen.setting.DurationType;

import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * What someone wants to see of the block and chest logs. Can be written as a text, so that the UI can ask for it.
 *
 * @param radius blocks to each side, or -1 for only this block
 * @param player only what this player did, by name or UUID, or empty for everyone
 * @param time   how far back in milliseconds, or 0 for everything
 */
public record LogQuery(ResourceKey<Level> world, BlockPos pos, int radius, String player, long time) {
	public static final int ONLY_BLOCK = -1;
	public static final DurationType TIME = DurationType.upToDays(365);
	private static final String NOTHING = "-";
	private static final int PARTS = 7;

	/** The same with other filters. */
	public LogQuery with(String player, long time) {
		return new LogQuery(this.world, this.pos, this.radius, player, time);
	}

	public String write() {
		return this.world.identifier() + " " + this.pos.getX() + " " + this.pos.getY() + " " + this.pos.getZ() + " " + this.radius + " "
			+ this.time + " " + (this.player.isBlank() ? NOTHING : this.player.trim().replace(' ', '_'));
	}

	public static LogQuery read(String text) throws RefusedException {
		String[] parts = text.split(" ");
		Identifier world = Identifier.tryParse(parts[0]);

		try {
			if (parts.length == PARTS && world != null) {
				int radius = Math.clamp(Integer.parseInt(parts[4]), ONLY_BLOCK, ModerationSettings.WIDEST);
				return new LogQuery(ResourceKey.create(Registries.DIMENSION, world),
					new BlockPos(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3])),
					radius, parts[6].equals(NOTHING) ? "" : parts[6], Math.max(0, Long.parseLong(parts[5])));
			}
		} catch (NumberFormatException e) {
			// The same answer as for everything else that is wrong with it.
		}

		throw new RefusedException(Text.tr("blocklog.bad_query", "This cannot be looked up."));
	}

	LogArea area() {
		long since = this.time == 0 ? 0 : System.currentTimeMillis() - this.time;
		return LogArea.around(this.world, this.pos, Math.max(0, this.radius), since);
	}

	/** @param reveals if the reader may know who was hidden. Otherwise searching for them must not find those entries */
	Predicate<BlockEntry> filter(boolean reveals) {
		return entry -> (this.radius != ONLY_BLOCK || entry.pos().equals(this.pos))
			&& (this.player.isEmpty() || entry.isBy(this.player) && (reveals || !entry.who().hidden()));
	}
}
