package com.forsakenblank.omen.bot.brain;

import com.forsakenblank.omen.setting.Choice;

/** How good bots are, to pick in a setting. */
public enum SkillLevel implements Choice {
	WEAK("weak", "Weak", new Skill(7, 12, 13, 13, 8, 12, 0.6, 0.05F, 0.2F, 0.05F, 0.15F, 0.3F, 50, 0.25F, 80, 0)),
	NORMAL("normal", "Normal", new Skill(5, 7, 21, 7, 3, 7, 0.3, 0.3F, 0.5F, 0.2F, 0.5F, 0.4F, 20, 0.5F, 120, 0.4F)),
	STRONG("strong", "Strong", new Skill(4, 4, 34, 3.5F, 1, 3, 0.12, 0.6F, 0.8F, 0.35F, 0.8F, 0.4F, 10, 0.8F, 180, 0.75F)),
	EXTREME("extreme", "Extreme", new Skill(3, 2, 55, 1.2F, 0, 1, 0.03, 0.85F, 1, 0.5F, 1, 0.45F, 3, 1, 260, 1));

	private final String id;
	private final String label;
	private final Skill skill;

	SkillLevel(String id, String label, Skill skill) {
		this.id = id;
		this.label = label;
		this.skill = skill;
	}

	@Override
	public String id() {
		return this.id;
	}

	@Override
	public String label() {
		return this.label;
	}

	public Skill skill() {
		return this.skill;
	}
}
