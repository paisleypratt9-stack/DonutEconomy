package com.zaylon.donut.economy;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionType;

public final class DonutEconomy extends JavaPlugin implements Listener {
	public static final double START_BALANCE = 1000;
	public static final double SELL_PERCENT = 30;
	public static final double OTHER_SELL_PRICE = 1;
	public static final double SHARDS_PER_MINUTE = 1;

	private static DonutEconomy instance;

	public static DonutEconomy get() {
		return instance;
	}

	private final Map<UUID, Double> money = new HashMap<>();
	private final Map<UUID, Double> shards = new HashMap<>();
	private File dataFile;
	private boolean dirty;

	public double money(UUID u) {
		return money.getOrDefault(u, 0.0);
	}

	public void setMoney(UUID u, double v) {
		money.put(u, Math.max(0, v));
		dirty = true;
		skriptVar("money::" + u, money(u));
	}

	private java.lang.reflect.Method skSet;
	private boolean skMissing;

	private void skriptVar(String name, double v) {
		if (skMissing) return;
		try {
			if (skSet == null) {
				var sk = Bukkit.getPluginManager().getPlugin("Skript");
				if (sk == null || !sk.isEnabled()) return;
				skSet = Class.forName("ch.njol.skript.variables.Variables", true, sk.getClass().getClassLoader())
						.getMethod("setVariable", String.class, Object.class, org.bukkit.event.Event.class, boolean.class);
			}
			skSet.invoke(null, name, v, null, false);
		} catch (Throwable t) {
			skMissing = true;
			getLogger().warning("Skript balance mirror off: " + t);
		}
	}

	private void syncSkript() {
		money.forEach((u, v) -> skriptVar("money::" + u, v));
		shards.forEach((u, v) -> skriptVar("shards::" + u, v));
	}

	public void addMoney(UUID u, double v) {
		setMoney(u, money(u) + v);
	}

	public double shards(UUID u) {
		return shards.getOrDefault(u, 0.0);
	}

	public void setShards(UUID u, double v) {
		shards.put(u, Math.max(0, v));
		dirty = true;
		skriptVar("shards::" + u, shards(u));
	}

	public void addShards(UUID u, double v) {
		setShards(u, shards(u) + v);
	}

	public record ShopItem(Material icon, int amount, double price, String name, boolean shards, Supplier<ItemStack> give) {}

	private final Map<String, List<ShopItem>> shop = new LinkedHashMap<>();
	private final Map<Material, Double> shopSell = new HashMap<>();
	private final Map<Material, Double> extraSell = new HashMap<>();

	public void addShopItem(String category, ShopItem item) {
		shop.computeIfAbsent(category, k -> new ArrayList<>()).add(item);
		if (!item.shards()) shopSell.putIfAbsent(item.icon(), item.price() / item.amount() * SELL_PERCENT / 100);
	}

	public void registerSellPrice(Material m, double each) {
		extraSell.put(m, each);
	}

	public double sellPrice(ItemStack it) {
		if (it == null) return 0;
		Double v = extraSell.get(it.getType());
		if (v != null) return v;
		v = shopSell.get(it.getType());
		return v != null ? v : OTHER_SELL_PRICE;
	}

	private void add(String cat, Material m, int amt, double price, String name) {
		addShopItem(cat, new ShopItem(m, amt, price, name, false, () -> new ItemStack(m)));
	}

