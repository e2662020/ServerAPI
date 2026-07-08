package com.moc.serverapi.rule;

import com.moc.serverapi.rule.model.MessageRule;
import com.moc.serverapi.rule.model.PlayerInfoRule;
import com.moc.serverapi.rule.model.RuleSet;
import com.moc.serverapi.rule.model.ScoreboardRule;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

/**
 * RuleManager 单元测试。
 */
class RuleManagerTest {

    @TempDir
    Path tempDir;

    private RuleManager ruleManager;

    @BeforeEach
    void setUp() {
        ruleManager = new RuleManager(tempDir.toFile());
    }

    // --- createDefaultRules Tests ---

    @Test
    @DisplayName("createDefaultRules: 应创建有效的默认规则文件")
    void createDefaultRulesShouldCreateValidFile() {
        ruleManager.createDefaultRules();

        RuleSet result = ruleManager.getRuleSet();
        assertNotNull(result);
        assertEquals(1, result.getVersion());
        assertTrue(result.isGlobalEnabled());
        assertNotNull(result.getRules());
        assertNotNull(result.getRules().getMessages());
        assertNotNull(result.getRules().getScoreboard());
        assertNotNull(result.getRules().getPlayerInfo());
        assertTrue(result.getRules().getMessages().isEmpty());
        assertTrue(result.getRules().getScoreboard().isEmpty());
        assertTrue(result.getRules().getPlayerInfo().isEmpty());
    }

    @Test
    @DisplayName("createDefaultRules: 应写入 rules.json 文件到磁盘")
    void createDefaultRulesShouldWriteFileToDisk() {
        ruleManager.createDefaultRules();

        File rulesFile = new File(tempDir.toFile(), "rules.json");
        assertTrue(rulesFile.exists());
        assertTrue(rulesFile.isFile());
        assertTrue(rulesFile.length() > 0);
    }

    @Test
    @DisplayName("createDefaultRules: 创建的 JSON 应可被 loadRules 重新加载")
    void createDefaultRulesShouldBeReloadable() {
        ruleManager.createDefaultRules();
        RuleSet original = ruleManager.getRuleSet();

        RuleManager anotherManager = new RuleManager(tempDir.toFile());
        anotherManager.loadRules();
        RuleSet loaded = anotherManager.getRuleSet();

        assertNotNull(loaded);
        assertEquals(original.getVersion(), loaded.getVersion());
        assertEquals(original.isGlobalEnabled(), loaded.isGlobalEnabled());
    }

    // --- loadRules Tests ---

    @Test
    @DisplayName("loadRules: 文件不存在时 ruleSet 应为 null")
    void loadRulesShouldReturnNullWhenFileMissing() {
        ruleManager.loadRules();

        assertNull(ruleManager.getRuleSet());
    }

    @Test
    @DisplayName("loadRules: 应正确加载完整的规则集")
    void loadRulesShouldParseFullRuleSet() throws IOException {
        createValidRulesJson();
        ruleManager.loadRules();

        RuleSet result = ruleManager.getRuleSet();
        assertNotNull(result);
        assertEquals(1, result.getVersion());
        assertTrue(result.isGlobalEnabled());

        assertEquals(1, result.getRules().getMessages().size());
        assertEquals("msg_test", result.getRules().getMessages().get(0).getId());

        assertEquals(1, result.getRules().getScoreboard().size());
        assertEquals("sb_test", result.getRules().getScoreboard().get(0).getId());

        assertEquals(1, result.getRules().getPlayerInfo().size());
        assertEquals("pi_test", result.getRules().getPlayerInfo().get(0).getId());
    }

    @Test
    @DisplayName("loadRules: JSON 格式错误时 ruleSet 应为 null")
    void loadRulesShouldReturnNullOnInvalidJson() throws IOException {
        Files.write(tempDir.resolve("rules.json"),
                "{ invalid json }".getBytes(StandardCharsets.UTF_8));
        ruleManager.loadRules();

        assertNull(ruleManager.getRuleSet());
    }

    // --- saveRules Tests ---

    @Test
    @DisplayName("saveRules: 应正确保存并更新内部 ruleSet")
    void saveRulesShouldSaveAndUpdateInternalState() {
        RuleSet ruleSet = buildSampleRuleSet();

        ruleManager.saveRules(ruleSet);

        assertSame(ruleSet, ruleManager.getRuleSet());
        File rulesFile = new File(tempDir.toFile(), "rules.json");
        assertTrue(rulesFile.exists());
    }

