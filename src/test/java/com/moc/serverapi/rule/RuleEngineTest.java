package com.moc.serverapi.rule;

import com.moc.serverapi.rule.model.MessageRule;
import com.moc.serverapi.rule.model.PlayerInfoRule;
import com.moc.serverapi.rule.model.RuleSet;
import com.moc.serverapi.rule.model.ScoreboardRule;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * RuleEngine 单元测试。
 */
class RuleEngineTest {

    private RuleManager ruleManager;
    private RuleEngine ruleEngine;
    private RuleSet ruleSet;

    @BeforeEach
    void setUp() {
        ruleSet = new RuleSet();
        ruleSet.setVersion(1);
        ruleSet.setGlobalEnabled(true);

        // 构建消息规则
        MessageRule chatRule = new MessageRule();
        chatRule.setId("msg_global");
        chatRule.setEnabled(true);
        chatRule.setPattern("\\[Global\\].*");
        chatRule.setTrigger("event");

        MessageRule adminRule = new MessageRule();
        adminRule.setId("msg_admin");
        adminRule.setEnabled(false);
        adminRule.setPattern("\\[Admin\\].*");
        adminRule.setTrigger("event");

        MessageRule brokenRule = new MessageRule();
        brokenRule.setId("msg_broken");
        brokenRule.setEnabled(true);
        brokenRule.setPattern("[invalid");
        brokenRule.setTrigger("event");

        // 构建比分板规则
        ScoreboardRule deathsRule = new ScoreboardRule();
        deathsRule.setId("sb_deaths");
        deathsRule.setEnabled(true);
        deathsRule.setObjective("deaths");
        deathsRule.setTrigger("poll");
        deathsRule.setInterval(5000);

        ScoreboardRule killsRule = new ScoreboardRule();
        killsRule.setId("sb_kills");
        killsRule.setEnabled(false);
        killsRule.setObjective("kills");
        killsRule.setTrigger("poll");
        killsRule.setInterval(3000);

        // 构建玩家信息规则
        PlayerInfoRule healthRule = new PlayerInfoRule();
        healthRule.setId("pi_health");
        healthRule.setEnabled(true);
        healthRule.setFields(Arrays.asList("health", "level", "food"));
        healthRule.setTrigger("event");

        PlayerInfoRule positionRule = new PlayerInfoRule();
        positionRule.setId("pi_position");
        positionRule.setEnabled(true);
        positionRule.setFields(Arrays.asList("location"));
        positionRule.setTrigger("poll");
        positionRule.setInterval(1000);

        PlayerInfoRule disabledRule = new PlayerInfoRule();
        disabledRule.setId("pi_disabled");
        disabledRule.setEnabled(false);
        disabledRule.setFields(Arrays.asList("xp"));
        disabledRule.setTrigger("event");

        RuleSet.Rules rules = new RuleSet.Rules();
        rules.setMessages(Arrays.asList(chatRule, adminRule, brokenRule));
        rules.setScoreboard(Arrays.asList(deathsRule, killsRule));
        rules.setPlayerInfo(Arrays.asList(healthRule, positionRule, disabledRule));
        ruleSet.setRules(rules);

        ruleManager = new RuleManager(null);
        ruleManager.saveRules(ruleSet);
        ruleEngine = new RuleEngine(ruleManager);
    }

    // --- Message Matching Tests ---

    @Test
    @DisplayName("matchMessage: 正则匹配成功应返回对应规则")
    void matchMessageShouldReturnMatchingRule() {
        List<MessageRule> result = ruleEngine.matchMessage("[Global] Hello everyone");

        assertEquals(1, result.size());
        assertEquals("msg_global", result.get(0).getId());
    }

