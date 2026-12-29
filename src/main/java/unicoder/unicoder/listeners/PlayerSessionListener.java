package unicoder.unicoder.listeners;

import java.util.UUID;
import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent.Result;
import unicoder.unicoder.UnicoderPlugin;
import unicoder.unicoder.utils.PunishmentManager;

public class PlayerSessionListener implements Listener {
    private final UnicoderPlugin plugin;

    public PlayerSessionListener(UnicoderPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(
        priority = EventPriority.HIGHEST
    )
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (this.plugin.isCustomPunishmentEnabled()) {
            UUID uuid = event.getUniqueId();
            String ip = event.getAddress().getHostAddress();
            PunishmentManager.PunishmentEntry ipBan = this.plugin.getPunishmentManager().getIpBan(ip);
            if (ipBan != null) {
                String kickMessage = this.plugin
                    .getLang()
                    .get(
                        "punishments.ipban_kick_format",
                        "&cYou are IP Banned from this server!\n&7Reason: &f%reason%\n&7Expiry: &f%expiry%\n&7Operator: &f%operator%"
                    )
                    .replace("%reason%", ipBan.reason)
                    .replace("%expiry%", PunishmentManager.formatRemaining(ipBan.expiry))
                    .replace("%operator%", ipBan.operator);
                event.disallow(Result.KICK_BANNED, ChatColor.translateAlternateColorCodes('&', kickMessage));
            } else {
                PunishmentManager.PunishmentEntry ban = this.plugin.getPunishmentManager().getBan(uuid);
                if (ban != null) {
                    String kickMessage = this.plugin
                        .getLang()
                        .get(
                            "punishments.ban_kick_format",
                            "&cYou are Banned from this server!\n&7Reason: &f%reason%\n&7Expiry: &f%expiry%\n&7Operator: &f%operator%"
                        )
                        .replace("%reason%", ban.reason)
                        .replace("%expiry%", PunishmentManager.formatRemaining(ban.expiry))
                        .replace("%operator%", ban.operator);
                    event.disallow(Result.KICK_BANNED, ChatColor.translateAlternateColorCodes('&', kickMessage));
                }
            }
        }
    }

    @EventHandler(
        priority = EventPriority.MONITOR
    )
    public void onJoin(PlayerJoinEvent event) {
        this.plugin.getPlayerDataManager().onJoin(event.getPlayer().getUniqueId());
    }

    @EventHandler(
        priority = EventPriority.MONITOR
    )
    public void onQuit(PlayerQuitEvent event) {
        this.plugin.getPlayerDataManager().onQuit(event.getPlayer().getUniqueId());
    }
}
