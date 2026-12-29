package unicoder.unicoder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import unicoder.unicoder.listeners.AnvilListener;
import unicoder.unicoder.listeners.AuctionGuardListener;
import unicoder.unicoder.listeners.BlockedItemsListener;
import unicoder.unicoder.listeners.ChatListener;
import unicoder.unicoder.listeners.ConsoleCommandListener;
import unicoder.unicoder.listeners.CraftingListener;
import unicoder.unicoder.listeners.PaperChatListener;
import unicoder.unicoder.listeners.PlayerSessionListener;
import unicoder.unicoder.listeners.SpamListener;
import unicoder.unicoder.listeners.TabCompleteListener;
import unicoder.unicoder.utils.DiscordWebhook;
import unicoder.unicoder.utils.LangManager;
import unicoder.unicoder.utils.PlayerDataManager;
import unicoder.unicoder.utils.PunishmentManager;
import unicoder.unicoder.utils.SchedulerUtils;

public class UnicoderPlugin extends JavaPlugin implements PluginMessageListener {
    private static UnicoderPlugin instance;
    private ChatListener chatListener;
    private AnvilListener anvilListener;
    private BlockedItemsListener blockedItemsListener;
    private AuctionGuardListener auctionGuardListener;
    private SpamListener spamListener;
    private TabCompleteListener tabCompleteListener;
    private LangManager langManager;
    private PlayerDataManager playerDataManager;
    private boolean customPunishmentEnabled;
    private PunishmentManager punishmentManager;
    private FileConfiguration discordConfig;
    private File discordFile;
    private FileConfiguration blockedItemsConfig;
    private File blockedItemsFile;
    public final Map<UUID, String> clientBrands = new HashMap<>();
    private boolean paper;
    private final List<UnicoderPlugin.BlockedLogEntry> blockedLogs = new ArrayList<>();

    public boolean isCustomPunishmentEnabled() {
        return this.customPunishmentEnabled;
    }

    public PunishmentManager getPunishmentManager() {
        return this.punishmentManager;
    }

    public synchronized void addBlockedLog(String playerName, String message, String reason) {
        if (this.blockedLogs.size() >= 10) {
            this.blockedLogs.remove(0);
        }

        this.blockedLogs.add(new UnicoderPlugin.BlockedLogEntry(playerName, message, reason));
    }

    public synchronized List<UnicoderPlugin.BlockedLogEntry> getBlockedLogs() {
        return new ArrayList<>(this.blockedLogs);
    }

    public boolean isPaper() {
        return this.paper;
    }

    public List<Pattern> loadSwearPatterns(String levelKey) {
        List<Pattern> patterns = new ArrayList<>();
        String basePath = "swear_filters." + levelKey;
        FileConfiguration config = this.getConfig();
        ConfigurationSection section = config.getConfigurationSection(basePath);
        if (section != null) {
            for (String lang : section.getKeys(false)) {
                if (!config.getBoolean("swear_filter_languages." + lang, true)) {
                    continue;
                }

                for (String regex : section.getStringList(lang)) {
                    try {
                        patterns.add(Pattern.compile(regex, 258));
                    } catch (Exception e) {
                        this.getLogger().log(Level.WARNING, "Invalid " + levelKey + " (" + lang + ") regex: " + regex, e);
                    }
                }
            }
        } else {
            for (String regex : config.getStringList(basePath)) {
                try {
                    patterns.add(Pattern.compile(regex, 258));
                } catch (Exception e) {
                    this.getLogger().warning("Invalid " + levelKey + " regex: " + regex);
                }
            }
        }

        return patterns;
    }

