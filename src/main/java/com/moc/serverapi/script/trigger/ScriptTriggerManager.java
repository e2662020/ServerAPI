package com.moc.serverapi.script.trigger;

import com.moc.serverapi.ServerApiPlugin;
import com.moc.serverapi.script.engine.ExecutionContext;
import com.moc.serverapi.script.engine.ScriptEngine;
import com.moc.serverapi.script.model.Action;
import com.moc.serverapi.script.model.Script;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public class ScriptTriggerManager implements Listener {

    private static final Logger LOGGER = Logger.getLogger(ScriptTriggerManager.class.getName());

    private final ServerApiPlugin plugin;
    private final ScriptEngine scriptEngine;
    private final Map<String, BukkitTask> timerTasks;

    public ScriptTriggerManager(ServerApiPlugin plugin, ScriptEngine scriptEngine) {
        this.plugin = plugin;
        this.scriptEngine = scriptEngine;
        this.timerTasks = new ConcurrentHashMap<>();
    }

    public void start() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        scheduleTimerScripts();
        LOGGER.info("脚本触发器管理器已启动");
    }

    public void shutdown() {
        cancelAllTimerTasks();
        LOGGER.info("脚本触发器管理器已停止");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        List<Script> scripts = plugin.getScriptManager().getScripts();
        for (Script script : scripts) {
            if (!script.isEnabled()) {
                continue;
            }
            Action trigger = script.getTriggerAction();
            if (trigger == null || !"chat_trigger".equals(trigger.getType())) {
                continue;
            }
            String pattern = trigger.getConfigString("pattern", ".*");
            if (!matchesPattern(pattern, event.getMessage())) {
                continue;
            }
            Player player = event.getPlayer();
            ExecutionContext ctx = new ExecutionContext(script.getId(), player);
            ctx.setVariable("__trigger_message", event.getMessage());
            scriptEngine.execute(script, ctx);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        executeTriggerScripts("player_join", event.getPlayer(), null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        executeTriggerScripts("player_quit", event.getPlayer(), null);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        Player player = (Player) event.getEntity();
        ExecutionContext ctx = new ExecutionContext("", player);
        ctx.setVariable("__trigger_damage", event.getFinalDamage());
        List<Script> scripts = plugin.getScriptManager().getScripts();
        for (Script script : scripts) {
            if (!script.isEnabled()) {
                continue;
            }
            Action trigger = script.getTriggerAction();
            if (trigger == null || !"player_damage".equals(trigger.getType())) {
                continue;
            }
            ctx = new ExecutionContext(script.getId(), player);
            ctx.setVariable("__trigger_damage", event.getFinalDamage());
            scriptEngine.execute(script, ctx);
        }
    }

    public void executeTriggerScripts(String triggerType, Player player,
                                       Map<String, Object> extraVariables) {
        List<Script> scripts = plugin.getScriptManager().getScripts();
        for (Script script : scripts) {
            if (!script.isEnabled()) {
                continue;
            }
            Action trigger = script.getTriggerAction();
            if (trigger == null || !triggerType.equals(trigger.getType())) {
                continue;
            }
            ExecutionContext ctx = new ExecutionContext(script.getId(), player);
            if (extraVariables != null) {
                extraVariables.forEach(ctx::setVariable);
            }
            scriptEngine.execute(script, ctx);
        }
    }

    private void scheduleTimerScripts() {
        List<Script> scripts = plugin.getScriptManager().getScripts();
        for (Script script : scripts) {
            if (!script.isEnabled()) {
                continue;
            }
            Action trigger = script.getTriggerAction();
            if (trigger == null || !"timer".equals(trigger.getType())) {
                continue;
            }
            long interval = (long) trigger.getConfigNumber("interval", 1000);
            boolean once = "true".equalsIgnoreCase(trigger.getConfigString("once", "false"));
            if (interval < 100) {
                interval = 100;
            }

            if (once) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    ExecutionContext ctx = new ExecutionContext(script.getId(), null);
                    ctx.setVariable("__trigger_tick", System.currentTimeMillis());
                    scriptEngine.execute(script, ctx);
                }, interval / 50);
            } else {
                BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                    if (!script.isEnabled()) {
                        return;
                    }
                    ExecutionContext ctx = new ExecutionContext(script.getId(), null);
                    ctx.setVariable("__trigger_tick", System.currentTimeMillis());
                    scriptEngine.execute(script, ctx);
                }, interval / 50, interval / 50);
                timerTasks.put(script.getId(), task);
            }
        }
    }

    private void cancelAllTimerTasks() {
        for (Map.Entry<String, BukkitTask> entry : timerTasks.entrySet()) {
            try {
                entry.getValue().cancel();
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "取消定时器任务失败: " + entry.getKey(), e);
            }
        }
        timerTasks.clear();
    }

    private boolean matchesPattern(String patternStr, String content) {
        if (patternStr == null || patternStr.isEmpty()) {
            return true;
        }
        try {
            Pattern pattern = Pattern.compile(patternStr);
            return pattern.matcher(content).find();
        } catch (PatternSyntaxException e) {
            LOGGER.log(Level.WARNING, "正则表达式无效: " + patternStr, e);
            return false;
        }
    }
}
