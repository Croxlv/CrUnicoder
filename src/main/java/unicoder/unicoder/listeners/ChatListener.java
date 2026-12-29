package unicoder.unicoder.listeners;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import unicoder.unicoder.UnicoderPlugin;
import unicoder.unicoder.utils.DiscordWebhook;
import unicoder.unicoder.utils.PunishmentManager;
import unicoder.unicoder.utils.SchedulerUtils;

public class ChatListener implements Listener {
    private final UnicoderPlugin plugin;
    private Pattern allowedCharacters;
    private List<Pattern> blockedPatterns;
    private List<Pattern> swearLevel1;
    private List<Pattern> swearLevel2;
    private List<Pattern> swearLevel3;
    private List<String> strictBlockedExactWords;
    private List<Pattern> strictBlockedPatterns;
    private boolean itemInChatEnabled;
    private String itemInChatTrigger;
    private boolean adEnabled;
    private boolean adBlockLinks;
    private boolean adBlockIps;
    private boolean adBlockDiscord;
    private List<String> adWhitelist;
    private String adPunishCommand;

    public ChatListener(UnicoderPlugin plugin) {
        this.plugin = plugin;
        this.reloadConfig();
    }

    public final void reloadConfig() {
        String regex = this.plugin
            .getConfig()
            .getString(
                "allowed_characters_regex", "^[a-zA-Z0-9 \\!\\?\\.\\,\\:\\;\\-\\_\\+\\=\\(\\)\\[\\]\\{\\}\\*\\&\\%\\$\\#\\@\\'\\\"\\/\\\\ğüşıöçĞÜŞİÖÇ]*$"
            );
        this.allowedCharacters = Pattern.compile(regex, 256);
        this.blockedPatterns = new ArrayList<>();

        for (String p : this.plugin.getConfig().getStringList("blocked_patterns")) {
            try {
                this.blockedPatterns.add(Pattern.compile(p, 258));
            } catch (Exception var9) {
                this.plugin.getLogger().log(Level.WARNING, "Invalid regex pattern: {0}", p);
            }
        }

        this.swearLevel1 = this.plugin.loadSwearPatterns("level_1");
        this.swearLevel2 = this.plugin.loadSwearPatterns("level_2");
        this.swearLevel3 = this.plugin.loadSwearPatterns("level_3");

        this.strictBlockedExactWords = Arrays.asList(":unicoder:", "%img_unicoder%", "  ");
        this.strictBlockedPatterns = new ArrayList<>();
        this.strictBlockedPatterns.add(Pattern.compile("%img_[^%]*%", 2));
        this.strictBlockedPatterns.add(Pattern.compile(":[^:\\s]+:", 2));
        this.strictBlockedPatterns.add(Pattern.compile("[\\u00A7]"));
        this.strictBlockedPatterns.add(Pattern.compile("[\\uE000-\\uF8FF]"));
        this.strictBlockedPatterns.add(Pattern.compile("[\\uFDD0-\\uFDEF]"));
        this.strictBlockedPatterns.add(Pattern.compile("[\\uF900-\\uFAFF]"));
        this.strictBlockedPatterns.add(Pattern.compile("[\\u0378-\\u0379]"));
        this.itemInChatEnabled = this.plugin.getConfig().getBoolean("item_in_chat.enabled", true);
        this.itemInChatTrigger = this.plugin.getConfig().getString("item_in_chat.trigger", "[item]").toLowerCase();
        this.adEnabled = this.plugin.getConfig().getBoolean("anti_advertising.enabled", true);
        this.adBlockLinks = this.plugin.getConfig().getBoolean("anti_advertising.block_links", true);
        this.adBlockIps = this.plugin.getConfig().getBoolean("anti_advertising.block_ips", true);
        this.adBlockDiscord = this.plugin.getConfig().getBoolean("anti_advertising.block_discord", true);
        this.adWhitelist = this.plugin.getConfig().getStringList("anti_advertising.whitelist");
        this.adPunishCommand = this.plugin.getConfig().getString("anti_advertising.punish_command", "");
    }

    public boolean isItemInChatEnabled() {
        return this.itemInChatEnabled;
    }

