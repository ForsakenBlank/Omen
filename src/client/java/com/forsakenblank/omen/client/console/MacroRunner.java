package com.forsakenblank.omen.client.console;

import com.forsakenblank.omen.client.OmenKeys;
import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Macro;
import com.forsakenblank.omen.client.state.Quick;
import com.forsakenblank.omen.client.ui.layer.UiScreen;
import com.forsakenblank.omen.core.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** Runs the commands of macros one after another. The time stands still while the world is paused. */
public final class MacroRunner {
	private static final int MILLISECONDS_PER_TICK = 50;
	/** Ticks between two commands at least, for all macros together. The server refuses commands that come faster for long. */
	private static final int LEAST_WAIT = 4;

	private static final List<Run> RUNNING = new ArrayList<>();
	/** Ticks until the next command may be sent. */
	private static int cooldown;

	private MacroRunner() {
	}

	/** A macro that is running. It goes on as it was when it started, also when the player changes it meanwhile. */
	public static final class Run {
		private final Macro macro;
		private final List<Macro.Step> steps;
		private int next;
		private long ticksLeft;

		private Run(Macro macro) {
			this.macro = macro;
			this.steps = macro.steps;
		}

		public Macro macro() {
			return this.macro;
		}

		/** How many commands were sent, such as 2/5. */
		public String progress() {
			return this.next + "/" + this.steps.size();
		}

		/** Milliseconds until the next command. */
		public long timeLeft() {
			return this.ticksLeft * MILLISECONDS_PER_TICK;
		}
	}

	/** Starts a macro, or stops it when it is running already. */
	public static void toggle(Macro macro) {
		Run running = runOf(macro);

		if (running != null) {
			RUNNING.remove(running);
			say(Text.tr("ui.macro.stopped", "Stopped %s.", macro.displayName()));
		} else if (!macro.steps.isEmpty()) {
			RUNNING.add(new Run(macro));

			if (macro.steps.size() > 1) {
				say(Text.tr("ui.macro.started", "Running %s. Press %s to stop it.", macro.displayName(), OmenKeys.stopMacros().getTranslatedKeyMessage()));
			}
		}
	}

	/** Gives false when nothing was running. */
	public static boolean stopAll() {
		if (RUNNING.isEmpty()) {
			return false;
		}

		RUNNING.clear();
		say(Text.tr("ui.macro.stopped_all", "Stopped every macro."));
		return true;
	}

	/** The player left the world. */
	public static void clear() {
		RUNNING.clear();
	}

	public static List<Run> running() {
		return Collections.unmodifiableList(RUNNING);
	}

	public static @Nullable Run runOf(Macro macro) {
		for (Run run : RUNNING) {
			if (run.macro == macro) {
				return run;
			}
		}

		return null;
	}

	public static void tick(Minecraft minecraft) {
		if (cooldown > 0) {
			cooldown--;
		}

		if (RUNNING.isEmpty()) {
			return;
		}

		if (minecraft.getConnection() == null || minecraft.player == null) {
			clear();
			return;
		}

		// Nothing can be sent in a preview, so macros wait for the end of it.
		if (minecraft.isPaused() || ClientState.previewing()) {
			return;
		}

		RUNNING.forEach(run -> run.ticksLeft = Math.max(0, run.ticksLeft - 1));

		if (cooldown > 0) {
			return;
		}

		for (Run run : List.copyOf(RUNNING)) {
			if (run.ticksLeft == 0) {
				send(run);
				return;
			}
		}
	}

	private static void send(Run run) {
		Macro.Step step = run.steps.get(run.next++);
		run.ticksLeft = Math.ceilDiv(step.pause(), MILLISECONDS_PER_TICK);
		cooldown = LEAST_WAIT;
		RUNNING.remove(run);

		if (run.next < run.steps.size()) {
			// At the end, so that every macro gets its turn.
			RUNNING.add(run);
		}

		Quick.without(() -> Console.run(step.command()));
	}

	private static void say(Component message) {
		UiScreen screen = UiScreen.current();
		Minecraft minecraft = Minecraft.getInstance();

		if (screen != null) {
			screen.notice(message);
		} else if (minecraft.player != null) {
			minecraft.player.displayClientMessage(message, true);
		}
	}
}
