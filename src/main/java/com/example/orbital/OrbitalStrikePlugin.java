package com.example.orbital;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.List;

public class OrbitalStrikePlugin extends JavaPlugin implements Listener {

    private NamespacedKey rodKey;

    @Override
    public void onEnable() {
        rodKey = new NamespacedKey(this, "orbital_type");
        getServer().getPluginManager().registerEvents(this, this);
        registerRecipes();
        getLogger().info("OrbitalStrikePlugin включен! Рецепты крафта загружены.");
    }

    private void registerRecipes() {
        // Крафт Orbital Nuke Rod:
        // T N T
        // T F T
        // T B T
        NamespacedKey nukeKey = new NamespacedKey(this, "orbital_nuke_rod");
        ShapedRecipe nukeRecipe = new ShapedRecipe(nukeKey, createOrbitalRod("nuke"));
        nukeRecipe.shape("TNT", "TFT", "TBT");
        nukeRecipe.setIngredient('T', Material.TNT);
        nukeRecipe.setIngredient('N', Material.NETHER_STAR);
        nukeRecipe.setIngredient('F', Material.FISHING_ROD);
        nukeRecipe.setIngredient('B', Material.NETHERITE_INGOT);
        Bukkit.addRecipe(nukeRecipe);

        // Крафт Orbital Stab Rod:
        // T E T
        // T F T
        // T D T
        NamespacedKey stabKey = new NamespacedKey(this, "orbital_stab_rod");
        ShapedRecipe stabRecipe = new ShapedRecipe(stabKey, createOrbitalRod("stab"));
        stabRecipe.shape("TET", "TFT", "TDT");
        stabRecipe.setIngredient('T', Material.TNT);
        stabRecipe.setIngredient('E', Material.END_CRYSTAL);
        stabRecipe.setIngredient('F', Material.FISHING_ROD);
        stabRecipe.setIngredient('D', Material.DIAMOND_BLOCK);
        Bukkit.addRecipe(stabRecipe);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Команда только для игроков.");
            return true;
        }
        if (!player.hasPermission("orbital.use")) {
            player.sendMessage(ChatColor.RED + "Нет прав!");
            return true;
        }
        if (args.length != 1 || (!args[0].equalsIgnoreCase("nuke") && !args[0].equalsIgnoreCase("stab"))) {
            player.sendMessage(ChatColor.YELLOW + "Использование: /orbital <nuke|stab>");
            return true;
        }

        String type = args[0].toLowerCase();
        player.getInventory().addItem(createOrbitalRod(type));
        player.sendMessage(ChatColor.GREEN + "Вы получили Orbital Rod: " + type.toUpperCase());
        return true;
    }

    private ItemStack createOrbitalRod(String type) {
        ItemStack rod = new ItemStack(Material.FISHING_ROD);
        ItemMeta meta = rod.getItemMeta();
        if (meta != null) {
            String title = type.equals("nuke")
                    ? ChatColor.RED + "☢ Orbital Nuke Rod"
                    : ChatColor.AQUA + "⚡ Orbital Stab Rod";
            meta.setDisplayName(title);
            meta.setLore(List.of(
                    ChatColor.GRAY + "Закиньте удочку, чтобы нанести орбитальный удар",
                    ChatColor.DARK_GRAY + "Тип: " + type.toUpperCase()
            ));
            meta.getPersistentDataContainer().set(rodKey, PersistentDataType.STRING, type);
            rod.setItemMeta(meta);
        }
        return rod;
    }

    @EventHandler
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.FISHING) return;

        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType() != Material.FISHING_ROD || !item.hasItemMeta()) return;

        String type = item.getItemMeta().getPersistentDataContainer().get(rodKey, PersistentDataType.STRING);
        if (type == null) return;

        // Отменяем обычный заброс и забираем удочку
        event.setCancelled(true);
        item.setAmount(item.getAmount() - 1);

        // Определяем точку удара по взгляду игрока (до 150 блоков)
        Block targetBlock = player.getTargetBlockExact(150);
        Location target = (targetBlock != null)
                ? targetBlock.getLocation().add(0.5, 1, 0.5)
                : player.getEyeLocation().add(player.getLocation().getDirection().multiply(50));

        World world = target.getWorld();
        if (world == null) return;

        world.playSound(target, Sound.ENTITY_WITHER_SPAWN, 3.0f, 0.6f);
        player.sendMessage(ChatColor.GOLD + "Орбитальный удар (" + type.toUpperCase() + ") запущен!");

        if (type.equals("nuke")) {
            launchNuke(target);
        } else if (type.equals("stab")) {
            launchStab(target);
        }
    }

    private void launchNuke(Location center) {
        World world = center.getWorld();
        double spawnY = Math.min(center.getY() + 35, world.getMaxHeight() - 5);

        // Центральный заряд
        spawnOrbitalTnt(new Location(world, center.getX(), spawnY, center.getZ()), 60, 8.0f);

        // 5 концентрических колец TNT
        int rings = 8;
        for (int r = 1; r <= rings; r++) {
            double radius = r * 4.5;
            int count = r * 16;
            for (int i = 0; i < count; i++) {
                double angle = 2 * Math.PI * i / count;
                double x = center.getX() + radius * Math.cos(angle);
                double z = center.getZ() + radius * Math.sin(angle);
                spawnOrbitalTnt(new Location(world, x, spawnY, z), 60 + r * 2, 8.0f);
            }
        }
    }

    private void launchStab(Location center) {
        World world = center.getWorld();
        double spawnY = Math.min(center.getY() + 30, world.getMaxHeight() - 5);

        // Серия точечных зарядов, пробивающих землю до бедрока
        new BukkitRunnable() {
            int waves = 0;

            @Override
            public void run() {
                if (waves >= 40) {
                    cancel();
                    return;
                }
                Location dropLoc = new Location(world, center.getX(), spawnY, center.getZ());
                TNTPrimed tnt = spawnOrbitalTnt(dropLoc, 45, 8.0f);
                tnt.setVelocity(new Vector(0, -2.0, 0));
                waves++;
            }
        }.runTaskTimer(this, 0L, 2L);
    }

    private TNTPrimed spawnOrbitalTnt(Location loc, int fuseTicks, float yield) {
        TNTPrimed tnt = loc.getWorld().spawn(loc, TNTPrimed.class);
        tnt.setFuseTicks(fuseTicks);
        tnt.setYield(yield);
        return tnt;
    }
}
