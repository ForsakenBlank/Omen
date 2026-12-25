package com.forsakenblank.omen.features.dummy;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.OnlineNames;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.DecimalType;
import com.forsakenblank.omen.setting.WholeType;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** The test dummies: bots that admins hit, or get hit by, to try things out alone. They are gone when the server stops. */
public final class DummyService {
	public static final WholeType HEARTS = new WholeType(1, 512);
	public static final DecimalType HITS_PER_SECOND = new DecimalType(0, 20);
	private static final int MOST = 20;
	private static final String NAME = "Dummy";
	/** Means every dummy in commands. */
	public static final String ALL = "all";
	/** Their health is in the UI. */
	private static final int SHOW_EVERY = 10;
	private static final double AWAY = 2;

	private final OmenServer omen;
	/** By name in lower case. */
	private final Map<String, Dummy> dummies = new LinkedHashMap<>();

	public DummyService(OmenServer omen) {
		this.omen = omen;
	}

	private static String key(String name) {
		return name.toLowerCase(Locale.ROOT);
	}

	public Collection<Dummy> all() {
		return this.dummies.values();
	}

	public Dummy require(String name) throws RefusedException {
		Dummy dummy = this.dummies.get(key(name));

		if (dummy == null) {
			throw new RefusedException(Text.tr("dummy.unknown", "There is no test dummy called %s.", name));
		}

		return dummy;
	}

	/** The dummy with this name, or null. */
	public @Nullable ServerPlayer body(String name) {
		Dummy dummy = this.dummies.get(key(name));
		return dummy == null ? null : dummy.body();
	}

	/** @param name empty to make one up */
	public Dummy spawn(String name, ServerLevel level, Vec3 place, float yaw) throws RefusedException {
		BotService.requireAvailable();

		if (this.dummies.size() >= MOST) {
			throw new RefusedException(Text.tr("dummy.too_many", "There can be %s test dummies. Remove one first.", MOST));
		}

		String chosen = name.isEmpty() ? this.freeName() : name;

		if (!OnlineNames.isValid(chosen)) {
			throw new RefusedException(Text.tr("dummy.bad_name", "The name of a test dummy can have at most 16 letters, numbers and _."));
		}

		if (this.isTaken(chosen)) {
			throw new RefusedException(Text.tr("dummy.taken", "There already is someone called %s.", chosen));
		}

		// In front of whoever makes it, looking at them, when there is room.
		Vec3 front = place.add(Vec3.directionFromRotation(0, yaw).scale(AWAY));
		boolean fits = level.noBlockCollision(null, EntityType.PLAYER.getDimensions().makeBoundingBox(front));
		Vec3 home = fits ? front : place;
		float homeYaw = fits ? yaw + 180 : yaw;
		Dummy dummy = new Dummy(this.omen, chosen, level, home, homeYaw);
		dummy.setBot(this.omen.bots.spawn(new GameProfile(UUID.randomUUID(), chosen), ClientInformation.createDefault(), level, home, homeYaw, dummy));
		this.dummies.put(key(chosen), dummy);
		this.omen.views.changed();
		return dummy;
	}

	private boolean isTaken(String name) {
		return ALL.equals(key(name)) || this.dummies.containsKey(key(name)) || this.omen.server.getPlayerList().getPlayerByName(name) != null;
	}

	private String freeName() {
		for (int number = 1; ; number++) {
			String name = number == 1 ? NAME : NAME + number;

			if (!this.isTaken(name)) {
				return name;
			}
		}
	}

	public void remove(Dummy dummy) {
		this.omen.bots.remove(dummy.bot());
		this.forget(dummy);
	}

	/** It is no longer in the world. */
	void forget(Dummy dummy) {
		this.dummies.remove(key(dummy.name()), dummy);
		this.omen.freeze.botGone(dummy.body().getUUID());
		this.omen.views.changed();
	}

	public void setHearts(Dummy dummy, int hearts) {
		dummy.setHearts(hearts);
		this.omen.views.changed();
	}

	public void setHitsPerSecond(Dummy dummy, double hits) {
		dummy.setHitsPerSecond(hits);
		this.omen.views.changed();
	}

	public void equip(Dummy dummy, EquipmentSlot slot, ItemStack item) {
		dummy.equip(slot, item);
		this.omen.views.changed();
	}

	public void copyGear(Dummy dummy, LivingEntity from) {
		dummy.copyGear(from);
		this.omen.views.changed();
	}

	public void follow(Dummy dummy, @Nullable ServerPlayer player) {
		dummy.follow(player);
		this.omen.views.changed();
	}

	public void tick() {
		if (!this.dummies.isEmpty() && this.omen.scheduler.now() % SHOW_EVERY == 0) {
			this.omen.views.changed();
		}
	}

	/** The world closes. */
	public void close() {
		List.copyOf(this.dummies.values()).forEach(this::remove);
	}
}
