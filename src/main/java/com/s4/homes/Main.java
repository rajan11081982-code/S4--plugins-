
package com.s4.homes;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

public class Main extends JavaPlugin implements Listener {

    private final int[] BED_SLOTS = {11, 12, 13, 14, 15};
    private final int[] DYE_SLOTS = {20, 21, 22, 23, 24};

    private final Map<UUID, BukkitTask> teleportTasks = new HashMap<>();

    @Override
    public void onEnable() {
        saveConfig();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("S4Homes enabled!");
    }

    @Override
    public void onDisable() {
        for (BukkitTask task : teleportTasks.values()) {
            task.cancel();
        }
        teleportTasks.clear();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command,
                             String label, String[] args) {

        if (!(sender instanceof Player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        Player player = (Player) sender;
        openHomes(player);
        return true;
    }

    private String homePath(Player player, int number) {
        return "homes." + player.getUniqueId() + ".home" + number;
    }

    private Location getHome(Player player, int number) {
        return getConfig().getLocation(homePath(player, number));
    }

    private boolean hasAccess(Player player, int number) {
        return number != 5 || player.hasPermission("home.vip");
    }

    private ItemStack createItem(Material material, String name, String lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(java.util.Collections.singletonList(lore));
            item.setItemMeta(meta);
        }

        return item;
    }

    private void openHomes(Player player) {
        MenuHolder holder = new MenuHolder(MenuType.HOMES, 0);

        Inventory inventory = Bukkit.createInventory(
                holder, 27, ChatColor.DARK_AQUA + "Your Homes"
        );

        holder.setInventory(inventory);

        for (int i = 0; i < 5; i++) {
            int number = i + 1;
            Location home = getHome(player, number);
            boolean allowed = hasAccess(player, number);

            String homeName = ChatColor.YELLOW + "Home " + number;

            String bedLore;
            if (!allowed) {
                bedLore = ChatColor.RED + "VIP permission required";
            } else if (home == null) {
                bedLore = ChatColor.GRAY + "Set this home using the dye below";
            } else {
                bedLore = ChatColor.GREEN + "Click to teleport";
            }

            inventory.setItem(
                    BED_SLOTS[i],
                    createItem(Material.WHITE_BED, homeName, bedLore)
            );

            Material dyeMaterial;
            String dyeLore;

            if (!allowed) {
                dyeMaterial = Material.GRAY_DYE;
                dyeLore = ChatColor.RED + "VIP permission required";
            } else if (home == null) {
                dyeMaterial = Material.LIME_DYE;
                dyeLore = ChatColor.GREEN + "Click to set home";
            } else {
                dyeMaterial = Material.RED_DYE;
                dyeLore = ChatColor.RED + "Click to delete home";
            }

            inventory.setItem(
                    DYE_SLOTS[i],
                    createItem(
                            dyeMaterial,
                            ChatColor.YELLOW + "Home " + number,
                            dyeLore
                    )
            );
        }

        player.openInventory(inventory);
    }

    private void openDeleteConfirmation(Player player, int number) {
        MenuHolder holder = new MenuHolder(MenuType.CONFIRM, number);

        Inventory inventory = Bukkit.createInventory(
                holder, 27, ChatColor.RED + "Delete Home?"
        );

        holder.setInventory(inventory);

        inventory.setItem(
                11,
                createItem(
                        Material.GREEN_WOOL,
                        ChatColor.GREEN + "Confirm Delete",
                        ChatColor.GRAY + "Delete Home " + number
                )
        );

        inventory.setItem(
                15,
                createItem(
                        Material.RED_WOOL,
                        ChatColor.RED + "Cancel",
                        ChatColor.GRAY + "Keep this home"
                )
        );

        player.openInventory(inventory);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        if (!(event.getInventory().getHolder() instanceof MenuHolder)) {
            return;
        }

        event.setCancelled(true);

        Player player = (Player) event.getWhoClicked();
        MenuHolder holder = (MenuHolder) event.getInventory().getHolder();

        int slot = event.getRawSlot();

        if (slot < 0 || slot >= event.getInventory().getSize()) {
            return;
        }

        if (holder.type == MenuType.HOMES) {
            for (int i = 0; i < 5; i++) {
                int number = i + 1;

                if (slot == BED_SLOTS[i]) {
                    if (!hasAccess(player, number)) {
                        player.sendMessage(
                                ChatColor.RED + "You need home.vip permission!"
                        );
                        return;
                    }

                    Location home = getHome(player, number);

                    if (home == null) {
                        player.sendMessage(
                                ChatColor.RED + "This home is not set yet! Use the dye below."
                        );
                        return;
                    }

                    player.closeInventory();
                    startTeleport(player, home);
                    return;
                }

                if (slot == DYE_SLOTS[i]) {
                    if (!hasAccess(player, number)) {
                        player.sendMessage(
                                ChatColor.RED + "You need home.vip permission!"
                        );
                        return;
                    }

                    Location home = getHome(player, number);

                    if (home == null) {
                        getConfig().set(
                                homePath(player, number),
                                player.getLocation()
                        );
                        saveConfig();

                        player.sendMessage(
                                ChatColor.GREEN + "Home " + number + " has been set!"
                        );

                        openHomes(player);
                    } else {
                        openDeleteConfirmation(player, number);
                    }

                    return;
                }
            }
        }

        if (holder.type == MenuType.CONFIRM) {
            int number = holder.homeNumber;

            if (slot == 11) {
                getConfig().set(homePath(player, number), null);
                saveConfig();

                player.sendMessage(
                        ChatColor.GREEN + "Home " + number + " deleted!"
                );

                openHomes(player);
            } else if (slot == 15) {
                openHomes(player);
            }
        }
    }

    private void startTeleport(Player player, Location destination) {
        cancelTeleport(player);

        Location startLocation = player.getLocation().clone();
        UUID uuid = player.getUniqueId();

        player.sendMessage(
                ChatColor.YELLOW + "Teleporting in 5 seconds. Don't move!"
        );

        BukkitTask task = new BukkitRunnable() {
            int ticksLeft = 100;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancelTeleport(player);
                    return;
                }

                if (player.getWorld() != startLocation.getWorld()
                        || player.getLocation().distanceSquared(startLocation) > 1.0) {

                    player.sendMessage(
                            ChatColor.RED + "Teleport cancelled because you moved!"
                    );

                    cancelTeleport(player);
                    return;
                }

                if (ticksLeft <= 0) {
                    player.teleport(destination);
                    player.playSound(
                            player.getLocation(),
                            Sound.ENTITY_ENDERMAN_TELEPORT,
                            1.0f,
                            1.0f
                    );

                    player.sendMessage(
                            ChatColor.GREEN + "Teleported to your home!"
                    );

                    teleportTasks.remove(uuid);
                    cancel();
                    return;
                }

                if (ticksLeft % 20 == 0) {
                    player.sendMessage(
                            ChatColor.YELLOW + "Teleporting in "
                                    + (ticksLeft / 20) + "..."
                    );
                }

                ticksLeft--;
            }
        }.runTaskTimer(this, 0L, 1L);

        teleportTasks.put(uuid, task);
    }

    private void cancelTeleport(Player player) {
        BukkitTask task = teleportTasks.remove(player.getUniqueId());

        if (task != null) {
            task.cancel();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cancelTeleport(event.getPlayer());
    }

    private enum MenuType {
        HOMES,
        CONFIRM
    }

    private static class MenuHolder implements InventoryHolder {
        private final MenuType type;
        private final int homeNumber;
        private Inventory inventory;

        private MenuHolder(MenuType type, int homeNumber) {
            this.type = type;
            this.homeNumber = homeNumber;
        }

        private void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
