package unicoder.unicoder.listeners;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import unicoder.unicoder.UnicoderPlugin;
import unicoder.unicoder.utils.SchedulerUtils;

public class BlockedItemsListener implements Listener {
    private final UnicoderPlugin plugin;
    private Set<Material> blockedMaterials;
    private final Map<UUID, Long> discordCooldown = new ConcurrentHashMap<>();
    private static final long COOLDOWN_MS = 10000L;
    private Object scanTaskId = null;

    public BlockedItemsListener(UnicoderPlugin plugin) {
        this.plugin = plugin;
        this.reloadConfig();
    }

    public final void reloadConfig() {
        this.blockedMaterials = new HashSet<>();

        for (String name : this.plugin.getBlockedItemsConfig().getStringList("blocked_items")) {
            try {
                this.blockedMaterials.add(Material.valueOf(name.toUpperCase().trim()));
            } catch (IllegalArgumentException var5) {
                this.plugin.getLogger().warning("[BlockedItems] Unknown material: " + name);
            }
        }

        if (this.scanTaskId != null) {
            SchedulerUtils.cancelTask(this.scanTaskId);
            this.scanTaskId = null;
        }

        if (!this.blockedMaterials.isEmpty()) {
            this.scanTaskId = SchedulerUtils.runTaskTimer(this.plugin, () -> {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (!p.hasPermission("crunicoder.bypass")) {
                        SchedulerUtils.runTaskLater(p, this.plugin, () -> this.removeBlockedFromInventory(p, "Periodic Scan"), 0L);
                    }
                }
            }, 60L, 60L);
        }
    }

    private boolean isBlocked(ItemStack item) {
        return item != null && item.getType() != Material.AIR && this.blockedMaterials.contains(item.getType());
    }

    @EventHandler(
        priority = EventPriority.HIGHEST
    )
    public void onPrepare(PrepareItemCraftEvent event) {
        if (this.isBlocked(event.getInventory().getResult())) {
            event.getInventory().setResult(new ItemStack(Material.AIR));
        }
    }

    @EventHandler(
        priority = EventPriority.HIGHEST,
        ignoreCancelled = true
    )
    public void onCraft(CraftItemEvent event) {
        if (event.getWhoClicked() instanceof Player) {
            if (this.isBlocked(event.getRecipe().getResult())) {
                event.setCancelled(true);
                Player p = (Player)event.getWhoClicked();
                SchedulerUtils.runTaskLater(p, this.plugin, () -> this.removeBlockedFromInventory(p, "Crafting Bypass Attempt"), 2L);
                this.reportViolation(p, event.getRecipe().getResult().getType().name(), "Craft Attempt");
            }
        }
    }

    @EventHandler(
        priority = EventPriority.HIGHEST
    )
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player) {
            Player p = (Player)event.getEntity();
            if (!p.hasPermission("crunicoder.bypass")) {
                if (this.isBlocked(event.getItem().getItemStack())) {
                    event.setCancelled(true);
                    event.getItem().remove();
                    this.reportViolation(p, event.getItem().getItemStack().getType().name(), "Ground Pickup");
                }
            }
        }
    }

    @EventHandler(
        priority = EventPriority.HIGHEST,
        ignoreCancelled = true
    )
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player) {
            Player p = (Player)event.getWhoClicked();
            if (!p.hasPermission("crunicoder.bypass")) {
                boolean blocked = this.isBlocked(event.getCursor()) || this.isBlocked(event.getCurrentItem());
                if (blocked) {
                    event.setCancelled(true);
                    SchedulerUtils.runTaskLater(p, this.plugin, () -> this.removeBlockedFromInventory(p, "Inventory Click Bypass"), 1L);
                    Material mat = this.isBlocked(event.getCursor()) ? event.getCursor().getType() : event.getCurrentItem().getType();
                    this.reportViolation(p, mat.name(), "Inventory Click");
                }
            }
        }
    }

    @EventHandler(
        priority = EventPriority.HIGHEST,
        ignoreCancelled = true
    )
    public void onHopperMove(InventoryMoveItemEvent event) {
        if (this.isBlocked(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(
        priority = EventPriority.MONITOR,
        ignoreCancelled = true
    )
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player) {
            Player p = (Player)event.getPlayer();
            if (!p.hasPermission("crunicoder.bypass")) {
                SchedulerUtils.runTaskLater(p, this.plugin, () -> this.removeBlockedFromInventory(p, "Inventory Open Scan"), 1L);
            }
        }
    }

    @EventHandler(
        priority = EventPriority.MONITOR
    )
    public void onJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        if (!p.hasPermission("crunicoder.bypass")) {
            SchedulerUtils.runTaskLater(p, this.plugin, () -> this.removeBlockedFromInventory(p, "Login Scan"), 20L);
        }
    }

    private void removeBlockedFromInventory(Player p, String reason) {
        if (p.isOnline()) {
            if (!p.hasPermission("crunicoder.bypass")) {
                Inventory inv = p.getInventory();
                boolean found = false;
                Material foundMat = null;

                for (int i = 0; i < inv.getSize(); i++) {
                    ItemStack item = inv.getItem(i);
                    if (this.isBlocked(item)) {
                        foundMat = item.getType();
                        inv.setItem(i, new ItemStack(Material.AIR));
                        found = true;
                    }
                }

                if (p.getOpenInventory() != null) {
                    ItemStack cursor = p.getOpenInventory().getCursor();
                    if (this.isBlocked(cursor)) {
                        foundMat = cursor.getType();
                        p.getOpenInventory().setCursor(new ItemStack(Material.AIR));
                        found = true;
                    }
                }

                if (found) {
                    String msg = this.plugin.getLang().get("messages.blocked_item", "&cYou cannot obtain or use this item.");
                    p.sendMessage(this.plugin.getLang().getPrefix() + msg);
                    this.plugin.getPlayerDataManager().addViolation(p.getUniqueId());
                    this.reportViolation(p, foundMat != null ? foundMat.name() : "UNKNOWN", reason);
                }
            }
        }
    }

    private void reportViolation(Player p, String itemName, String reason) {
        long now = System.currentTimeMillis();
        Long last = this.discordCooldown.get(p.getUniqueId());
        if (last == null || now - last >= 10000L) {
            this.discordCooldown.put(p.getUniqueId(), now);
            this.plugin.sendBlockedItemDiscord(p, itemName, reason);
        }
    }
}
