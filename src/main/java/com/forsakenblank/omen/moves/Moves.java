package com.forsakenblank.omen.moves;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.bot.brain.Belt;
import com.forsakenblank.omen.bot.motion.Motion;
import com.forsakenblank.omen.bot.motion.Need;
import com.forsakenblank.omen.bot.motion.Routine;
import com.forsakenblank.omen.core.Actor;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.features.dummy.Dummy;
import com.forsakenblank.omen.movement.MovementService;
import com.forsakenblank.omen.null_army.NullBossSettings;
import com.forsakenblank.omen.null_army.NullGear;
import com.forsakenblank.omen.null_army.NullKit;
import com.forsakenblank.omen.null_army.NullMember;
import com.forsakenblank.omen.null_army.NullSettings;
import com.forsakenblank.omen.null_army.NullSight;
import com.forsakenblank.omen.null_army.NullStyle;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/** NUL-17: recording moves, trying them out, and which null member may use which one. The moves themselves are in {@link #saved}. */
public final class Moves {
	/** How far away someone can be to record a move with them, or to try one. */
	private static final double WITHIN = 48;
	private static final int SHOW_EVERY = 4;
	private static final int MOST_TRIALS = 5;

	private final OmenServer omen;
	public final MoveStore saved;
	/** By the admin who records. */
	private final Map<UUID, MoveRecorder> recorders = new HashMap<>();
	private final List<MoveTrial> trials = new ArrayList<>();
	/** What everyone has from the start, only for this tick. */
	private final Map<String, List<ItemStack>> carried = new HashMap<>();
	private long carriedAt = -1;

	public Moves(OmenServer omen) {
		this.omen = omen;
		this.saved = new MoveStore(omen);
	}

	/** Call this while the game starts, after everything that can refuse a click or a hit. */
	public static void register() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			MoveRecorder recorder = player instanceof ServerPlayer admin ? recorder(admin) : null;

			if (recorder != null) {
				recorder.attacked(entity instanceof EnderDragonPart part ? part.parentMob : entity, false);
			}

