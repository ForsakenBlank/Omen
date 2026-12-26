package com.forsakenblank.omen.null_army;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.feature.Activation;
import com.forsakenblank.omen.feature.FeatureInfo;
import com.forsakenblank.omen.feature.FeatureOption;
import com.forsakenblank.omen.feature.Tool;
import com.forsakenblank.omen.setting.ChoiceType;

import java.util.Objects;

import net.minecraft.world.item.Items;

/** NUL-07: {@code /null <order>}, for whoever leads null members. Works without holding the horn or rod, also from pins and keys. */
public final class NullOrdersTool extends Tool {
	private static final FeatureOption<NullOrder> ORDER = new FeatureOption<>("null_order", "Order", new ChoiceType<>(NullOrder.class), true);
	private static final FeatureOption<NullShape> SHAPE = new FeatureOption<>("null_shape", "Shape of a formation", new ChoiceType<>(NullShape.class), false);

	public NullOrdersTool() {
		super(FeatureInfo.of("null_orders", "Null orders", Items.GOAT_HORN)
			.describe("Tell the null members who you lead what to do.")
			.forEveryone()
			.command("null")
			.option(ORDER)
			.option(SHAPE));
	}

	@Override
	protected void use(Activation activation) throws RefusedException {
		NullOrder order = Objects.requireNonNull(activation.options().get(ORDER));
		activation.player().displayClientMessage(activation.omen().army.orders.give(activation.player(), order, activation.options().get(SHAPE)), true);
	}
}
