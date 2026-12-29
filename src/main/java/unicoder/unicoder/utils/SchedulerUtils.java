package unicoder.unicoder.utils;

import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public class SchedulerUtils {
    private static boolean folia = false;

    public static boolean isFolia() {
        return folia;
    }

    public static void runTask(Plugin plugin, Runnable runnable) {
        if (folia) {
            try {
                Object globalScheduler = Bukkit.class.getMethod("getGlobalRegionScheduler").invoke(null);
                Class<?> consumerClass = Class.forName("java.util.function.Consumer");
                globalScheduler.getClass()
                    .getMethod("run", Plugin.class, consumerClass)
                    .invoke(globalScheduler, plugin, (Consumer<Object>)task -> runnable.run());
            } catch (Exception var4) {
                plugin.getLogger().log(Level.SEVERE, "Failed to run global Folia task", (Throwable)var4);
            }
        } else {
            Bukkit.getScheduler().runTask(plugin, runnable);
        }
    }

    public static void runTaskLater(Plugin plugin, Runnable runnable, long delayTicks) {
        if (folia) {
            try {
                Object globalScheduler = Bukkit.class.getMethod("getGlobalRegionScheduler").invoke(null);
                Class<?> consumerClass = Class.forName("java.util.function.Consumer");
                globalScheduler.getClass()
                    .getMethod("runDelayed", Plugin.class, consumerClass, long.class)
                    .invoke(globalScheduler, plugin, (Consumer<Object>)task -> runnable.run(), delayTicks);
            } catch (Exception var6) {
                plugin.getLogger().log(Level.SEVERE, "Failed to run global delayed Folia task", (Throwable)var6);
            }
        } else {
            Bukkit.getScheduler().runTaskLater(plugin, runnable, delayTicks);
        }
    }

    public static void runTaskLater(Player player, Plugin plugin, Runnable runnable, long delayTicks) {
        if (player != null) {
            if (folia) {
                try {
                    Object entityScheduler = player.getClass().getMethod("getScheduler").invoke(player);
                    Class<?> consumerClass = Class.forName("java.util.function.Consumer");
                    entityScheduler.getClass()
                        .getMethod("runDelayed", Plugin.class, consumerClass, Runnable.class, long.class)
                        .invoke(entityScheduler, plugin, (Consumer<Object>)task -> runnable.run(), null, delayTicks);
                } catch (Exception var7) {
                    plugin.getLogger().log(Level.SEVERE, "Failed to run player-entity delayed Folia task", (Throwable)var7);
                }
            } else {
                Bukkit.getScheduler().runTaskLater(plugin, runnable, delayTicks);
            }
        }
    }

    public static Object runTaskTimer(Plugin plugin, Runnable runnable, long delayTicks, long periodTicks) {
        if (folia) {
            try {
                Object globalScheduler = Bukkit.class.getMethod("getGlobalRegionScheduler").invoke(null);
                Class<?> consumerClass = Class.forName("java.util.function.Consumer");
                return globalScheduler.getClass()
                    .getMethod("runAtFixedRate", Plugin.class, consumerClass, long.class, long.class)
                    .invoke(globalScheduler, plugin, (Consumer<Object>)task -> runnable.run(), delayTicks, periodTicks);
            } catch (Exception var8) {
                plugin.getLogger().log(Level.SEVERE, "Failed to start repeating global Folia task", (Throwable)var8);
                return null;
            }
        } else {
            return Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, runnable, delayTicks, periodTicks);
        }
    }

    public static void cancelTask(Object taskObj) {
        if (taskObj != null) {
            if (folia) {
                try {
                    taskObj.getClass().getMethod("cancel").invoke(taskObj);
                } catch (Exception var2) {
                    Bukkit.getLogger().log(Level.SEVERE, "Failed to cancel Folia task", (Throwable)var2);
                }
            } else if (taskObj instanceof Integer) {
                Bukkit.getScheduler().cancelTask((Integer)taskObj);
            }
        }
    }

    public static void runAsync(Plugin plugin, Runnable runnable) {
        if (folia) {
            try {
                Object asyncScheduler = Bukkit.class.getMethod("getAsyncScheduler").invoke(null);
                Class<?> consumerClass = Class.forName("java.util.function.Consumer");
                asyncScheduler.getClass()
                    .getMethod("runNow", Plugin.class, consumerClass)
                    .invoke(asyncScheduler, plugin, (Consumer<Object>)task -> runnable.run());
            } catch (Exception var4) {
                plugin.getLogger().log(Level.SEVERE, "Failed to run async Folia task", (Throwable)var4);
            }
        } else {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, runnable);
        }
    }

    static {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionScheduler");
            folia = true;
        } catch (ClassNotFoundException var1) {
            folia = false;
        }
    }
}
