package ru.example.plaugins;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

public class Plaugins extends JavaPlugin {

    @Override
    public void onEnable() {
        getLogger().info("Плагин Plaugins успешно включен!");
    }

    @Override
    public void onDisable() {
        getLogger().info("Плагин Plaugins выключен.");
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("hello")) {
            sender.sendMessage(Component.text("Плагин Plaugins работает!", NamedTextColor.GREEN));
            return true;
        }
        return false;
    }
}
