package com.moc.serverapi.data.scoreboard;

import com.google.gson.JsonObject;
import com.moc.serverapi.ServerApiPlugin;
import com.moc.serverapi.rule.RuleEngine;
import com.moc.serverapi.rule.model.RuleSet;
import com.moc.serverapi.rule.model.ScoreboardRule;
import com.moc.serverapi.server.NettyServer;
import com.moc.serverapi.server.ws.WebSocketSessionManager;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 比分板数据采集器，按规则配置的 interval 定时轮询指定 objective 的分数。
 * 仅采集 trigger="poll" 的比分板规则。
 */
public class ScoreboardCollector {

    private static final Logger LOGGER = Logger.getLogger(
            ScoreboardCollector.class.getName());
    private static final long MIN_INTERVAL_MS = 500L;

    private final ServerApiPlugin plugin;
    private final RuleEngine ruleEngine;
    private final Map<String, Integer> taskIds;

    public ScoreboardCollector(ServerApiPlugin plugin, RuleEngine ruleEngine) {
        this.plugin = plugin;
        this.ruleEngine = ruleEngine;
        this.taskIds = new HashMap<>();
    }

    /**
     * 启动比分板轮询，为每个 trigger="poll" 的规则创建定时任务。
     */
    public void start() {
        RuleSet ruleSet = getRuleSet();
        if (ruleSet == null) {
            return;
        }
        List<ScoreboardRule> rules = ruleSet.getRules().getScoreboard();
        if (rules == null || rules.isEmpty()) {
            return;
        }
        schedulePollTasks(rules);
    }

    /**
     * 停止所有比分板轮询任务。
     */
    public void shutdown() {
        BukkitScheduler scheduler = plugin.getServer().getScheduler();
        for (Map.Entry<String, Integer> entry : taskIds.entrySet()) {
            scheduler.cancelTask(entry.getValue());
        }
        taskIds.clear();
        LOGGER.info("比分板采集器已停止 (" + taskIds.size() + " 个任务)");
    }

    /**
     * 为每个启用的 poll 规则创建定时任务。
     */
    private void schedulePollTasks(List<ScoreboardRule> rules) {
        BukkitScheduler scheduler = plugin.getServer().getScheduler();
        for (ScoreboardRule rule : rules) {
            if (!rule.isEnabled() || !"poll".equals(rule.getTrigger())) {
                continue;
            }
            long interval = Math.max(rule.getInterval(), MIN_INTERVAL_MS);
            int taskId = scheduler.runTaskTimer(plugin,
                    () -> collectForRule(rule), 20L,
                    interval / 50L).getTaskId();
            taskIds.put(rule.getId(), taskId);
            LOGGER.info("比分板轮询已启动: " + rule.getId()
                    + " (objective=" + rule.getObjective()
                    + ", interval=" + interval + "ms)");
        }
    }

    /**
     * 采集指定规则的比分板数据并广播。
     */
    @SuppressWarnings("deprecation")
    private void collectForRule(ScoreboardRule rule) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Objective objective = scoreboard.getObjective(rule.getObjective());
        if (objective == null) {
            return;
        }
        Map<String, Integer> scores = collectScores(scoreboard, objective);
        broadcastScoreboard(rule, scores);
    }

    /**
     * 收集指定 objective 的所有分数条目。
     */
    @SuppressWarnings("deprecation")
    private Map<String, Integer> collectScores(Scoreboard scoreboard,
                                                Objective objective) {
        Map<String, Integer> scores = new HashMap<>();
        for (String entry : scoreboard.getEntries()) {
            Score score = objective.getScore(entry);
            if (score != null) {
                scores.put(entry, score.getScore());
            }
        }
        return scores;
    }

    /**
     * 构造比分板 JSON 并通过 WebSocket 广播。
     */
    private void broadcastScoreboard(ScoreboardRule rule,
                                      Map<String, Integer> scores) {
        WebSocketSessionManager sessionManager = getSessionManager();
        if (sessionManager == null) {
            return;
        }
        JsonObject json = new JsonObject();
        json.addProperty("type", "scoreboard");
        json.addProperty("objective", rule.getObjective());
        JsonObject scoresObj = new JsonObject();
        for (Map.Entry<String, Integer> entry : scores.entrySet()) {
            scoresObj.addProperty(entry.getKey(), entry.getValue());
        }
        json.add("scores", scoresObj);
        json.addProperty("matched_rule", rule.getId());
        sessionManager.broadcast(json.toString());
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