    public void onEnable() {
        instance = this;
        this.saveDefaultConfig();

        try {
            Class.forName("io.papermc.paper.event.player.AsyncChatEvent");
            this.paper = true;
        } catch (ClassNotFoundException var2) {
            this.paper = false;
        }

        this.playerDataManager = new PlayerDataManager();
        this.langManager = new LangManager(this);
        this.customPunishmentEnabled = this.getConfig().getBoolean("custom_punishment_system.enabled", true);
        this.punishmentManager = new PunishmentManager(this);
        this.createDiscordConfig();
        this.createBlockedItemsConfig();
        this.saveBuiltinLang("lang/en.yml");
        this.saveBuiltinLang("lang/tr.yml");
        this.saveBuiltinLang("lang/ru.yml");
        this.saveBuiltinLang("lang/de.yml");
        this.saveBuiltinLang("lang/es.yml");
        this.saveBuiltinLang("lang/fr.yml");
        this.chatListener = new ChatListener(this);
        this.anvilListener = new AnvilListener(this);
        this.blockedItemsListener = new BlockedItemsListener(this);
        this.auctionGuardListener = new AuctionGuardListener(this);
        this.spamListener = new SpamListener(this);
        this.tabCompleteListener = new TabCompleteListener(this);
        this.getServer().getPluginManager().registerEvents(this.chatListener, this);
        if (this.paper) {
            this.getServer().getPluginManager().registerEvents(new PaperChatListener(this, this.chatListener), this);
            this.getLogger().info("Paper detected. Registered Paper-specific chat listener.");
        } else {
            this.getLogger().info("Paper not detected. Using legacy Spigot chat listener.");
        }

        this.getServer().getPluginManager().registerEvents(this.anvilListener, this);
        this.getServer().getPluginManager().registerEvents(new CraftingListener(this), this);
        this.getServer().getPluginManager().registerEvents(this.blockedItemsListener, this);
        this.getServer().getPluginManager().registerEvents(this.auctionGuardListener, this);
        this.getServer().getPluginManager().registerEvents(this.spamListener, this);
        this.getServer().getPluginManager().registerEvents(this.tabCompleteListener, this);
        this.getServer().getPluginManager().registerEvents(new PlayerSessionListener(this), this);
        this.getServer().getPluginManager().registerEvents(new ConsoleCommandListener(this), this);
        this.getServer().getMessenger().registerIncomingPluginChannel(this, "minecraft:brand", this);
        this.printStartupLogo();
    }

    private void saveBuiltinLang(String resourcePath) {
        File f = new File(this.getDataFolder(), resourcePath);
        if (!f.exists() && this.getResource(resourcePath) != null) {
            this.saveResource(resourcePath, false);
        }
    }

    public void onDisable() {
        this.getLogger().info("CrUnicoder disabled.");
    }

    private void printStartupLogo() {
        ConsoleCommandSender console = Bukkit.getConsoleSender();
        String c = "§b";
        String w = "§f";
        String gr = "§a";
        String r = "§r";
        String y = "§e";
        console.sendMessage(r);
        console.sendMessage(c + "   ___      _   _       _               _           ");
        console.sendMessage(c + "  / __|_ _ | | | |_ _ (_)__ ___   __| |___ _ _   ");
        console.sendMessage(c + " | (__| '_|| |_| | ' \\| / _/ _ \\ / _` / -_) '_|  ");
        console.sendMessage(c + "  \\___|_|   \\___/|_||_|_\\__\\___/ \\__,_\\___|_|    ");
        console.sendMessage(r);
        console.sendMessage(w + "    " + gr + "✔ " + w + "Chat & Swear Filter (" + y + this.langManager.getLocale().toUpperCase() + w + ")");
        console.sendMessage(w + "    " + gr + "✔ " + w + "Blocked Items + Packet Guard");
        console.sendMessage(w + "    " + gr + "✔ " + w + "Auction Guard");
        console.sendMessage(w + "    " + gr + "✔ " + w + "Discord Reporting");
        console.sendMessage(w + "    " + gr + "✔ " + w + "Anti-Spam & Tab Blocker");
        console.sendMessage(w + "    " + gr + "✔ " + w + "PlayerInfo Command");
        console.sendMessage(r);
        console.sendMessage(c + "    Running " + y + "CrUnicoder v" + this.getDescription().getVersion() + " " + w + "by Croxlv");
        console.sendMessage(r);
    }

    /** @deprecated */
    public FileConfiguration getLangConfig() {
        return this.langManager.getRaw();
    }

    public LangManager getLang() {
        return this.langManager;
    }

    public void createDiscordConfig() {
        this.discordFile = new File(this.getDataFolder(), "discord.yml");
        if (!this.discordFile.exists() && this.getResource("discord.yml") != null) {
            this.saveResource("discord.yml", false);
        }

        this.discordConfig = YamlConfiguration.loadConfiguration(this.discordFile);
    }

