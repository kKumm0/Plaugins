package ru.example.plaugins;

import net.kyori.adventure.bossbar.BossBar;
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
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class WarpManager {

    private final Plaugins plugin;
    private final Map<UUID, BukkitTask> activeTeleports = new HashMap<>();
    private final Map<UUID, BossBar> activeBossBars = new HashMap<>();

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

        plugin.getConfig().set("warps." + name, null);
        plugin.saveConfig();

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

    public void cancelAllTeleports() {
        activeTeleports.values().forEach(BukkitTask::cancel);
        activeTeleports.clear();

        for (Map.Entry<UUID, BossBar> entry : activeBossBars.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                player.hideBossBar(entry.getValue());
            }
        }
        activeBossBars.clear();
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

                // Проверка права plaugins.tpuse
                if (!player.hasPermission("plaugins.tpuse")) {
                    player.sendMessage(Component.text("У вас нет права (plaugins.tpuse) для использования этой команды!", NamedTextColor.RED));
                    return true;
                }

                // Проверка, не идёт ли уже отсчёт телепортации у этого игрока
                if (activeTeleports.containsKey(player.getUniqueId())) {
                    player.sendMessage(Component.text("Вы уже телепортируетесь! Дождитесь окончания отсчёта.", NamedTextColor.YELLOW));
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
                Location targetLoc = locations.get(randomIdx);
                int pointNumber = randomIdx + 1;

                startTeleportCountdown(player, name, targetLoc, pointNumber);
                return true;
            }
        };

        dynamicCmd.setDescription("Случайная телепортация на " + name);
        dynamicCmd.setUsage("/" + name);
        dynamicCmd.setPermission("plaugins.tpuse");
        commandMap.register("plaugins", dynamicCmd);

        Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
    }

    private void startTeleportCountdown(Player player, String warpName, Location targetLoc, int pointNumber) {
        final int totalSeconds = 7;
        UUID uuid = player.getUniqueId();

        BossBar bossBar = BossBar.bossBar(
                Component.text("Вы будете перенесены через " + totalSeconds, NamedTextColor.YELLOW),
                1.0f,
                BossBar.Color.YELLOW,
                BossBar.Overlay.PROGRESS
        );

        // Показываем BossBar только этому игроку
        player.showBossBar(bossBar);
        activeBossBars.put(uuid, bossBar);

        BukkitTask task = new BukkitRunnable() {
            int secondsLeft = totalSeconds;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    cleanup();
                    return;
                }

                if (secondsLeft <= 0) {
                    cleanup();
                    player.teleport(targetLoc);
                    player.sendMessage(Component.text("Вы телепортированы на " + warpName + "!", NamedTextColor.GREEN));
                    return;
                }

                bossBar.name(Component.text("Вы будете перенесены через " + secondsLeft, NamedTextColor.YELLOW));
                bossBar.progress(Math.max(0.0f, Math.min(1.0f, (float) secondsLeft / totalSeconds)));
                secondsLeft--;
            }

            private void cleanup() {
                this.cancel();
                activeTeleports.remove(uuid);
                BossBar bar = activeBossBars.remove(uuid);
                if (bar != null && player.isOnline()) {
                    player.hideBossBar(bar);
                }
            }
        }.runTaskTimer(plugin, 0L, 20L);

        activeTeleports.put(uuid, task);
    }
}
