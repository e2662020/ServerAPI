package com.moc.serverapi.script;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.moc.serverapi.script.model.Script;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FilenameFilter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ScriptManager {

    private static final Logger LOGGER = Logger.getLogger(ScriptManager.class.getName());
    private static final String SCRIPTS_DIR_NAME = "scripts";
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private final File scriptsDir;
    private final List<Script> scripts;

    public ScriptManager(File dataFolder) {
        this.scriptsDir = new File(dataFolder, SCRIPTS_DIR_NAME);
        this.scripts = new CopyOnWriteArrayList<>();
    }

    public void loadScripts() {
        scripts.clear();
        ensureDirectory(scriptsDir);

        File[] files = scriptsDir.listFiles(new FilenameFilter() {
            @Override
            public boolean accept(File dir, String name) {
                return name.endsWith(".json");
            }
        });

        if (files == null || files.length == 0) {
            LOGGER.info("scripts/ 目录为空，无脚本加载");
            return;
        }

        int loaded = 0;
        for (File file : files) {
            Script script = readScriptFile(file);
            if (script != null) {
                scripts.add(script);
                loaded++;
            }
        }
        LOGGER.info("已从 scripts/ 目录加载 " + loaded + " 个脚本文件");
    }

    public List<Script> getScripts() {
        return Collections.unmodifiableList(scripts);
    }

    public Optional<Script> getScript(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return scripts.stream()
                .filter(s -> id.equals(s.getId()))
                .findFirst();
    }

    public void saveAllScripts(List<Script> newScripts) {
        if (newScripts == null) {
            return;
        }
        ensureDirectory(scriptsDir);

        Map<String, Script> incoming = new ConcurrentHashMap<>();
        for (Script s : newScripts) {
            if (s.getId() != null) {
                incoming.put(s.getId(), s);
            }
        }

        for (Script existing : scripts) {
            if (!incoming.containsKey(existing.getId())) {
                deleteScriptFile(existing.getId());
            }
        }

        for (Script s : newScripts) {
            if (s.getId() == null) {
                continue;
            }
            saveScriptFile(s);
        }

        this.scripts.clear();
        this.scripts.addAll(newScripts);
    }

    public void saveScript(Script script) {
        if (script == null || script.getId() == null) {
            return;
        }
        ensureDirectory(scriptsDir);
        saveScriptFile(script);
        scripts.removeIf(s -> script.getId().equals(s.getId()));
        scripts.add(script);
    }

    public boolean enableScript(String id) {
        Optional<Script> opt = getScript(id);
        if (!opt.isPresent()) {
            return false;
        }
        Script script = opt.get();
        script.setEnabled(true);
        saveScriptFile(script);
        return true;
    }

    public boolean disableScript(String id) {
        Optional<Script> opt = getScript(id);
        if (!opt.isPresent()) {
            return false;
        }
        Script script = opt.get();
        script.setEnabled(false);
        saveScriptFile(script);
        return true;
    }

    public boolean deleteScript(String id) {
        boolean removed = scripts.removeIf(s -> id.equals(s.getId()));
        if (removed) {
            deleteScriptFile(id);
        }
        return removed;
    }

    public int getScriptCount() {
        return scripts.size();
    }

    public File getScriptsDir() {
        return scriptsDir;
    }

    private void saveScriptFile(Script script) {
        File file = scriptFile(script.getId());
        try (Writer writer = new OutputStreamWriter(
                new FileOutputStream(file), StandardCharsets.UTF_8)) {
            GSON.toJson(script, writer);
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "保存脚本文件失败: " + file.getAbsolutePath(), e);
        }
    }

    private Script readScriptFile(File file) {
        try (Reader reader = new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8)) {
            Script script = GSON.fromJson(reader, Script.class);
            if (script == null || script.getId() == null) {
                LOGGER.warning("脚本文件无效 (缺少 id): " + file.getName());
                return null;
            }
            return script;
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "读取脚本文件失败: " + file.getAbsolutePath(), e);
            return null;
        } catch (JsonSyntaxException e) {
            LOGGER.log(Level.WARNING, "脚本 JSON 格式错误: " + file.getName(), e);
            return null;
        }
    }

    private void deleteScriptFile(String id) {
        File file = scriptFile(id);
        if (file.exists()) {
            boolean deleted = file.delete();
            if (!deleted) {
                LOGGER.warning("无法删除脚本文件: " + file.getAbsolutePath());
            }
        }
    }

    private File scriptFile(String id) {
        return new File(scriptsDir, id + ".json");
    }

    private void ensureDirectory(File dir) {
        if (!dir.exists()) {
            boolean created = dir.mkdirs();
            if (!created) {
                LOGGER.warning("无法创建目录: " + dir.getAbsolutePath());
            } else {
                LOGGER.info("已创建脚本目录: " + dir.getAbsolutePath());
            }
        }
    }
}