    @Test
    @DisplayName("matchMessage: 不匹配的消息应返回空列表")
    void matchMessageShouldReturnEmptyWhenNoMatch() {
        List<MessageRule> result = ruleEngine.matchMessage("Hello world");

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("matchMessage: 禁用的规则不应被匹配")
    void matchMessageShouldSkipDisabledRule() {
        List<MessageRule> result = ruleEngine.matchMessage("[Admin] Server restart");

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("matchMessage: 无效正则应被静默跳过")
    void matchMessageShouldSkipInvalidRegex() {
        List<MessageRule> result = ruleEngine.matchMessage("[invalid something");

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("matchMessage: null 输入应返回空列表")
    void matchMessageShouldHandleNullContent() {
        List<MessageRule> result = ruleEngine.matchMessage(null);

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("matchMessage: 空字符串输入应返回空列表")
    void matchMessageShouldHandleEmptyContent() {
        List<MessageRule> result = ruleEngine.matchMessage("");

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("matchMessage: 全局禁用时应返回空列表")
    void matchMessageShouldReturnEmptyWhenGloballyDisabled() {
        ruleSet.setGlobalEnabled(false);

        List<MessageRule> result = ruleEngine.matchMessage("[Global] test");

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("matchMessage: 正则 find 语义——部分匹配即可触发")
    void matchMessageShouldUseFindSemantics() {
        List<MessageRule> result = ruleEngine.matchMessage("prefix [Global] suffix");

        assertEquals(1, result.size());
        assertEquals("msg_global", result.get(0).getId());
    }

    // --- Scoreboard Matching Tests ---

    @Test
    @DisplayName("matchScoreboard: objective 匹配应返回对应规则")
    void matchScoreboardShouldReturnMatchingRule() {
        List<ScoreboardRule> result = ruleEngine.matchScoreboard("deaths");

        assertEquals(1, result.size());
        assertEquals("sb_deaths", result.get(0).getId());
    }

    @Test
    @DisplayName("matchScoreboard: 不匹配的 objective 应返回空列表")
    void matchScoreboardShouldReturnEmptyWhenNoMatch() {
        List<ScoreboardRule> result = ruleEngine.matchScoreboard("unknown");

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("matchScoreboard: 禁用的规则不应被匹配")
    void matchScoreboardShouldSkipDisabledRule() {
        List<ScoreboardRule> result = ruleEngine.matchScoreboard("kills");

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("matchScoreboard: null 输入应返回空列表")
    void matchScoreboardShouldHandleNullObjective() {
        List<ScoreboardRule> result = ruleEngine.matchScoreboard(null);

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("matchScoreboard: 全局禁用时应返回空列表")
    void matchScoreboardShouldReturnEmptyWhenGloballyDisabled() {
        ruleSet.setGlobalEnabled(false);

        List<ScoreboardRule> result = ruleEngine.matchScoreboard("deaths");

        assertTrue(result.isEmpty());
    }

    // --- PlayerInfo Matching Tests ---

    @Test
    @DisplayName("matchPlayerInfo: 字段完全匹配应返回对应规则")
    void matchPlayerInfoShouldReturnRuleForMatchingField() {
        List<PlayerInfoRule> result = ruleEngine.matchPlayerInfo(
                Collections.singletonList("health"));

        assertEquals(1, result.size());
        assertEquals("pi_health", result.get(0).getId());
    }

    @Test
    @DisplayName("matchPlayerInfo: 多字段变更中任一匹配应触发规则")
    void matchPlayerInfoShouldTriggerOnAnyFieldMatch() {
        List<PlayerInfoRule> result = ruleEngine.matchPlayerInfo(
                Arrays.asList("xp", "food", "location"));

        assertEquals(2, result.size());
    }

    @Test
    @DisplayName("matchPlayerInfo: 不匹配的字段应返回空列表")
    void matchPlayerInfoShouldReturnEmptyWhenNoMatch() {
        List<PlayerInfoRule> result = ruleEngine.matchPlayerInfo(
                Collections.singletonList("unknown"));

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("matchPlayerInfo: 禁用的规则不应被匹配")
    void matchPlayerInfoShouldSkipDisabledRule() {
        List<PlayerInfoRule> result = ruleEngine.matchPlayerInfo(
                Collections.singletonList("xp"));

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("matchPlayerInfo: null 输入应返回空列表")
    void matchPlayerInfoShouldHandleNullFields() {
        List<PlayerInfoRule> result = ruleEngine.matchPlayerInfo(null);

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("matchPlayerInfo: 空列表输入应返回空列表")
    void matchPlayerInfoShouldHandleEmptyFields() {
        List<PlayerInfoRule> result = ruleEngine.matchPlayerInfo(Collections.emptyList());

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("matchPlayerInfo: 全局禁用时应返回空列表")
    void matchPlayerInfoShouldReturnEmptyWhenGloballyDisabled() {
        ruleSet.setGlobalEnabled(false);

        List<PlayerInfoRule> result = ruleEngine.matchPlayerInfo(
                Collections.singletonList("health"));

        assertTrue(result.isEmpty());
    }

    // --- Edge Cases ---

    @Test
    @DisplayName("规则集为 null 时所有匹配方法应返回空列表")
    void allMatchMethodsShouldHandleNullRuleSet() {
        RuleEngine emptyEngine = new RuleEngine(new RuleManager(null));

        assertTrue(emptyEngine.matchMessage("[Global] test").isEmpty());
        assertTrue(emptyEngine.matchScoreboard("deaths").isEmpty());
        assertTrue(emptyEngine.matchPlayerInfo(Arrays.asList("health")).isEmpty());
    }

    @Test
    @DisplayName("规则列表为空时所有匹配方法应返回空列表")
    void allMatchMethodsShouldHandleEmptyRuleLists() {
        RuleSet emptySet = new RuleSet();
        emptySet.setGlobalEnabled(true);

        RuleManager emptyManager = new RuleManager(null);
        emptyManager.saveRules(emptySet);
        RuleEngine emptyEngine = new RuleEngine(emptyManager);

        assertTrue(emptyEngine.matchMessage("[Global] test").isEmpty());
        assertTrue(emptyEngine.matchScoreboard("deaths").isEmpty());
        assertTrue(emptyEngine.matchPlayerInfo(Arrays.asList("health")).isEmpty());
    }
}
