package com.zaylon.donut.economy;

import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class Gui implements InventoryHolder {
	public final String state;
	private final Inventory inv;

	public Gui(String state, int rows, String title) {
		this.state = state;
		this.inv = Bukkit.createInventory(this, rows * 9, Txt.c(title));
	}

	@Override
	public Inventory getInventory() {
		return inv;
	}
}
