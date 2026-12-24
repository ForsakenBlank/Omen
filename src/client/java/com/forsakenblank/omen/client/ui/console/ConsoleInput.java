package com.forsakenblank.omen.client.ui.console;

import com.forsakenblank.omen.client.console.CommandLine;
import com.forsakenblank.omen.client.console.Console;
import com.forsakenblank.omen.client.state.ClientData;
import com.forsakenblank.omen.client.ui.widget.TextField;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.RunPayload;

import java.util.List;

import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** Where commands are typed. Enter runs it, Tab fills in a suggestion and the up arrow brings back older commands. */
public final class ConsoleInput extends TextField {
	private final Runnable afterRun;
	private @Nullable Component help;
	/** How many commands back the shown one is. 0 is what the player is typing now. */
	private int back;
	private String unsent = "";

	public ConsoleInput(Runnable afterRun) {
		super(Text.tr("ui.console.input", "Command"), RunPayload.MAX_LENGTH);
		this.afterRun = afterRun;
		this.placeholder(Text.tr("ui.console.placeholder", "Type a command"));
		this.suggest(CommandLine::suggest, false);
		this.onEdit(() -> this.help = CommandLine.help(this.getValue()));
	}

	/** What can be typed next, or null. */
	@Nullable Component help() {
		return this.help;
	}

	/** Puts a command here without running it. */
	public void fill(String command) {
		this.setQuietly(command);
		this.back = 0;
	}

	private void moveInHistory(int step) {
		List<String> history = ClientData.HISTORY;
		int target = Math.clamp(this.back + step, 0, history.size());

		if (target == this.back) {
			return;
		}

		if (this.back == 0) {
			this.unsent = this.getValue();
		}

		this.back = target;
		this.setQuietly(target == 0 ? this.unsent : history.get(history.size() - target));
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isConfirmation()) {
			String command = this.getValue();
			this.fill("");
			Console.type(command);
			this.afterRun.run();
			return true;
		}

		if (event.isUp() || event.isDown()) {
			this.moveInHistory(event.isUp() ? 1 : -1);
			return true;
		}

		if (event.isCycleFocus() && !event.hasShiftDown() && !this.getValue().isBlank() && this.suggester() != null) {
			this.suggester().ask();
			return true;
		}

		return super.keyPressed(event);
	}
}
