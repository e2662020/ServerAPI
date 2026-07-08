package com.moc.serverapi.rule;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.moc.serverapi.rule.model.RuleSet;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 规则文件管理器，负责 rules.json 的读写操作。
 * 规则文件路径: plugins/ServerAPI/rules.json
 */
public class RuleManager {

    private static final Logger LOGGER = Logger.getLogger(RuleManager.class.getName());
    private static final String RULES_FILE_NAME = "rules.json";
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private final File dataFolder;
    private RuleSet ruleSet;

    public RuleManager(File dataFolder) {
        this.dataFolder = dataFolder;
    }

    /**
     * 从插件数据目录加载规则文件。
     * 文件不存在或 JSON 格式错误时，ruleSet 保持为 null（由调用方决定是否创建默认规则）。
     */
    public void loadRules() {
        File rulesFile = getRulesFile();
        if (!rulesFile.exists()) {
            LOGGER.warning("规则文件不存在: " + rulesFile.getAbsolutePath());
            return;
        }
        ruleSet = readRuleSetFromFile(rulesFile);
    }

    /**
     * 创建默认空规则集并写入文件。
     */
    public void createDefaultRules() {
        RuleSet defaultRuleSet = buildDefaultRuleSet();
        saveRules(defaultRuleSet);
        ruleSet = defaultRuleSet;
        LOGGER.info("已创建默认规则文件");
    }

    /**
     * 将规则集保存到 rules.json。
     */
    public void saveRules(RuleSet rules) {
        if (rules == null) {
            LOGGER.warning("拒绝保存 null 规则集");
            return;
        }
        File rulesFile = getRulesFile();
        ensureParentDirectory(rulesFile);
        writeRuleSetToFile(rules, rulesFile);
        this.ruleSet = rules;
    }

    /**
     * 获取当前加载的规则集。
     */
    public RuleSet getRuleSet() {
        return ruleSet;
    }

    /**
     * 获取规则文件对象。
     */
    public File getRulesFile() {
        return new File(dataFolder, RULES_FILE_NAME);
    }

    private RuleSet buildDefaultRuleSet() {
        RuleSet defaultSet = new RuleSet();
        defaultSet.setVersion(1);
        defaultSet.setGlobalEnabled(true);
        return defaultSet;
    }

    private RuleSet readRuleSetFromFile(File file) {
        try (Reader reader = new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8)) {
            RuleSet parsed = GSON.fromJson(reader, RuleSet.class);
            if (parsed == null) {
                LOGGER.warning("规则文件内容为空，JSON 解析返回 null");
                return null;
            }
            if (parsed.getRules() == null) {
                LOGGER.warning("规则文件缺少 rules 字段，使用空规则");
                parsed.setRules(new RuleSet.Rules());
            }
            LOGGER.info("规则文件加载成功: " + file.getAbsolutePath());
            return parsed;
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "读取规则文件失败: " + file.getAbsolutePath(), e);
            return null;
        } catch (JsonSyntaxException e) {
            LOGGER.log(Level.WARNING, "规则 JSON 格式错误: " + file.getAbsolutePath(), e);
            return null;
        }
    }

    private void writeRuleSetToFile(RuleSet rules, File file) {
        try (Writer writer = new OutputStreamWriter(
                new FileOutputStream(file), StandardCharsets.UTF_8)) {
            GSON.toJson(rules, writer);
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "保存规则文件失败: " + file.getAbsolutePath(), e);
        }
    }

    private void ensureParentDirectory(File file) {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            boolean created = parent.mkdirs();
            if (!created) {
                LOGGER.warning("无法创建目录: " + parent.getAbsolutePath());
            }
        }
    }
}
