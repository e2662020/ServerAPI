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
    private static final int MAX_LOOP_ITERATIONS = 1000;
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
            LOGGER.warning("脚本 [" + script.getId() + "] 执行上下文为空，跳过执行");
            return;
        }
        if (script.getActions() == null || script.getActions().isEmpty()) {
            LOGGER.fine("脚本 [" + script.getId() + "] 无操作，跳过执行");
            return;
        }
        int actionCount = script.getActions().size();
        if (actionCount > MAX_ACTIONS) {
            LOGGER.warning("脚本 [" + script.getId() + "] 操作数 (" + actionCount
                    + ") 超过上限 (" + MAX_ACTIONS + ")，跳过执行");
            return;
        }
        long startTime = System.currentTimeMillis();
        try {
            executeActions(script, context);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "脚本 [" + script.getId() + "] 执行异常", e);
        }
        long elapsed = System.currentTimeMillis() - startTime;
        if (elapsed > MAX_EXECUTION_MS) {
            LOGGER.warning("脚本 [" + script.getId() + "] 执行超时: " + elapsed + "ms");
        }
    }

    private void executeActions(Script script, ExecutionContext context) {
        int index = 0;
        int iterationCount = 0;

        while (index < script.getActions().size()) {
            if (iterationCount++ > MAX_LOOP_ITERATIONS) {
                LOGGER.warning("脚本 [" + script.getId() + "] 达到最大迭代次数限制");
                break;
            }
            if (System.currentTimeMillis() - context.getStartTime() > MAX_EXECUTION_MS) {
                LOGGER.warning("脚本 [" + script.getId() + "] 执行超时，中止");
                break;
            }

            Action action = script.getActions().get(index);
            if (action == null) {
                index++;
                continue;
            }

            if (isLoopType(action.getType())) {
                index = handleLoopAction(script, action, index, context);
            } else if (isBranchType(action.getType())) {
                index = handleBranchAction(action, index, context);
            } else {
                executeSingleAction(action, context);
                index++;
            }
        }
    }

    private int handleLoopAction(Script script, Action loopAction, int currentIndex,
                                  ExecutionContext context) {
        NodeExecutor executor = registry.getExecutor(loopAction.getType());
        if (executor == null) {
            LOGGER.warning("未找到循环执行器: " + loopAction.getType());
            return currentIndex + 1;
        }

        Map<String, Object> inputs = resolveInputs(loopAction, context);
        Map<String, Object> outputs = executor.execute(inputs, loopAction.getConfig(), context);
        writeOutputs(loopAction, outputs, context);

        int blockSize = getBlockSize(loopAction, 0);
        if (blockSize <= 0) {
            return currentIndex + 1;
        }

        int iterationCount = 0;
        while (iterationCount < MAX_LOOP_ITERATIONS) {
            boolean shouldContinue = !Boolean.FALSE.equals(outputs.get("__loop_continue"));

            if (!shouldContinue) {
                break;
            }

            for (int i = 1; i <= blockSize && (currentIndex + i) < script.getActions().size(); i++) {
                Action bodyAction = script.getActions().get(currentIndex + i);
                if (bodyAction != null) {
                    executeSingleAction(bodyAction, context);
                }
            }

            outputs = executor.execute(inputs, loopAction.getConfig(), context);
            writeOutputs(loopAction, outputs, context);

            iterationCount++;
            if (iterationCount % 100 == 0) {
                LOGGER.fine("脚本 [" + script.getId() + "] 循环迭代: " + iterationCount);
            }
        }

        Object doneData = context.getVariable(getOutputVarName(loopAction, "done"));
        if (doneData != null) {
            int doneIndex = getBlockSkip(loopAction, blockSize + 1);
            return currentIndex + blockSize + doneIndex + 1;
        }
        return currentIndex + blockSize + 1;
    }

    private int handleBranchAction(Action action, int currentIndex, ExecutionContext context) {
        NodeExecutor executor = registry.getExecutor(action.getType());
        if (executor == null) {
            LOGGER.warning("未找到分支执行器: " + action.getType());
            return currentIndex + 1;
        }

        Map<String, Object> inputs = resolveInputs(action, context);
        Map<String, Object> outputs = executor.execute(inputs, action.getConfig(), context);
        writeOutputs(action, outputs, context);

        String branchResult = outputs.get("__branch") != null
                ? outputs.get("__branch").toString() : "default";

        int falseSkip = getBlockSkip(action, 0);
        int defaultSkip = getBlockSkip(action, falseSkip);

        if ("true".equals(branchResult)) {
            return currentIndex + 1;
        } else if ("false".equals(branchResult)) {
            return currentIndex + 1 + falseSkip;
        }

        return currentIndex + 1 + defaultSkip;
    }

    void executeSingleAction(Action action, ExecutionContext context) {
        NodeExecutor executor = registry.getExecutor(action.getType());
        if (executor == null) {
            LOGGER.fine("未注册的操作类型: " + action.getType() + " (操作: " + action.getId() + ")");
            return;
        }
        Map<String, Object> inputs = resolveInputs(action, context);
        Map<String, Object> outputs;
        try {
            outputs = executor.execute(inputs, action.getConfig(), context);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "操作 [" + action.getId() + "] 执行失败: " + e.getMessage(), e);
            outputs = new HashMap<>();
        }
        writeOutputs(action, outputs, context);
    }

    Map<String, Object> resolveInputs(Action action, ExecutionContext context) {
        Map<String, Object> inputs = new HashMap<>();
        if (action.getInputBindings() == null) {
            return inputs;
        }
        for (Map.Entry<String, String> binding : action.getInputBindings().entrySet()) {
            String portId = binding.getKey();
            String varName = binding.getValue();
            if (context.hasVariable(varName)) {
                inputs.put(portId, context.getVariable(varName));
            }
        }
        return inputs;
    }

    void writeOutputs(Action action, Map<String, Object> outputs, ExecutionContext context) {
        if (action.getOutputBindings() == null || outputs == null) {
            return;
        }
        for (Map.Entry<String, String> binding : action.getOutputBindings().entrySet()) {
            String portId = binding.getKey();
            String varName = binding.getValue();
            if (outputs.containsKey(portId)) {
                context.setVariable(varName, outputs.get(portId));
            }
        }
    }

    private String getOutputVarName(Action action, String portId) {
        if (action.getOutputBindings() != null && action.getOutputBindings().containsKey(portId)) {
            return action.getOutputBindings().get(portId);
        }
        return portId;
    }

    private boolean isLoopType(String type) {
        return "for_each".equals(type) || "repeat".equals(type)
                || "while_loop".equals(type) || "loop_counter".equals(type);
    }

    private boolean isBranchType(String type) {
        return "if_else".equals(type) || "switch".equals(type);
    }

    private int getBlockSize(Action action, int defaultValue) {
        Object size = action.getConfig().get("blockSize");
        if (size instanceof Number) {
            return ((Number) size).intValue();
        }
        return defaultValue;
    }

    private int getBlockSkip(Action action, int defaultValue) {
        Object skip = action.getConfig().get("blockSkip");
        if (skip instanceof Number) {
            return ((Number) skip).intValue();
        }
        return defaultValue;
    }
}
