package com.moc.serverapi.script.model;

import java.util.ArrayList;
import java.util.List;

public class Script {

    private String id;
    private String name;
    private boolean enabled;
    private List<Action> actions;

    public Script() {
        this.enabled = true;
        this.actions = new ArrayList<>();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public List<Action> getActions() {
        return actions;
    }

    public void setActions(List<Action> actions) {
        this.actions = actions;
    }

    public Action getTriggerAction() {
        if (actions == null || actions.isEmpty()) {
            return null;
        }
        return actions.get(0);
    }
}
