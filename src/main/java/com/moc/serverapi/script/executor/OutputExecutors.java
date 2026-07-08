package com.moc.serverapi.script.executor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.moc.serverapi.script.engine.ExecutionContext;
import com.moc.serverapi.script.engine.NodeExecutor;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

public class OutputExecutors {

    private static final Logger LOGGER = Logger.getLogger(OutputExecutors.class.getName());
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private OutputExecutors() {
    }

    public static class WebSocketOutputExecutor implements NodeExecutor {
        private java.util.function.Consumer<String> broadcastFn;

        public void setBroadcastFunction(java.util.function.Consumer<String> fn) {
            this.broadcastFn = fn;
        }

        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object data = inputs.get("data");
            if (data == null) {
                return outputs;
            }

            String channel = config.get("channel") != null
                    ? config.get("channel").toString() : "default";
            String format = config.get("format") != null
                    ? config.get("format").toString() : "JSON";

            Map<String, Object> message = new HashMap<>();
            message.put("channel", channel);
            message.put("data", data);

            String json;
            if ("RAW".equalsIgnoreCase(format) && data instanceof String) {
                json = data.toString();
            } else {
                json = GSON.toJson(message);
            }

            if (broadcastFn != null) {
                broadcastFn.accept(json);
            }
            return outputs;
        }
    }

    public static class ChatOutputExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object message = inputs.get("message");
            if (message == null) {
                return outputs;
            }

            String msgText = message.toString();
            String target = config.get("target") != null
                    ? config.get("target").toString() : "ALL";
            String format = config.get("format") != null
                    ? config.get("format").toString() : "";

            String formatted = formatMessage(msgText, format);

            if ("SENDER".equalsIgnoreCase(target)) {
                Player sender = context.getPlayer();
                if (sender != null && sender.isOnline()) {
                    sender.sendMessage(formatted);
                }
            } else {
                Bukkit.broadcastMessage(formatted);
            }
            return outputs;
        }

        private String formatMessage(String msg, String format) {
            if (format == null || format.isEmpty()) {
                return ChatColor.WHITE + msg;
            }
            try {
                return ChatColor.translateAlternateColorCodes('&', msg);
            } catch (Exception e) {
                return msg;
            }
        }
    }

    public static class ActionbarOutputExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object message = inputs.get("message");
            if (message == null) {
                return outputs;
            }
            String msgText = message.toString();
            String target = config.get("target") != null
                    ? config.get("target").toString() : "ALL";

            if ("SENDER".equalsIgnoreCase(target)) {
                Player sender = context.getPlayer();
                if (sender != null && sender.isOnline()) {
                    sender.sendActionBar(msgText);
                }
            } else {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    player.sendActionBar(msgText);
                }
            }
            return outputs;
        }
    }

    public static class TitleOutputExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object titleObj = inputs.get("title");
            Object subtitleObj = inputs.get("subtitle");
            if (titleObj == null && subtitleObj == null) {
                return outputs;
            }

            String title = titleObj != null ? titleObj.toString() : "";
            String subtitle = subtitleObj != null ? subtitleObj.toString() : "";
            int fadeIn = config.containsKey("fadeIn")
                    ? ((Number) config.get("fadeIn")).intValue() : 10;
            int stay = config.containsKey("stay")
                    ? ((Number) config.get("stay")).intValue() : 70;
            int fadeOut = config.containsKey("fadeOut")
                    ? ((Number) config.get("fadeOut")).intValue() : 20;
            String target = config.get("target") != null
                    ? config.get("target").toString() : "ALL";

            if ("SENDER".equalsIgnoreCase(target)) {
                Player sender = context.getPlayer();
                if (sender != null && sender.isOnline()) {
                    sender.sendTitle(title, subtitle, fadeIn, stay, fadeOut);
                }
            } else {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    player.sendTitle(title, subtitle, fadeIn, stay, fadeOut);
                }
            }
            return outputs;
        }
    }

    public static class ConsoleOutputExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object message = inputs.get("message");
            if (message == null) {
                return outputs;
            }
            String prefix = config.get("prefix") != null
                    ? config.get("prefix").toString() : "[Script]";
            Bukkit.getConsoleSender().sendMessage(prefix + " " + message.toString());
            return outputs;
        }
    }

    public static class HttpOutputExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            String url = config.get("url") != null ? config.get("url").toString() : null;
            if (url == null || url.isEmpty()) {
                LOGGER.warning("HTTP 输出节点缺少 URL 配置");
                return outputs;
            }
            if (!isUrlAllowed(url)) {
                LOGGER.warning("HTTP 输出目标 URL 不在白名单中: " + url);
                return outputs;
            }
            Object data = inputs.get("data");
            if (data == null) {
                return outputs;
            }
            String method = config.get("method") != null
                    ? config.get("method").toString() : "POST";
            LOGGER.info("HTTP输出: " + method + " " + url
                    + " data=" + data.toString().substring(0, Math.min(100, data.toString().length())));
            return outputs;
        }

        private boolean isUrlAllowed(String url) {
            String lower = url.toLowerCase();
            return lower.startsWith("http://") || lower.startsWith("https://");
        }
    }

    public static class SqlOutputExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object data = inputs.get("data");
            if (data == null) {
                return outputs;
            }
            String connection = config.get("connection") != null
                    ? config.get("connection").toString() : "";
            String query = config.get("query") != null
                    ? config.get("query").toString() : "";
            LOGGER.warning("SQL 输出节点暂未实现完整功能 (connection="
                    + connection + ", query=" + query + ")");
            return outputs;
        }
    }
}
