package com.forsakenblank.omen.rules;

import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.data.JsonFile;
import com.forsakenblank.omen.data.Savable;
import com.forsakenblank.omen.messages.Announcements;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.setting.DurationType;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;

/**
 * RUL-11: the world border of Minecraft, with stages that follow each other. Minecraft moves and saves the border itself, and
 * this only says when the next stage starts. The time only runs while the server does.
 */
public final class Border implements Savable {
	private static final int TICKS_PER_SECOND = 20;
	private static final int MILLISECONDS_PER_TICK = 50;
	private static final int SAVE_INTERVAL = 600;
	/** When a stage is announced before it starts, in ticks. */
	private static final int WARNING = 60 * TICKS_PER_SECOND;

	private final OmenServer omen;
	private final JsonFile file;
	/** What still has to happen, with the next one first. A copy, so that changing the setting does not mix up what is going on. */
	private final List<BorderStage> stages = new ArrayList<>();
	/** How many stages there were when they were started. */
	private int total;
	/** Ticks until the next stage starts. */
	private long wait;
	/** Ticks until the border has the size of the stage that started last. The next wait comes after that. */
	private long moving;
	private boolean running;

	public Border(OmenServer omen) {
		this.omen = omen;
		this.file = new JsonFile(omen.folder.resolve("border.json"), List.of(), omen.io, omen.problems);
		JsonObject json = this.file.load();

		if (json != null) {
			try {
				for (JsonElement stage : json.getAsJsonArray("stages")) {
					this.stages.add(BorderStageType.INSTANCE.fromJson(stage));
				}

				this.total = json.get("total").getAsInt();
				this.wait = json.get("wait").getAsLong();
				this.moving = json.get("moving").getAsLong();
				this.running = json.get("running").getAsBoolean();
			} catch (RefusedException | RuntimeException e) {
				this.clear();
				this.file.keepBroken();
			}
		}
	}

	private void clear() {
		this.stages.clear();
		this.total = 0;
		this.wait = 0;
		this.moving = 0;
		this.running = false;
	}

	private static long ticks(long milliseconds) {
		return milliseconds / MILLISECONDS_PER_TICK;
	}

	// What it is like now

	/** The border of the Overworld. */
	public WorldBorder main() {
		return this.omen.server.overworld().getWorldBorder();
	}

	/** In milliseconds, until the border stops moving. */
	public long movingFor() {
		return this.main().getLerpTime() * MILLISECONDS_PER_TICK;
	}

	public boolean isRunning() {
		return this.running;
	}

	/** The number of the stage that comes next or that is going on, starting at 1. */
	public int stage() {
		return this.total - this.stages.size() + (this.moving > 0 ? 0 : 1);
	}

	public int total() {
		return this.total;
	}

	/** In milliseconds, until the next stage starts. */
	public long untilNext() {
		return this.stages.isEmpty() ? 0 : (this.moving + this.wait) * MILLISECONDS_PER_TICK;
	}

	// Changing it

	private List<ServerLevel> worlds() {
		if (!this.omen.settings.get(RuleSettings.BORDER_EVERYWHERE)) {
			return List.of(this.omen.server.overworld());
		}

		List<ServerLevel> levels = new ArrayList<>();
		this.omen.server.getAllLevels().forEach(levels::add);
		return levels;
	}

	private void resize(int size, long ticks) {
		for (ServerLevel level : this.worlds()) {
			WorldBorder border = level.getWorldBorder();

			if (ticks > 0) {
				border.lerpSizeBetween(border.getSize(), size, ticks, level.getGameTime());
			} else {
				border.setSize(size);
			}
		}
	}