    public FileConfiguration getDiscordConfig() {
        return this.discordConfig;
    }

    public void createBlockedItemsConfig() {
        this.blockedItemsFile = new File(this.getDataFolder(), "blocked-items.yml");
        if (!this.blockedItemsFile.exists() && this.getResource("blocked-items.yml") != null) {
            this.saveResource("blocked-items.yml", false);
        }

        this.blockedItemsConfig = YamlConfiguration.loadConfiguration(this.blockedItemsFile);
    }

    public FileConfiguration getBlockedItemsConfig() {
        return this.blockedItemsConfig;
    }

    public PlayerDataManager getPlayerDataManager() {
        return this.playerDataManager;
    }

    public SpamListener getSpamListener() {
        return this.spamListener;
    }

    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (channel.equals("minecraft:brand")) {
            String brand = new String(message, StandardCharsets.UTF_8).replaceAll("[^a-zA-Z0-9_\\-/. ]", "").trim();
            this.clientBrands.put(player.getUniqueId(), brand.isEmpty() ? "Vanilla" : brand);
        }
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase();
        if (!cmd.equals("crunicoder") && !cmd.equals("unicoder")) {
            if (cmd.equals("clearchat")) {
                if (!sender.hasPermission("crunicoder.clearchat")) {
                    sender.sendMessage(this.langManager.getPrefix() + this.langManager.get("messages.no_permission"));
                    return true;
                } else {
                    for (int i = 0; i < 100; i++) {
                        for (Player online : Bukkit.getOnlinePlayers()) {
                            online.sendMessage(" ");
                        }
                    }

                    String clearedMsg = this.langManager.get("messages.chat_cleared").replace("%player%", sender.getName());
                    Bukkit.broadcastMessage(this.langManager.getPrefix() + clearedMsg);
                    return true;
                }
            } else if (!cmd.equals("playerinfo")) {
                if (!Arrays.asList("cban", "ctempban", "cunban", "cmute", "ctempmute", "cunmute", "cipban", "cunipban", "ckick").contains(cmd)) {
                    return false;
                } else if (!this.isCustomPunishmentEnabled()) {
                    sender.sendMessage(this.langManager.getPrefix() + "§cCustom punishment system is disabled in config.");
                    return true;
                } else {
                    String permissionSuffix = cmd.startsWith("c") && !cmd.equals("ckick") ? cmd.substring(1) : cmd;
                    if (!sender.hasPermission("crunicoder." + permissionSuffix)) {
                        sender.sendMessage(this.langManager.getPrefix() + this.langManager.get("messages.no_permission"));
                        return true;
                    } else {
                        StringBuilder cmdLineBuilder = new StringBuilder(cmd);

                        for (String arg : args) {
                            cmdLineBuilder.append(" ").append(arg);
                        }

                        this.punishmentManager.executePunishmentCommand(sender, cmd, cmdLineBuilder.toString());
                        return true;
                    }
                }
            } else if (!sender.hasPermission("crunicoder.admin")) {
                sender.sendMessage(this.langManager.getPrefix() + this.langManager.get("messages.no_permission"));
                return true;
            } else if (args.length == 0) {
                sender.sendMessage(this.langManager.getPrefix() + "&cUsage: /playerinfo <name>");
                return true;
            } else {
                this.handlePlayerInfo(sender, args[0]);
                return true;
            }
        } else if (args.length > 0 && args[0].equalsIgnoreCase("logs")) {
            if (!sender.hasPermission("crunicoder.admin")) {
                sender.sendMessage(this.langManager.getPrefix() + this.langManager.get("messages.no_permission"));
                return true;
            } else {
                List<UnicoderPlugin.BlockedLogEntry> logs = this.getBlockedLogs();
                if (logs.isEmpty()) {
                    sender.sendMessage(ChatColor.translateAlternateColorCodes('&', this.langManager.getPrefix() + "&cNo blocked messages logged yet."));
                    return true;
                } else {
                    String bar = "&8&m─────────────────────────────────";
                    sender.sendMessage(ChatColor.translateAlternateColorCodes('&', bar));
                    sender.sendMessage(ChatColor.translateAlternateColorCodes('&', "&b&lCrUnicoder - Last Blocked Messages"));
                    sender.sendMessage(ChatColor.translateAlternateColorCodes('&', bar));

                    for (int i = logs.size() - 1; i >= 0; i--) {
                        UnicoderPlugin.BlockedLogEntry entry = logs.get(i);
                        String time = new SimpleDateFormat("HH:mm:ss").format(new Date(entry.timestamp));
                        sender.sendMessage(
                            ChatColor.translateAlternateColorCodes(
                                '&', "&8[&7" + time + "&8] &e" + entry.playerName + " &7» &c" + entry.message + " &8(&7Reason: &d" + entry.reason + "&8)"
                            )
                        );
                    }

                    sender.sendMessage(ChatColor.translateAlternateColorCodes('&', bar));
                    return true;
                }
            }
        } else if (args.length != 0 && !args[0].equalsIgnoreCase("reload")) {
            return false;
        } else if (!sender.hasPermission("crunicoder.admin")) {
            sender.sendMessage(this.langManager.getPrefix() + this.langManager.get("messages.no_permission"));
            return true;
        } else {
            this.reloadConfig();
            this.customPunishmentEnabled = this.getConfig().getBoolean("custom_punishment_system.enabled", true);
            if (this.punishmentManager != null) {
                this.punishmentManager.load();
            } else {
                this.punishmentManager = new PunishmentManager(this);
            }

            this.langManager.reload();
            this.createDiscordConfig();
            this.createBlockedItemsConfig();
            this.chatListener.reloadConfig();
            this.anvilListener.reloadConfig();
            this.blockedItemsListener.reloadConfig();
            this.auctionGuardListener.reloadConfig();
            this.spamListener.reloadConfig();
            this.tabCompleteListener.reloadConfig();
            sender.sendMessage(this.langManager.getPrefix() + this.langManager.get("messages.reload_success"));
            return true;
        }
    }

    private void handlePlayerInfo(CommandSender sender, String targetName) {
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            sender.sendMessage(this.langManager.getPrefix() + "&cPlayer &e" + targetName + " &cis not online.");
        } else {
            PlayerDataManager.PlayerData pd = this.playerDataManager.get(target.getUniqueId());
            String client = this.clientBrands.getOrDefault(target.getUniqueId(), "Vanilla");
            String version = this.getClientVersion(target);
            String ip = target.getAddress() != null ? target.getAddress().getAddress().getHostAddress() : "Unknown";
            String uuid = target.getUniqueId().toString();
            int violations = pd.violations;
            String joinTime = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(pd.sessionJoin));
            long onlineSec = (System.currentTimeMillis() - pd.sessionJoin) / 1000L;
            String playtime = String.format(
                "%02dh %02dm %02ds", TimeUnit.SECONDS.toHours(onlineSec), TimeUnit.SECONDS.toMinutes(onlineSec) % 60L, onlineSec % 60L
            );
            int ping = 0;

            try {
                ping = target.getPing();
            } catch (NoSuchMethodError var17) {
            }

            String modInfo = this.detectMods(client);
            String bar = "&8&m─────────────────────────────────";
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', bar));
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', "&b&lPlayerInfo &8» &e" + target.getName()));
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', bar));
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', " &7UUID:         &f" + uuid));
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', " &7IP Address:   &c" + ip));
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', " &7Client:       &a" + client));
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', " &7Version:      &a" + version));
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', " &7Ping:         &a" + ping + "ms"));
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', " &7Joined:       &e" + joinTime));
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', " &7Playtime:     &e" + playtime));
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', " &7Violations:   &c" + violations));
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', " &7Detected Mods:&d " + modInfo));
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', bar));
        }
    }

    private String detectMods(String brand) {
        if (brand != null && !brand.equalsIgnoreCase("vanilla")) {
            String lower = brand.toLowerCase();
            List<String> detected = new ArrayList<>();
            if (lower.contains("fabric")) {
                detected.add("Fabric");
            }

            if (lower.contains("forge")) {
                detected.add("Forge");
            }

            if (lower.contains("neoforge")) {
                detected.add("NeoForge");
            }

            if (lower.contains("quilt")) {
                detected.add("Quilt");
            }

            if (lower.contains("lunar")) {
                detected.add("Lunar Client");
            }

            if (lower.contains("badlion")) {
                detected.add("Badlion Client");
            }

            if (lower.contains("labymod")) {
                detected.add("LabyMod");
            }

            if (lower.contains("meteor")) {
                detected.add("Meteor Client");
            }

            if (lower.contains("impact")) {
                detected.add("Impact Client");
            }

            if (lower.contains("wurst")) {
                detected.add("Wurst Client");
            }

            if (lower.contains("feather")) {
                detected.add("Feather Client");
            }

            if (lower.contains("optifine")) {
                detected.add("OptiFine");
            }

            if (lower.contains("pvplounge")) {
                detected.add("PvP Lounge");
            }

            if (lower.contains("rankheim")) {
                detected.add("Rankheim");
            }

            if (lower.contains("aristois")) {
                detected.add("Aristois");
            }

            return detected.isEmpty() ? brand + " (unrecognized)" : String.join(", ", detected) + " &8[raw: &7" + brand + "&8]";
        } else {
            return "None detected";
        }
    }

    private String getClientVersion(Player player) {
        try {
            Plugin via = Bukkit.getPluginManager().getPlugin("ViaVersion");
            if (via != null && via.isEnabled()) {
                Class<?> apiClass = Class.forName("com.viaversion.viaversion.api.Via");
                Object api = apiClass.getMethod("getAPI").invoke(null);
                int proto = (Integer)api.getClass().getMethod("getPlayerVersion", UUID.class).invoke(api, player.getUniqueId());
                return "Protocol " + proto;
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

    public void sendBlockedItemDiscord(Player player, String itemName, String reason) {
        FileConfiguration dc = this.getDiscordConfig();
        if (dc != null && dc.getBoolean("enabled", false)) {
            String webhookUrl = dc.getString("webhook_url", "");
            if (!webhookUrl.isEmpty() && !webhookUrl.startsWith("PASTE")) {
                String client = this.clientBrands.getOrDefault(player.getUniqueId(), "Vanilla");
                String version = this.getClientVersion(player);
                String ip = player.getAddress() != null ? player.getAddress().getAddress().getHostAddress() : "Unknown";

                int ping;
                try {
                    ping = player.getPing();
                } catch (NoSuchMethodError var16) {
                    ping = -1;
                }

                String escapedItem = itemName.replace("\\", "\\\\").replace("\"", "\\\"");
                String username = dc.getString("embed.username", "CrUnicoder Guard");
                String avatar = dc.getString("embed.avatar_url", "");
                String footer = dc.getString("embed.footer", "CrUnicoder System");
                int color = 16711680;
                String json = "{\"username\": \""
                    + username
                    + "\", \"avatar_url\": \""
                    + avatar
                    + "\", \"embeds\": [{\"title\": \"\ud83d\udeab Blocked Item Attempt\", \"color\": "
                    + color
                    + ", \"fields\": [{\"name\": \"\ud83d\udc64 Player\", \"value\": \"`"
                    + player.getName()
                    + "`\", \"inline\": true}, {\"name\": \"\ud83d\udce6 Item\", \"value\": \"`"
                    + escapedItem
                    + "`\", \"inline\": true}, {\"name\": \"⚠️ Reason\", \"value\": \"`"
                    + reason
                    + "`\", \"inline\": true}, {\"name\": \"\ud83c\udf10 Version\", \"value\": \"`"
                    + version
                    + "`\", \"inline\": true}, {\"name\": \"\ud83d\udcbb Client\", \"value\": \"`"
                    + client
                    + "`\", \"inline\": true}, {\"name\": \"\ud83d\udd0c IP\", \"value\": \"`"
                    + ip
                    + "`\", \"inline\": true}, {\"name\": \"\ud83d\udce1 Ping\", \"value\": \"`"
                    + ping
                    + "ms`\", \"inline\": true}], \"footer\": {\"text\": \""
                    + footer
                    + "\"}}]}";
                SchedulerUtils.runAsync(this, () -> new DiscordWebhook(webhookUrl).send(json));
            }
        }
    }

    public static UnicoderPlugin getInstance() {
        return instance;
    }

    public static class BlockedLogEntry {
        public final String playerName;
        public final String message;
        public final String reason;
        public final long timestamp;

        public BlockedLogEntry(String playerName, String message, String reason) {
            this.playerName = playerName;
            this.message = message;
            this.reason = reason;
            this.timestamp = System.currentTimeMillis();
        }
    }
}
