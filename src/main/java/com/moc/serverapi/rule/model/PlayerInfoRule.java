package com.moc.serverapi.rule.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 玩家信息规则模型，用于匹配玩家属性字段变更。
 * fields 支持: health, level, food, xp, location
 * trigger 支持 "event"（事件触发）或 "poll"（定时轮询）。
 */
public class PlayerInfoRule {

    private String id;
    private boolean enabled;
    private List<String> fields;
    private String trigger;
    private long interval;

    public PlayerInfoRule() {
        this.enabled = true;
        this.fields = new ArrayList<>();
        this.trigger = "event";
        this.interval = 0;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public List<String> getFields() {
        return fields;
    }

    public void setFields(List<String> fields) {
        this.fields = fields;
    }

    public String getTrigger() {
        return trigger;
    }

    public void setTrigger(String trigger) {
        this.trigger = trigger;
    }

    public long getInterval() {
        return interval;
    }

    public void setInterval(long interval) {
        this.interval = interval;
    }
}