	/** Changes the size now. Stages that are running stop, because they would change it again. */
	public void size(Actor actor, int size, long milliseconds) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.BORDER);
		String before = this.sizeText();
		boolean wasRunning = this.running;
		this.clear();
		this.resize(size, ticks(milliseconds));
		this.changed();
		this.omen.audit.record(actor, wasRunning ? "world border size, stages stopped" : "world border size", "world border", before,
			size + (milliseconds == 0 ? "" : " in " + DurationType.text(milliseconds)));
	}

	private String sizeText() {
		return String.valueOf(Math.round(this.main().getSize()));
	}

	/** The middle in blocks of the Overworld. The Nether gets the matching place, and the End keeps its island in the middle. */
	public void centre(Actor actor, int x, int z) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.BORDER);
		WorldBorder main = this.main();
		String before = Math.round(main.getCenterX()) + " " + Math.round(main.getCenterZ());

		for (ServerLevel level : this.worlds()) {
			if (level.dimension() != Level.END) {
				double scale = level.dimensionType().coordinateScale();
				level.getWorldBorder().setCenter(x / scale, z / scale);
			}
		}

		this.changed();
		this.omen.audit.record(actor, "world border centre", "world border", before, x + " " + z);
	}

	/** Starts with the first stage of the setting, also when they are running already. */
	public void start(Actor actor) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.BORDER);
		List<BorderStage> planned = this.omen.settings.get(RuleSettings.BORDER_STAGES);

		if (planned.isEmpty()) {
			throw new RefusedException(Text.tr("border.no_stages", "There are no stages yet. Add them in the settings under World and dimensions."));
		}

		this.clear();
		this.stages.addAll(planned);
		this.total = planned.size();
		this.wait = ticks(planned.getFirst().delay());
		this.running = true;
		this.changed();
		this.omen.audit.record(actor, "world border stages start", "world border", this.sizeText(), planned.size() + " stages");

		if (this.wait > WARNING) {
			this.announce(Text.tr("border.will_change", "The world border changes to %s blocks in %s.", planned.getFirst().size(), DurationType.text(planned.getFirst().delay())));
		}
	}

	/** Stops the stages, and leaves the border where it is now. */
	public void stop(Actor actor) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.BORDER);

		if (!this.running && this.main().getLerpTime() <= 0) {
			throw new RefusedException(Text.tr("border.not_moving", "The world border does not move right now, and no stages are running."));
		}

		for (ServerLevel level : this.worlds()) {
			level.getWorldBorder().setSize(level.getWorldBorder().getSize());
		}

		this.clear();
		this.changed();
		this.omen.audit.record(actor, "world border stop", "world border", "", this.sizeText());
	}

	private void changed() {
		this.omen.saves.changed(this);
		this.omen.views.changed();
	}

	public void tick() {
		if (!this.running) {
			return;
		}

		if (this.omen.scheduler.now() % SAVE_INTERVAL == 0) {
			this.omen.saves.changed(this);
		}

		if (this.omen.scheduler.now() % TICKS_PER_SECOND == 0) {
			// The page in the UI counts along.
			this.omen.views.changed();
		}

		if (this.moving > 0) {
			this.moving--;

			if (this.moving == 0 && this.stages.isEmpty()) {
				this.finish();
			}

			return;
		}

		if (this.wait == WARNING) {
			this.announce(Text.tr("border.will_change", "The world border changes to %s blocks in %s.", this.stages.getFirst().size(), DurationType.text((long) WARNING * MILLISECONDS_PER_TICK)));
		}

		if (this.wait > 0) {
			this.wait--;
			return;
		}

		BorderStage stage = this.stages.removeFirst();
		boolean shrinks = stage.size() < this.main().getSize();
		this.moving = ticks(stage.time());
		this.wait = this.stages.isEmpty() ? 0 : ticks(this.stages.getFirst().delay());
		this.resize(stage.size(), this.moving);

		if (this.moving == 0) {
			this.announce(Text.tr("border.changed", "The world border is %s blocks wide now.", stage.size()));
		} else {
			this.announce(shrinks
				? Text.tr("border.shrinks", "The world border shrinks to %s blocks in %s.", stage.size(), DurationType.text(stage.time()))
				: Text.tr("border.grows", "The world border grows to %s blocks in %s.", stage.size(), DurationType.text(stage.time())));
		}

		if (this.moving == 0 && this.stages.isEmpty()) {
			this.finish();
		} else {
			this.changed();
		}
	}

	private void finish() {
		this.clear();
		this.changed();
		this.announce(Text.tr("border.done", "The world border has reached its last size."));
	}

	private void announce(MutableComponent text) {
		if (this.omen.settings.get(RuleSettings.ANNOUNCE_BORDER)) {
			Announcements.send(this.omen, text.withStyle(ChatFormatting.GOLD), SoundEvents.NOTE_BLOCK_BELL.value(), 1);
		}
	}

	/** Keeps the exact time. */
	public void stopping() {
		if (this.running) {
			this.omen.saves.changed(this);
		}
	}

	@Override
	public void save() {
		JsonArray left = new JsonArray();
		this.stages.forEach(stage -> left.add(BorderStageType.INSTANCE.toJson(stage)));
		JsonObject json = new JsonObject();
		json.add("stages", left);
		json.addProperty("total", this.total);
		json.addProperty("wait", this.wait);
		json.addProperty("moving", this.moving);
		json.addProperty("running", this.running);
		this.file.save(json);
	}
}
