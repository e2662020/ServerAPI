package com.moc.serverapi.script.model;

import java.util.ArrayList;
import java.util.List;

public class ScriptFile {

    private int version;
    private List<Script> scripts;

    public ScriptFile() {
        this.version = 3;
        this.scripts = new ArrayList<>();
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public List<Script> getScripts() {
        return scripts;
    }

    public void setScripts(List<Script> scripts) {
        this.scripts = scripts;
    }
}
