package com.moc.serverapi.rule.model;

/**
 * 消息规则模型，用于匹配聊天消息内容。
 * trigger 固定为 "event"（消息类型仅支持事件触发）。
 */
public class MessageRule {

    private String id;
    private boolean enabled;
    private String pattern;
    private String trigger;

    public MessageRule() {
        this.enabled = true;
        this.trigger = "event";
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

    public String getPattern() {
        return pattern;
    }

    public void setPattern(String pattern) {
        this.pattern = pattern;
    }

    public String getTrigger() {
        return trigger;
    }

    public void setTrigger(String trigger) {
        this.trigger = trigger;
    }
}