	private void loadShop() {
		add("end", Material.ENDER_CHEST, 1, 2500, "ender chest");
		add("end", Material.ENDER_PEARL, 1, 75, "ender pearl");
		add("end", Material.END_STONE, 16, 128, "end stone");
		add("end", Material.DRAGON_BREATH, 1, 1000, "dragon's breath");
		add("end", Material.END_ROD, 1, 100, "end rod");
		add("end", Material.CHORUS_FRUIT, 1, 108, "chorus fruit");
		add("end", Material.POPPED_CHORUS_FRUIT, 1, 24, "popped chorus fruit");
		add("end", Material.SHULKER_SHELL, 1, 350, "shulker shell");
		add("end", Material.SHULKER_BOX, 1, 800, "shulker box");

		add("nether", Material.BLAZE_ROD, 1, 150, "blaze rod");
		add("nether", Material.NETHER_WART, 1, 96, "nether wart");
		add("nether", Material.GLOWSTONE_DUST, 1, 15, "glowstone dust");
		add("nether", Material.MAGMA_CREAM, 1, 96, "magma cream");
		add("nether", Material.GHAST_TEAR, 1, 350, "ghast tear");
		add("nether", Material.QUARTZ, 1, 30, "nether quartz");
		add("nether", Material.SOUL_SAND, 1, 50, "soul sand");
		add("nether", Material.MAGMA_BLOCK, 1, 35, "magma block");
		add("nether", Material.CRYING_OBSIDIAN, 1, 150, "crying obsidian");

		add("gear", Material.OBSIDIAN, 1, 100, "obsidian");
		add("gear", Material.END_CRYSTAL, 1, 350, "end crystal");
		add("gear", Material.RESPAWN_ANCHOR, 1, 1000, "respawn anchor");
		add("gear", Material.GLOWSTONE, 1, 100, "glowstone");
		add("gear", Material.TOTEM_OF_UNDYING, 1, 1500, "totem of undying");
		add("gear", Material.ENDER_PEARL, 1, 75, "ender pearl");
		add("gear", Material.GOLDEN_APPLE, 1, 250, "golden apple");
		add("gear", Material.EXPERIENCE_BOTTLE, 1, 100, "bottle o' enchanting");
		addShopItem("gear", new ShopItem(Material.TIPPED_ARROW, 1, 500, "arrow of slow falling", false, () -> {
			ItemStack a = new ItemStack(Material.TIPPED_ARROW);
			PotionMeta pm = (PotionMeta) a.getItemMeta();
			pm.setBasePotionType(PotionType.SLOW_FALLING);
			a.setItemMeta(pm);
			return a;
		}));

		add("food", Material.POTATO, 1, 96, "potato");
		add("food", Material.SWEET_BERRIES, 1, 50, "sweet berries");
		add("food", Material.MELON_SLICE, 1, 36, "melon slice");
		add("food", Material.CARROT, 1, 96, "carrot");
		add("food", Material.APPLE, 1, 25, "apple");
		add("food", Material.COOKED_CHICKEN, 1, 48, "cooked chicken");
		add("food", Material.COOKED_BEEF, 1, 35, "steak");
		add("food", Material.GOLDEN_CARROT, 1, 120, "golden carrot");
		add("food", Material.GOLDEN_APPLE, 1, 250, "golden apple");
		shop.computeIfAbsent("shard", k -> new ArrayList<>());
	}

	@Override
	public void onEnable() {
		instance = this;
		getDataFolder().mkdirs();
		dataFile = new File(getDataFolder(), "balances.yml");
		if (dataFile.exists()) load();
		else importSkript();
		loadShop();
		getServer().getPluginManager().registerEvents(this, this);
		Bukkit.getScheduler().runTask(this, this::syncSkript);
		Bukkit.getScheduler().runTaskTimer(this, () -> {
			for (Player p : Bukkit.getOnlinePlayers()) addShards(p.getUniqueId(), SHARDS_PER_MINUTE);
		}, 1200, 1200);
		Bukkit.getScheduler().runTaskTimer(this, () -> {
			if (dirty) save();
		}, 600, 600);
	}

	@Override
	public void onDisable() {
		save();
	}

	private void load() {
		YamlConfiguration y = YamlConfiguration.loadConfiguration(dataFile);
		var m = y.getConfigurationSection("money");
		if (m != null) for (String k : m.getKeys(false)) money.put(UUID.fromString(k), m.getDouble(k));
		var s = y.getConfigurationSection("shards");
		if (s != null) for (String k : s.getKeys(false)) shards.put(UUID.fromString(k), s.getDouble(k));
	}

	public void save() {
		YamlConfiguration y = new YamlConfiguration();
		money.forEach((u, v) -> y.set("money." + u, v));
		shards.forEach((u, v) -> y.set("shards." + u, v));
		try {
			y.save(dataFile);
			dirty = false;
		} catch (IOException e) {
			getLogger().warning("Could not save balances: " + e.getMessage());
		}
	}

	private void importSkript() {
		File csv = new File(getDataFolder().getParentFile(), "Skript/variables.csv");
		var vars = SkriptVars.read(csv);
		int n = 0;
		for (var e : vars.entrySet()) {
			String k = e.getKey();
			double v = SkriptVars.number(e.getValue());
			if (Double.isNaN(v)) continue;
			try {
				if (k.startsWith("money::")) {
					money.put(UUID.fromString(k.substring(7)), v);
					n++;
				} else if (k.startsWith("shards::")) {
					shards.put(UUID.fromString(k.substring(8)), v);
					n++;
				}
			} catch (IllegalArgumentException ignored) {
			}
		}
		getLogger().info("Imported " + n + " balances from Skript.");
		save();
	}