    public String getItemInChatTrigger() {
        return this.itemInChatTrigger;
    }

    @EventHandler(
        priority = EventPriority.HIGHEST
    )
    public void onChat(AsyncPlayerChatEvent event) {
        if (!this.plugin.isPaper()) {
            if (!event.isCancelled()) {
                Player player = event.getPlayer();
                String message = event.getMessage();
                if (!this.plugin.isCustomPunishmentEnabled() || !this.checkMute(player, event)) {
                    if (this.checkAdvertising(player, message)) {
                        event.setCancelled(true);
                        event.setMessage("");
                        if (event.getRecipients() != null) {
                            event.getRecipients().clear();
                        }
                    } else if (this.checkMessage(player, message)) {
                        event.setCancelled(true);
                        event.setMessage("");
                        if (event.getRecipients() != null) {
                            event.getRecipients().clear();
                        }
                    } else {
                        if (this.itemInChatEnabled && message.toLowerCase().contains(this.itemInChatTrigger) && this.checkItemInChat(player)) {
                            event.setCancelled(true);
                            event.setMessage("");
                            if (event.getRecipients() != null) {
                                event.getRecipients().clear();
                            }
                        }
                    }
                }
            }
        }
    }

    @EventHandler(
        priority = EventPriority.HIGHEST
    )
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!event.isCancelled()) {
            Player player = event.getPlayer();
            String message = event.getMessage();
            String[] args = message.split(" ");
            String cmd = args[0].toLowerCase();
            if (!this.plugin.isCustomPunishmentEnabled()
                || this.plugin.getPunishmentManager().getMute(player.getUniqueId()) == null
                || !cmd.equals("/msg") && !cmd.equals("/tell") && !cmd.equals("/w") && !cmd.equals("/r") && !cmd.equals("/reply") && !cmd.equals("/me")) {
                if (this.plugin.isCustomPunishmentEnabled()) {
                    String cmdLabel = cmd.substring(1);
                    if (Arrays.asList(
                            "ban",
                            "tempban",
                            "unban",
                            "mute",
                            "tempmute",
                            "unmute",
                            "ipban",
                            "unipban",
                            "kick",
                            "cban",
                            "ctempban",
                            "cunban",
                            "cmute",
                            "ctempmute",
                            "cunmute",
                            "cipban",
                            "cunipban",
                            "ckick"
                        )
                        .contains(cmdLabel)) {
                        String permSuffix = cmdLabel.startsWith("c") && !cmdLabel.equals("kick") ? cmdLabel.substring(1) : cmdLabel;
                        if (!player.hasPermission("crunicoder." + permSuffix)) {
                            player.sendMessage(this.plugin.getLang().getPrefix() + this.plugin.getLang().get("messages.no_permission"));
                            event.setCancelled(true);
                            return;
                        }

                        String cmdLine = message.substring(1);
                        this.plugin.getPunishmentManager().handleCommandInternally(player, cmdLine);
                        event.setCancelled(true);
                        return;
                    }
                }

                List<String> blockedCmds = this.plugin.getConfig().getStringList("blocked_commands");
                if (!player.hasPermission("crunicoder.bypass") && !player.hasPermission("crunicoder.admin") && blockedCmds.contains(cmd)) {
                    event.setCancelled(true);
                    String blockedMsg = this.plugin.getConfig().getString("blocked_command_message", "&6You are not allowed to use this command.");
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&', this.plugin.getLang().getPrefix() + blockedMsg));
                } else {
                    if ((cmd.equals("/msg") || cmd.equals("/tell") || cmd.equals("/w") || cmd.equals("/r") || cmd.equals("/reply"))
                        && (args.length > 2 || cmd.equals("/r") && args.length > 1 || cmd.equals("/reply") && args.length > 1)) {
                        StringBuilder msgBuilder = new StringBuilder();
                        int startIndex = !cmd.equals("/r") && !cmd.equals("/reply") ? 2 : 1;

                        for (int i = startIndex; i < args.length; i++) {
                            msgBuilder.append(args[i]).append(" ");
                        }

                        String pmMsg = msgBuilder.toString().trim();
                        if (this.checkAdvertising(player, pmMsg) || this.checkMessage(player, pmMsg)) {
                            event.setCancelled(true);
                        }
                    }
                }
            } else {
                event.setCancelled(true);
                PunishmentManager.PunishmentEntry mute = this.plugin.getPunishmentManager().getMute(player.getUniqueId());
                String muteMessage = this.plugin
                    .getLang()
                    .get("punishments.mute_message", "&cYou are muted!\n&7Reason: &f%reason%\n&7Remaining: &f%expiry%")
                    .replace("%reason%", mute.reason)
                    .replace("%expiry%", PunishmentManager.formatRemaining(mute.expiry));
                player.sendMessage(ChatColor.translateAlternateColorCodes('&', muteMessage));
            }
        }
    }

    private boolean checkStrictWords(String message) {
        String lowerMessage = message.toLowerCase();

        for (String word : this.strictBlockedExactWords) {
            if (lowerMessage.contains(word)) {
                return true;
            }
        }

        for (Pattern pattern : this.strictBlockedPatterns) {
            if (pattern.matcher(message).find()) {
                return true;
            }
        }

        return false;
    }

    public boolean checkItemInChat(Player player) {
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held != null && held.getType() != Material.AIR) {
            ItemMeta meta = held.getItemMeta();
            if (meta != null && meta.hasDisplayName()) {
                String displayName = meta.getDisplayName();
                String stripped = ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&', displayName));
                boolean violation = !this.allowedCharacters.matcher(stripped).matches();
                if (!violation) {
                    for (Pattern pattern : this.swearLevel3) {
                        if (pattern.matcher(stripped).find()) {
                            violation = true;
                            break;
                        }
                    }
                }

                if (!violation) {
                    for (Pattern patternx : this.swearLevel2) {
                        if (patternx.matcher(stripped).find()) {
                            violation = true;
                            break;
                        }
                    }
                }

                if (!violation) {
                    for (Pattern patternxx : this.swearLevel1) {
                        if (patternxx.matcher(stripped).find()) {
                            violation = true;
                            break;
                        }
                    }
                }

                if (!violation) {
                    for (Pattern p : this.strictBlockedPatterns) {
                        if (p.matcher(displayName).find()) {
                            violation = true;
                            break;
                        }
                    }
                }

                if (violation) {
                    this.sendDiscordReport(player, "Item Name Violation", displayName);
                    player.sendMessage(this.plugin.getLang().getPrefix() + this.plugin.getLang().get("messages.item_chat_violation"));
                    return true;
                } else {
                    return false;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    public boolean checkAdvertising(Player player, String message) {
        if (this.adEnabled && !player.hasPermission("crunicoder.bypass")) {
            if (this.adBlockDiscord) {
                Pattern discordPattern = Pattern.compile("(?i)discord\\.(gg|com/invite)/[a-zA-Z0-9]+");
                if (discordPattern.matcher(message).find() && !this.isWhitelisted(message)) {
                    this.punishAd(player, message, "Discord Invite Link");
                    return true;
                }
            }

            if (this.adBlockIps) {
                Pattern ipPattern = Pattern.compile("\\b\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\b");
                if (ipPattern.matcher(message).find()) {
                    this.punishAd(player, message, "IP Address");
                    return true;
                }
            }

            if (this.adBlockLinks) {
                Pattern linkPattern = Pattern.compile("(?i)\\b(https?://)?(www\\.)?[a-zA-Z0-9-]{2,256}\\.[a-z]{2,6}\\b");
                Matcher matcher = linkPattern.matcher(message);

                while (matcher.find()) {
                    String match = matcher.group();
                    if (!this.isWhitelisted(match)) {
                        this.punishAd(player, message, "Web Link");
                        return true;
                    }
                }
            }

            return false;
        } else {
            return false;
        }
    }

    private boolean isWhitelisted(String message) {
        String lower = message.toLowerCase();

        for (String white : this.adWhitelist) {
            if (lower.contains(white.toLowerCase())) {
                return true;
            }
        }

        return false;
    }

    private void punishAd(Player player, String message, String reason) {
        this.plugin.getPlayerDataManager().addViolation(player.getUniqueId());
        this.plugin.addBlockedLog(player.getName(), message, "Advertising (" + reason + ")");
        this.sendDiscordReport(player, "Advertising (" + reason + ")", message);
        String msg = this.plugin.getLang().get("messages.ad_blocked");
        if (msg == null || msg.isEmpty()) {
            msg = "&cAdvertising is not allowed!";
        }

        player.sendMessage(this.plugin.getLang().getPrefix() + ChatColor.translateAlternateColorCodes('&', msg));
        if (this.adPunishCommand != null && !this.adPunishCommand.isEmpty()) {
            String command = this.adPunishCommand.replace("%player%", player.getName());
            if (!this.plugin.isCustomPunishmentEnabled() || !this.plugin.getPunishmentManager().handleCommandInternally(Bukkit.getConsoleSender(), command)) {
                SchedulerUtils.runTask(this.plugin, () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
            }
        }
    }

    public boolean checkMessage(Player player, String message) {
        if (this.checkStrictWords(message)) {
            this.sendDiscordReport(player, "Strict Blocked Symbol/Emoji", message);
            this.punishPlayer(player, null, "strict_emoji_warning");
            this.plugin.addBlockedLog(player.getName(), message, "Strict Word/Emoji");
            return true;
        } else if (player.hasPermission("crunicoder.bypass")) {
            return false;
        } else if (!this.allowedCharacters.matcher(message).matches()) {
            this.sendDiscordReport(player, "Unknown Unicode Character", message);
            this.punishPlayer(player, "punish_unicode", "unicode_warning");
            this.plugin.addBlockedLog(player.getName(), message, "Unicode Character");
            return true;
        } else {
            for (Pattern pattern : this.blockedPatterns) {
                if (pattern.matcher(message).find()) {
                    this.sendDiscordReport(player, "Blocked Pattern", message);
                    this.punishPlayer(player, "punish_unicode", "unicode_warning");
                    this.plugin.addBlockedLog(player.getName(), message, "Blocked Pattern");
                    return true;
                }
            }

            for (Pattern patternx : this.swearLevel3) {
                if (patternx.matcher(message).find()) {
                    this.sendDiscordReport(player, "Heavy Swear (Level 3)", message);
                    this.punishPlayer(player, "punish_swear_level_3", "swear_warning");
                    this.plugin.addBlockedLog(player.getName(), message, "Profanity (Level 3)");
                    return true;
                }
            }

            for (Pattern patternxx : this.swearLevel2) {
                if (patternxx.matcher(message).find()) {
                    this.sendDiscordReport(player, "Swear/Slang (Level 2)", message);
                    this.punishPlayer(player, "punish_swear_level_2", "swear_warning");
                    this.plugin.addBlockedLog(player.getName(), message, "Profanity (Level 2)");
                    return true;
                }
            }

            for (Pattern patternxxx : this.swearLevel1) {
                if (patternxxx.matcher(message).find()) {
                    this.sendDiscordReport(player, "Swear/Slang (Level 1)", message);
                    this.punishPlayer(player, "punish_swear_level_1", "swear_warning");
                    this.plugin.addBlockedLog(player.getName(), message, "Profanity (Level 1)");
                    return true;
                }
            }

            return false;
        }
    }

    private void punishPlayer(Player player, String commandKey, String messageKey) {
        this.plugin.getPlayerDataManager().addViolation(player.getUniqueId());
        String msg = this.plugin.getLang().get("messages." + messageKey);
        if (msg != null && !msg.isEmpty()) {
            player.sendMessage(this.plugin.getLang().getPrefix() + msg);
        }

        if (commandKey != null) {
            String rawCommand = this.plugin.getConfig().getString("commands." + commandKey);
            if (rawCommand != null && !rawCommand.isEmpty()) {
                String command = rawCommand.replace("%player%", player.getName());
                if (!this.plugin.isCustomPunishmentEnabled() || !this.plugin.getPunishmentManager().handleCommandInternally(Bukkit.getConsoleSender(), command)
                    )
                 {
                    SchedulerUtils.runTask(this.plugin, () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
                }
            }
        }
    }

    private void sendDiscordReport(Player player, String offense, String messageContent) {
        FileConfiguration discordConfig = this.plugin.getDiscordConfig();
        if (discordConfig != null && discordConfig.getBoolean("enabled", false)) {
            String webhookUrl = discordConfig.getString("webhook_url");
            if (webhookUrl != null && !webhookUrl.isEmpty() && !webhookUrl.startsWith("PASTE")) {
                String clientBrand = this.plugin.clientBrands.getOrDefault(player.getUniqueId(), "Unknown (or Vanilla)");
                String clientVersion = this.getClientVersion(player);
                int ping = 0;

                try {
                    ping = player.getPing();
                } catch (NoSuchMethodError var16) {
                }

                String escapedMessage = messageContent.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
                String username = discordConfig.getString("embed.username", "Unicoder Guard");
                String avatar = discordConfig.getString("embed.avatar_url", "");
                String title = discordConfig.getString("embed.title", "⚠️ Violation Report");
                int color = discordConfig.getInt("embed.color", 16753920);
                String footer = discordConfig.getString("embed.footer", "Unicoder System");
                String json = "{\"username\": \""
                    + username
                    + "\", \"avatar_url\": \""
                    + avatar
                    + "\", \"embeds\": [{\"title\": \""
                    + title
                    + "\", \"color\": "
                    + color
                    + ", \"fields\": [{\"name\": \"\ud83d\udc64 Player\", \"value\": \"`"
                    + player.getName()
                    + "`\", \"inline\": true}, {\"name\": \"\ud83d\udea9 Offense\", \"value\": \"`"
                    + offense
                    + "`\", \"inline\": true}, {\"name\": \"\ud83c\udf10 Client Version\", \"value\": \"`"
                    + clientVersion
                    + "`\", \"inline\": true}, {\"name\": \"\ud83d\udcbb Client\", \"value\": \"`"
                    + clientBrand
                    + "`\", \"inline\": true}, {\"name\": \"\ud83d\udce1 Ping\", \"value\": \"`"
                    + ping
                    + "ms`\", \"inline\": true}, {\"name\": \"\ud83d\udcac Caught Message\", \"value\": \"```"
                    + escapedMessage
                    + "```\", \"inline\": false} ], \"footer\": {\"text\": \""
                    + footer
                    + "\"}}]}";
                SchedulerUtils.runAsync(this.plugin, () -> {
                    DiscordWebhook webhook = new DiscordWebhook(webhookUrl);
                    webhook.send(json);
                });
            }
        }
    }

    private String getClientVersion(Player player) {
        try {
            Plugin via = Bukkit.getPluginManager().getPlugin("ViaVersion");
            if (via != null && via.isEnabled()) {
                Class<?> apiClass = Class.forName("com.viaversion.viaversion.api.Via");
                Object api = apiClass.getMethod("getAPI").invoke(null);
                int proto = (Integer)api.getClass().getMethod("getPlayerVersion", UUID.class).invoke(api, player.getUniqueId());
                return proto + " (protocol)";
            }
        } catch (Exception var7) {
        }

        try {
            Object handle = player.getClass().getMethod("getHandle").invoke(player);
            return String.valueOf(handle.getClass().getMethod("getProtocolVersion").invoke(handle));
        } catch (Exception var6) {
            return Bukkit.getBukkitVersion().split("-")[0];
        }
    }

    public boolean checkMute(Player player, Cancellable event) {
        PunishmentManager.PunishmentEntry mute = this.plugin.getPunishmentManager().getMute(player.getUniqueId());
        if (mute != null) {
            event.setCancelled(true);
            if (event instanceof AsyncPlayerChatEvent chatEvent) {
                chatEvent.setMessage("");
                if (chatEvent.getRecipients() != null) {
                    chatEvent.getRecipients().clear();
                }
            }

            String muteMessage = this.plugin
                .getLang()
                .get("punishments.mute_message", "&cYou are muted!\n&7Reason: &f%reason%\n&7Remaining: &f%expiry%")
                .replace("%reason%", mute.reason)
                .replace("%expiry%", PunishmentManager.formatRemaining(mute.expiry));
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', muteMessage));
            return true;
        } else {
            return false;
        }
    }
}
