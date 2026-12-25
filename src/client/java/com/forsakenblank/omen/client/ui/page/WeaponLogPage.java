package com.forsakenblank.omen.client.ui.page;

import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.net.view.View;
import com.forsakenblank.omen.net.view.WatchPayload;
import com.forsakenblank.omen.permission.AdminTool;

import java.util.List;

/** Who used super weapons. */
final class WeaponLogPage extends LogPage<View.WeaponLog> {
	WeaponLogPage() {
		super(AdminTool.WEAPONS, View.WeaponLog.class, WatchPayload.Kind.WEAPON_LOG, "", Text.tr("weapon.log_empty", "Nobody used a super weapon."));
	}

	@Override
	protected List<View.LogLine> entries(View.WeaponLog view) {
		return view.entries();
	}

	@Override
	protected boolean more(View.WeaponLog view) {
		return view.more();
	}
}
