package ru.example.plaugins;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class DanwCommand implements CommandExecutor, TabCompleter {

    private final Plaugins plugin;
    private final WarpManager warpManager;

    public DanwCommand(Plaugins plugin, WarpManager warpManager) {
        this.plugin = plugin;
        this.warpManager = warpManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Эту команду может использовать только игрок!", NamedTextColor.RED));
            return true;
        }

        if (args.length == 0) {
            sendHelp(player);
            return true;
        }

        // 1. Создание: /danw create [name] [сколько тп]
        if (args[0].equalsIgnoreCase("create")) {
            if (args.length != 3) {
                player.sendMessage(Component.text("Использование: /danw create [name] [сколько тп]", NamedTextColor.RED));
                return true;
            }

            String warpName = args[1].replace("/", "");
            if (warpName.equalsIgnoreCase("create") || warpName.equalsIgnoreCase("delete")) {
                player.sendMessage(Component.text("Нельзя использовать системное слово '" + warpName + "' в качестве названия!", NamedTextColor.RED));
                return true;
            }

            int maxPoints;
            try {
                maxPoints = Integer.parseInt(args[2]);
                if (maxPoints < 1) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                player.sendMessage(Component.text("Количество точек должно быть числом больше 0!", NamedTextColor.RED));
                return true;
            }

            warpManager.createWarp(warpName, maxPoints);
            player.sendMessage(Component.text(
                    "Команда /" + warpName + " создана на " + maxPoints + " точек! Задайте первую: /danw " + warpName + " ~ ~ ~ 1",
                    NamedTextColor.GREEN
            ));
            return true;
        }

        // 2. Удаление: /danw delete [name]
        if (args[0].equalsIgnoreCase("delete")) {
            if (args.length != 2) {
                player.sendMessage(Component.text("Использование: /danw delete [name]", NamedTextColor.RED));
                return true;
            }

            String warpName = args[1].replace("/", "");
            if (warpManager.deleteWarp(warpName)) {
                player.sendMessage(Component.text("Команда /" + warpName + " и все её точки успешно удалены!", NamedTextColor.GREEN));
            } else {
                player.sendMessage(Component.text("Команда '" + warpName + "' не найдена!", NamedTextColor.RED));
            }
            return true;
        }

        // 3. Установка точки: /danw [name] [x] [y] [z] [номер]
        if (args.length == 5) {
            String warpName = args[0].replace("/", "");
            String basePath = "warps." + warpName;

            if (!warpManager.exists(warpName)) {
                player.sendMessage(Component.text("Команда '" + warpName + "' не найдена! Сначала создайте её через /danw create " + warpName + " <количество>", NamedTextColor.RED));
                return true;
            }

            int maxPoints = plugin.getConfig().getInt(basePath + ".max");
            int pointIndex;

            try {
                pointIndex = Integer.parseInt(args[4]);
            } catch (NumberFormatException e) {
                player.sendMessage(Component.text("Номер точки должен быть целым числом!", NamedTextColor.RED));
                return true;
            }

            if (pointIndex < 1 || pointIndex > maxPoints) {
                player.sendMessage(Component.text("Номер точки должен быть от 1 до " + maxPoints + "!", NamedTextColor.RED));
                return true;
            }

            if (pointIndex > 1 && !plugin.getConfig().contains(basePath + ".points." + (pointIndex - 1))) {
                player.sendMessage(Component.text(
                        "Нельзя создать точку №" + pointIndex + ", пока не создана точка №" + (pointIndex - 1) + "!",
                        NamedTextColor.RED
                ));
                return true;
            }

            try {
                Location playerLoc = player.getLocation();
                double x = parseCoordinate(args[1], playerLoc.getX());
                double y = parseCoordinate(args[2], playerLoc.getY());
                double z = parseCoordinate(args[3], playerLoc.getZ());

                String pointPath = basePath + ".points." + pointIndex;
                plugin.getConfig().set(pointPath + ".world", player.getWorld().getName());
                plugin.getConfig().set(pointPath + ".x", x);
                plugin.getConfig().set(pointPath + ".y", y);
                plugin.getConfig().set(pointPath + ".z", z);
                plugin.getConfig().set(pointPath + ".yaw", playerLoc.getYaw());
                plugin.getConfig().set(pointPath + ".pitch", playerLoc.getPitch());
                plugin.saveConfig();

                player.sendMessage(Component.text(
                        String.format("Точка №%d/%d для /%s установлена! (X=%.1f, Y=%.1f, Z=%.1f)", pointIndex, maxPoints, warpName, x, y, z),
                        NamedTextColor.GREEN
                ));
            } catch (NumberFormatException e) {
                player.sendMessage(Component.text("Ошибка! Координаты [x] [y] [z] должны быть числами или ~", NamedTextColor.RED));
            }
            return true;
        }

        sendHelp(player);
        return true;
    }

    private void sendHelp(Player player) {
        player.sendMessage(Component.text("Доступные команды:", NamedTextColor.YELLOW));
        player.sendMessage(Component.text("• /danw create [name] [сколько тп]", NamedTextColor.GRAY));
        player.sendMessage(Component.text("• /danw [name] [x] [y] [z] [номер]", NamedTextColor.GRAY));
        player.sendMessage(Component.text("• /danw delete [name]", NamedTextColor.GRAY));
    }

    private double parseCoordinate(String input, double current) throws NumberFormatException {
        if (input.equals("~")) return current;
        if (input.startsWith("~")) return current + Double.parseDouble(input.substring(1));
        return Double.parseDouble(input);
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        // 1-й аргумент: create, delete ИЛИ список уже созданных danw
        if (args.length == 1) {
            List<String> suggestions = new ArrayList<>(List.of("create", "delete"));
            suggestions.addAll(warpManager.getWarpNames());
            return suggestions.stream()
                    .filter(s -> s.toLowerCase().startsWith(args[0].toLowerCase()))
                    .toList();
        }

        // Если вводится /danw create ...
        if (args[0].equalsIgnoreCase("create")) {
            if (args.length == 2) return List.of("[name]");
            if (args.length == 3) return List.of("1", "3", "5");
            return List.of();
        }

        // Если вводится /danw delete [name] — подсказываем существующие названия
        if (args[0].equalsIgnoreCase("delete")) {
            if (args.length == 2) {
                return warpManager.getWarpNames().stream()
                        .filter(s -> s.toLowerCase().startsWith(args[1].toLowerCase()))
                        .toList();
            }
            return List.of();
        }

        // Если вводится /danw [существующее_имя] [x] [y] [z] [номер]
        String warpName = args[0];
        if (warpManager.exists(warpName)) {
            if (args.length >= 2 && args.length <= 4) {
                return List.of("~");
            }
            if (args.length == 5) {
                int max = plugin.getConfig().getInt("warps." + warpName + ".max", 1);
                ConfigurationSection points = plugin.getConfig().getConfigurationSection("warps." + warpName + ".points");
                int createdCount = (points != null) ? points.getKeys(false).size() : 0;

                List<String> numbers = new ArrayList<>();
                int nextAvailable = Math.min(createdCount + 1, max);
                numbers.add(String.valueOf(nextAvailable));
                for (int i = 1; i <= createdCount; i++) {
                    if (i != nextAvailable) numbers.add(String.valueOf(i));
                }
                return numbers;
            }
        }

        return List.of();
    }
}
