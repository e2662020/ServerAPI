package com.moc.serverapi.rule.model;

/**
 * 比分板规则模型，用于匹配指定 objective 的比分板数据。
 * trigger 支持 "event"（比分变化事件）或 "poll"（定时轮询）。
 */
public class ScoreboardRule {

    private String id;
    private boolean enabled;
    private String objective;
    private String trigger;
    private long interval;

    public ScoreboardRule() {
        this.enabled = true;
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

    public String getObjective() {
        return objective;
    }

    public void setObjective(String objective) {
        this.objective = objective;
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
