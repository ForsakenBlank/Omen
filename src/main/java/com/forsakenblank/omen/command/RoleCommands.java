package com.forsakenblank.omen.command;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.permission.AdminTool;
import com.forsakenblank.omen.permission.Role;
import com.forsakenblank.omen.setting.ColourType;
import com.forsakenblank.omen.setting.Setting;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.players.NameAndId;

/** {@code /omen role} */
final class RoleCommands {
	private static final String ROLE = "role";
	private static final String PLAYER = "player";
	private static final String OTHER = "other";

	private RoleCommands() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("role").requires(CommandTools.has(AdminTool.ROLES))
			.executes(CommandTools.admin(RoleCommands::list))
			.then(Commands.literal("list").executes(CommandTools.admin(RoleCommands::list)))
			.then(Commands.literal("info").then(CommandTools.role(ROLE).executes(CommandTools.admin(RoleCommands::info))))
			.then(Commands.literal("create").then(CommandTools.rest("name").executes(CommandTools.admin(RoleCommands::create))))
			.then(Commands.literal("delete").then(CommandTools.role(ROLE).executes(CommandTools.admin(RoleCommands::delete))))
			.then(Commands.literal("rename").then(CommandTools.role(ROLE)
				.then(CommandTools.rest("name").executes(CommandTools.admin(RoleCommands::rename)))))
			.then(Commands.literal("colour").then(CommandTools.role(ROLE)
				.then(CommandTools.rest("colour")
					.suggests((context, builder) -> ColourType.INSTANCE.suggest(builder))
					.executes(CommandTools.admin(RoleCommands::colour)))))
			.then(Commands.literal("move").then(move()))
			.then(Commands.literal("inherit").then(CommandTools.role(ROLE)
				.then(Commands.literal("add").then(CommandTools.role(OTHER).executes(CommandTools.admin(RoleCommands::addInherit))))
				.then(Commands.literal("remove").then(CommandTools.word(OTHER, RoleCommands::inherited).executes(CommandTools.admin(RoleCommands::removeInherit))))))
			.then(Commands.literal("add").then(CommandTools.role(ROLE)
				.then(CommandTools.player(PLAYER).executes(CommandTools.admin(RoleCommands::addMember)))))
			.then(Commands.literal("remove").then(CommandTools.role(ROLE)
				.then(CommandTools.word(PLAYER, RoleCommands::memberNames).executes(CommandTools.admin(RoleCommands::removeMember)))))
			.then(Commands.literal("permission").then(GrantCommands.addTo(CommandTools.role(ROLE),
				call -> {
					Role role = call.omen().roles.get(call.id(ROLE));
					return role == null ? null : role.grants;
				},
				(call, node, grant) -> call.omen().access.setGrant(call.actor(), call.role(ROLE), node, grant))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> move() {
		return CommandTools.role(ROLE)
			.then(Commands.literal("up").executes(CommandTools.admin(call -> moveTo(call, place(call) - 1))))
			.then(Commands.literal("down").executes(CommandTools.admin(call -> moveTo(call, place(call) + 1))))
			.then(Commands.literal("top").executes(CommandTools.admin(call -> moveTo(call, 0))))
			.then(Commands.literal("bottom").executes(CommandTools.admin(call -> moveTo(call, Integer.MAX_VALUE))))
			.then(Commands.argument("place", IntegerArgumentType.integer(1)).executes(CommandTools.admin(call -> moveTo(call, call.number("place") - 1))));
	}

	private static int place(CommandCall call) throws RefusedException {
		return call.omen().roles.all().indexOf(call.role(ROLE));
	}

	private static void moveTo(CommandCall call, int position) throws RefusedException {
		Role role = call.role(ROLE);
		call.omen().access.moveRole(call.actor(), role, position);
		call.reply(Text.tr("role.moved", "%s is now at place %s. Place 1 has the highest priority.", role.displayName(), place(call) + 1));
	}

	private static void create(CommandCall call) throws RefusedException {
		Role role = call.omen().access.createRole(call.actor(), call.text("name"));
		call.reply(Text.tr("role.created", "Created the role %s. In commands it is called %s.", role.displayName(), Text.value(role.id())));
	}

	private static void delete(CommandCall call) throws RefusedException {
		Role role = call.role(ROLE);
		call.omen().access.deleteRole(call.actor(), role);
		call.reply(Text.tr("role.deleted", "Deleted the role %s.", role.displayName()));
	}

	private static void rename(CommandCall call) throws RefusedException {
		Role role = call.role(ROLE);
		call.omen().access.renameRole(call.actor(), role, call.text("name"));
		call.reply(Text.tr("role.renamed", "The role %s is now shown as %s.", Text.value(role.id()), role.displayName()));
	}

	private static void colour(CommandCall call) throws RefusedException {
		Role role = call.role(ROLE);
		call.omen().access.colourRole(call.actor(), role, ColourType.INSTANCE.parse(call.text("colour")));
		call.reply(Text.tr("role.coloured", "%s has a new colour.", role.displayName()));
	}

	private static void addInherit(CommandCall call) throws RefusedException {
		Role role = call.role(ROLE);
		Role other = call.role(OTHER);
		call.omen().access.addInherit(call.actor(), role, other);
		call.reply(Text.tr("role.inherits", "%s now gets everything %s has.", role.displayName(), other.displayName()));
	}

	private static void removeInherit(CommandCall call) throws RefusedException {
		Role role = call.role(ROLE);
		Role other = call.role(OTHER);
		call.omen().access.removeInherit(call.actor(), role, other);
		call.reply(Text.tr("role.inherits_no_more", "%s no longer inherits %s.", role.displayName(), other.displayName()));
	}

	private static void addMember(CommandCall call) throws RefusedException {
		Role role = call.role(ROLE);
		NameAndId target = call.player(PLAYER);
		call.omen().access.addMember(call.actor(), role, target);
		call.reply(Text.tr("role.member_added", "%s now has the role %s.", target.name(), role.displayName()));
	}

	private static void removeMember(CommandCall call) throws RefusedException {
		Role role = call.role(ROLE);
		NameAndId target = call.player(PLAYER);
		call.omen().access.removeMember(call.actor(), role, target);
		call.reply(Text.tr("role.member_removed", "%s no longer has the role %s.", target.name(), role.displayName()));
	}

	private static Stream<String> inherited(CommandCall call) {
		Role role = call.omen().roles.get(call.id(ROLE));
		return role == null ? Stream.empty() : role.inherits().stream();
	}

	private static Stream<String> memberNames(CommandCall call) {
		Role role = call.omen().roles.get(call.id(ROLE));
		return role == null ? Stream.empty() : role.members().stream().map(call.omen().players::name);
	}

	private static void list(CommandCall call) {
		call.reply(Text.title(Text.tr("role.list", "Roles, from the highest priority to the lowest")));
		int place = 1;

		for (Role role : call.omen().roles.all()) {
			Component members = role.isDefault()
				? Text.tr("role.everyone", "everyone")
				: Text.tr("role.member_count", "%s players", role.members().size());
			MutableComponent line = Component.literal(place++ + ". ")
				.append(Text.clickable(role.displayName(), "/omen role info " + role.id(), Text.tr("role.click_info", "Click to type the command that shows this role")))
				.append(Text.muted(Component.literal(" (" + role.id() + "), ").append(members)));

			if (!role.inherits().isEmpty()) {
				line.append(Text.muted(Text.tr("role.list_inherits", ", inherits %s", String.join(", ", role.inherits()))));
			}

			call.reply(line);
		}
	}

	private static void info(CommandCall call) throws RefusedException {
		OmenServer omen = call.omen();
		Role role = call.role(ROLE);
		call.reply(Text.title(role.displayName()));
		call.reply(CommandTools.line(Text.tr("role.info_id", "Name in commands"), Text.value(role.id())));
		call.reply(CommandTools.line(Text.tr("role.info_place", "Priority place"), Text.value(Integer.toString(place(call) + 1))));
		call.reply(CommandTools.line(Text.tr("role.info_colour", "Colour"), Text.value(ColourType.INSTANCE.format(role.colour()))));
		call.reply(CommandTools.line(Text.tr("role.info_inherits", "Inherits"),
			CommandTools.join(role.inherits().stream().map(omen.roles::get).filter(Objects::nonNull).map(Role::displayName).toList())));
		call.reply(CommandTools.line(Text.tr("role.info_members", "Players"), role.isDefault()
			? Text.tr("role.everyone", "everyone")
			: CommandTools.join(role.members().stream().map(omen.players::name).sorted(String.CASE_INSENSITIVE_ORDER).map(Text::value).toList())));
		call.reply(Text.muted(Text.tr("role.info_permissions", "Permissions:")));
		GrantCommands.show(call, role.grants);
		List<Component> settings = new ArrayList<>();
		role.settings.changed().forEach(setting -> settings.add(settingText(role, setting)));

		if (!settings.isEmpty()) {
			call.reply(CommandTools.line(Text.tr("role.info_settings", "Own settings"), CommandTools.join(settings)));
		}
	}

	private static <T> Component settingText(Role role, Setting<T> setting) {
		return Text.value(setting.id() + " = " + setting.type().format(Objects.requireNonNull(role.settings.get(setting))));
	}
}
