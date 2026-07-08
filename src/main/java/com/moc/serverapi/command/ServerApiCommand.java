package com.moc.serverapi.command;

import com.moc.serverapi.ServerApiPlugin;
import com.moc.serverapi.config.PluginConfig;
import com.moc.serverapi.rule.RuleManager;
import com.moc.serverapi.rule.model.MessageRule;
import com.moc.serverapi.rule.model.PlayerInfoRule;
import com.moc.serverapi.rule.model.RuleSet;
import com.moc.serverapi.rule.model.ScoreboardRule;
import com.moc.serverapi.script.model.Script;
import com.moc.serverapi.server.NettyServer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * /serverapi 命令处理器，实现 CommandExecutor 和 TabCompleter 接口。
 * 提供插件管理子命令和智能 Tab 补全功能。
 */
public class ServerApiCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUB_COMMANDS = Collections.unmodifiableList(
        Arrays.asList("reload", "enable", "disable", "enable-all", "disable-all",
            "setport", "password", "status", "editor",
            "script", "apply")
    );
    private static final List<String> SCRIPT_SUB_COMMANDS = Collections.unmodifiableList(
        Arrays.asList("list", "enable", "disable", "reload", "test")
    );
    private static final List<String> PORT_TYPES = Collections.unmodifiableList(
        Arrays.asList("ws", "http")
    );
    private static final int MIN_PORT = 1024;
    private static final int MAX_PORT = 65535;

    private final ServerApiPlugin plugin;

    public ServerApiCommand(ServerApiPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command,
                             String label, String[] args) {
        if (args.length == 0) {
            sendMessage(sender, "§e使用 §f/serverapi help §e查看帮助");
            return true;
        }
        String subCommand = args[0].toLowerCase();
        switch (subCommand) {
            case "reload":
                return handleReload(sender);
            case "enable":
                return handleEnable(sender, args);
            case "disable":
                return handleDisable(sender, args);
            case "enable-all":
                return handleEnableAll(sender);
            case "disable-all":
                return handleDisableAll(sender);
            case "setport":
                return handleSetPort(sender, args);
            case "password":
                return handlePassword(sender);
            case "status":
                return handleStatus(sender);
            case "editor":
                return handleEditor(sender);
            case "script":
                return handleScript(sender, args);
            case "apply":
                return handleApply(sender, args);
            default:
                sendMessage(sender, "§c未知子命令: §f" + subCommand);
                sendAvailableCommands(sender);
                return true;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command,
                                       String alias, String[] args) {
        if (args.length == 1) {
            return filterByPrefix(SUB_COMMANDS, args[0]);
        }
        if (args.length == 2) {
            return completeSecondArg(args);
        }
        if (args.length == 3 && "script".equalsIgnoreCase(args[0])) {
            return completeScriptThirdArg(args);
        }
        return Collections.emptyList();
    }

    // ======================== 子命令处理器 ========================

    private boolean handleReload(CommandSender sender) {
        RuleManager ruleManager = plugin.getRuleManager();
        ruleManager.loadRules();
        RuleSet ruleSet = ruleManager.getRuleSet();
        if (ruleSet == null) {
            sendMessage(sender, "§c规则加载失败，请检查 rules.json 文件格式");
            return true;
        }
        int totalRules = countTotalRules(ruleSet);
        sendMessage(sender, "§a规则已重新加载，共 " + totalRules + " 条规则");
        return true;
    }

    private boolean handleEnable(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendMessage(sender, "§c用法: /serverapi enable <ruleId>");
            return true;
        }
        String ruleId = args[1];
        if (findAndSetEnabled(ruleId, true)) {
            plugin.getRuleManager().saveRules(
                plugin.getRuleManager().getRuleSet());
            sendMessage(sender, "§a规则 §f" + ruleId + " §a已启用");
        } else {
            sendMessage(sender, "§c未找到规则: §f" + ruleId);
        }
        return true;
    }

    private boolean handleDisable(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendMessage(sender, "§c用法: /serverapi disable <ruleId>");
            return true;
        }
        String ruleId = args[1];
        if (findAndSetEnabled(ruleId, false)) {
            plugin.getRuleManager().saveRules(
                plugin.getRuleManager().getRuleSet());
            sendMessage(sender, "§a规则 §f" + ruleId + " §a已禁用");
        } else {
            sendMessage(sender, "§c未找到规则: §f" + ruleId);
        }
        return true;
    }

    private boolean handleEnableAll(CommandSender sender) {
        RuleSet ruleSet = plugin.getRuleManager().getRuleSet();
        if (ruleSet == null) {
            sendMessage(sender, "§c规则集未加载，请先执行 /serverapi reload");
            return true;
        }
        ruleSet.setGlobalEnabled(true);
        enableAllRules(ruleSet);
        int totalRules = countTotalRules(ruleSet);
        plugin.getRuleManager().saveRules(ruleSet);
        sendMessage(sender, "§a已启用全部 " + totalRules + " 条规则");
        return true;
    }

    private boolean handleDisableAll(CommandSender sender) {
        RuleSet ruleSet = plugin.getRuleManager().getRuleSet();
        if (ruleSet == null) {
            sendMessage(sender, "§c规则集未加载，请先执行 /serverapi reload");
            return true;
        }
        ruleSet.setGlobalEnabled(false);
        plugin.getRuleManager().saveRules(ruleSet);
        sendMessage(sender, "§a所有规则已全局禁用");
        return true;
    }

    private boolean handleSetPort(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sendMessage(sender, "§c用法: /serverapi setport <ws|http> <端口>");
            return true;
        }
        String portType = args[1].toLowerCase();
        if (!portType.equals("ws") && !portType.equals("http")) {
            sendMessage(sender, "§c端口类型只能为 ws 或 http");
            return true;
        }
        int port;
        try {
            port = Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            sendMessage(sender, "§c端口号必须为数字");
            return true;
        }
        if (port < MIN_PORT || port > MAX_PORT) {
            sendMessage(sender, "§c端口必须在 " + MIN_PORT + " 到 " + MAX_PORT + " 之间");
            return true;
        }
        setPortByType(portType, port);
        sendMessage(sender, "§a" + portType.toUpperCase() + " 端口已设置为 §f" + port);
        sendMessage(sender, "§e请重启服务器或执行 /serverapi reload 使配置生效");
        return true;
    }

    private boolean handlePassword(CommandSender sender) {
        PluginConfig config = plugin.getPluginConfig();
        String newPassword = config.generateNewPassword();
        sendMessage(sender, "§a已生成新密码: §f" + newPassword);
        sendMessage(sender, "§e请妥善保管此密码，用于登录 Web 编辑器");
        return true;
    }

    private boolean handleStatus(CommandSender sender) {
        PluginConfig config = plugin.getPluginConfig();
        RuleSet ruleSet = plugin.getRuleManager().getRuleSet();
        int wsPort = config.getWsPort();
        int httpPort = config.getHttpPort();
        int totalRules = ruleSet == null ? 0 : countTotalRules(ruleSet);
        String globalStatus = getGlobalStatusText(ruleSet);
        String connections = getConnectionCountText();

        sendMessage(sender, "§6===== ServerAPI 状态 =====");
        sendMessage(sender, "§eWebSocket 端口: §f" + wsPort);
        sendMessage(sender, "§eHTTP 端口: §f" + httpPort);
        sendMessage(sender, "§e规则总数: §f" + totalRules);
        sendMessage(sender, "§e活跃连接数: §f" + connections);
        sendMessage(sender, "§e全局启用: §f" + globalStatus);
        sendMessage(sender, "§e编辑器地址: §fhttp://" + config.getBindAddress()
            + ":" + httpPort + "/");
        return true;
    }

    private boolean handleEditor(CommandSender sender) {
        PluginConfig config = plugin.getPluginConfig();
        String url = "http://" + config.getBindAddress()
            + ":" + config.getHttpPort() + "/";
        sendMessage(sender, "§6===== Web 编辑器 =====");
        sendMessage(sender, "§e编辑器地址: §f" + url);
        sendMessage(sender, "§e登录密码: §f使用 /serverapi password 查看或重置");
        return true;
    }

    // ======================== 脚本命令处理器 ========================

    private boolean handleScript(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendMessage(sender, "§c用法: /serverapi script <list|enable|disable|reload|test> [id]");
            return true;
        }
        String sub = args[1].toLowerCase();
        switch (sub) {
            case "list":
                return handleScriptList(sender);
            case "enable":
                return handleScriptEnable(sender, args);
            case "disable":
                return handleScriptDisable(sender, args);
            case "reload":
                return handleScriptReload(sender);
            case "test":
                return handleScriptTest(sender, args);
            default:
                sendMessage(sender, "§c未知脚本子命令: §f" + sub);
                sendMessage(sender, "§e可用: list, enable, disable, reload, test");
                return true;
        }
    }

    private boolean handleScriptList(CommandSender sender) {
        if (plugin.getScriptManager() == null) {
            sendMessage(sender, "§c脚本管理器未初始化");
            return true;
        }
        List<Script> scripts = plugin.getScriptManager().getScripts();
        if (scripts.isEmpty()) {
            sendMessage(sender, "§e暂无脚本");
            return true;
        }
        sendMessage(sender, "§6===== 脚本列表 (" + scripts.size() + ") =====");
        for (Script script : scripts) {
            String status = script.isEnabled() ? "§a启用" : "§c禁用";
            int actionCount = script.getActions() != null ? script.getActions().size() : 0;
            sendMessage(sender, "§f  " + script.getId() + " §7- " + script.getName()
                    + " §7[" + status + "§7] §8(" + actionCount + " 个操作)");
        }
        return true;
    }

    private boolean handleScriptEnable(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sendMessage(sender, "§c用法: /serverapi script enable <scriptId>");
            return true;
        }
        if (plugin.getScriptManager() == null) {
            sendMessage(sender, "§c脚本管理器未初始化");
            return true;
        }
        String id = args[2];
        if (plugin.getScriptManager().enableScript(id)) {
            sendMessage(sender, "§a脚本 §f" + id + " §a已启用");
        } else {
            sendMessage(sender, "§c未找到脚本: §f" + id);
        }
        return true;
    }

    private boolean handleScriptDisable(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sendMessage(sender, "§c用法: /serverapi script disable <scriptId>");
            return true;
        }
        if (plugin.getScriptManager() == null) {
            sendMessage(sender, "§c脚本管理器未初始化");
            return true;
        }
        String id = args[2];
        if (plugin.getScriptManager().disableScript(id)) {
            sendMessage(sender, "§a脚本 §f" + id + " §a已禁用");
        } else {
            sendMessage(sender, "§c未找到脚本: §f" + id);
        }
        return true;
    }

    private boolean handleScriptReload(CommandSender sender) {
        if (plugin.getScriptManager() == null) {
            sendMessage(sender, "§c脚本管理器未初始化");
            return true;
        }
        plugin.getScriptManager().loadScripts();
        int count = plugin.getScriptManager().getScriptCount();
        sendMessage(sender, "§a脚本已重新加载，共 " + count + " 条脚本");
        return true;
    }

    private boolean handleScriptTest(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sendMessage(sender, "§c用法: /serverapi script test <scriptId>");
            return true;
        }
        if (plugin.getScriptManager() == null) {
            sendMessage(sender, "§c脚本管理器未初始化");
            return true;
        }
        String id = args[2];
        Optional<Script> scriptOpt = plugin.getScriptManager().getScript(id);
        if (!scriptOpt.isPresent()) {
            sendMessage(sender, "§c未找到脚本: §f" + id);
            return true;
        }
        Script script = scriptOpt.get();
        if (!script.isEnabled()) {
            sendMessage(sender, "§e脚本 §f" + id + " §e已禁用，仍将执行测试");
        }
        sendMessage(sender, "§e正在测试执行脚本: §f" + script.getName());
        plugin.getScriptEngine().execute(script,
                new com.moc.serverapi.script.engine.ExecutionContext(script.getId(), null));
        sendMessage(sender, "§a脚本 §f" + id + " §a测试执行完成");
        return true;
    }

    private boolean handleApply(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendMessage(sender, "§c用法: /serverapi apply <session-id>");
            return true;
        }
        String sessionId = args[1];
        sendMessage(sender, "§e会话 §f" + sessionId + " §e的更改已应用");
        sendMessage(sender, "§7(编辑器会话内容已通过 HTTP API 自动保存)");
        return true;
    }

    // ======================== 规则查找辅助方法 ========================

    /**
     * 在全部规则列表中按 ID 查找并设置启用状态。
     *
     * @param ruleId  规则 ID
     * @param enabled 目标启用状态
     * @return 是否找到并成功设置
     */
    private boolean findAndSetEnabled(String ruleId, boolean enabled) {
        RuleSet ruleSet = plugin.getRuleManager().getRuleSet();
        if (ruleSet == null || ruleSet.getRules() == null) {
            return false;
        }
        RuleSet.Rules rules = ruleSet.getRules();
        if (setMessageRuleEnabled(rules, ruleId, enabled)) {
            return true;
        }
        if (setScoreboardRuleEnabled(rules, ruleId, enabled)) {
            return true;
        }
        return setPlayerInfoRuleEnabled(rules, ruleId, enabled);
    }

    private boolean setMessageRuleEnabled(RuleSet.Rules rules,
                                          String ruleId, boolean enabled) {
        List<MessageRule> list = rules.getMessages();
        if (list == null) {
            return false;
        }
        for (MessageRule rule : list) {
            if (ruleId.equals(rule.getId())) {
                rule.setEnabled(enabled);
                return true;
            }
        }
        return false;
    }

    private boolean setScoreboardRuleEnabled(RuleSet.Rules rules,
                                             String ruleId, boolean enabled) {
        List<ScoreboardRule> list = rules.getScoreboard();
        if (list == null) {
            return false;
        }
        for (ScoreboardRule rule : list) {
            if (ruleId.equals(rule.getId())) {
                rule.setEnabled(enabled);
                return true;
            }
        }
        return false;
    }

    private boolean setPlayerInfoRuleEnabled(RuleSet.Rules rules,
                                             String ruleId, boolean enabled) {
        List<PlayerInfoRule> list = rules.getPlayerInfo();
        if (list == null) {
            return false;
        }
        for (PlayerInfoRule rule : list) {
            if (ruleId.equals(rule.getId())) {
                rule.setEnabled(enabled);
                return true;
            }
        }
        return false;
    }

    // ======================== Tab 补全辅助方法 ========================

    private List<String> completeSecondArg(String[] args) {
        String subCommand = args[0].toLowerCase();
        if ("enable".equals(subCommand)) {
            return collectDisabledRuleIds();
        }
        if ("disable".equals(subCommand)) {
            return collectEnabledRuleIds();
        }
        if ("setport".equals(subCommand)) {
            return filterByPrefix(PORT_TYPES, args[1]);
        }
        if ("script".equals(subCommand)) {
            return filterByPrefix(SCRIPT_SUB_COMMANDS, args[1]);
        }
        return Collections.emptyList();
    }

    private List<String> completeScriptThirdArg(String[] args) {
        String sub = args[1].toLowerCase();
        if ("enable".equals(sub)) {
            return collectDisabledScriptIds();
        }
        if ("disable".equals(sub)) {
            return collectEnabledScriptIds();
        }
        if ("test".equals(sub)) {
            return collectAllScriptIds();
        }
        return Collections.emptyList();
    }

    private List<String> collectAllScriptIds() {
        if (plugin.getScriptManager() == null) {
            return Collections.emptyList();
        }
        List<String> ids = new ArrayList<>();
        for (Script script : plugin.getScriptManager().getScripts()) {
            if (script.getId() != null) {
                ids.add(script.getId());
            }
        }
        return ids;
    }

    private List<String> collectEnabledScriptIds() {
        if (plugin.getScriptManager() == null) {
            return Collections.emptyList();
        }
        List<String> ids = new ArrayList<>();
        for (Script script : plugin.getScriptManager().getScripts()) {
            if (script.isEnabled() && script.getId() != null) {
                ids.add(script.getId());
            }
        }
        return ids;
    }

    private List<String> collectDisabledScriptIds() {
        if (plugin.getScriptManager() == null) {
            return Collections.emptyList();
        }
        List<String> ids = new ArrayList<>();
        for (Script script : plugin.getScriptManager().getScripts()) {
            if (!script.isEnabled() && script.getId() != null) {
                ids.add(script.getId());
            }
        }
        return ids;
    }

    private List<String> collectDisabledRuleIds() {
        RuleSet ruleSet = plugin.getRuleManager().getRuleSet();
        if (ruleSet == null || ruleSet.getRules() == null) {
            return Collections.emptyList();
        }
        List<String> ids = new ArrayList<>();
        RuleSet.Rules rules = ruleSet.getRules();
        addDisabledFromMessages(rules, ids);
        addDisabledFromScoreboard(rules, ids);
        addDisabledFromPlayerInfo(rules, ids);
        return ids;
    }

    private List<String> collectEnabledRuleIds() {
        RuleSet ruleSet = plugin.getRuleManager().getRuleSet();
        if (ruleSet == null || ruleSet.getRules() == null) {
            return Collections.emptyList();
        }
        List<String> ids = new ArrayList<>();
        RuleSet.Rules rules = ruleSet.getRules();
        addEnabledFromMessages(rules, ids);
        addEnabledFromScoreboard(rules, ids);
        addEnabledFromPlayerInfo(rules, ids);
        return ids;
    }

    private void addDisabledFromMessages(RuleSet.Rules rules,
                                         List<String> ids) {
        List<MessageRule> list = rules.getMessages();
        if (list == null) {
            return;
        }
        for (MessageRule rule : list) {
            if (!rule.isEnabled() && rule.getId() != null) {
                ids.add(rule.getId());
            }
        }
    }

    private void addDisabledFromScoreboard(RuleSet.Rules rules,
                                           List<String> ids) {
        List<ScoreboardRule> list = rules.getScoreboard();
        if (list == null) {
            return;
        }
        for (ScoreboardRule rule : list) {
            if (!rule.isEnabled() && rule.getId() != null) {
                ids.add(rule.getId());
            }
        }
    }

    private void addDisabledFromPlayerInfo(RuleSet.Rules rules,
                                           List<String> ids) {
        List<PlayerInfoRule> list = rules.getPlayerInfo();
        if (list == null) {
            return;
        }
        for (PlayerInfoRule rule : list) {
            if (!rule.isEnabled() && rule.getId() != null) {
                ids.add(rule.getId());
            }
        }
    }

    private void addEnabledFromMessages(RuleSet.Rules rules,
                                        List<String> ids) {
        List<MessageRule> list = rules.getMessages();
        if (list == null) {
            return;
        }
        for (MessageRule rule : list) {
            if (rule.isEnabled() && rule.getId() != null) {
                ids.add(rule.getId());
            }
        }
    }

    private void addEnabledFromScoreboard(RuleSet.Rules rules,
                                          List<String> ids) {
        List<ScoreboardRule> list = rules.getScoreboard();
        if (list == null) {
            return;
        }
        for (ScoreboardRule rule : list) {
            if (rule.isEnabled() && rule.getId() != null) {
                ids.add(rule.getId());
            }
        }
    }

    private void addEnabledFromPlayerInfo(RuleSet.Rules rules,
                                          List<String> ids) {
        List<PlayerInfoRule> list = rules.getPlayerInfo();
        if (list == null) {
            return;
        }
        for (PlayerInfoRule rule : list) {
            if (rule.isEnabled() && rule.getId() != null) {
                ids.add(rule.getId());
            }
        }
    }

    // ======================== 通用辅助方法 ========================
    private void enableAllRules(RuleSet ruleSet) {
        if (ruleSet.getRules() == null) {
            return;
        }
        RuleSet.Rules rules = ruleSet.getRules();
        setAllEnabled(rules.getMessages(), true);
        setAllEnabled(rules.getScoreboard(), true);
        setAllEnabled(rules.getPlayerInfo(), true);
    }

    private void setAllEnabled(List<?> ruleList, boolean enabled) {
        if (ruleList == null) {
            return;
        }
        for (Object obj : ruleList) {
            if (obj instanceof MessageRule) {
                ((MessageRule) obj).setEnabled(enabled);
            } else if (obj instanceof ScoreboardRule) {
                ((ScoreboardRule) obj).setEnabled(enabled);
            } else if (obj instanceof PlayerInfoRule) {
                ((PlayerInfoRule) obj).setEnabled(enabled);
            }
        }
    }

    private int countTotalRules(RuleSet ruleSet) {
        if (ruleSet.getRules() == null) {
            return 0;
        }
        RuleSet.Rules rules = ruleSet.getRules();
        return countList(rules.getMessages())
            + countList(rules.getScoreboard())
            + countList(rules.getPlayerInfo());
    }

    private int countList(List<?> list) {
        return list == null ? 0 : list.size();
    }

    private void setPortByType(String portType, int port) {
        PluginConfig config = plugin.getPluginConfig();
        if ("ws".equals(portType)) {
            config.setWsPort(port);
        } else {
            config.setHttpPort(port);
        }
    }

    private String getGlobalStatusText(RuleSet ruleSet) {
        if (ruleSet == null) {
            return "§c未加载";
        }
        return ruleSet.isGlobalEnabled() ? "§a已启用" : "§c已禁用";
    }

    private String getConnectionCountText() {
        NettyServer server = plugin.getNettyServer();
        if (server == null) {
            return "N/A（服务未启动）";
        }
        return String.valueOf(server.getSessionManager().getActiveCount());
    }

    private List<String> filterByPrefix(List<String> options, String prefix) {
        String lowerPrefix = prefix.toLowerCase();
        List<String> result = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase().startsWith(lowerPrefix)) {
                result.add(option);
            }
        }
        return result;
    }

    private void sendMessage(CommandSender sender, String message) {
        sender.sendMessage(message);
    }

    private void sendAvailableCommands(CommandSender sender) {
        sendMessage(sender, "§e可用子命令:");
        sendMessage(sender, "§f  reload, enable, disable, enable-all, disable-all");
        sendMessage(sender, "§f  setport, password, status, editor");
        sendMessage(sender, "§f  script <list|enable|disable|reload|test>");
        sendMessage(sender, "§f  apply <session-id>");
    }
}