    @Test
    @DisplayName("saveRules: null 参数不应修改状态")
    void saveRulesShouldRejectNull() {
        ruleManager.createDefaultRules();
        RuleSet original = ruleManager.getRuleSet();

        ruleManager.saveRules(null);

        assertSame(original, ruleManager.getRuleSet());
    }

    @Test
    @DisplayName("saveRules + loadRules: 保存后重新加载应保持一致")
    void saveAndLoadRoundTrip() {
        RuleSet original = buildSampleRuleSet();
        ruleManager.saveRules(original);

        RuleManager anotherManager = new RuleManager(tempDir.toFile());
        anotherManager.loadRules();
        RuleSet loaded = anotherManager.getRuleSet();

        assertNotNull(loaded);
        assertEquals(original.getVersion(), loaded.getVersion());
        assertEquals(original.isGlobalEnabled(), loaded.isGlobalEnabled());
        assertEquals(
                original.getRules().getMessages().get(0).getPattern(),
                loaded.getRules().getMessages().get(0).getPattern());
    }

    @Test
    @DisplayName("getRulesFile: 应返回正确的文件路径")
    void getRulesFileShouldReturnCorrectPath() {
        File rulesFile = ruleManager.getRulesFile();

        assertEquals("rules.json", rulesFile.getName());
        assertEquals(tempDir.toFile().getAbsolutePath(),
                rulesFile.getParentFile().getAbsolutePath());
    }

    // --- Helper Methods ---

    private RuleSet buildSampleRuleSet() {
        RuleSet ruleSet = new RuleSet();
        ruleSet.setVersion(1);
        ruleSet.setGlobalEnabled(true);

        MessageRule msgRule = new MessageRule();
        msgRule.setId("msg_test");
        msgRule.setEnabled(true);
        msgRule.setPattern("\\[Test\\].*");
        msgRule.setTrigger("event");

        ScoreboardRule sbRule = new ScoreboardRule();
        sbRule.setId("sb_test");
        sbRule.setEnabled(true);
        sbRule.setObjective("test");
        sbRule.setTrigger("poll");
        sbRule.setInterval(1000);

        PlayerInfoRule piRule = new PlayerInfoRule();
        piRule.setId("pi_test");
        piRule.setEnabled(true);
        piRule.setFields(Arrays.asList("health", "level"));
        piRule.setTrigger("event");

        RuleSet.Rules rules = new RuleSet.Rules();
        rules.setMessages(Collections.singletonList(msgRule));
        rules.setScoreboard(Collections.singletonList(sbRule));
        rules.setPlayerInfo(Collections.singletonList(piRule));
        ruleSet.setRules(rules);

        return ruleSet;
    }

    private void createValidRulesJson() throws IOException {
        String json = "{\n" +
                "  \"version\": 1,\n" +
                "  \"global_enabled\": true,\n" +
                "  \"rules\": {\n" +
                "    \"messages\": [\n" +
                "      {\n" +
                "        \"id\": \"msg_test\",\n" +
                "        \"enabled\": true,\n" +
                "        \"pattern\": \"\\\\\\\\[Test\\\\\\\\].*\",\n" +
                "        \"trigger\": \"event\"\n" +
                "      }\n" +
                "    ],\n" +
                "    \"scoreboard\": [\n" +
                "      {\n" +
                "        \"id\": \"sb_test\",\n" +
                "        \"enabled\": true,\n" +
                "        \"objective\": \"test\",\n" +
                "        \"trigger\": \"poll\",\n" +
                "        \"interval\": 5000\n" +
                "      }\n" +
                "    ],\n" +
                "    \"player_info\": [\n" +
                "      {\n" +
                "        \"id\": \"pi_test\",\n" +
                "        \"enabled\": true,\n" +
                "        \"fields\": [\"health\", \"level\"],\n" +
                "        \"trigger\": \"event\",\n" +
                "        \"interval\": 0\n" +
                "      }\n" +
                "    ]\n" +
                "  }\n" +
                "}\n";
        Files.write(tempDir.resolve("rules.json"),
                json.getBytes(StandardCharsets.UTF_8));
    }
}
