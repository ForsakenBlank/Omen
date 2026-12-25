package com.forsakenblank.omen.client.state;

import java.util.ArrayList;
import java.util.List;

/** What is in a folder on Home. Its name and icon belong to the pin. A folder never holds another folder. */
public final class Folder {
	public final List<Pin> pins = new ArrayList<>();
}
