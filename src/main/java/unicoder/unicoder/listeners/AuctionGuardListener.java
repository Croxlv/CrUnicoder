package unicoder.unicoder.listeners;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import unicoder.unicoder.UnicoderPlugin;
import unicoder.unicoder.utils.DiscordWebhook;
import unicoder.unicoder.utils.SchedulerUtils;

public class AuctionGuardListener implements Listener {
    private final UnicoderPlugin plugin;
    private boolean enabled;
    private List<String> auctionKeywords;
    private Pattern allowedCharacters;
    private final List<Pattern> swearLevel1 = new ArrayList<>();
    private final List<Pattern> swearLevel2 = new ArrayList<>();
    private final List<Pattern> swearLevel3 = new ArrayList<>();

    public AuctionGuardListener(UnicoderPlugin plugin) {
        this.plugin = plugin;
        this.reloadConfig();
    }

    public final void reloadConfig() {
        this.enabled = this.plugin.getConfig().getBoolean("auction_guard.enabled", true);
        this.auctionKeywords = this.plugin.getConfig().getStringList("auction_guard.title_keywords");
        String regex = this.plugin
            .getConfig()
            .getString(
                "allowed_characters_regex", "^[a-zA-Z0-9 \\!\\?\\.\\,\\:\\;\\-\\_\\+\\=\\(\\)\\[\\]\\{\\}\\*\\&\\%\\$\\#\\@\\'\\\"\\/\\\\ğüşıöçĞÜŞİÖÇ]*$"
            );
        this.allowedCharacters = Pattern.compile(regex, 256);
        this.swearLevel1.clear();
        this.swearLevel1.addAll(this.plugin.loadSwearPatterns("level_1"));

        this.swearLevel2.clear();
        this.swearLevel2.addAll(this.plugin.loadSwearPatterns("level_2"));

        this.swearLevel3.clear();
        this.swearLevel3.addAll(this.plugin.loadSwearPatterns("level_3"));
    }

    private boolean hasViolation(String text) {
        if (text != null && !text.isEmpty()) {
            String stripped = ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&', text));
            if (!this.allowedCharacters.matcher(stripped).matches()) {
                return true;
            } else {
                for (Pattern p : this.swearLevel3) {
                    if (p.matcher(stripped).find()) {
                        return true;
                    }
                }

                for (Pattern px : this.swearLevel2) {
                    if (px.matcher(stripped).find()) {
                        return true;
                    }
                }

                for (Pattern pxx : this.swearLevel1) {
                    if (pxx.matcher(stripped).find()) {
                        return true;
                    }
                }

                return false;
            }
        } else {
            return false;
        }
    }

    @EventHandler(
        priority = EventPriority.HIGHEST,
        ignoreCancelled = true
    )
    public void onInventoryClick(InventoryClickEvent event) {
        if (this.enabled) {
            if (event.getWhoClicked() instanceof Player player) {
                if (!player.hasPermission("crunicoder.bypass")) {
                    String title = event.getView().getTitle().toLowerCase();
                    boolean isAuction = this.auctionKeywords.stream().anyMatch(title::contains);
                    if (isAuction) {
                        ItemStack toCheck = event.getCursor();
                        if (toCheck == null || toCheck.getType().isAir()) {
                            toCheck = event.getCurrentItem();
                        }

                        if (toCheck != null && !toCheck.getType().isAir()) {
                            ItemMeta meta = toCheck.getItemMeta();
                            if (meta != null && meta.hasDisplayName()) {
                                String displayName = meta.getDisplayName();
                                if (this.hasViolation(displayName)) {
                                    event.setCancelled(true);
                                    player.sendMessage(this.plugin.getLang().getPrefix() + this.plugin.getLang().get("messages.blocked_item_auction"));
                                    this.sendDiscordReport(player, "Auction Item Name Violation", displayName);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private void sendDiscordReport(Player player, String offense, String itemName) {
        FileConfiguration discordConfig = this.plugin.getDiscordConfig();
        if (discordConfig != null && discordConfig.getBoolean("enabled", false)) {
            String webhookUrl = discordConfig.getString("webhook_url");
            if (webhookUrl != null && !webhookUrl.isEmpty() && !webhookUrl.startsWith("PASTE")) {
                String username = discordConfig.getString("embed.username", "CrUnicoder Guard");
                String avatar = discordConfig.getString("embed.avatar_url", "");
                String title = discordConfig.getString("embed.title", "⚠️ Violation Report");
                int color = discordConfig.getInt("embed.color", 16753920);
                String footer = discordConfig.getString("embed.footer", "CrUnicoder System");
                String escaped = itemName.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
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
                    + "`\", \"inline\": true}, {\"name\": \"\ud83c\udff7️ Item Name\", \"value\": \"```"
                    + escaped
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
}
