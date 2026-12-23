package id.vortex.alert;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class VortexAlertPlugin extends JavaPlugin implements TabCompleter {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private BukkitTask autoAlertTask;
    private int autoAlertIndex = 0;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (getCommand("alert") != null) {
            getCommand("alert").setExecutor(this);
            getCommand("alert").setTabCompleter(this);
        }
        startAutoAlertTask();
        getLogger().info("VortexAlert enabled.");
    }

    @Override
    public void onDisable() {
        stopAutoAlertTask();
        getLogger().info("VortexAlert disabled.");
    }

    private void startAutoAlertTask() {
        stopAutoAlertTask();
        if (!getConfig().getBoolean("auto-alert.enabled", false)) {
            return;
        }
        List<String> messages = getConfig().getStringList("auto-alert.messages");
        if (messages.isEmpty()) {
            return;
        }
        long intervalTicks = Math.max(20L, getConfig().getLong("auto-alert.interval-seconds", 600L) * 20L);
        autoAlertTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            List<String> current = getConfig().getStringList("auto-alert.messages");
            if (current.isEmpty()) {
                return;
            }
            String message = current.get(autoAlertIndex % current.size());
            autoAlertIndex++;
            sendChatAlert(message);
        }, intervalTicks, intervalTicks);
    }

    private void stopAutoAlertTask() {
        if (autoAlertTask != null) {
            autoAlertTask.cancel();
            autoAlertTask = null;
        }
    }

    private Component color(String text) {
        return LEGACY.deserialize(text == null ? "" : text);
    }

    private String prefix() {
        return getConfig().getString("prefix", "&8[&bVortex&3Alert&8]&r ");
    }

    private void playSound(String soundName) {
        if (soundName == null || soundName.isBlank()) {
            return;
        }
        try {
            Sound sound = Sound.valueOf(soundName.toUpperCase(Locale.ROOT));
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
            }
        } catch (IllegalArgumentException ignored) {
            getLogger().warning("Invalid sound in config.yml: " + soundName);
        }
    }

    private void sendChatAlert(String message) {
        String style = getConfig().getString("chat-alert.style", "box").toLowerCase(Locale.ROOT);
        if ("simple".equals(style)) {
            Bukkit.getServer().sendMessage(color(prefix() + message));
        } else {
            String border = getConfig().getString("chat-alert.border", "&8&m----------------------------------------");
            String header = getConfig().getString("chat-alert.header", "&b&lSERVER ALERT");
            boolean footerEnabled = getConfig().getBoolean("chat-alert.footer-enabled", true);

            Bukkit.getServer().sendMessage(color(border));
            Bukkit.getServer().sendMessage(color(prefix() + header));
            Bukkit.getServer().sendMessage(color("&f" + message));
            if (footerEnabled) {
                Bukkit.getServer().sendMessage(color(border));
            }
        }
        playSound(getConfig().getString("chat-alert.sound", "BLOCK_NOTE_BLOCK_PLING"));
    }

    private void sendTitleAlert(String message) {
        long fadeIn = getConfig().getLong("title-alert.fade-in-ticks", 10L);
        long stay = getConfig().getLong("title-alert.stay-ticks", 60L);
        long fadeOut = getConfig().getLong("title-alert.fade-out-ticks", 15L);
        String heading = getConfig().getString("title-alert.title", "&b&lVORTEX ALERT");

        Title.Times times = Title.Times.times(
                Duration.ofMillis(fadeIn * 50L),
                Duration.ofMillis(stay * 50L),
                Duration.ofMillis(fadeOut * 50L)
        );
        Title title = Title.title(color(heading), color(message), times);

        for (Player player : Bukkit.getOnlinePlayers()) {
            player.showTitle(title);
        }
        playSound(getConfig().getString("title-alert.sound", "BLOCK_NOTE_BLOCK_PLING"));
    }

    private void sendActionBarAlert(String message) {
        Component component = color(prefix() + message);
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendActionBar(component);
        }
        playSound(getConfig().getString("actionbar-alert.sound", "BLOCK_NOTE_BLOCK_PLING"));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("vortexalert.admin")) {
            sender.sendMessage(color(prefix() + "&cYou do not have permission to use this command."));
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(color(prefix() + "&eUsage: /" + label + " <message|chat|title|actionbar|reload>"));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("reload")) {
            reloadConfig();
            autoAlertIndex = 0;
            startAutoAlertTask();
            sender.sendMessage(color(prefix() + "&aConfiguration reloaded."));
            return true;
        }

        if (sub.equals("chat") || sub.equals("broadcast")) {
            if (args.length < 2) {
                sender.sendMessage(color(prefix() + "&cPlease enter a message."));
                return true;
            }
            sendChatAlert(String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
            return true;
        }

        if (sub.equals("title")) {
            if (args.length < 2) {
                sender.sendMessage(color(prefix() + "&cPlease enter a message."));
                return true;
            }
            sendTitleAlert(String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
            return true;
        }

        if (sub.equals("actionbar") || sub.equals("bar")) {
            if (args.length < 2) {
                sender.sendMessage(color(prefix() + "&cPlease enter a message."));
                return true;
            }
            sendActionBarAlert(String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
            return true;
        }

        sendChatAlert(String.join(" ", args));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("vortexalert.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            String input = args[0].toLowerCase(Locale.ROOT);
            List<String> options = List.of("chat", "title", "actionbar", "reload");
            List<String> matches = new ArrayList<>();
            for (String option : options) {
                if (option.startsWith(input)) {
                    matches.add(option);
                }
            }
            return matches;
        }
        return List.of();
    }
}
