package gg.chaossmp.chaoschat;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ChaosChatPlugin extends JavaPlugin implements CommandExecutor, TabCompleter, Listener {

    private static final Set<String> BLOCKED_PM_COMMANDS = Set.of(
            "msg", "tell", "w", "whisper", "r", "reply",
            "minecraft:msg", "minecraft:tell", "minecraft:w", "minecraft:whisper"
    );

    private final MiniMessage mm = MiniMessage.miniMessage();
    private String ownerName = "Infernus";
    private boolean lockChat = true;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();

        var cmd = getCommand("chaoschat");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }

        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("ChaosChat включён. Владелец чата: " + ownerName + ", блокировка: " + lockChat);
    }

    private void loadSettings() {
        reloadConfig();
        String configuredOwner = getConfig().getString("owner", "Infernus");
        ownerName = (configuredOwner == null || configuredOwner.isBlank()) ? "Infernus" : configuredOwner.trim();
        lockChat = getConfig().getBoolean("lock-chat", true);
    }

    private boolean isOwner(Player player) {
        return player.getName().equalsIgnoreCase(ownerName);
    }

    private void sendMsg(CommandSender sender, String key, String... replacements) {
        String raw = getConfig().getString("messages." + key, "");
        if (raw == null || raw.isEmpty()) return;

        raw = raw.replace("{owner}", ownerName);
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            raw = raw.replace(replacements[i], replacements[i + 1]);
        }
        sender.sendMessage(mm.deserialize(raw));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAsyncChat(AsyncChatEvent event) {
        if (!lockChat) {
            return;
        }

        Player player = event.getPlayer();
        if (isOwner(player)) {
            return;
        }

        event.setCancelled(true);
        sendMsg(player, "chat-muted");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        if (!lockChat) {
            return;
        }

        Player player = event.getPlayer();
        if (isOwner(player)) {
            return;
        }

        String message = event.getMessage().trim();
        if (!message.startsWith("/")) {
            return;
        }

        String rawCommand = message.substring(1).split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        if (BLOCKED_PM_COMMANDS.contains(rawCommand)) {
            event.setCancelled(true);
            sendMsg(player, "chat-muted");
        }
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (sender instanceof Player player && !player.isOp() && !isOwner(player)) {
            sendMsg(sender, "no-permission");
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            loadSettings();
            sendMsg(sender, "reloaded");
            return true;
        }

        sendMsg(sender, "status", "{locked}", lockChat ? "включена" : "выключена");
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return List.of("status", "reload").stream()
                    .filter(s -> s.startsWith(prefix))
                    .toList();
        }
        return Collections.emptyList();
    }
}
