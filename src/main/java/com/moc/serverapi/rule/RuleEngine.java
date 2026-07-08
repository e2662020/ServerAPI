package com.moc.serverapi.rule;

import com.moc.serverapi.rule.model.MessageRule;
import com.moc.serverapi.rule.model.PlayerInfoRule;
import com.moc.serverapi.rule.model.RuleSet;
import com.moc.serverapi.rule.model.ScoreboardRule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * 规则匹配引擎，根据规则集对数据进行匹配过滤。
 * 所有匹配方法均检查全局启用状态和单条规则的启用状态。
 */
public class RuleEngine {

    private static final Logger LOGGER = Logger.getLogger(RuleEngine.class.getName());

    private final RuleManager ruleManager;

    public RuleEngine(RuleManager ruleManager) {
        this.ruleManager = ruleManager;
    }

    /**
     * 匹配聊天消息内容，返回所有正则匹配成功的 MessageRule。
     *
     * @param content 聊天消息内容
     * @return 匹配成功的规则列表，无匹配时返回空列表
     */
    public List<MessageRule> matchMessage(String content) {
        RuleSet ruleSet = getActiveRuleSet();
        if (ruleSet == null) {
            return Collections.emptyList();
        }
        if (content == null || content.isEmpty()) {
            return Collections.emptyList();
        }
        return matchMessageRules(ruleSet, content);
    }

    /**
     * 匹配比分板 objective 名称，返回所有 objective 匹配的 ScoreboardRule。
     *
     * @param objective 比分板目标名称
     * @return 匹配成功的规则列表，无匹配时返回空列表
     */
    public List<ScoreboardRule> matchScoreboard(String objective) {
        RuleSet ruleSet = getActiveRuleSet();
        if (ruleSet == null) {
            return Collections.emptyList();
        }
        if (objective == null || objective.isEmpty()) {
            return Collections.emptyList();
        }
        return matchScoreboardRules(ruleSet, objective);
    }

    /**
     * 匹配玩家信息字段变更，返回所有字段有交集的 PlayerInfoRule。
     *
     * @param changedFields 发生变化的玩家属性字段列表
     * @return 匹配成功的规则列表，无匹配时返回空列表
     */
    public List<PlayerInfoRule> matchPlayerInfo(List<String> changedFields) {
        RuleSet ruleSet = getActiveRuleSet();
        if (ruleSet == null) {
            return Collections.emptyList();
        }
        if (changedFields == null || changedFields.isEmpty()) {
            return Collections.emptyList();
        }
        return matchPlayerInfoRules(ruleSet, changedFields);
    }

    /**
     * 获取当前激活的规则集（检查全局启用状态）。
     */
    private RuleSet getActiveRuleSet() {
        RuleSet ruleSet = ruleManager.getRuleSet();
        if (ruleSet == null) {
            return null;
        }
        if (!ruleSet.isGlobalEnabled()) {
            return null;
        }
        return ruleSet;
    }

    /**
     * 遍历消息规则列表，编译正则并匹配。
     */
    private List<MessageRule> matchMessageRules(RuleSet ruleSet, String content) {
        List<MessageRule> matched = new ArrayList<>();
        List<MessageRule> rules = ruleSet.getRules().getMessages();
        if (rules == null || rules.isEmpty()) {
            return matched;
        }
        for (MessageRule rule : rules) {
            if (!rule.isEnabled()) {
                continue;
            }
            if (tryMatchPattern(rule, content)) {
                matched.add(rule);
            }
        }
        return matched;
    }

    /**
     * 编译单个规则的正则并尝试匹配。
     */
    private boolean tryMatchPattern(MessageRule rule, String content) {
        String patternStr = rule.getPattern();
        if (patternStr == null || patternStr.isEmpty()) {
            return false;
        }
        try {
            Pattern pattern = Pattern.compile(patternStr);
            return pattern.matcher(content).find();
        } catch (PatternSyntaxException e) {
            LOGGER.log(Level.WARNING,
                    "规则 [" + rule.getId() + "] 的正则表达式无效: " + patternStr, e);
            return false;
        }
    }

    /**
     * 遍历比分板规则列表，按 objective 名称匹配。
     */
    private List<ScoreboardRule> matchScoreboardRules(RuleSet ruleSet, String objective) {
        List<ScoreboardRule> matched = new ArrayList<>();
        List<ScoreboardRule> rules = ruleSet.getRules().getScoreboard();
        if (rules == null || rules.isEmpty()) {
            return matched;
        }
        for (ScoreboardRule rule : rules) {
            if (!rule.isEnabled()) {
                continue;
            }
            if (objective.equals(rule.getObjective())) {
                matched.add(rule);
            }
        }
        return matched;
    }

    /**
     * 遍历玩家信息规则列表，按字段交集匹配。
     */
    private List<PlayerInfoRule> matchPlayerInfoRules(RuleSet ruleSet, List<String> changedFields) {
        List<PlayerInfoRule> matched = new ArrayList<>();
        List<PlayerInfoRule> rules = ruleSet.getRules().getPlayerInfo();
        if (rules == null || rules.isEmpty()) {
            return matched;
        }
        for (PlayerInfoRule rule : rules) {
            if (!rule.isEnabled()) {
                continue;
            }
            if (hasFieldIntersection(rule, changedFields)) {
                matched.add(rule);
            }
        }
        return matched;
    }

    /**
     * 检查规则的 fields 与变更字段列表是否有交集。
     */
    private boolean hasFieldIntersection(PlayerInfoRule rule, List<String> changedFields) {
        List<String> ruleFields = rule.getFields();
        if (ruleFields == null || ruleFields.isEmpty()) {
            return false;
        }
        for (String field : changedFields) {
            if (ruleFields.contains(field)) {
                return true;
            }
        }
        return false;
    }
}
