package com.forsakenblank.omen.setting;

/** Something in a list that has a number, such as an item with how many. */
public interface Counted<T> {
	int count();

	T withCount(int count);

	/** What the number can be. */
	WholeType countType();
}
