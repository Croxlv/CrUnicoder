package unicoder.unicoder.utils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerDataManager {
    private final Map<UUID, PlayerDataManager.PlayerData> data = new ConcurrentHashMap<>();

    public PlayerDataManager.PlayerData get(UUID uuid) {
        return this.data.computeIfAbsent(uuid, k -> new PlayerDataManager.PlayerData());
    }

    public void addViolation(UUID uuid) {
        this.get(uuid).violations++;
    }

    public int getViolations(UUID uuid) {
        return this.get(uuid).violations;
    }

    public void onJoin(UUID uuid) {
        PlayerDataManager.PlayerData d = this.get(uuid);
        d.sessionJoin = System.currentTimeMillis();
    }

    public void onQuit(UUID uuid) {
    }

    public long getSessionJoinTime(UUID uuid) {
        return this.get(uuid).sessionJoin;
    }

    public Map<UUID, PlayerDataManager.PlayerData> getAll() {
        return this.data;
    }

    public static class PlayerData {
        public int violations = 0;
        public long firstJoin = System.currentTimeMillis();
        public long sessionJoin = System.currentTimeMillis();
    }
}
