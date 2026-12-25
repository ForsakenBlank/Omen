package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.mixin.CommandSourceStackAccessor;
import com.forsakenblank.omen.moderation.ModerationRules;
import com.forsakenblank.omen.rules.CommandRules;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.tree.CommandNode;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Commands.class)
abstract class CommandsMixin {
	/** Chat, the console of Omen and everything else that runs a command for a player ends here. */
	@Inject(method = "performCommand", at = @At("HEAD"), cancellable = true)
	private void omen$refuse(ParseResults<CommandSourceStack> command, String text, CallbackInfo callback) {
		Component refusal = CommandRules.refusal(command);

		if (refusal == null) {
			refusal = ModerationRules.refusal(command);
		}

		if (refusal != null) {
			((CommandSourceStackAccessor) command.getContext().getSource()).omen$getSource().sendSystemMessage(refusal);
			callback.cancel();
		}
	}

	@WrapOperation(method = "fillUsableCommands", at = @At(value = "INVOKE", target = "Lcom/mojang/brigadier/tree/CommandNode;canUse(Ljava/lang/Object;)Z"))
	private static boolean omen$hide(CommandNode<?> command, Object source, Operation<Boolean> original, @Local(argsOnly = true, ordinal = 0) CommandNode<?> parent) {
		return original.call(command, source) && !CommandRules.isHidden(parent, command, source);
	}
}