	private final Map<UUID, Integer> qty = new HashMap<>();

	private static String cost(boolean sh, double n) {
		return sh ? "&d" + Txt.num(n) + " shards" : "&a" + Txt.money(n);
	}

	private ItemStack icon(ShopItem si, int q) {
		int amt = si.amount() * q;
		double price = si.price() * q;
		String col = si.shards() ? "&e" : "&f";
		ItemStack it = si.give().get();
		it.setAmount(Math.max(1, Math.min(amt, 64)));
		if (q == 1) return Txt.named(it, col + Txt.sc(si.name()), "&fPrice: " + cost(si.shards(), price), "&fClick to buy");
		return Txt.named(it, col + Txt.sc(si.name()), "&fAmount: &7" + amt, "&fTotal: " + cost(si.shards(), price));
	}

	public void openShop(Player p) {
		Gui g = new Gui("main", 3, "&8" + Txt.sc("shop"));
		Inventory inv = g.getInventory();
		inv.setItem(11, Txt.item(Material.END_STONE, 1, "&a" + Txt.sc("end"), "&fClick to view the end shop"));
		inv.setItem(12, Txt.item(Material.NETHERRACK, 1, "&a" + Txt.sc("nether"), "&fClick to view the nether shop"));
		inv.setItem(13, Txt.item(Material.TOTEM_OF_UNDYING, 1, "&a" + Txt.sc("gear"), "&fClick to view the gear shop"));
		inv.setItem(14, Txt.item(Material.COOKED_BEEF, 1, "&a" + Txt.sc("food"), "&fClick to view the food shop"));
		inv.setItem(15, Txt.item(Material.AMETHYST_SHARD, 1, "&d" + Txt.sc("shard"), "&fClick to view the shard shop"));
		p.openInventory(inv);
	}

	private void openCat(Player p, String cat) {
		Gui g = new Gui("cat:" + cat, 3, "&8" + Txt.sc("shop - " + cat));
		List<ShopItem> items = shop.getOrDefault(cat, List.of());
		for (int i = 0; i < items.size() && i < 9; i++) g.getInventory().setItem(9 + i, icon(items.get(i), 1));
		g.getInventory().setItem(18, Txt.item(Material.RED_STAINED_GLASS_PANE, 1, "&c" + Txt.sc("back")));
		p.openInventory(g.getInventory());
	}

	private void openBuy(Player p, String cat, int i) {
		ShopItem si = shop.get(cat).get(i);
		int q = qty.getOrDefault(p.getUniqueId(), 1);
		Gui g = new Gui("buy:" + cat + ":" + i, 3, "&8" + Txt.sc("buying " + si.name()));
		Inventory inv = g.getInventory();
		inv.setItem(9, Txt.item(Material.RED_STAINED_GLASS_PANE, 64, "&c" + Txt.sc("remove 64")));
		inv.setItem(10, Txt.item(Material.RED_STAINED_GLASS_PANE, 10, "&c" + Txt.sc("remove 10")));
		inv.setItem(11, Txt.item(Material.RED_STAINED_GLASS_PANE, 1, "&c" + Txt.sc("remove 1")));
		inv.setItem(13, icon(si, q));
		inv.setItem(15, Txt.item(Material.LIME_STAINED_GLASS_PANE, 1, "&a" + Txt.sc("add 1")));
		inv.setItem(16, Txt.item(Material.LIME_STAINED_GLASS_PANE, 10, "&a" + Txt.sc("add 10")));
		inv.setItem(17, Txt.item(Material.LIME_STAINED_GLASS_PANE, 64, "&a" + Txt.sc("set to 64")));
		inv.setItem(21, Txt.item(Material.RED_STAINED_GLASS_PANE, 1, "&c" + Txt.sc("cancel")));
		inv.setItem(23, Txt.item(Material.LIME_STAINED_GLASS_PANE, 1, "&a" + Txt.sc("confirm"), "&fBuy for " + cost(si.shards(), si.price() * q)));
		p.openInventory(inv);
	}

	private int maxQty(ShopItem si) {
		return Math.max(si.give().get().getMaxStackSize() / si.amount(), 1);
	}

