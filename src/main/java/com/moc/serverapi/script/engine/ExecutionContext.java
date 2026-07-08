package com.moc.serverapi.script.engine;

import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;

public class ExecutionContext {

    private final String scriptId;
    private final Map<String, Object> variables;
    private final Player player;
    private final long startTime;
    private final int loopDepth;
    private final int maxLoopDepth;

    public ExecutionContext(String scriptId, Player player, int loopDepth) {
        this.scriptId = scriptId;
        this.variables = new HashMap<>();
        this.player = player;
        this.startTime = System.currentTimeMillis();
        this.loopDepth = loopDepth;
        this.maxLoopDepth = 10;
    }

    public ExecutionContext(String scriptId, Player player) {
        this(scriptId, player, 0);
    }

    public String getScriptId() {
        return scriptId;
    }

    public Map<String, Object> getVariables() {
        return variables;
    }

    public Object getVariable(String name) {
        return variables.get(name);
    }

    public void setVariable(String name, Object value) {
        variables.put(name, value);
    }

    public boolean hasVariable(String name) {
        return variables.containsKey(name);
    }

    public Player getPlayer() {
        return player;
    }

    public long getStartTime() {
        return startTime;
    }

    public long getElapsedMs() {
        return System.currentTimeMillis() - startTime;
    }

    public boolean isTimedOut() {
        return getElapsedMs() > 5000;
    }

    public int getLoopDepth() {
        return loopDepth;
    }

    public int getMaxLoopDepth() {
        return maxLoopDepth;
    }

    public ExecutionContext withLoopDepth(int depth) {
        return new ExecutionContext(scriptId, player, depth);
    }
}
