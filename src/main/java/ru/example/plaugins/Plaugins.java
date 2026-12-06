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
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class Plaugins extends JavaPlugin {

    @Override
    public void onEnable() {
        // Создаем папку плагина, если её нет, без требования встроенного config.yml
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }
        loadSavedCommands();
        getLogger().info("Плагин Plaugins успешно включен!");
    }

    private void loadSavedCommands() {
        ConfigurationSection section = getConfig().getConfigurationSection("warps");
        if (section == null) return;

        for (String name : section.getKeys(false)) {
            String worldName = section.getString(name + ".world");
            double x = section.getDouble(name + ".x");
            double y = section.getDouble(name + ".y");
            double z = section.getDouble(name + ".z");
            float yaw = (float) section.getDouble(name + ".yaw");
            float pitch = (float) section.getDouble(name + ".pitch");

            World world = worldName != null ? Bukkit.getWorld(worldName) : null;
            if (world != null) {
                registerDynamicCommand(name, new Location(world, x, y, z, yaw, pitch));
            }
        }
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!command.getName().equalsIgnoreCase("danw")) return false;

        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Эту команду может использовать только игрок!", NamedTextColor.RED));
            return true;
        }

        if (args.length != 5 || !args[0].equalsIgnoreCase("create")) {
            player.sendMessage(Component.text("Использование: /danw create <name> <x> <y> <z>", NamedTextColor.RED));
            return true;
        }

        // Берем любое введенное имя команды без слеша
        String warpName = args[1].replace("/", "");

        try {
            Location playerLoc = player.getLocation();
            double x = parseCoordinate(args[2], playerLoc.getX());
            double y = parseCoordinate(args[3], playerLoc.getY());
            double z = parseCoordinate(args[4], playerLoc.getZ());

            Location targetLoc = new Location(player.getWorld(), x, y, z, playerLoc.getYaw(), playerLoc.getPitch());

            // Сохраняем в plugins/Plaugins/config.yml
            String path = "warps." + warpName;
            getConfig().set(path + ".world", targetLoc.getWorld().getName());
            getConfig().set(path + ".x", x);
            getConfig().set(path + ".y", y);
            getConfig().set(path + ".z", z);
            getConfig().set(path + ".yaw", targetLoc.getYaw());
            getConfig().set(path + ".pitch", targetLoc.getPitch());
            saveConfig();

            // Регистрируем команду /<name> прямо во время работы сервера
            registerDynamicCommand(warpName, targetLoc);

            player.sendMessage(Component.text(
                    String.format("Команда /%s создана! Координаты: X=%.1f, Y=%.1f, Z=%.1f", warpName, x, y, z),
                    NamedTextColor.GREEN
            ));
        } catch (NumberFormatException e) {
            player.sendMessage(Component.text("Ошибка! Координаты [x] [y] [z] должны быть числами или ~", NamedTextColor.RED));
        }

        return true;
    }

    private double parseCoordinate(String input, double current) throws NumberFormatException {
        if (input.equals("~")) {
            return current;
        }
        if (input.startsWith("~")) {
            return current + Double.parseDouble(input.substring(1));
        }
        return Double.parseDouble(input);
    }

    private void registerDynamicCommand(String name, Location location) {
        CommandMap commandMap = Bukkit.getCommandMap();

        BukkitCommand dynamicCmd = new BukkitCommand(name) {
            @Override
            public boolean execute(@NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String[] args) {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Команда доступна только игрокам!", NamedTextColor.RED));
                    return true;
                }
                player.teleport(location);
                player.sendMessage(Component.text("Вы телепортированы на /" + name + "!", NamedTextColor.AQUA));
                return true;
            }
        };

        dynamicCmd.setDescription("Телепортация на точку " + name);
        dynamicCmd.setUsage("/" + name);
        commandMap.register("plaugins", dynamicCmd);

        // Обновляем список команд у всех игроков онлайн, чтобы новая команда сразу появилась в автодополнении
        Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("danw")) {
            if (args.length == 1) return List.of("create");
            if (args.length == 2) return List.of("[name]");
            if (args.length == 3) return List.of("[x]", "~");
            if (args.length == 4) return List.of("[y]", "~");
            if (args.length == 5) return List.of("[z]", "~");
        }
        return List.of();
    }
}
