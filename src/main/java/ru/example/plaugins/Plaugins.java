package ru.example.plaugins;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public class Plaugins extends JavaPlugin {

    private WarpManager warpManager;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }

        this.warpManager = new WarpManager(this);
        this.warpManager.loadSavedCommands();

        PluginCommand danwCmd = getCommand("danw");
        if (danwCmd != null) {
            DanwCommand executor = new DanwCommand(this, warpManager);
            danwCmd.setExecutor(executor);
            danwCmd.setTabCompleter(executor);
        }

        getLogger().info("Плагин Plaugins (v" + getPluginMeta().getVersion() + ") успешно включен!");
    }

    @Override
    public void onDisable() {
        if (warpManager != null) {
            warpManager.cancelAllTeleports();
        }
    }
}
