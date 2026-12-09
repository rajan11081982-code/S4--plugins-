
package com.s4.homes;

import com.booksaw.betterTeams.Team;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class Main extends JavaPlugin implements Listener {

    private final String title = ChatColor.DARK_GRAY + "Your Homes";
    private final Map<UUID, Integer> deleteMenus = new HashMap<>();

    @Override
    public void onEnable() {
        saveConfig();
        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("S4Homes enabled!");
    }

    @Override
    public void onDisable() {
        saveConfig();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command,
                             String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only!");
            return true;
        }
        openHomes(player);
        return true;
    }

    private ItemStack item(Material material, String name, String... lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(Arrays.asList(lore));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private boolean canUse(Player player, int number) {
        return number != 5 || player.hasPermission("home.vip");
    }

    private String homePath(Player player, int number) {
        return "homes." + player.getUniqueId() + "." + number;
    }

    private Location getHome(Player player, int number) {
        if (number == 0) {
            Team team = Team.getTeam(player);
            return team == null ? null : team.getTeamHome();
        }

        String path = homePath(player, number);
        if (!getConfig().contains(path + ".world")) return null;

        World world = Bukkit.getWorld(getConfig().getString(path + ".world"));
        if (world == null) return null;

        return new Location(
                world,
                getConfig().getDouble(path + ".x"),
                getConfig().getDouble(path + ".y"),
                getConfig().getDouble(path + ".z"),
                (float) getConfig().getDouble(path + ".yaw"),
                (float) getConfig().getDouble(path + ".pitch")
        );
    }

    private void setHome(Player player, int number, Location location) {
        if (number == 0) {
            Team team = Team.getTeam(player);
            if (team != null) team.setTeamHome(location);
            return;
        }

        String path = homePath(player, number);
        getConfig().set(path + ".world", location.getWorld().getName());
        getConfig().set(path + ".x", location.getX());
        getConfig().set(path + ".y", location.getY());
        getConfig().set(path + ".z", location.getZ());
        getConfig().set(path + ".yaw", location.getYaw());
        getConfig().set(path + ".pitch", location.getPitch());
        saveConfig();
    }

    private void deleteHome(Player player, int number) {
        if (number == 0) {
            Team team = Team.getTeam(player);
            if (team != null) team.deleteTeamHome();
        } else {
            getConfig().set(homePath(player, number), null);
            saveConfig();
        }
    }

    private void openHomes(Player player) {
        Inventory gui = Bukkit.createInventory(null, 27, title);

        for (int i = 0; i < 27; i++) {
            gui.setItem(i, item(Material.GRAY_STAINED_GLASS_PANE, " "));
        }

        for (int number = 0; number <= 5; number++) {
            int bedSlot = number == 0 ? 10 : 11 + number;
            int dyeSlot = bedSlot + 9;

            if (!canUse(player, number)) {
                gui.setItem(bedSlot, item(Material.RED_BED,
                        ChatColor.RED + "VIP+ Home",
                        ChatColor.GRAY + "Locked",
                        ChatColor.GRAY + "Requires VIP+"));
                gui.setItem(dyeSlot, item(Material.RED_DYE,
                        ChatColor.RED + "Locked",
                        ChatColor.GRAY + "VIP+ only"));
                continue;
            }

            Location location = getHome(player, number);
            String name = number == 0 ? "Team Base" : "Home " + number;

            if (location != null) {
                gui.setItem(bedSlot, item(
                        number == 0 ? Material.RED_BANNER : Material.LIGHT_BLUE_BED,
                        ChatColor.AQUA + name,
                        ChatColor.GRAY + "Click: " + ChatColor.WHITE + "Teleport"));

                gui.setItem(dyeSlot, item(Material.LIGHT_BLUE_DYE,
                        ChatColor.AQUA + "Delete home",
                        ChatColor.GRAY + "Click to delete"));
            } else {
                gui.setItem(bedSlot, item(
                        number == 0 ? Material.RED_BANNER : Material.GRAY_BED,
                        ChatColor.GRAY + name + " (Empty)"));

                gui.setItem(dyeSlot, item(Material.GRAY_DYE,
                        ChatColor.GREEN + "Set home here",
                        ChatColor.GRAY + "Click to set where you stand"));
            }
        }

        player.openInventory(gui);
    }

    private void openConfirm(Player player, int number) {
        String name = number == 0 ? "Team Base" : "Home " + number;

        Inventory gui = Bukkit.createInventory(
                null, 27, ChatColor.DARK_GRAY + "Delete " + name + "?");

        for (int i = 0; i < 27; i++) {
            gui.setItem(i, item(Material.GRAY_STAINED_GLASS_PANE, " "));
        }

        gui.setItem(11, item(Material.LIME_CONCRETE,
                ChatColor.GREEN + "Confirm",
                ChatColor.GRAY + "Delete " + name));

        gui.setItem(15, item(Material.RED_CONCRETE,
                ChatColor.RED + "Reject",
                ChatColor.GRAY + "Keep " + name));

        deleteMenus.put(player.getUniqueId(), number);
        player.openInventory(gui);
    }

    private void startTeleport(Player player, Location target) {
        Location start = player.getLocation().clone();

        player.sendMessage(ChatColor.YELLOW +
                "Teleporting in 5 seconds... Don't move!");

        new BukkitRunnable() {
            int seconds = 5;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancel();
                    return;
                }

                Location current = player.getLocation();

                if (!current.getWorld().equals(start.getWorld())
                        || current.distanceSquared(start) > 1) {
                    player.sendMessage(ChatColor.RED +
                            "Teleport cancelled, you moved!");
                    cancel();
                    return;
                }

                seconds--;

                if (seconds <= 0) {
                    player.teleport(target);
                    player.playSound(player.getLocation(),
                            Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
                    player.sendMessage(ChatColor.GREEN + "Teleported!");
                    cancel();
                }
            }
        }.runTaskTimer(this, 20L, 20L);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        Inventory top = event.getView().getTopInventory();
        if (event.getClickedInventory() != top) return;

        String guiTitle = event.getView().getTitle();

        if (!guiTitle.equals(title)
                && !guiTitle.startsWith(ChatColor.DARK_GRAY + "Delete ")) return;

        event.setCancelled(true);
        int slot = event.getRawSlot();

        if (guiTitle.equals(title)) {
            int number;
            boolean bed;

            if (slot == 10) {
                number = 0;
                bed = true;
            } else if (slot == 19) {
                number = 0;
                bed = false;
            } else if (slot >= 12 && slot <= 16) {
                number = slot - 11;
                bed = true;
            } else if (slot >= 21 && slot <= 25) {
                number = slot - 20;
                bed = false;
            } else {
                return;
            }

            if (!canUse(player, number)) {
                player.sendMessage(ChatColor.RED +
                        "This home is only for VIP+.");
                return;
            }

            if (number == 0 && Team.getTeam(player) == null) {
                player.sendMessage(ChatColor.RED +
                        "You are not in a team.");
                return;
            }

            Location location = getHome(player, number);

            if (bed) {
                if (location != null) {
                    player.closeInventory();
                    startTeleport(player, location);
                } else {
                    player.sendMessage(ChatColor.GRAY +
                            "Nothing set here. Click the dye below.");
                }
            } else {
                if (location != null) {
                    openConfirm(player, number);
                } else {
                    setHome(player, number, player.getLocation());
                    player.sendMessage(ChatColor.GREEN + "Set!");
                    openHomes(player);
                }
            }
        } else {
            Integer number = deleteMenus.get(player.getUniqueId());
            if (number == null) return;

            if (slot == 11) {
                deleteHome(player, number);
                player.sendMessage(ChatColor.RED + "Deleted.");
                deleteMenus.remove(player.getUniqueId());
                openHomes(player);
            } else if (slot == 15) {
                deleteMenus.remove(player.getUniqueId());
                openHomes(player);
            }
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) {
            if (event.getView().getTitle().startsWith(
                    ChatColor.DARK_GRAY + "Delete ")) {
                deleteMenus.remove(player.getUniqueId());
            }
        }
    }
}
