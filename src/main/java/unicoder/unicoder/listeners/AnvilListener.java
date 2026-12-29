package unicoder.unicoder.listeners;

import java.util.regex.Pattern;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import unicoder.unicoder.UnicoderPlugin;

public class AnvilListener implements Listener {
    private final UnicoderPlugin plugin;
    private Pattern allowedCharacters;

    public AnvilListener(UnicoderPlugin plugin) {
        this.plugin = plugin;
        this.reloadConfig();
    }

    public final void reloadConfig() {
        String regex = this.plugin
            .getConfig()
            .getString(
                "allowed_characters_regex", "^[a-zA-Z0-9 \\!\\?\\.\\,\\:\\;\\-\\_\\+\\=\\(\\)\\[\\]\\{\\}\\*\\&\\%\\$\\#\\@\\'\\\"\\/\\\\ğüşıöçĞÜŞİÖÇ]*$"
            );
        this.allowedCharacters = Pattern.compile(regex);
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        ItemStack result = event.getResult();
        if (result != null && result.hasItemMeta()) {
            ItemMeta meta = result.getItemMeta();
            if (meta != null && meta.hasDisplayName()) {
                String displayName = meta.getDisplayName();
                if (!this.allowedCharacters.matcher(displayName).matches()) {
                    event.setResult(null);
                }
            }
        }
    }
}
