package com.forsakenblank.omen.data;

/** Something with a file. {@code save} copies the data on the server thread and writes it on the IO thread. */
public interface Savable {
	void save();
}
