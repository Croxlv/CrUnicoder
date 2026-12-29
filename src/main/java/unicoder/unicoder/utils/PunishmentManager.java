package unicoder.unicoder.utils;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import unicoder.unicoder.UnicoderPlugin;

public class PunishmentManager {
    private final UnicoderPlugin plugin;
    private final File file;
    private FileConfiguration config;
    private final Map<UUID, PunishmentManager.PunishmentEntry> bans = new ConcurrentHashMap<>();
    private final Map<UUID, PunishmentManager.PunishmentEntry> mutes = new ConcurrentHashMap<>();
    private final Map<String, PunishmentManager.PunishmentEntry> ipBans = new ConcurrentHashMap<>();

    public PunishmentManager(UnicoderPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "punishments.yml");
        this.load();
    }

    public synchronized void load() {
        this.bans.clear();
        this.mutes.clear();
        this.ipBans.clear();
        if (!this.file.exists()) {
            try {
                this.file.createNewFile();
            } catch (IOException var13) {
                this.plugin.getLogger().severe("Could not create punishments.yml: " + var13.getMessage());
            }
        }

        this.config = YamlConfiguration.loadConfiguration(this.file);
        if (this.config.isConfigurationSection("punishments")) {
            for (String key : this.config.getConfigurationSection("punishments").getKeys(false)) {
                String path = "punishments." + key + ".";
                String type = this.config.getString(path + "type");
                String target = this.config.getString(path + "target");
                String targetName = this.config.getString(path + "targetName");
                String reason = this.config.getString(path + "reason");
                String operator = this.config.getString(path + "operator");
                long expiry = this.config.getLong(path + "expiry");
                boolean active = this.config.getBoolean(path + "active");
                PunishmentManager.PunishmentEntry entry = new PunishmentManager.PunishmentEntry(type, target, targetName, reason, operator, expiry, active);
                if (entry.active && !entry.isExpired()) {
                    if ("BAN".equalsIgnoreCase(type)) {
                        this.bans.put(UUID.fromString(target), entry);
                    } else if ("MUTE".equalsIgnoreCase(type)) {
                        this.mutes.put(UUID.fromString(target), entry);
                    } else if ("IPBAN".equalsIgnoreCase(type)) {
                        this.ipBans.put(target, entry);
                    }
                }
            }
        }
    }

    public synchronized void save(PunishmentManager.PunishmentEntry entry) {
        String id = entry.type + "_" + entry.target.replace(":", "_").replace(".", "_") + "_" + System.currentTimeMillis();
        String path = "punishments." + id + ".";
        this.config.set(path + "type", entry.type);
        this.config.set(path + "target", entry.target);
        this.config.set(path + "targetName", entry.targetName);
        this.config.set(path + "reason", entry.reason);
        this.config.set(path + "operator", entry.operator);
        this.config.set(path + "expiry", entry.expiry);
        this.config.set(path + "active", entry.active);

        try {
            this.config.save(this.file);
        } catch (IOException var5) {
            this.plugin.getLogger().severe("Could not save punishments.yml: " + var5.getMessage());
        }
    }

    public synchronized void deactivate(String type, String target) {
        if ("BAN".equalsIgnoreCase(type)) {
            this.bans.remove(UUID.fromString(target));
        } else if ("MUTE".equalsIgnoreCase(type)) {
            this.mutes.remove(UUID.fromString(target));
        } else if ("IPBAN".equalsIgnoreCase(type)) {
            this.ipBans.remove(target);
        }

        if (this.config.isConfigurationSection("punishments")) {
            for (String key : this.config.getConfigurationSection("punishments").getKeys(false)) {
                String path = "punishments." + key + ".";
                String entryType = this.config.getString(path + "type");
                String entryTarget = this.config.getString(path + "target");
                if (type.equalsIgnoreCase(entryType) && target.equalsIgnoreCase(entryTarget)) {
                    this.config.set(path + "active", false);
                }
            }

            try {
                this.config.save(this.file);
            } catch (IOException var8) {
                this.plugin.getLogger().severe("Could not save punishments.yml: " + var8.getMessage());
            }
        }
    }

    public PunishmentManager.PunishmentEntry getBan(UUID uuid) {
        PunishmentManager.PunishmentEntry entry = this.bans.get(uuid);
        if (entry != null && entry.isExpired()) {
            this.deactivate("BAN", uuid.toString());
            return null;
        } else {
            return entry;
        }
    }

    public PunishmentManager.PunishmentEntry getMute(UUID uuid) {
        PunishmentManager.PunishmentEntry entry = this.mutes.get(uuid);
        if (entry != null && entry.isExpired()) {
            this.deactivate("MUTE", uuid.toString());
            return null;
        } else {
            return entry;
        }
    }

    public PunishmentManager.PunishmentEntry getIpBan(String ip) {
        PunishmentManager.PunishmentEntry entry = this.ipBans.get(ip);
        if (entry != null && entry.isExpired()) {
            this.deactivate("IPBAN", ip);
            return null;
        } else {
            return entry;
        }
    }

    public void addBan(UUID uuid, String name, String reason, String operator, long durationMs) {
        long expiry = durationMs > 0L ? System.currentTimeMillis() + durationMs : -1L;
        PunishmentManager.PunishmentEntry entry = new PunishmentManager.PunishmentEntry("BAN", uuid.toString(), name, reason, operator, expiry, true);
        this.bans.put(uuid, entry);
        this.save(entry);
    }

    public void addMute(UUID uuid, String name, String reason, String operator, long durationMs) {
        long expiry = durationMs > 0L ? System.currentTimeMillis() + durationMs : -1L;
        PunishmentManager.PunishmentEntry entry = new PunishmentManager.PunishmentEntry("MUTE", uuid.toString(), name, reason, operator, expiry, true);
        this.mutes.put(uuid, entry);
        this.save(entry);
    }

    public void addIpBan(String ip, String name, String reason, String operator, long durationMs) {
        long expiry = durationMs > 0L ? System.currentTimeMillis() + durationMs : -1L;
        PunishmentManager.PunishmentEntry entry = new PunishmentManager.PunishmentEntry("IPBAN", ip, name, reason, operator, expiry, true);
        this.ipBans.put(ip, entry);
        this.save(entry);
    }

    public static long parseDuration(String durationStr) {
        if (durationStr != null && !durationStr.isEmpty()) {
            try {
                char unit = durationStr.charAt(durationStr.length() - 1);
                if (Character.isDigit(unit)) {
                    return Long.parseLong(durationStr) * 1000L;
                } else {
                    long value = Long.parseLong(durationStr.substring(0, durationStr.length() - 1));
                    switch (Character.toLowerCase(unit)) {
                        case 'd':
                            return value * 24L * 60L * 60L * 1000L;
                        case 'h':
                            return value * 60L * 60L * 1000L;
                        case 'm':
                            return value * 60L * 1000L;
                        case 's':
                            return value * 1000L;
                        case 'w':
                            return value * 7L * 24L * 60L * 60L * 1000L;
                        default:
                            return -1L;
                    }
                }
            } catch (NumberFormatException var4) {
                return -1L;
            }
        } else {
            return -1L;
        }
    }

    public static String formatRemaining(long expiry) {
        if (expiry == -1L) {
            return "Permanent";
        } else {
            long diff = expiry - System.currentTimeMillis();
            if (diff <= 0L) {
                return "Expired";
            } else {
                long seconds = diff / 1000L;
                long minutes = seconds / 60L;
                long hours = minutes / 60L;
                long days = hours / 24L;
                if (days > 0L) {
                    return days + "d " + hours % 24L + "h";
                } else if (hours > 0L) {
                    return hours + "h " + minutes % 60L + "m";
                } else {
                    return minutes > 0L ? minutes + "m " + seconds % 60L + "s" : seconds + "s";
                }
            }
        }
    }

    public boolean handleCommandInternally(CommandSender sender, String commandLine) {
        String clean = commandLine.trim();
        if (clean.startsWith("/")) {
            clean = clean.substring(1);
        }

        String[] args = clean.split("\\s+");
        if (args.length == 0) {
            return false;
        } else {
            String cmd = args[0].toLowerCase();
            if (cmd.startsWith("c") && !cmd.equals("ckick")) {
                cmd = cmd.substring(1);
            }

            if (!Arrays.asList("ban", "tempban", "unban", "mute", "tempmute", "unmute", "ipban", "unipban", "kick").contains(cmd)) {
                return false;
            } else {
                String opName = sender.getName();
                if (args.length < 2) {
                    sender.sendMessage(this.plugin.getLang().getPrefix() + "§cUsage: /" + args[0] + " <player> [reason/duration]");
                    return true;
                } else {
                    String targetName = args[1];
                    switch (cmd) {
                        case "ban": {
                            UUID uuid = this.getPlayerUUID(targetName);
                            if (uuid == null) {
                                sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer not found.");
                                return true;
                            }

                            StringBuilder reasonBuilder = new StringBuilder();

                            for (int ixxxx = 2; ixxxx < args.length; ixxxx++) {
                                if (!args[ixxxx].startsWith("--sender=")) {
                                    reasonBuilder.append(args[ixxxx]).append(" ");
                                }
                            }

                            String reasonxxx = reasonBuilder.toString().trim();
                            if (reasonxxx.isEmpty()) {
                                reasonxxx = "Banned by system";
                            }

                            this.addBan(uuid, targetName, reasonxxx, opName, -1L);
                            Player targetx = Bukkit.getPlayerExact(targetName);
                            if (targetx != null) {
                                String kickMessage = this.plugin
                                    .getLang()
                                    .get(
                                        "punishments.ban_kick_format",
                                        "&cYou are Banned from this server!\n&7Reason: &f%reason%\n&7Expiry: &f%expiry%\n&7Operator: &f%operator%"
                                    )
                                    .replace("%reason%", reasonxxx)
                                    .replace("%expiry%", formatRemaining(-1L))
                                    .replace("%operator%", opName);
                                targetx.kickPlayer(ChatColor.translateAlternateColorCodes('&', kickMessage));
                            }

                            sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully banned player §e" + targetName + "§a.");
                            return true;
                        }
                        case "tempban":
                            if (args.length < 3) {
                                sender.sendMessage(this.plugin.getLang().getPrefix() + "§cUsage: /" + args[0] + " <player> <duration> [reason]");
                                return true;
                            } else {
                                UUID uuidx = this.getPlayerUUID(targetName);
                                if (uuidx == null) {
                                    sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer not found.");
                                    return true;
                                } else {
                                    long durationx = parseDuration(args[2]);
                                    if (durationx == -1L) {
                                        sender.sendMessage(this.plugin.getLang().getPrefix() + "§cInvalid duration format (e.g. 10m, 2h, 1d).");
                                        return true;
                                    }

                                    StringBuilder reasonBuilder = new StringBuilder();

                                    for (int ixxx = 3; ixxx < args.length; ixxx++) {
                                        if (!args[ixxx].startsWith("--sender=")) {
                                            reasonBuilder.append(args[ixxx]).append(" ");
                                        }
                                    }

                                    String reasonxx = reasonBuilder.toString().trim();
                                    if (reasonxx.isEmpty()) {
                                        reasonxx = "Temporarily banned by system";
                                    }

                                    this.addBan(uuidx, targetName, reasonxx, opName, durationx);
                                    Player targetx = Bukkit.getPlayerExact(targetName);
                                    if (targetx != null) {
                                        String kickMessage = this.plugin
                                            .getLang()
                                            .get(
                                                "punishments.ban_kick_format",
                                                "&cYou are Banned from this server!\n&7Reason: &f%reason%\n&7Expiry: &f%expiry%\n&7Operator: &f%operator%"
                                            )
                                            .replace("%reason%", reasonxx)
                                            .replace("%expiry%", formatRemaining(System.currentTimeMillis() + durationx))
                                            .replace("%operator%", opName);
                                        targetx.kickPlayer(ChatColor.translateAlternateColorCodes('&', kickMessage));
                                    }

                                    sender.sendMessage(
                                        this.plugin.getLang().getPrefix() + "§aSuccessfully temp-banned player §e" + targetName + " §afor §e" + args[2] + "§a."
                                    );
                                    return true;
                                }
                            }
                        case "unban": {
                            UUID uuid = this.getPlayerUUID(targetName);
                            if (uuid == null) {
                                sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer not found.");
                                return true;
                            }

                            this.deactivate("BAN", uuid.toString());
                            sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully unbanned player §e" + targetName + "§a.");
                            return true;
                        }
                        case "mute": {
                            UUID uuid = this.getPlayerUUID(targetName);
                            if (uuid == null) {
                                sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer not found.");
                                return true;
                            }

                            StringBuilder reasonBuilder = new StringBuilder();

                            for (int ixx = 2; ixx < args.length; ixx++) {
                                if (!args[ixx].startsWith("--sender=")) {
                                    reasonBuilder.append(args[ixx]).append(" ");
                                }
                            }

                            String reasonx = reasonBuilder.toString().trim();
                            if (reasonx.isEmpty()) {
                                reasonx = "Muted by system";
                            }

                            this.addMute(uuid, targetName, reasonx, opName, -1L);
                            Player targetx = Bukkit.getPlayerExact(targetName);
                            if (targetx != null) {
                                String muteMessage = this.plugin
                                    .getLang()
                                    .get("punishments.mute_message", "&cYou are muted!\n&7Reason: &f%reason%\n&7Remaining: &f%expiry%")
                                    .replace("%reason%", reasonx)
                                    .replace("%expiry%", formatRemaining(-1L));
                                targetx.sendMessage(ChatColor.translateAlternateColorCodes('&', muteMessage));
                            }

                            sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully muted player §e" + targetName + "§a.");
                            return true;
                        }
                        case "tempmute": {
                            if (args.length < 3) {
                                sender.sendMessage(this.plugin.getLang().getPrefix() + "§cUsage: /" + args[0] + " <player> <duration> [reason]");
                                return true;
                            } else {
                                UUID uuid = this.getPlayerUUID(targetName);
                                if (uuid == null) {
                                    sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer not found.");
                                    return true;
                                } else {
                                    long duration = parseDuration(args[2]);
                                    if (duration == -1L) {
                                        sender.sendMessage(this.plugin.getLang().getPrefix() + "§cInvalid duration format (e.g. 10m, 2h, 1d).");
                                        return true;
                                    }

                                    StringBuilder reasonBuilder = new StringBuilder();

                                    for (int ix = 3; ix < args.length; ix++) {
                                        if (!args[ix].startsWith("--sender=")) {
                                            reasonBuilder.append(args[ix]).append(" ");
                                        }
                                    }

                                    String reason = reasonBuilder.toString().trim();
                                    if (reason.isEmpty()) {
                                        reason = "Temporarily muted by system";
                                    }

                                    this.addMute(uuid, targetName, reason, opName, duration);
                                    Player targetx = Bukkit.getPlayerExact(targetName);
                                    if (targetx != null) {
                                        String muteMessage = this.plugin
                                            .getLang()
                                            .get("punishments.mute_message", "&cYou are muted!\n&7Reason: &f%reason%\n&7Remaining: &f%expiry%")
                                            .replace("%reason%", reason)
                                            .replace("%expiry%", formatRemaining(System.currentTimeMillis() + duration));
                                        targetx.sendMessage(ChatColor.translateAlternateColorCodes('&', muteMessage));
                                    }

                                    sender.sendMessage(
                                        this.plugin.getLang().getPrefix() + "§aSuccessfully temp-muted player §e" + targetName + " §afor §e" + args[2] + "§a."
                                    );
                                    return true;
                                }
                            }
                        }
                        case "unmute":
                            UUID uuid = this.getPlayerUUID(targetName);
                            if (uuid == null) {
                                sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer not found.");
                                return true;
                            }

                            this.deactivate("MUTE", uuid.toString());
                            sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully unmuted player §e" + targetName + "§a.");
                            return true;
                        case "ipban":
                            String targetIp = "";
                            Player targetPlayer = Bukkit.getPlayerExact(targetName);
                            if (targetPlayer != null && targetPlayer.getAddress() != null) {
                                targetIp = targetPlayer.getAddress().getAddress().getHostAddress();
                            } else {
                                if (!targetName.matches("\\b\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\b")) {
                                    sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer is not online, or invalid IP format.");
                                    return true;
                                }

                                targetIp = targetName;
                            }

                            StringBuilder reasonBuilder = new StringBuilder();

                            for (int ixxxxx = 2; ixxxxx < args.length; ixxxxx++) {
                                if (!args[ixxxxx].startsWith("--sender=")) {
                                    reasonBuilder.append(args[ixxxxx]).append(" ");
                                }
                            }

                            String reasonxxxx = reasonBuilder.toString().trim();
                            if (reasonxxxx.isEmpty()) {
                                reasonxxxx = "IP Banned by system";
                            }

                            this.addIpBan(targetIp, targetName, reasonxxxx, opName, -1L);
                            if (targetPlayer != null) {
                                String kickMessage = this.plugin
                                    .getLang()
                                    .get(
                                        "punishments.ipban_kick_format",
                                        "&cYou are IP Banned from this server!\n&7Reason: &f%reason%\n&7Expiry: &f%expiry%\n&7Operator: &f%operator%"
                                    )
                                    .replace("%reason%", reasonxxxx)
                                    .replace("%expiry%", formatRemaining(-1L))
                                    .replace("%operator%", opName);
                                targetPlayer.kickPlayer(ChatColor.translateAlternateColorCodes('&', kickMessage));
                            }

                            sender.sendMessage(
                                this.plugin.getLang().getPrefix() + "§aSuccessfully IP banned §e" + targetIp + " §a(Player: §e" + targetName + "§a)."
                            );
                            return true;
                        case "unipban":
                            String targetIp = targetName;
                            if (!targetName.matches("\\b\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\b")) {
                                targetIp = this.getIpFromConfig(targetName);
                                if (targetIp == null) {
                                    sender.sendMessage(this.plugin.getLang().getPrefix() + "§cCould not resolve IP for: " + targetName);
                                    return true;
                                }
                            }

                            this.deactivate("IPBAN", targetIp);
                            sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully IP-unbanned §e" + targetIp + "§a.");
                            return true;
                        case "kick":
                            Player target = Bukkit.getPlayerExact(targetName);
                            if (target == null) {
                                sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer is not online.");
                                return true;
                            }

                            StringBuilder reasonBuilder = new StringBuilder();

                            for (int i = 2; i < args.length; i++) {
                                if (!args[i].startsWith("--sender=")) {
                                    reasonBuilder.append(args[i]).append(" ");
                                }
                            }

                            String reason = reasonBuilder.toString().trim();
                            if (reason.isEmpty()) {
                                reason = "Kicked by system";
                            }

                            String kickMessage = this.plugin
                                .getLang()
                                .get("punishments.kick_format", "&cYou were kicked from this server!\n&7Reason: &f%reason%\n&7Operator: &f%operator%")
                                .replace("%reason%", reason)
                                .replace("%operator%", opName);
                            target.kickPlayer(ChatColor.translateAlternateColorCodes('&', kickMessage));
                            sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully kicked player §e" + targetName + "§a.");
                            return true;
                        default:
                            return false;
                    }
                }
            }
        }
    }

    public void executePunishmentCommand(CommandSender sender, String label, String commandLine) {
        String clean = commandLine.trim();
        if (clean.startsWith("/")) {
            clean = clean.substring(1);
        }

        String[] args = clean.split("\\s+");
        if (args.length < 2) {
            sender.sendMessage(this.plugin.getLang().getPrefix() + "§cUsage: /" + label + " <player> [reason/duration]");
        } else {
            String targetName = args[1];
            String opName = sender.getName();
            String normalizedLabel = label.toLowerCase();
            if (normalizedLabel.startsWith("c") && !normalizedLabel.equals("kick")) {
                normalizedLabel = normalizedLabel.substring(1);
            }

            switch (normalizedLabel) {
                case "ban":
                    UUID uuid = this.getPlayerUUID(targetName);
                    if (uuid == null) {
                        sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer not found.");
                        return;
                    }

                    StringBuilder reasonBuilder = new StringBuilder();

                    for (int i = 2; i < args.length; i++) {
                        reasonBuilder.append(args[i]).append(" ");
                    }

                    String reason = reasonBuilder.toString().trim();
                    if (reason.isEmpty()) {
                        reason = "Banned by an administrator";
                    }

                    this.addBan(uuid, targetName, reason, opName, -1L);
                    Player targetPlayer = Bukkit.getPlayerExact(targetName);
                    if (targetPlayer != null) {
                        String kickMessage = this.plugin
                            .getLang()
                            .get(
                                "punishments.ban_kick_format",
                                "&cYou are Banned from this server!\n&7Reason: &f%reason%\n&7Expiry: &f%expiry%\n&7Operator: &f%operator%"
                            )
                            .replace("%reason%", reason)
                            .replace("%expiry%", formatRemaining(-1L))
                            .replace("%operator%", opName);
                        targetPlayer.kickPlayer(ChatColor.translateAlternateColorCodes('&', kickMessage));
                    }

                    sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully banned player §e" + targetName + "§a.");
                    break;
                case "tempban":
                    if (args.length < 3) {
                        sender.sendMessage(this.plugin.getLang().getPrefix() + "§cUsage: /" + label + " <player> <duration> [reason]");
                        return;
                    }

                    UUID uuidx = this.getPlayerUUID(targetName);
                    if (uuidx == null) {
                        sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer not found.");
                        return;
                    }

                    long duration = parseDuration(args[2]);
                    if (duration == -1L) {
                        sender.sendMessage(this.plugin.getLang().getPrefix() + "§cInvalid duration format (e.g. 10m, 2h, 1d).");
                        return;
                    }

                    StringBuilder reasonBuilder = new StringBuilder();

                    for (int i = 3; i < args.length; i++) {
                        reasonBuilder.append(args[i]).append(" ");
                    }

                    String reasonx = reasonBuilder.toString().trim();
                    if (reasonx.isEmpty()) {
                        reasonx = "Temporarily banned by an administrator";
                    }

                    this.addBan(uuidx, targetName, reasonx, opName, duration);
                    Player targetPlayer = Bukkit.getPlayerExact(targetName);
                    if (targetPlayer != null) {
                        String kickMessage = this.plugin
                            .getLang()
                            .get(
                                "punishments.ban_kick_format",
                                "&cYou are Banned from this server!\n&7Reason: &f%reason%\n&7Expiry: &f%expiry%\n&7Operator: &f%operator%"
                            )
                            .replace("%reason%", reasonx)
                            .replace("%expiry%", formatRemaining(System.currentTimeMillis() + duration))
                            .replace("%operator%", opName);
                        targetPlayer.kickPlayer(ChatColor.translateAlternateColorCodes('&', kickMessage));
                    }

                    sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully temp-banned player §e" + targetName + " §afor §e" + args[2] + "§a.");
                    break;
                case "unban":
                    UUID uuid = this.getPlayerUUID(targetName);
                    if (uuid == null) {
                        sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer not found.");
                        return;
                    }

                    this.deactivate("BAN", uuid.toString());
                    sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully unbanned player §e" + targetName + "§a.");
                    break;
                case "mute":
                    UUID uuidxx = this.getPlayerUUID(targetName);
                    if (uuidxx == null) {
                        sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer not found.");
                        return;
                    }

                    StringBuilder reasonBuilder = new StringBuilder();

                    for (int i = 2; i < args.length; i++) {
                        reasonBuilder.append(args[i]).append(" ");
                    }

                    String reasonxx = reasonBuilder.toString().trim();
                    if (reasonxx.isEmpty()) {
                        reasonxx = "Muted by an administrator";
                    }

                    this.addMute(uuidxx, targetName, reasonxx, opName, -1L);
                    sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully muted player §e" + targetName + "§a.");
                    break;
                case "tempmute":
                    if (args.length < 3) {
                        sender.sendMessage(this.plugin.getLang().getPrefix() + "§cUsage: /" + label + " <player> <duration> [reason]");
                        return;
                    }

                    UUID uuidxxx = this.getPlayerUUID(targetName);
                    if (uuidxxx == null) {
                        sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer not found.");
                        return;
                    }

                    long durationx = parseDuration(args[2]);
                    if (durationx == -1L) {
                        sender.sendMessage(this.plugin.getLang().getPrefix() + "§cInvalid duration format (e.g. 10m, 2h, 1d).");
                        return;
                    }

                    StringBuilder reasonBuilder = new StringBuilder();

                    for (int i = 3; i < args.length; i++) {
                        reasonBuilder.append(args[i]).append(" ");
                    }

                    String reasonxx = reasonBuilder.toString().trim();
                    if (reasonxx.isEmpty()) {
                        reasonxx = "Temporarily muted by an administrator";
                    }

                    this.addMute(uuidxxx, targetName, reasonxx, opName, durationx);
                    sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully temp-muted player §e" + targetName + " §afor §e" + args[2] + "§a.");
                    break;
                case "unmute":
                    UUID uuid = this.getPlayerUUID(targetName);
                    if (uuid == null) {
                        sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer not found.");
                        return;
                    }

                    this.deactivate("MUTE", uuid.toString());
                    sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully unmuted player §e" + targetName + "§a.");
                    break;
                case "ipban":
                    String targetIp = "";
                    Player targetPlayer = Bukkit.getPlayerExact(targetName);
                    if (targetPlayer != null && targetPlayer.getAddress() != null) {
                        targetIp = targetPlayer.getAddress().getAddress().getHostAddress();
                    } else {
                        if (!targetName.matches("\\b\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\b")) {
                            sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer is not online, or invalid IP format.");
                            return;
                        }

                        targetIp = targetName;
                    }

                    StringBuilder reasonBuilder = new StringBuilder();

                    for (int i = 2; i < args.length; i++) {
                        reasonBuilder.append(args[i]).append(" ");
                    }

                    String reasonxx = reasonBuilder.toString().trim();
                    if (reasonxx.isEmpty()) {
                        reasonxx = "IP Banned by an administrator";
                    }

                    this.addIpBan(targetIp, targetName, reasonxx, opName, -1L);
                    if (targetPlayer != null) {
                        String kickMessage = this.plugin
                            .getLang()
                            .get(
                                "punishments.ipban_kick_format",
                                "&cYou are IP Banned from this server!\n&7Reason: &f%reason%\n&7Expiry: &f%expiry%\n&7Operator: &f%operator%"
                            )
                            .replace("%reason%", reasonxx)
                            .replace("%expiry%", formatRemaining(-1L))
                            .replace("%operator%", opName);
                        targetPlayer.kickPlayer(ChatColor.translateAlternateColorCodes('&', kickMessage));
                    }

                    sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully IP banned §e" + targetIp + " §a(Player: §e" + targetName + "§a).");
                    break;
                case "unipban":
                    String targetIp = targetName;
                    if (!targetName.matches("\\b\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\b")) {
                        targetIp = this.getIpFromConfig(targetName);
                        if (targetIp == null) {
                            sender.sendMessage(this.plugin.getLang().getPrefix() + "§cCould not resolve IP for: " + targetName);
                            return;
                        }
                    }

                    this.deactivate("IPBAN", targetIp);
                    sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully IP-unbanned §e" + targetIp + "§a.");
                    break;
                case "kick":
                    Player targetPlayerx = Bukkit.getPlayerExact(targetName);
                    if (targetPlayerx == null) {
                        sender.sendMessage(this.plugin.getLang().getPrefix() + "§cPlayer is not online.");
                        return;
                    }

                    StringBuilder reasonBuilder = new StringBuilder();

                    for (int i = 2; i < args.length; i++) {
                        reasonBuilder.append(args[i]).append(" ");
                    }

                    String reasonxxx = reasonBuilder.toString().trim();
                    if (reasonxxx.isEmpty()) {
                        reasonxxx = "Kicked by an administrator";
                    }

                    String kickMessage = this.plugin
                        .getLang()
                        .get("punishments.kick_format", "&cYou were kicked from this server!\n&7Reason: &f%reason%\n&7Operator: &f%operator%")
                        .replace("%reason%", reasonxxx)
                        .replace("%operator%", opName);
                    targetPlayerx.kickPlayer(ChatColor.translateAlternateColorCodes('&', kickMessage));
                    sender.sendMessage(this.plugin.getLang().getPrefix() + "§aSuccessfully kicked player §e" + targetName + "§a.");
            }
        }
    }

    private UUID getPlayerUUID(String name) {
        Player p = Bukkit.getPlayerExact(name);
        if (p != null) {
            return p.getUniqueId();
        } else {
            OfflinePlayer op = Bukkit.getOfflinePlayer(name);
            return !op.hasPlayedBefore() && op.getName() == null ? null : op.getUniqueId();
        }
    }

    private String getIpFromConfig(String name) {
        if (this.config.isConfigurationSection("punishments")) {
            for (String key : this.config.getConfigurationSection("punishments").getKeys(false)) {
                String path = "punishments." + key + ".";
                String type = this.config.getString(path + "type");
                String targetName = this.config.getString(path + "targetName");
                if ("IPBAN".equalsIgnoreCase(type) && name.equalsIgnoreCase(targetName)) {
                    return this.config.getString(path + "target");
                }
            }
        }

        return null;
    }

    public static class PunishmentEntry {
        public String type;
        public String target;
        public String targetName;
        public String reason;
        public String operator;
        public long expiry;
        public boolean active;

        public PunishmentEntry(String type, String target, String targetName, String reason, String operator, long expiry, boolean active) {
            this.type = type;
            this.target = target;
            this.targetName = targetName;
            this.reason = reason;
            this.operator = operator;
            this.expiry = expiry;
            this.active = active;
        }

        public boolean isExpired() {
            return this.expiry != -1L && System.currentTimeMillis() > this.expiry;
        }
    }
}
