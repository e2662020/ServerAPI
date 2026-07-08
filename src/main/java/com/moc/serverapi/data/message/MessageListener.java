package com.moc.serverapi.data.message;

import com.google.gson.JsonObject;
import com.moc.serverapi.ServerApiPlugin;
import com.moc.serverapi.rule.RuleEngine;
import com.moc.serverapi.rule.model.MessageRule;
import com.moc.serverapi.server.NettyServer;
import com.moc.serverapi.server.ws.WebSocketSessionManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 聊天消息监听器，拦截 AsyncPlayerChatEvent 并通过规则引擎匹配后推送。
 */
public class MessageListener implements Listener {

    private static final Logger LOGGER = Logger.getLogger(
            MessageListener.class.getName());

    private final ServerApiPlugin plugin;
    private final RuleEngine ruleEngine;

    public MessageListener(ServerApiPlugin plugin, RuleEngine ruleEngine) {
        this.plugin = plugin;
        this.ruleEngine = ruleEngine;
    }

    /**
     * 监听异步玩家聊天事件，匹配规则并推送匹配的消息。
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAsyncPlayerChat(AsyncPlayerChatEvent event) {
        String content = event.getMessage();
        if (content == null || content.isEmpty()) {
            return;
        }
        List<MessageRule> matchedRules = ruleEngine.matchMessage(content);
        if (matchedRules.isEmpty()) {
            return;
        }
        String playerName = event.getPlayer().getName();
        for (MessageRule rule : matchedRules) {
            broadcastMessage(playerName, content, rule);
        }
    }

    /**
     * 构造 JSON 消息并通过 WebSocket 广播。
     */
    private void broadcastMessage(String playerName, String content,
                                   MessageRule rule) {
        WebSocketSessionManager sessionManager = getSessionManager();
        if (sessionManager == null) {
            return;
        }
        JsonObject json = new JsonObject();
        json.addProperty("type", "message");
        json.addProperty("player", playerName);
        json.addProperty("content", content);
        json.addProperty("matched_rule", rule.getId());
        sessionManager.broadcast(json.toString());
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
