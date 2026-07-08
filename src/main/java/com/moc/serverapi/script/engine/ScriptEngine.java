package com.moc.serverapi.script.engine;

import com.moc.serverapi.script.model.Action;
import com.moc.serverapi.script.model.Script;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ScriptEngine {

    private static final Logger LOGGER = Logger.getLogger(ScriptEngine.class.getName());
    private static final int MAX_ACTIONS = 100;
    private static final long MAX_EXECUTION_MS = 5000;

    private final NodeRegistry registry;

    public ScriptEngine(NodeRegistry registry) {
        this.registry = registry;
    }

    public void execute(Script script, ExecutionContext context) {
        if (script == null || !script.isEnabled()) {
            return;
        }
        if (context == null) {
            LOGGER.warning("脚本 [" + script.getId() + "] 执行上下文为空");
            return;
        }
        if (script.getActions() == null || script.getActions().isEmpty()) {
            return;
        }
        if (script.getActions().size() > MAX_ACTIONS) {
            LOGGER.warning("脚本 [" + script.getId() + "] 操作数超过上限 " + MAX_ACTIONS);
            return;
        }
        try {
            executeSequentially(script, context);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "脚本 [" + script.getId() + "] 执行异常", e);
        }
    }

    private void executeSequentially(Script script, ExecutionContext context) {
        for (int i = 0; i < script.getActions().size(); i++) {
            if (context.isTimedOut()) {
                LOGGER.warning("脚本 [" + script.getId() + "] 执行超时");
                break;
            }
            Action action = script.getActions().get(i);
            if (action == null) {
                continue;
            }
            executeSingleAction(action, context);
        }
    }

    void executeSingleAction(Action action, ExecutionContext context) {
        NodeExecutor executor = registry.getExecutor(action.getType());
        if (executor == null) {
            LOGGER.fine("未注册的操作类型: " + action.getType());
            return;
        }
        Map<String, Object> inputs = resolveInputs(action, context);
        Map<String, Object> outputs;
        try {
            outputs = executor.execute(inputs, action.getConfig(), context);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING,
                    "操作 [" + action.getId() + "] (" + action.getType() + ") 执行失败", e);
            outputs = new HashMap<>();
        }
        if (outputs != null) {
            writeOutputs(action, outputs, context);
        }
    }

    Map<String, Object> resolveInputs(Action action, ExecutionContext context) {
        Map<String, Object> inputs = new HashMap<>();
        if (action.getInputBindings() == null) {
            return inputs;
        }
        for (Map.Entry<String, String> binding : action.getInputBindings().entrySet()) {
            String portId = binding.getKey();
            String varName = binding.getValue();
            if (varName != null && context.hasVariable(varName)) {
                inputs.put(portId, context.getVariable(varName));
            }
        }
        return inputs;
    }

    void writeOutputs(Action action, Map<String, Object> outputs, ExecutionContext context) {
        if (action.getOutputBindings() == null) {
            return;
        }
        for (Map.Entry<String, String> binding : action.getOutputBindings().entrySet()) {
            String portId = binding.getKey();
            String varName = binding.getValue();
            if (varName != null && outputs.containsKey(portId)) {
                context.setVariable(varName, outputs.get(portId));
            }
        }
    }
}