			return InteractionResult.PASS;
		});
		UseItemCallback.EVENT.register((player, level, hand) -> {
			MoveRecorder recorder = player instanceof ServerPlayer admin ? recorder(admin) : null;

			if (recorder != null) {
				recorder.used(hand);
			}

			return InteractionResult.PASS;
		});
	}

	private static @Nullable MoveRecorder recorder(ServerPlayer player) {
		OmenServer omen = OmenServer.ifOnThread();
		return omen == null || omen.moves.recorders.isEmpty() ? null : omen.moves.recorders.get(player.getUUID());
	}

	/** Someone uses the attack of a spear. */
	public static void stabs(LivingEntity attacker) {
		MoveRecorder recorder = attacker instanceof ServerPlayer admin ? recorder(admin) : null;

		if (recorder != null) {
			recorder.attacked(null, true);
		}
	}

	/** Someone was hurt. @param damage in half hearts */
	public void dealt(LivingEntity victim, DamageSource source, float damage) {
		if (this.recorders.isEmpty() && this.trials.isEmpty() || !(source.getEntity() instanceof ServerPlayer attacker)) {
			return;
		}

		MoveRecorder recorder = this.recorders.get(attacker.getUUID());

		if (recorder != null && recorder.target == victim) {
			recorder.dealt(damage);
		}

		for (MoveTrial trial : this.trials) {
			if (trial.body() == attacker) {
				trial.hit(damage);
			}
		}
	}

	// Recording

	/** What someone records right now, in words, or null. */
	public @Nullable Component recording(ServerPlayer player) {
		MoveRecorder recorder = this.recorders.get(player.getUUID());
		return recorder == null ? null : Text.tr("move.recording_now", "Recording against %s", this.nameOf(player, recorder.target));
	}

	private Component nameOf(ServerPlayer viewer, LivingEntity target) {
		return Text.plain(this.omen.identity.seenName(viewer, target).getString());
	}

	/** Starts to record what an admin does. Gives who it is against. */
	public Component record(Actor actor) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.MOVES);
		ServerPlayer player = actor.requirePlayer();

		if (this.recorders.containsKey(player.getUUID())) {
			throw new RefusedException(Text.tr("move.recording", "You are recording a move already."));
		}

		if (!player.isAlive() || player.isSpectator()) {
			throw new RefusedException(Text.tr("move.cannot_play", "You have to be in the game for this."));
		}

		if (player.getAbilities().flying) {
			throw new RefusedException(Text.tr("move.flying", "Stop flying first. Bots cannot fly like in creative mode."));
		}

		this.saved.requireRoom();
		LivingEntity target = this.findTarget(player);

		if (target == null) {
			throw new RefusedException(Text.tr("move.no_target", "There is nobody to record it with. Make a test dummy with %s, or look at someone who is at most %s blocks away.", Text.value("/omen dummy spawn"), (int) WITHIN));
		}

		int longest = MovementService.ticks(this.omen.settings.get(NullSettings.LONGEST_MOVE));
		this.recorders.put(player.getUUID(), new MoveRecorder(player, target, longest));
		this.omen.views.changed();
		return this.nameOf(player, target);
	}

	/** Whoever they look at, and otherwise the closest one: test dummies first, then other bots, then everyone else. */
	private @Nullable LivingEntity findTarget(ServerPlayer player) {
		LivingEntity looked = NullSight.anyone(player, WITHIN);

		if (looked != null) {
			return looked;
		}

		return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(WITHIN), other -> other != player && other.isAlive() && !other.isSpectator()
				&& !(other instanceof ArmorStand) && !(other instanceof ServerPlayer one && !this.omen.identity.mayKnow(player, one)) && !this.omen.smoke.isBetween(player, other)).stream()
			.filter(other -> other.closerThan(player, WITHIN))
			.min(Comparator.<LivingEntity>comparingInt(other -> BotService.life(other) instanceof Dummy ? 0 : BotService.isBot(other) ? 1 : 2).thenComparingDouble(player::distanceToSqr))
			.orElse(null);
	}

	/**
	 * Ends a recording and saves it.
	 *
	 * @param name empty to make one up
	 */
	public Move stop(Actor actor, String name) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.MOVES);
		ServerPlayer player = actor.requirePlayer();
		MoveRecorder recorder = this.recorders.get(player.getUUID());

		if (recorder == null) {
			throw new RefusedException(Text.tr("move.not_recording", "You are not recording a move. Start with %s.", Text.value("/omen moves record")));
		}

		if (!name.isEmpty()) {
			// Otherwise the recording would be lost because of a wrong name.
			this.saved.requireFree(name);
		}

		this.recorders.remove(player.getUUID());
		this.omen.views.changed();
		return this.save(actor, recorder, name);
	}

	private Move save(Actor actor, MoveRecorder recorder, String name) throws RefusedException {
		Motion motion = recorder.finish();

		if (motion == null) {
			throw new RefusedException(Text.tr("move.empty", "Nothing was recorded, because you did not do anything."));
		}

		return this.saved.create(actor, name.isEmpty() ? this.saved.freeName() : name, motion, recorder.items(), recorder.damage());
	}

	/** Throws away what was recorded. */
	public void cancel(Actor actor) throws RefusedException {
		if (this.recorders.remove(actor.requirePlayer().getUUID()) == null) {
			throw new RefusedException(Text.tr("move.not_recording", "You are not recording a move. Start with %s.", Text.value("/omen moves record")));
		}

		this.omen.views.changed();
	}

	public boolean isRecording(ServerPlayer player) {
		return this.recorders.containsKey(player.getUUID());
	}

	public void left(ServerPlayer player) {
		this.recorders.remove(player.getUUID());
	}

	/** What an admin should know about a move that was just saved. */
	public Component saved(Move move) {
		MutableComponent text = Text.tr("move.saved", "Saved %s: %s. It needs: %s.", Text.value(move.name()), move.describe(), move.describeNeeds());

		if (move.routine().motion().hits() == 0) {
			text.append(" ").append(Text.tr("move.no_hits", "There is no hit in it."));
		}

		return text.append(" ").append(this.describeUsers(move));
	}

	// Trying

	/**
	 * Lets a bot play a move on a test dummy.
	 *
	 * @param dummy null for the closest one, or a new one when there is none
	 */
	public Dummy tryOut(Actor actor, Move move, @Nullable Dummy dummy) throws RefusedException {
		this.omen.permissions.require(actor, AdminTool.MOVES);
		BotService.requireAvailable();
		Dummy target = dummy == null ? this.findDummy(actor.requirePlayer()) : dummy;

		if (this.trials.size() >= MOST_TRIALS || this.trials.stream().anyMatch(trial -> trial.isOn(target))) {
			throw new RefusedException(Text.tr("move.trial_busy", "Someone shows a move on %s right now. Wait until it is over.", target.name()));
		}

		this.trials.add(MoveTrial.start(this.omen, actor.id(), move, target));
		return target;
	}

	private Dummy findDummy(ServerPlayer player) throws RefusedException {
		Dummy closest = this.omen.dummies.all().stream()
			.filter(dummy -> dummy.body().level() == player.level() && dummy.body().closerThan(player, WITHIN))
			.min(Comparator.comparingDouble(dummy -> dummy.body().distanceToSqr(player))).orElse(null);
		return closest != null ? closest : this.omen.dummies.spawn("", player.level(), player.position(), player.getYRot());
	}

	void over(MoveTrial trial) {
		if (this.trials.remove(trial)) {
			trial.remove();
		}
	}

	// Who uses them

	/** What a null member may use right now. */
	public List<Routine> routinesOf(NullMember member) {
		return this.saved.all().isEmpty() || !this.omen.settings.get(NullSettings.USE_MOVES) ? List.of()
			: this.saved.all().stream().filter(move -> move.isFor(member)).map(Move::routine).toList();
	}

	/** Gives a null member that just arrived what it needs for its moves. */
	public void supply(NullMember member, ServerPlayer body) {
		for (Move move : this.saved.all()) {
			if (move.isFor(member)) {
				equip(body, move, move.get(MoveSettings.GIVES), false);
			}
		}
	}

	/** Who may use a move is different now, or what they get for it. */
	void supplyAll(Move move) {
		for (NullMember member : this.omen.army.members()) {
			ServerPlayer body = member.body();

			if (body != null && body.isAlive() && move.isFor(member)) {
				equip(body, move, move.get(MoveSettings.GIVES), false);
			}
		}
	}

	/**
	 * Gives a bot what it does not have of what a move needs. Nothing of it ever drops, like everything else of a bot.
	 *
	 * @param uses     for how many times. 0 gives nothing
	 * @param replaces if its sword and axe become the ones from the recording
	 */
	static void equip(ServerPlayer body, Move move, int uses, boolean replaces) {
		Inventory inventory = body.getInventory();

		for (Map.Entry<Need, Integer> entry : uses == 0 ? List.<Map.Entry<Need, Integer>>of() : move.routine().needs().entrySet()) {
			Need need = entry.getKey();
			ItemStack example = move.example(need);

			if (example.isDamageableItem()) {
				example.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
			}

			if (replaces && (need.test(inventory.getItem(Belt.SWORD)) || need.test(inventory.getItem(Belt.AXE)))) {
				inventory.setItem(need.test(inventory.getItem(Belt.SWORD)) ? Belt.SWORD : Belt.AXE, example);
				continue;
			}

			int has = 0;

			for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
				has += need.test(inventory.getItem(slot)) ? inventory.getItem(slot).getCount() : 0;
			}

			give(inventory, need.isUsedUp() ? NullGear.many(example) : example, (need.isUsedUp() ? entry.getValue() * uses : 1) - has);
		}
	}

	/** Behind everything that has a place of its own. */
	private static void give(Inventory inventory, ItemStack item, int count) {
		int left = count;

		for (int slot = Belt.REST; left > 0 && slot < Inventory.INVENTORY_SIZE; slot++) {
			if (inventory.getItem(slot).isEmpty()) {
				int size = Math.min(left, item.getMaxStackSize());
				inventory.setItem(slot, item.copyWithCount(size));
				left -= size;
			}
		}
	}

	/** Which of those who may use a move have everything for it, in words. */
	public Component describeUsers(Move move) {
		if (!move.get(MoveSettings.ON)) {
			return Text.tr("move.users_off", "It is switched off.");
		}

		List<Component> able = new ArrayList<>();
		boolean anyone = !move.get(MoveSettings.BOTS).isEmpty();

		for (NullKit kit : NullKit.values()) {
			for (NullStyle style : this.stylesOf(kit)) {
				MoveRank rank = kit == NullKit.BOSS ? MoveRank.BOSS : kit == NullKit.COMMANDER ? MoveRank.COMMANDER : MoveRank.SOLDIER;

				if (!move.get(MoveSettings.RANKS).contains(rank) || !move.get(MoveSettings.STYLES).contains(style)) {
					continue;
				}

				anyone = true;

				if (move.get(MoveSettings.GIVES) > 0 || hasAll(move, this.carriedBy(kit, style))) {
					able.add(kit.displayName());
					break;
				}
			}
		}

		if (!anyone) {
			return Text.tr("move.users_nobody", "Nobody may use it. Choose who does in its settings.");
		} else if (able.isEmpty()) {
			return Text.tr("move.users_none", "Nobody who may use it has all of this. Give it to them with the setting \"%s\".", MoveSettings.GIVES.name());
		}

		MutableComponent names = Component.empty();
		able.forEach(name -> names.append(names.getSiblings().isEmpty() ? "" : ", ").append(name));
		return Text.tr("move.users", "These have all of it: %s.", names);
	}

	/** Which styles somebody with this kit can have. */
	private Collection<NullStyle> stylesOf(NullKit kit) {
		return switch (kit) {
			case SOLDIER -> List.of(NullStyle.BASIC);
			case DIVER -> List.of(NullStyle.DIVER);
			case ARCHER -> List.of(NullStyle.ARCHER);
			case HEALER -> List.of(NullStyle.HEALER);
			case CART -> List.of(NullStyle.CART);
			case COMMANDER -> List.of(this.omen.settings.get(NullSettings.COMMANDER_STYLE));
			case BOSS -> this.omen.settings.get(NullBossSettings.PHASES).stream().distinct().toList();
		};
	}

	/** Making all of it is a bit of work, and pages ask for it once for every move. */
	private List<ItemStack> carriedBy(NullKit kit, NullStyle style) {
		if (this.carriedAt != this.omen.scheduler.now()) {
			this.carriedAt = this.omen.scheduler.now();
			this.carried.clear();
		}

		return this.carried.computeIfAbsent(kit.id() + " " + style.id(), key -> this.omen.army.gear.carried(kit, style));
	}

	private static boolean hasAll(Move move, List<ItemStack> items) {
		return move.routine().needs().entrySet().stream()
			.allMatch(need -> items.stream().filter(need.getKey()).mapToInt(ItemStack::getCount).sum() >= need.getValue());
	}

	// Ticking

	/** Comes after the bots did something. */
	public void tick() {
		for (MoveRecorder recorder : List.copyOf(this.recorders.values())) {
			MoveRecorder.State state = recorder.tick();

			if (state != MoveRecorder.State.GOES_ON) {
				this.end(recorder, state);
			} else if (this.omen.scheduler.now() % SHOW_EVERY == 0) {
				this.show(recorder);
			}
		}
	}

	private void show(MoveRecorder recorder) {
		recorder.player.displayClientMessage(recorder.hasBegun()
			? Text.tr("move.shows", "Recording: %s seconds, %s hits", Move.number(recorder.length() / (double) Motion.TICKS_PER_SECOND), recorder.hits())
			: Text.tr("move.shows_ready", "Recording starts when you move. Target: %s", this.nameOf(recorder.player, recorder.target)), true);
	}

	/** A recording ends by itself. */
	private void end(MoveRecorder recorder, MoveRecorder.State state) {
		ServerPlayer player = recorder.player;
		this.recorders.remove(player.getUUID());
		this.omen.views.changed();

		if (state == MoveRecorder.State.LOST) {
			player.sendSystemMessage(Text.bad(Text.tr("move.lost", "The recording is gone, because you died or left this world.")));
			return;
		}

		try {
			Move move = this.save(Actor.of(player), recorder, "");
			player.sendSystemMessage(state == MoveRecorder.State.FLIES
				? Text.tr("move.ended_flying", "The recording ended, because bots cannot fly like in creative mode.")
				: Text.tr("move.ended", "The recording ended by itself."));
			player.sendSystemMessage(this.saved(move));
		} catch (RefusedException e) {
			player.sendSystemMessage(Text.bad(e.reason()));
		}
	}

	/** The world closes. */
	public void close() {
		this.recorders.clear();
		List.copyOf(this.trials).forEach(this::over);
	}
}
