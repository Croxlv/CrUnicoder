package unicoder.unicoder.listeners;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import unicoder.unicoder.UnicoderPlugin;
import unicoder.unicoder.utils.SchedulerUtils;

public class SpamListener implements Listener {
    private final UnicoderPlugin plugin;
    private final Map<UUID, List<Long>> messageTimes = new HashMap<>();
    private final Map<UUID, String> lastMessage = new HashMap<>();
    private final Map<UUID, Integer> repeatCount = new HashMap<>();
    private boolean enabled;
    private boolean floodEnabled;
    private int floodMax;
    private int floodWindowSec;
    private String floodCmd;
    private boolean repeatEnabled;
    private int repeatMax;
    private String repeatCmd;
    private boolean capsEnabled;
    private int capsMinLen;
    private int capsThreshold;
    private String capsCmd;

    public SpamListener(UnicoderPlugin plugin) {
        this.plugin = plugin;
        this.reloadConfig();
    }

    public final void reloadConfig() {
        this.enabled = this.plugin.getConfig().getBoolean("anti_spam.enabled", true);
        this.floodEnabled = this.plugin.getConfig().getBoolean("anti_spam.flood.enabled", true);
        this.floodMax = this.plugin.getConfig().getInt("anti_spam.flood.max_messages", 3);
        this.floodWindowSec = this.plugin.getConfig().getInt("anti_spam.flood.interval_seconds", 4);
        this.floodCmd = this.plugin.getConfig().getString("anti_spam.flood.mute_command", "");
        this.repeatEnabled = this.plugin.getConfig().getBoolean("anti_spam.repeat.enabled", true);
        this.repeatMax = this.plugin.getConfig().getInt("anti_spam.repeat.max_repeats", 2);
        this.repeatCmd = this.plugin.getConfig().getString("anti_spam.repeat.mute_command", "");
        this.capsEnabled = this.plugin.getConfig().getBoolean("anti_spam.caps.enabled", true);
        this.capsMinLen = this.plugin.getConfig().getInt("anti_spam.caps.min_length", 6);
        this.capsThreshold = this.plugin.getConfig().getInt("anti_spam.caps.threshold", 70);
        this.capsCmd = this.plugin.getConfig().getString("anti_spam.caps.mute_command", "");
    }

    @EventHandler(
        priority = EventPriority.HIGHEST,
        ignoreCancelled = true
    )
    public void onChat(AsyncPlayerChatEvent event) {
        if (!this.plugin.isPaper()) {
            Player player = event.getPlayer();
            String msg = event.getMessage();
            this.checkSpamAndCaps(player, msg, event::setMessage, () -> event.setCancelled(true));
        }
    }

    public boolean checkSpamAndCaps(Player player, String message, Consumer<String> messageSetter, Runnable canceller) {
        if (!this.enabled) {
            return false;
        } else if (player.hasPermission("crunicoder.bypass") || player.hasPermission("crunicoder.admin")) {
            return false;
        } else if (this.floodEnabled && this.isFlood(player)) {
            canceller.run();
            this.punish(player, "spam_warning", this.floodCmd);
            return true;
        } else if (this.repeatEnabled && this.isRepeat(player, message)) {
            canceller.run();
            this.punish(player, "repeat_warning", this.repeatCmd);
            return true;
        } else if (this.capsEnabled && this.isCaps(message)) {
            String corrected = message.toLowerCase();
            if (corrected.length() > 0 && Character.isLetter(corrected.charAt(0))) {
                corrected = Character.toUpperCase(corrected.charAt(0)) + corrected.substring(1);
            }

            messageSetter.accept(corrected);
            String prefix = this.plugin.getLang().getPrefix();
            String capsWarn = this.plugin.getLang().get("messages.caps_warning_corrected");
            if (capsWarn == null || capsWarn.isEmpty()) {
                capsWarn = "&eYour message was automatically converted to lowercase because of excessive CAPS.";
            }

            player.sendMessage(prefix + ChatColor.translateAlternateColorCodes('&', capsWarn));
            if (this.capsCmd != null && !this.capsCmd.isEmpty()) {
                String command = this.capsCmd.replace("%player%", player.getName());
                if (!this.plugin.isCustomPunishmentEnabled() || !this.plugin.getPunishmentManager().handleCommandInternally(Bukkit.getConsoleSender(), command)
                    )
                 {
                    SchedulerUtils.runTask(this.plugin, () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
                }
            }

            this.recordMessage(player, corrected);
            return false;
        } else {
            this.recordMessage(player, message);
            return false;
        }
    }

    private boolean isFlood(Player player) {
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        long window = (long)this.floodWindowSec * 1000L;
        List<Long> times = this.messageTimes.computeIfAbsent(uuid, k -> new ArrayList<>());
        times.removeIf(t -> now - t > window);
        return times.size() >= this.floodMax;
    }

    private boolean isRepeat(Player player, String msg) {
        UUID uuid = player.getUniqueId();
        String last = this.lastMessage.get(uuid);
        if (last != null && last.equalsIgnoreCase(msg)) {
            int count = this.repeatCount.merge(uuid, 1, (a, b) -> a + b);
            return count > this.repeatMax;
        } else {
            return false;
        }
    }

    private boolean isCaps(String msg) {
        if (msg.length() < this.capsMinLen) {
            return false;
        } else {
            long letters = msg.chars().filter(Character::isLetter).count();
            if (letters == 0L) {
                return false;
            } else {
                long upper = msg.chars().filter(Character::isLetter).filter(Character::isUpperCase).count();
                return upper * 100L / letters >= (long)this.capsThreshold;
            }
        }
    }

    private void recordMessage(Player player, String msg) {
        UUID uuid = player.getUniqueId();
        this.messageTimes.computeIfAbsent(uuid, k -> new ArrayList<>()).add(System.currentTimeMillis());
        String last = this.lastMessage.get(uuid);
        if (last != null && last.equalsIgnoreCase(msg)) {
            this.repeatCount.merge(uuid, 1, (a, b) -> a + b);
        } else {
            this.lastMessage.put(uuid, msg);
            this.repeatCount.put(uuid, 1);
        }
    }

    private void punish(Player player, String msgKey, String cmd) {
        player.sendMessage(this.plugin.getLang().getPrefix() + this.plugin.getLang().get("messages." + msgKey, "&cViolation detected."));
        if (cmd != null && !cmd.isEmpty()) {
            String command = cmd.replace("%player%", player.getName());
            if (!this.plugin.isCustomPunishmentEnabled() || !this.plugin.getPunishmentManager().handleCommandInternally(Bukkit.getConsoleSender(), command)) {
                SchedulerUtils.runTask(this.plugin, () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        this.messageTimes.remove(uuid);
        this.lastMessage.remove(uuid);
        this.repeatCount.remove(uuid);
    }
}
