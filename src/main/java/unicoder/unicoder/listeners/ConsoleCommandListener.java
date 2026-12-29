package unicoder.unicoder.listeners;

import java.util.Arrays;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerCommandEvent;
import unicoder.unicoder.UnicoderPlugin;

public class ConsoleCommandListener implements Listener {
    private final UnicoderPlugin plugin;

    public ConsoleCommandListener(UnicoderPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onConsoleCommand(ServerCommandEvent event) {
        if (this.plugin.isCustomPunishmentEnabled()) {
            String commandLine = event.getCommand();
            String[] args = commandLine.trim().split("\\s+");
            if (args.length != 0) {
                String label = args[0].toLowerCase();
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
                    .contains(label)) {
                    boolean success = this.plugin.getPunishmentManager().handleCommandInternally(event.getSender(), commandLine);
                    if (success) {
                        event.setCancelled(true);
                    }
                }
            }
        }
    }
}
