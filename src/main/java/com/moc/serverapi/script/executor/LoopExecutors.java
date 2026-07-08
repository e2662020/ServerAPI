package com.moc.serverapi.script.executor;

import com.moc.serverapi.script.engine.ExecutionContext;
import com.moc.serverapi.script.engine.NodeExecutor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class LoopExecutors {

    private LoopExecutors() {
    }

    public static class ForEachExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object listObj = inputs.get("list");

            if (!(listObj instanceof List)) {
                outputs.put("__loop_continue", false);
                context.setVariable("__foreach_idx", 0);
                return outputs;
            }

            List<?> list = (List<?>) listObj;
            Object idxObj = context.getVariable("__foreach_idx");
            int currentIndex = idxObj instanceof Number ? ((Number) idxObj).intValue() : 0;

            if (list.isEmpty() || currentIndex >= list.size()) {
                outputs.put("__loop_continue", false);
                outputs.put("done", true);
                context.setVariable("__foreach_idx", 0);
                return outputs;
            }

            outputs.put("item", list.get(currentIndex));
            outputs.put("index", currentIndex);
            outputs.put("__loop_continue", true);
            context.setVariable("__foreach_idx", currentIndex + 1);

            if (currentIndex + 1 >= list.size()) {
                outputs.put("done", true);
                context.setVariable("__foreach_idx", 0);
            }
            return outputs;
        }
    }

    public static class RepeatExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            int count = config.get("count") != null
                    ? ((Number) config.get("count")).intValue() : 1;

            Object cntObj = context.getVariable("__repeat_count");
            int currentCount = cntObj instanceof Number ? ((Number) cntObj).intValue() : 0;

            if (currentCount >= count) {
                outputs.put("__loop_continue", false);
                outputs.put("done", true);
                context.setVariable("__repeat_count", 0);
                return outputs;
            }

            outputs.put("item", currentCount);
            outputs.put("__loop_continue", true);
            context.setVariable("__repeat_count", currentCount + 1);

            if (currentCount + 1 >= count) {
                outputs.put("done", true);
                context.setVariable("__repeat_count", 0);
            }
            return outputs;
        }
    }

    public static class WhileLoopExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object conditionObj = inputs.get("condition");
            int maxIterations = config.get("maxIterations") != null
                    ? ((Number) config.get("maxIterations")).intValue() : 100;

            boolean condition = toBoolean(conditionObj);
            Object iterObj = context.getVariable("__while_iteration");
            int iteration = iterObj instanceof Number ? ((Number) iterObj).intValue() : 0;

            if (!condition || iteration >= maxIterations) {
                outputs.put("__loop_continue", false);
                outputs.put("done", true);
                context.setVariable("__while_iteration", 0);
                return outputs;
            }

            context.setVariable("__while_iteration", iteration + 1);
            outputs.put("item", iteration);
            outputs.put("__loop_continue", true);
            return outputs;
        }
    }

    public static class LoopCounterExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();

            Object initObj = context.getVariable("__loopcounter_init");
            boolean initialized = Boolean.TRUE.equals(initObj);

            int currentValue;
            int end;
            int step;

            if (initialized) {
                Object cvObj = context.getVariable("__loopcounter_val");
                currentValue = cvObj instanceof Number ? ((Number) cvObj).intValue() : 0;
                Object endObj = context.getVariable("__loopcounter_end");
                end = endObj instanceof Number ? ((Number) endObj).intValue() : 10;
                Object stepObj = context.getVariable("__loopcounter_step");
                step = stepObj instanceof Number ? ((Number) stepObj).intValue() : 1;
            } else {
                currentValue = config.get("start") != null
                        ? ((Number) config.get("start")).intValue() : 0;
                end = config.get("end") != null
                        ? ((Number) config.get("end")).intValue() : 10;
                step = config.get("step") != null
                        ? ((Number) config.get("step")).intValue() : 1;
                context.setVariable("__loopcounter_init", true);
                context.setVariable("__loopcounter_end", end);
                context.setVariable("__loopcounter_step", step);
            }

            boolean ascending = step > 0;
            boolean done = ascending ? currentValue > end : currentValue < end;

            if (done) {
                outputs.put("__loop_continue", false);
                outputs.put("done", true);
                context.setVariable("__loopcounter_init", false);
                context.setVariable("__loopcounter_val", 0);
                return outputs;
            }

            outputs.put("current", currentValue);
            outputs.put("__loop_continue", true);
            context.setVariable("__loopcounter_val", currentValue + step);
            return outputs;
        }
    }

    private static boolean toBoolean(Object value) {
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value instanceof String) {
            return "true".equalsIgnoreCase((String) value)
                    || "1".equals(value);
        }
        if (value instanceof Number) {
            return ((Number) value).doubleValue() != 0;
        }
        return false;
    }
}
