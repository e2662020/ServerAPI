package com.moc.serverapi.script.model;

import java.util.HashMap;
import java.util.Map;

public class Action {

    private String id;
    private String type;
    private Map<String, Object> config;
    private Map<String, String> outputBindings;
    private Map<String, String> inputBindings;

    public Action() {
        this.config = new HashMap<>();
        this.outputBindings = new HashMap<>();
        this.inputBindings = new HashMap<>();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Map<String, Object> getConfig() {
        return config;
    }

    public void setConfig(Map<String, Object> config) {
        this.config = config;
    }

    public Map<String, String> getOutputBindings() {
        return outputBindings;
    }

    public void setOutputBindings(Map<String, String> outputBindings) {
        this.outputBindings = outputBindings;
    }

    public Map<String, String> getInputBindings() {
        return inputBindings;
    }

    public void setInputBindings(Map<String, String> inputBindings) {
        this.inputBindings = inputBindings;
    }

    public String getConfigString(String key) {
        Object value = config.get(key);
        return value != null ? value.toString() : null;
    }

    public String getConfigString(String key, String defaultValue) {
        Object value = config.get(key);
        return value != null ? value.toString() : defaultValue;
    }

    public double getConfigNumber(String key, double defaultValue) {
        Object value = config.get(key);
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        if (value instanceof String) {
            try {
                return Double.parseDouble((String) value);
            } catch (NumberFormatException e) {
                return defaultValue;
            }
        }
        return defaultValue;
    }
}
