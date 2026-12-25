package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.client.state.ClientState;
import com.forsakenblank.omen.client.state.Watching;
import com.forsakenblank.omen.client.ui.Area;
import com.forsakenblank.omen.client.ui.Theme;
import com.forsakenblank.omen.client.ui.tab.Tab;
import com.forsakenblank.omen.client.ui.widget.Label;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

import org.jspecify.annotations.Nullable;

/** A page about something on the server. It follows along with every change while it is open. */
abstract class ViewPage<V extends View> extends Tab {
	private final Class<V> type;
	private final Label message = this.add(new Label(Component.empty()));
	/** The last thing the server sent, also when that was a refusal. */
	private @Nullable View received;
	private @Nullable V view;

	protected ViewPage(Component name, Item icon, Class<V> type) {
		super(name, icon);
		this.type = type;
	}

	/** Asks the server for what this page shows. */
	protected abstract void watch();

	/** Shows what the server sent, for the first time or after a change. */
	protected abstract void show(V view);

	protected abstract void arrangeBody(Area area);

	/** What is shown now, or null while nothing came in yet. */
	protected final @Nullable V view() {
		return this.view;
	}

	/** What is shown instead during a preview, or null when this page shows nothing then. */
	protected @Nullable V previewView() {
		return null;
	}

	@Override
	public void opened() {
		this.received = null;
		this.view = null;

		// The server would send what this player may see, and not what the previewed one may.
		if (ClientState.previewing()) {
			Watching.stop();
			V shown = this.previewView();

			if (shown == null) {
				this.say(Text.tr("ui.preview.hidden", "They can open this page. A preview does not show what is on it."), Theme.textMuted());
			} else {
				this.view = shown;
				this.setBody(true);
				this.show(shown);
				this.arrange();
			}

			return;
		}

		this.say(Text.tr("ui.loading", "Asking the server..."), Theme.textMuted());
		this.watch();
	}

	@Override
	public void closed() {
		Watching.stop();
	}

	@Override
	public void tick() {
		super.tick();

		if (ClientState.previewing()) {
			return;
		}

		View now = Watching.view();

		// While waiting for the next page of something, the old one stays.
		if (now == null || now == this.received) {
			return;
		}

		this.received = now;

		if (this.type.isInstance(now)) {
			this.view = this.type.cast(now);
			this.setBody(true);
			this.show(this.view);
			this.arrange();
		} else if (now instanceof View.Refused refused) {
			this.view = null;
			this.say(refused.reason(), Theme.bad());
		}
	}

	/** Shows a message instead of everything else. */
	private void say(Component text, int colour) {
		this.message.setMessage(text);
		this.message.colour(colour);
		this.setBody(false);
		this.arrange();
	}

	private void setBody(boolean visible) {
		this.children().forEach(child -> child.visible = visible != (child == this.message));
	}

	@Override
	protected final void arrange() {
		Area area = this.area();
		put(this.message, area.x(), area.y(), area.width(), this.message.heightFor(area.width()));
		this.arrangeBody(area);
	}
}