	private void buy(Player p, ShopItem si) {
		int q = qty.getOrDefault(p.getUniqueId(), 1);
		int amt = si.amount() * q;
		double total = si.price() * q;
		UUID u = p.getUniqueId();
		double have = si.shards() ? shards(u) : money(u);
		if (have < total) {
			p.sendMessage(Txt.c("&cYou can't afford that. You need " + cost(si.shards(), total) + "&c."));
			p.playSound(p.getLocation(), "entity.villager.no", 1, 1);
			return;
		}
		ItemStack give = si.give().get();
		if (!Inv.hasSpace(p, give, amt)) {
			p.sendMessage(Txt.c("&cYou don't have enough inventory space."));
			p.playSound(p.getLocation(), "entity.villager.no", 1, 1);
			return;
		}
		if (si.shards()) addShards(u, -total);
		else addMoney(u, -total);
		Inv.give(p, give, amt);
		p.sendMessage(Txt.c("&fYou bought &7" + amt + "x " + si.name() + " &ffor " + cost(si.shards(), total) + "&f."));
		p.playSound(p.getLocation(), "entity.experience_orb.pickup", 1, 1);
	}

	public void openSell(Player p) {
		p.openInventory(new Gui("sell", 6, "&8" + Txt.sc("sell items")).getInventory());
	}

	@EventHandler
	public void onClick(InventoryClickEvent e) {
		if (!(e.getView().getTopInventory().getHolder() instanceof Gui g) || !(e.getWhoClicked() instanceof Player p)) return;
		if (g.state.equals("sell")) return;
		e.setCancelled(true);
		if (e.getClickedInventory() != e.getView().getTopInventory()) return;
		int s = e.getSlot();
		String[] parts = g.state.split(":");
		switch (parts[0]) {
			case "main" -> {
				String cat = switch (s) {
					case 11 -> "end";
					case 12 -> "nether";
					case 13 -> "gear";
					case 14 -> "food";
					case 15 -> "shard";
					default -> null;
				};
				if (cat != null) later(() -> openCat(p, cat));
			}
			case "cat" -> {
				String cat = parts[1];
				if (s == 18) {
					later(() -> openShop(p));
					return;
				}
				int i = s - 9;
				if (i < 0 || i >= shop.getOrDefault(cat, List.of()).size() || s > 17) return;
				qty.put(p.getUniqueId(), 1);
				later(() -> openBuy(p, cat, i));
			}
			case "buy" -> {
				String cat = parts[1];
				int i = Integer.parseInt(parts[2]);
				ShopItem si = shop.get(cat).get(i);
				int q = qty.getOrDefault(p.getUniqueId(), 1);
				switch (s) {
					case 9 -> q -= 64;
					case 10 -> q -= 10;
					case 11 -> q -= 1;
					case 15 -> q += 1;
					case 16 -> q += 10;
					case 17 -> q = 64;
					case 21 -> {
						later(() -> openCat(p, cat));
						return;
					}
					case 23 -> {
						buy(p, si);
						later(() -> openBuy(p, cat, i));
						return;
					}
					default -> {
						return;
					}
				}
				qty.put(p.getUniqueId(), Math.min(Math.max(q, 1), maxQty(si)));
				p.playSound(p.getLocation(), "ui.button.click", 0.5f, 1.5f);
				later(() -> openBuy(p, cat, i));
			}
			default -> {}
		}
	}

	private void later(Runnable r) {
		Bukkit.getScheduler().runTask(this, r);
	}

	@EventHandler
	public void onDrag(InventoryDragEvent e) {
		if (e.getView().getTopInventory().getHolder() instanceof Gui g && !g.state.equals("sell")) e.setCancelled(true);
	}

	@EventHandler
	public void onClose(InventoryCloseEvent e) {
		if (!(e.getInventory().getHolder() instanceof Gui g) || !g.state.equals("sell") || !(e.getPlayer() instanceof Player p)) return;
		int count = 0;
		double total = 0;
		for (ItemStack it : e.getInventory().getContents()) {
			if (it == null || it.getType().isAir()) continue;
			count += it.getAmount();
			total += sellPrice(it) * it.getAmount();
		}
		e.getInventory().clear();
		if (count == 0) return;
		addMoney(p.getUniqueId(), total);
		p.sendMessage(Txt.c("&fYou sold &7" + count + " &fitems for &a" + Txt.money(total) + "&f."));
		p.playSound(p.getLocation(), "entity.experience_orb.pickup", 1, 1.2f);
	}

	@EventHandler
	public void onJoin(PlayerJoinEvent e) {
		if (!e.getPlayer().hasPlayedBefore() && !money.containsKey(e.getPlayer().getUniqueId())) setMoney(e.getPlayer().getUniqueId(), START_BALANCE);
	}

