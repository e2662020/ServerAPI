package com.moc.serverapi;

import com.moc.serverapi.command.ServerApiCommand;
import com.moc.serverapi.config.PluginConfig;
import com.moc.serverapi.rule.RuleManager;
import com.moc.serverapi.script.ScriptManager;
import com.moc.serverapi.script.engine.NodeRegistry;
import com.moc.serverapi.script.engine.ScriptEngine;
import com.moc.serverapi.script.executor.LogicExecutors;
import com.moc.serverapi.script.executor.LoopExecutors;
import com.moc.serverapi.script.executor.OutputExecutors;
import com.moc.serverapi.script.executor.ProcessorExecutors;
import com.moc.serverapi.script.executor.TriggerExecutors;
import com.moc.serverapi.script.trigger.ScriptTriggerManager;
import com.moc.serverapi.server.NettyServer;
import com.moc.serverapi.server.ws.WebSocketSessionManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;
import java.util.logging.Level;

public final class ServerApiPlugin extends JavaPlugin {

    private PluginConfig pluginConfig;
    private RuleManager ruleManager;
    private ScriptManager scriptManager;
    private ScriptEngine scriptEngine;
    private ScriptTriggerManager scriptTriggerManager;
    private NettyServer nettyServer;

    @Override
    public void onEnable() {
        initializeConfig();
        initializeRules();
        createNettyServer();
        initializeScripts();
        initializeCommands();
        startNettyServer();
        startScriptEngine();
        getLogger().info("ServerAPI 已启用");
    }

    @Override
    public void onDisable() {
        shutdownScriptEngine();
        shutdownNettyServer();
        getLogger().info("ServerAPI 已禁用");
    }

    private void initializeConfig() {
        saveDefaultConfig();
        pluginConfig = new PluginConfig(this);
        pluginConfig.load();
    }

    private void initializeRules() {
        ruleManager = new RuleManager(getDataFolder());
        ruleManager.loadRules();
        if (ruleManager.getRuleSet() == null) {
            getLogger().warning("未找到规则文件，已创建默认 rules.json");
            ruleManager.createDefaultRules();
        }
    }

    private void initializeScripts() {
        scriptManager = new ScriptManager(getDataFolder());
        scriptManager.loadScripts();
        getLogger().info("已加载 " + scriptManager.getScriptCount() + " 条脚本");

        NodeRegistry registry = new NodeRegistry();
        registerExecutors(registry);

        scriptEngine = new ScriptEngine(registry);
        scriptTriggerManager = new ScriptTriggerManager(this, scriptEngine);
    }

    private void initializeCommands() {
        ServerApiCommand command = new ServerApiCommand(this);
        Objects.requireNonNull(getCommand("serverapi")).setExecutor(command);
        Objects.requireNonNull(getCommand("serverapi")).setTabCompleter(command);
    }

    private void startNettyServer() {
        try {
            nettyServer.start();
        } catch (RuntimeException e) {
            getLogger().log(Level.SEVERE, "Netty 服务启动失败", e);
        }
    }

    private void createNettyServer() {
        nettyServer = new NettyServer(this);
    }

    private void startScriptEngine() {
        if (scriptTriggerManager != null) {
            scriptTriggerManager.start();
        }
    }

    private void shutdownScriptEngine() {
        if (scriptTriggerManager != null) {
            scriptTriggerManager.shutdown();
        }
    }

    private void shutdownNettyServer() {
        if (nettyServer != null) {
            nettyServer.shutdown();
        }
    }

    private void registerExecutors(NodeRegistry registry) {
        WebSocketSessionManager sessionManager = nettyServer.getSessionManager();

        registry.register("chat_trigger", new TriggerExecutors.ChatTriggerExecutor());
        registry.register("player_join", new TriggerExecutors.PlayerJoinTriggerExecutor());
        registry.register("player_quit", new TriggerExecutors.PlayerQuitTriggerExecutor());
        registry.register("player_damage", new TriggerExecutors.PlayerDamageTriggerExecutor());
        registry.register("health_change", new TriggerExecutors.HealthChangeTriggerExecutor());
        registry.register("scoreboard_trigger", new TriggerExecutors.ScoreboardTriggerExecutor());
        registry.register("timer", new TriggerExecutors.TimerTriggerExecutor());

        OutputExecutors.WebSocketOutputExecutor wsOutput = new OutputExecutors.WebSocketOutputExecutor();
        wsOutput.setBroadcastFunction(sessionManager::broadcast);
        registry.register("websocket_output", wsOutput);
        registry.register("chat_output", new OutputExecutors.ChatOutputExecutor());
        registry.register("actionbar_output", new OutputExecutors.ActionbarOutputExecutor());
        registry.register("title_output", new OutputExecutors.TitleOutputExecutor());
        registry.register("console_output", new OutputExecutors.ConsoleOutputExecutor());
        registry.register("http_output", new OutputExecutors.HttpOutputExecutor());
        registry.register("sql_output", new OutputExecutors.SqlOutputExecutor());

        registry.register("get_player_data", new ProcessorExecutors.GetPlayerDataExecutor());
        registry.register("get_scoreboard", new ProcessorExecutors.GetScoreboardExecutor());
        registry.register("arithmetic", new ProcessorExecutors.ArithmeticExecutor());
        registry.register("set_variable", new ProcessorExecutors.SetVariableExecutor());
        registry.register("get_variable", new ProcessorExecutors.GetVariableExecutor());
        registry.register("type_convert", new ProcessorExecutors.TypeConvertExecutor());
        registry.register("string_concat", new ProcessorExecutors.StringConcatExecutor());
        registry.register("string_replace", new ProcessorExecutors.StringReplaceExecutor());
        registry.register("string_format", new ProcessorExecutors.StringFormatExecutor());
        registry.register("filter", new ProcessorExecutors.FilterExecutor());
        registry.register("math_function", new ProcessorExecutors.MathFunctionExecutor());
        registry.register("aggregate", new ProcessorExecutors.AggregateExecutor());

        registry.register("if_else", new LogicExecutors.IfElseExecutor());
        registry.register("comparison", new LogicExecutors.ComparisonExecutor());
        registry.register("logical_gate", new LogicExecutors.LogicalGateExecutor());
        registry.register("switch", new LogicExecutors.SwitchExecutor());

        registry.register("for_each", new LoopExecutors.ForEachExecutor());
        registry.register("repeat", new LoopExecutors.RepeatExecutor());
        registry.register("while_loop", new LoopExecutors.WhileLoopExecutor());
        registry.register("loop_counter", new LoopExecutors.LoopCounterExecutor());

        getLogger().info("已注册 30 个操作执行器");
    }

    public PluginConfig getPluginConfig() {
        return pluginConfig;
    }

    public RuleManager getRuleManager() {
        return ruleManager;
    }

    public ScriptManager getScriptManager() {
        return scriptManager;
    }

    public ScriptEngine getScriptEngine() {
        return scriptEngine;
    }

    public NettyServer getNettyServer() {
        return nettyServer;
    }
}
