package com.moc.serverapi.data.player;

import com.google.gson.JsonObject;
import com.moc.serverapi.ServerApiPlugin;
import com.moc.serverapi.rule.RuleEngine;
import com.moc.serverapi.rule.model.PlayerInfoRule;
import com.moc.serverapi.rule.model.RuleSet;
import com.moc.serverapi.server.NettyServer;
import com.moc.serverapi.server.ws.WebSocketSessionManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLevelChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitScheduler;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 玩家信息采集器，通过事件监听和定时轮询收集玩家状态。
 * 采集字段: health, level, food, xp, location
 */
public class PlayerInfoCollector implements Listener {

    private static final Logger LOGGER = Logger.getLogger(
            PlayerInfoCollector.class.getName());
    private static final long MIN_INTERVAL_MS = 500L;
    private static final List<String> EVENT_FIELDS = Arrays.asList(
            "health", "level");

    private final ServerApiPlugin plugin;
    private final RuleEngine ruleEngine;
    private final Map<String, Integer> taskIds;

    public PlayerInfoCollector(ServerApiPlugin plugin, RuleEngine ruleEngine) {
        this.plugin = plugin;
        this.ruleEngine = ruleEngine;
        this.taskIds = new HashMap<>();
    }

    /**
     * 启动玩家信息采集（开始事件监听和定时轮询）。
     */
    public void start() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        schedulePollTasks();
        LOGGER.info("玩家信息采集器已启动");
    }

    /**
     * 停止所有采集任务。
     */
    public void shutdown() {
        BukkitScheduler scheduler = plugin.getServer().getScheduler();
        for (Map.Entry<String, Integer> entry : taskIds.entrySet()) {
            scheduler.cancelTask(entry.getValue());
        }
        taskIds.clear();
        LOGGER.info("玩家信息采集器已停止");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerJoin(PlayerJoinEvent event) {
        collectAndBroadcast(event.getPlayer(), event.getPlayer().getName(),
                EVENT_FIELDS);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerQuit(PlayerQuitEvent event) {
        collectAndBroadcast(event.getPlayer(), event.getPlayer().getName(),
                EVENT_FIELDS);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        Player player = (Player) event.getEntity();
        collectAndBroadcast(player, player.getName(),
                Arrays.asList("health"));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerLevelChange(PlayerLevelChangeEvent event) {
        collectAndBroadcast(event.getPlayer(), event.getPlayer().getName(),
                Arrays.asList("level"));
    }

    /**
     * 为每个 trigger="poll" 且启用的玩家信息规则创建定时轮询任务。
     */
    private void schedulePollTasks() {
        RuleSet ruleSet = getRuleSet();
        if (ruleSet == null) {
            return;
        }
        List<PlayerInfoRule> rules = ruleSet.getRules().getPlayerInfo();
        if (rules == null || rules.isEmpty()) {
            return;
        }
        BukkitScheduler scheduler = plugin.getServer().getScheduler();
        for (PlayerInfoRule rule : rules) {
            if (!rule.isEnabled() || !"poll".equals(rule.getTrigger())) {
                continue;
            }
            long interval = Math.max(rule.getInterval(), MIN_INTERVAL_MS);
            int taskId = scheduler.runTaskTimer(plugin,
                    () -> pollForRule(rule), 20L,
                    interval / 50L).getTaskId();
            taskIds.put(rule.getId(), taskId);
            LOGGER.info("玩家信息轮询已启动: " + rule.getId()
                    + " (interval=" + interval + "ms)");
        }
    }

    /**
     * 轮询采集指定规则对应的所有在线玩家数据。
     */
    private void pollForRule(PlayerInfoRule rule) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            collectAndBroadcast(player, player.getName(), rule.getFields());
        }
    }

    /**
     * 采集玩家数据、匹配规则、构造 JSON 并广播。
     */
    private void collectAndBroadcast(Player player, String playerName,
                                      List<String> changedFields) {
        WebSocketSessionManager sessionManager = getSessionManager();
        if (sessionManager == null) {
            return;
        }
        List<PlayerInfoRule> matchedRules = ruleEngine.matchPlayerInfo(
                changedFields);
        for (PlayerInfoRule rule : matchedRules) {
            JsonObject json = buildPlayerInfoJson(player, playerName, rule);
            sessionManager.broadcast(json.toString());
        }
    }

    /**
     * 根据规则配置的字段构造玩家信息 JSON。
     */
    private JsonObject buildPlayerInfoJson(Player player, String playerName,
                                            PlayerInfoRule rule) {
        JsonObject json = new JsonObject();
        json.addProperty("type", "player_info");
        json.addProperty("player", playerName);
        List<String> fields = rule.getFields();
        if (fields != null) {
            addPlayerFields(json, player, fields);
        }
        json.addProperty("matched_rule", rule.getId());
        return json;
    }

    /**
     * 将玩家字段值添加到 JSON 对象中。
     */
    private void addPlayerFields(JsonObject json, Player player,
                                  List<String> fields) {
        for (String field : fields) {
            switch (field) {
                case "health":
                    json.addProperty("health", player.getHealth());
                    break;
                case "level":
                    json.addProperty("level", player.getLevel());
                    break;
                case "food":
                    json.addProperty("food", player.getFoodLevel());
                    break;
                case "xp":
                    json.addProperty("xp", player.getExp());
                    break;
                case "location":
                    Location loc = player.getLocation();
                    JsonObject locObj = new JsonObject();
                    if (loc.getWorld() != null) {
                        locObj.addProperty("world", loc.getWorld().getName());
                    }
                    locObj.addProperty("x", loc.getX());
                    locObj.addProperty("y", loc.getY());
                    locObj.addProperty("z", loc.getZ());
                    json.add("location", locObj);
                    break;
                default:
                    break;
            }
        }
    }

    /**
     * 获取当前规则集。
     */
    private RuleSet getRuleSet() {
        try {
            return plugin.getRuleManager().getRuleSet();
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "获取规则集失败", e);
            return null;
        }
    }

    /**
     * 从插件获取 WebSocket 会话管理器。
     */
    private WebSocketSessionManager getSessionManager() {
        try {
            NettyServer nettyServer = plugin.getNettyServer();
            if (nettyServer == null) {
                return null;
            }
            return nettyServer.getSessionManager();
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "获取 WebSocket 会话管理器失败", e);
            return null;
        }
    }
}
