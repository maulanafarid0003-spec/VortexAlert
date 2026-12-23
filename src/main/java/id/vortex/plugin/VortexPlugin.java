package id.vortex.plugin;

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

public class VortexPlugin extends JavaPlugin implements TabCompleter {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private BukkitTask autoAlertTask;
    private int autoAlertIndex = 0;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (getCommand("vortexalert") != null) {
            getCommand("vortexalert").setExecutor(this);
            getCommand("vortexalert").setTabCompleter(this);
        }
        startAutoAlertTask();
        getLogger().info("VortexPlugin aktif!");
    }

    @Override
    public void onDisable() {
        stopAutoAlertTask();
        getLogger().info("VortexPlugin nonaktif.");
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
            List<String> currentMessages = getConfig().getStringList("auto-alert.messages");
            if (currentMessages.isEmpty()) {
                return;
            }
            String raw = currentMessages.get(autoAlertIndex % currentMessages.size());
            autoAlertIndex++;
            sendBroadcast(raw);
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

    private void playAlertSound() {
        String soundName = getConfig().getString("defaults.sound", "BLOCK_NOTE_BLOCK_PLING");
        if (soundName == null || soundName.isBlank()) {
            return;
        }
        try {
            Sound sound = Sound.valueOf(soundName.toUpperCase(Locale.ROOT));
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
            }
        } catch (IllegalArgumentException ignored) {
            getLogger().warning("Sound tidak valid di config.yml: " + soundName);
        }
    }

    private void sendBroadcast(String message) {
        Component msg = color(prefix() + message);
        Bukkit.getServer().sendMessage(msg);
        playAlertSound();
    }

    private void sendTitleAlert(String message) {
        long fadeIn = getConfig().getLong("defaults.title-fade-in-ticks", 10L);
        long stay = getConfig().getLong("defaults.title-stay-ticks", 60L);
        long fadeOut = getConfig().getLong("defaults.title-fade-out-ticks", 15L);

        Title.Times times = Title.Times.times(
                Duration.ofMillis(fadeIn * 50L),
                Duration.ofMillis(stay * 50L),
                Duration.ofMillis(fadeOut * 50L)
        );
        Title title = Title.title(color("&b&lVORTEX ALERT"), color(message), times);

        for (Player player : Bukkit.getOnlinePlayers()) {
            player.showTitle(title);
        }
        playAlertSound();
    }

    private void sendActionBarAlert(String message) {
        Component actionBar = color(prefix() + message);
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendActionBar(actionBar);
        }
        playAlertSound();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("vortexplugin.admin")) {
            sender.sendMessage(color(prefix() + "&cKamu tidak punya izin."));
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(color(prefix() + "&ePakai: /" + label + " <broadcast|title|actionbar|reload> <pesan>"));
            return true;
        }

        String mode = args[0].toLowerCase(Locale.ROOT);
        if (mode.equals("reload")) {
            reloadConfig();
            autoAlertIndex = 0;
            startAutoAlertTask();
            sender.sendMessage(color(prefix() + "&aConfig VortexPlugin berhasil di-reload."));
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(color(prefix() + "&cMasukkan isi pesan alert."));
            return true;
        }

        String message = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        switch (mode) {
            case "broadcast", "chat" -> sendBroadcast(message);
            case "title" -> sendTitleAlert(message);
            case "actionbar", "bar" -> sendActionBarAlert(message);
            default -> sender.sendMessage(color(prefix() + "&cMode tidak dikenal. Gunakan: broadcast, title, actionbar, reload."));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("vortexplugin.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            String input = args[0].toLowerCase(Locale.ROOT);
            List<String> options = List.of("broadcast", "title", "actionbar", "reload");
            List<String> result = new ArrayList<>();
            for (String opt : options) {
                if (opt.startsWith(input)) {
                    result.add(opt);
                }
            }
            return result;
        }
        return List.of();
    }
}