	@EventHandler
	public void onQuit(PlayerQuitEvent e) {
		qty.remove(e.getPlayer().getUniqueId());
	}

	@SuppressWarnings("deprecation")
	private static OfflinePlayer findPlayer(String name) {
		Player online = Bukkit.getPlayerExact(name);
		if (online != null) return online;
		OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
		return cached;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
		switch (cmd.getName()) {
			case "shop" -> {
				if (sender instanceof Player p) openShop(p);
			}
			case "sell" -> {
				if (sender instanceof Player p) openSell(p);
			}
			case "bal" -> {
				if (args.length > 0) {
					OfflinePlayer t = findPlayer(args[0]);
					if (t == null) sender.sendMessage(Txt.c("&cThat player has never joined."));
					else sender.sendMessage(Txt.c("&f" + t.getName() + "'s balance: &a" + Txt.money(money(t.getUniqueId()))));
				} else if (sender instanceof Player p) sender.sendMessage(Txt.c("&fBalance: &a" + Txt.money(money(p.getUniqueId()))));
			}
			case "shards" -> {
				if (args.length > 0) {
					OfflinePlayer t = findPlayer(args[0]);
					if (t == null) sender.sendMessage(Txt.c("&cThat player has never joined."));
					else sender.sendMessage(Txt.c("&f" + t.getName() + "'s shards: &d" + Txt.num(shards(t.getUniqueId()))));
				} else if (sender instanceof Player p) sender.sendMessage(Txt.c("&fShards: &d" + Txt.num(shards(p.getUniqueId()))));
			}
			case "pay" -> {
				if (!(sender instanceof Player p)) return true;
				if (args.length < 2) return false;
				OfflinePlayer t = findPlayer(args[0]);
				double amt = Txt.parseAmount(args[1]);
				if (amt <= 0) {
					p.sendMessage(Txt.c("&cAmount must be more than 0."));
					return true;
				}
				if (t == null) {
					p.sendMessage(Txt.c("&cThat player has never joined."));
					return true;
				}
				if (t.getUniqueId().equals(p.getUniqueId())) {
					p.sendMessage(Txt.c("&cYou can't pay yourself."));
					return true;
				}
				if (money(p.getUniqueId()) < amt) {
					p.sendMessage(Txt.c("&cYou don't have enough money."));
					return true;
				}
				addMoney(p.getUniqueId(), -amt);
				addMoney(t.getUniqueId(), amt);
				p.sendMessage(Txt.c("&fYou paid &7" + t.getName() + " &a" + Txt.money(amt) + "&f."));
				if (t.getPlayer() != null) t.getPlayer().sendMessage(Txt.c("&7" + p.getName() + " &fpaid you &a" + Txt.money(amt) + "&f."));
			}
			case "eco" -> {
				if (args.length < 3) return false;
				OfflinePlayer t = findPlayer(args[1]);
				if (t == null) {
					sender.sendMessage(Txt.c("&cThat player has never joined."));
					return true;
				}
				double amt = Txt.parseAmount(args[2]);
				if (amt < 0) {
					sender.sendMessage(Txt.c("&cThat's not a valid amount. Try 1000, 10k, 1m."));
					return true;
				}
				String cur = args.length > 3 ? args[3].toLowerCase() : "money";
				boolean sh;
				if (cur.equals("shard") || cur.equals("shards") || cur.equals("s")) sh = true;
				else if (cur.equals("money")) sh = false;
				else {
					sender.sendMessage(Txt.c("&cLast word must be money or shards. Example: /eco give " + args[1] + " 1k shards"));
					return true;
				}
				UUID u = t.getUniqueId();
				double now = sh ? shards(u) : money(u);
				double nv;
				switch (args[0].toLowerCase()) {
					case "give" -> nv = now + amt;
					case "take" -> nv = Math.max(now - amt, 0);
					case "set" -> nv = amt;
					default -> {
						return false;
					}
				}
				if (sh) setShards(u, nv);
				else setMoney(u, nv);
				sender.sendMessage(Txt.c("&f" + t.getName() + " now has &a" + Txt.money(money(u)) + " &fand &d" + Txt.num(shards(u)) + " shards&f."));
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
		if (cmd.getName().equals("eco")) {
			if (args.length == 1) return List.of("give", "take", "set");
			if (args.length == 4) return List.of("money", "shards");
			if (args.length == 3) return List.of();
		}
		if (cmd.getName().equals("pay") && args.length == 2) return List.of();
		return null;
	}
}
