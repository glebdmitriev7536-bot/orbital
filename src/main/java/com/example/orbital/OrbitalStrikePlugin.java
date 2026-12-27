package com.example.orbital;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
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
        // E M E
        // I F I
        // E B E
        NamespacedKey nukeKey = new NamespacedKey(this, "orbital_nuke_rod");
        ShapedRecipe nukeRecipe = new ShapedRecipe(nukeKey, createOrbitalRod("nuke"));
        nukeRecipe.shape("EME", "IFI", "EBE");
        nukeRecipe.setIngredient('E', Material.END_CRYSTAL);
        nukeRecipe.setIngredient('M', Material.BEACON);
        nukeRecipe.setIngredient('I', Material.NETHERITE_INGOT);
        nukeRecipe.setIngredient('F', Material.FISHING_ROD);
        nukeRecipe.setIngredient('B', Material.NETHERITE_BLOCK);
        Bukkit.addRecipe(nukeRecipe);

        // Крафт Orbital Stab Rod:
        // E N E
        // D F D
        // E I E
        NamespacedKey stabKey = new NamespacedKey(this, "orbital_stab_rod");
        ShapedRecipe stabRecipe = new ShapedRecipe(stabKey, createOrbitalRod("stab"));
        stabRecipe.shape("ENE", "DFD", "EIE");
        stabRecipe.setIngredient('E', Material.END_CRYSTAL);
        stabRecipe.setIngredient('N', Material.NETHER_STAR);
        stabRecipe.setIngredient('D', Material.DIAMOND_BLOCK);
        stabRecipe.setIngredient('F', Material.FISHING_ROD);
        stabRecipe.setIngredient('I', Material.NETHERITE_INGOT);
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

            // Устанавливаем ровно 1 единицу прочности
            if (meta instanceof Damageable damageable) {
                damageable.setDamage(Material.FISHING_ROD.getMaxDurability() - 1);
            }

            rod.setItemMeta(meta);
        }
        return rod;
    }

    @EventHandler
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.FISHING) return;

        Player player = event.getPlayer();
        EquipmentSlot hand = event.getHand();
        ItemStack item = (hand == EquipmentSlot.OFF_HAND)
                ? player.getInventory().getItemInOffHand()
                : player.getInventory().getItemInMainHand();

        if (item.getType() != Material.FISHING_ROD || !item.hasItemMeta()) return;

        String type = item.getItemMeta().getPersistentDataContainer().get(rodKey, PersistentDataType.STRING);
        if (type == null) return;

        // Отменяем обычный заброс
        event.setCancelled(true);

        // Эффект поломки удочки (звук + частицы) и удаление из нужной руки
        World playerWorld = player.getWorld();
        playerWorld.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0f, 1.0f);
        Location particleLoc = player.getEyeLocation().add(player.getLocation().getDirection().multiply(0.5));
        playerWorld.spawnParticle(Particle.ITEM, particleLoc, 12, 0.2, 0.2, 0.2, 0.05, item.clone());

        if (item.getAmount() > 1) {
            item.setAmount(item.getAmount() - 1);
        } else {
            if (hand == EquipmentSlot.OFF_HAND) {
                player.getInventory().setItemInOffHand(null);
            } else {
                player.getInventory().setItemInMainHand(null);
            }
        }

        // Определяем точку удара по взгляду игрока (до 400 блоков, включая воду/лаву)
        Location eyeLoc = player.getEyeLocation();
        Vector direction = eyeLoc.getDirection();
        RayTraceResult ray = playerWorld.rayTraceBlocks(eyeLoc, direction, 400.0, FluidCollisionMode.ALWAYS, true);

        Location target;
        if (ray != null && ray.getHitPosition() != null) {
            target = ray.getHitPosition().toLocation(playerWorld).add(0, 1, 0);
        } else {
            target = eyeLoc.clone().add(direction.multiply(250));
        }

        World world = target.getWorld();
        if (world == null) return;

        world.playSound(target, Sound.ENTITY_WITHER_SPAWN, 3.0f, 0.6f);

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
        int rings = 5;
        for (int r = 1; r <= rings; r++) {
            double radius = r * 4.5;
            int count = r * 10;
            for (int i = 0; i < count; i++) {
                double angle = 2 * Math.PI * i / count;
                double x = center.getX() + radius * Math.cos(angle);
                double z = center.getZ() + radius * Math.sin(angle);
                spawnOrbitalTnt(new Location(world, x, spawnY, z), 60 + r * 2, 5.5f);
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
                if (waves >= 18) {
                    cancel();
                    return;
                }
                Location dropLoc = new Location(world, center.getX(), spawnY, center.getZ());
                TNTPrimed tnt = spawnOrbitalTnt(dropLoc, 45, 5.0f);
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
