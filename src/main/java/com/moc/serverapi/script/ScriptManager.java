package com.moc.serverapi.script;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.moc.serverapi.script.model.Script;
import com.moc.serverapi.script.model.ScriptFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ScriptManager {

    private static final Logger LOGGER = Logger.getLogger(ScriptManager.class.getName());
    private static final String SCRIPTS_FILE_NAME = "scripts.json";
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private final File dataFolder;
    private ScriptFile scriptFile;

    public ScriptManager(File dataFolder) {
        this.dataFolder = dataFolder;
    }

    public void loadScripts() {
        File scriptsFile = getScriptsFile();
        if (!scriptsFile.exists()) {
            LOGGER.info("脚本文件不存在，将创建默认空文件: " + scriptsFile.getAbsolutePath());
            scriptFile = new ScriptFile();
            saveScripts();
            return;
        }
        scriptFile = readScriptFileFromFile(scriptsFile);
        if (scriptFile == null) {
            LOGGER.warning("脚本文件解析失败，创建默认空文件");
            scriptFile = new ScriptFile();
            saveScripts();
        }
    }

    public void saveScripts() {
        if (scriptFile == null) {
            LOGGER.warning("拒绝保存 null 脚本文件");
            return;
        }
        File scriptsFile = getScriptsFile();
        ensureParentDirectory(scriptsFile);
        writeScriptFileToFile(scriptFile, scriptsFile);
    }

    public List<Script> getScripts() {
        if (scriptFile == null) {
            return Collections.emptyList();
        }
        return scriptFile.getScripts();
    }

    public Optional<Script> getScript(String id) {
        if (scriptFile == null || id == null) {
            return Optional.empty();
        }
        return scriptFile.getScripts().stream()
                .filter(s -> id.equals(s.getId()))
                .findFirst();
    }

    public void setScripts(ScriptFile file) {
        this.scriptFile = file;
        saveScripts();
    }

    public boolean enableScript(String id) {
        Optional<Script> script = getScript(id);
        if (script.isPresent()) {
            script.get().setEnabled(true);
            saveScripts();
            return true;
        }
        return false;
    }

    public boolean disableScript(String id) {
        Optional<Script> script = getScript(id);
        if (script.isPresent()) {
            script.get().setEnabled(false);
            saveScripts();
            return true;
        }
        return false;
    }

    public boolean deleteScript(String id) {
        if (scriptFile == null) {
            return false;
        }
        boolean removed = scriptFile.getScripts().removeIf(s -> id.equals(s.getId()));
        if (removed) {
            saveScripts();
        }
        return removed;
    }

    public int getScriptCount() {
        if (scriptFile == null) {
            return 0;
        }
        return scriptFile.getScripts().size();
    }

    public File getScriptsFile() {
        return new File(dataFolder, SCRIPTS_FILE_NAME);
    }

    private ScriptFile readScriptFileFromFile(File file) {
        try (Reader reader = new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8)) {
            ScriptFile parsed = GSON.fromJson(reader, ScriptFile.class);
            if (parsed == null) {
                LOGGER.warning("脚本文件内容为空，JSON 解析返回 null");
                return null;
            }
            LOGGER.info("脚本文件加载成功: " + file.getAbsolutePath()
                    + " (脚本数: " + (parsed.getScripts() != null ? parsed.getScripts().size() : 0) + ")");
            return parsed;
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "读取脚本文件失败: " + file.getAbsolutePath(), e);
            return null;
        } catch (JsonSyntaxException e) {
            LOGGER.log(Level.WARNING, "脚本 JSON 格式错误: " + file.getAbsolutePath(), e);
            return null;
        }
    }

    private void writeScriptFileToFile(ScriptFile file, File target) {
        try (Writer writer = new OutputStreamWriter(
                new FileOutputStream(target), StandardCharsets.UTF_8)) {
            GSON.toJson(file, writer);
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "保存脚本文件失败: " + target.getAbsolutePath(), e);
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
