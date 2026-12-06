package ru.example.plaugins;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.defaults.BukkitCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class WarpManager {

    private final Plaugins plugin;

    public WarpManager(Plaugins plugin) {
        this.plugin = plugin;
    }

    public void loadSavedCommands() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("warps");
        if (section == null) return;

        for (String name : section.getKeys(false)) {
            registerDynamicCommand(name);
        }
    }

    public void createWarp(String name, int maxPoints) {
        plugin.getConfig().set("warps." + name, null);
        plugin.getConfig().set("warps." + name + ".max", maxPoints);
        plugin.saveConfig();
        registerDynamicCommand(name);
    }

    public boolean deleteWarp(String name) {
        if (!exists(name)) return false;

        // Удаляем из конфига
        plugin.getConfig().set("warps." + name, null);
        plugin.saveConfig();

        // Удаляем команду из CommandMap сервера
        CommandMap commandMap = Bukkit.getCommandMap();
        Map<String, Command> knownCommands = commandMap.getKnownCommands();
        Command cmd = knownCommands.remove(name.toLowerCase());
        knownCommands.remove("plaugins:" + name.toLowerCase());
        if (cmd != null) {
            cmd.unregister(commandMap);
        }

        Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
        return true;
    }

    public boolean exists(String name) {
        return plugin.getConfig().contains("warps." + name);
    }

    public List<String> getWarpNames() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("warps");
        if (section == null) return List.of();
        return new ArrayList<>(section.getKeys(false));
    }

    public void registerDynamicCommand(String name) {
        CommandMap commandMap = Bukkit.getCommandMap();
        if (commandMap.getCommand(name) != null) return;

        BukkitCommand dynamicCmd = new BukkitCommand(name) {
            @Override
            public boolean execute(@NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String[] args) {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Команда доступна только игрокам!", NamedTextColor.RED));
                    return true;
                }

                ConfigurationSection pointsSec = plugin.getConfig().getConfigurationSection("warps." + name + ".points");
                if (pointsSec == null || pointsSec.getKeys(false).isEmpty()) {
                    player.sendMessage(Component.text("Для /" + name + " ещё не задано ни одной точки телепортации!", NamedTextColor.RED));
                    return true;
                }

                List<Location> locations = new ArrayList<>();
                for (String key : pointsSec.getKeys(false)) {
                    String worldName = pointsSec.getString(key + ".world");
                    World world = worldName != null ? Bukkit.getWorld(worldName) : null;
                    if (world != null) {
                        double x = pointsSec.getDouble(key + ".x");
                        double y = pointsSec.getDouble(key + ".y");
                        double z = pointsSec.getDouble(key + ".z");
                        float yaw = (float) pointsSec.getDouble(key + ".yaw");
                        float pitch = (float) pointsSec.getDouble(key + ".pitch");
                        locations.add(new Location(world, x, y, z, yaw, pitch));
                    }
                }

                if (locations.isEmpty()) {
                    player.sendMessage(Component.text("Ошибка: мир для точек /" + name + " не загружен!", NamedTextColor.RED));
                    return true;
                }

                int randomIdx = ThreadLocalRandom.current().nextInt(locations.size());
                player.teleport(locations.get(randomIdx));
                player.sendMessage(Component.text("Вы телепортированы на /" + name + " (точка №" + (randomIdx + 1) + ")!", NamedTextColor.AQUA));
                return true;
            }
        };

        dynamicCmd.setDescription("Случайная телепортация на " + name);
        dynamicCmd.setUsage("/" + name);
        commandMap.register("plaugins", dynamicCmd);

        Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
    }
}
