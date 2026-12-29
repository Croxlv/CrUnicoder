package unicoder.unicoder.listeners;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import unicoder.unicoder.UnicoderPlugin;

public class PaperChatListener implements Listener {
    private final UnicoderPlugin plugin;
    private final ChatListener chatListener;

    public PaperChatListener(UnicoderPlugin plugin, ChatListener chatListener) {
        this.plugin = plugin;
        this.chatListener = chatListener;
    }

    @EventHandler(
        priority = EventPriority.HIGHEST
    )
    public void onChat(AsyncChatEvent event) {
        if (!event.isCancelled()) {
            Player player = event.getPlayer();
            String message = PlainTextComponentSerializer.plainText().serialize(event.message());
            if (this.plugin.isCustomPunishmentEnabled() && this.chatListener.checkMute(player, event)) {
                event.message(Component.empty());
            } else if (this.chatListener.checkAdvertising(player, message)) {
                event.setCancelled(true);
                event.message(Component.empty());
            } else if (this.chatListener.checkMessage(player, message)) {
                event.setCancelled(true);
                event.message(Component.empty());
            } else {
                boolean spamBlocked = this.plugin
                    .getSpamListener()
                    .checkSpamAndCaps(player, message, correctedMsg -> event.message(Component.text(correctedMsg)), () -> {
                        event.setCancelled(true);
                        event.message(Component.empty());
                    });
                if (!spamBlocked) {
                    if (this.chatListener.isItemInChatEnabled()
                        && message.toLowerCase().contains(this.chatListener.getItemInChatTrigger())
                        && this.chatListener.checkItemInChat(player)) {
                        event.setCancelled(true);
                        event.message(Component.empty());
                    }
                }
            }
        }
    }
}
