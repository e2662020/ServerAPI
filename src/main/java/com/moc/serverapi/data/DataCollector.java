package com.moc.serverapi.data;

import com.moc.serverapi.ServerApiPlugin;
import com.moc.serverapi.data.message.MessageListener;
import com.moc.serverapi.data.player.PlayerInfoCollector;
import com.moc.serverapi.data.scoreboard.ScoreboardCollector;
import com.moc.serverapi.rule.RuleEngine;
import org.bukkit.event.HandlerList;

import java.util.logging.Logger;

/**
 * 数据采集调度器，负责启动和停止所有数据采集器。
 * 持有 MessageListener（消息事件）、ScoreboardCollector（比分板轮询）、
 * PlayerInfoCollector（玩家信息事件+轮询）三个子采集器。
 */
public class DataCollector {

    private static final Logger LOGGER = Logger.getLogger(
            DataCollector.class.getName());

    private final ServerApiPlugin plugin;
    private final RuleEngine ruleEngine;
    private final MessageListener messageListener;
    private final ScoreboardCollector scoreboardCollector;
    private final PlayerInfoCollector playerInfoCollector;
    private boolean running;

    public DataCollector(ServerApiPlugin plugin) {
        this.plugin = plugin;
        this.ruleEngine = new RuleEngine(plugin.getRuleManager());
        this.messageListener = new MessageListener(plugin, ruleEngine);
        this.scoreboardCollector = new ScoreboardCollector(plugin, ruleEngine);
        this.playerInfoCollector = new PlayerInfoCollector(plugin, ruleEngine);
        this.running = false;
    }

    /**
     * 启动所有数据采集器（注册事件监听器 + 启动定时轮询）。
     */
    public void start() {
        if (running) {
            return;
        }
        registerEventListener(messageListener);
        scoreboardCollector.start();
        playerInfoCollector.start();
        running = true;
        LOGGER.info("数据采集调度器已启动");
    }

    /**
     * 停止所有数据采集器并清理资源。
     */
    public void shutdown() {
        if (!running) {
            return;
        }
        HandlerList.unregisterAll(messageListener);
        scoreboardCollector.shutdown();
        playerInfoCollector.shutdown();
        running = false;
        LOGGER.info("数据采集调度器已停止");
    }

    /**
     * 注册 Bukkit 事件监听器。
     */
    private void registerEventListener(MessageListener listener) {
        plugin.getServer().getPluginManager().registerEvents(
                listener, plugin);
    }

    /**
     * 获取规则引擎实例。
     */
    public RuleEngine getRuleEngine() {
        return ruleEngine;
    }
}
