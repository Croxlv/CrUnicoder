package unicoder.unicoder.listeners;

import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandSendEvent;
import unicoder.unicoder.UnicoderPlugin;

public class TabCompleteListener implements Listener {
    private final UnicoderPlugin plugin;
    private boolean enabled;
    private List<String> blockedCommands;

    public TabCompleteListener(UnicoderPlugin plugin) {
        this.plugin = plugin;
        this.reloadConfig();
    }

    public final void reloadConfig() {
        this.enabled = this.plugin.getConfig().getBoolean("tab_complete_blocker.enabled", true);
        this.blockedCommands = this.plugin.getConfig().getStringList("blocked_commands");
    }

    @EventHandler(
        priority = EventPriority.HIGHEST
    )
    public void onCommandSend(PlayerCommandSendEvent event) {
        if (this.enabled) {
            Player player = event.getPlayer();
            if (!player.hasPermission("crunicoder.bypass") && !player.hasPermission("crunicoder.admin")) {
                event.getCommands().removeIf(cmd -> this.blockedCommands.contains("/" + cmd.toLowerCase()) || this.blockedCommands.contains(cmd.toLowerCase()));
            }
        }
    }
}
