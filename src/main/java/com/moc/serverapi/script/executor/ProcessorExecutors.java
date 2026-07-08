package com.moc.serverapi.script.executor;

import com.moc.serverapi.script.engine.ExecutionContext;
import com.moc.serverapi.script.engine.NodeExecutor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ProcessorExecutors {

    private static final Logger LOGGER = Logger.getLogger(ProcessorExecutors.class.getName());

    private ProcessorExecutors() {
    }

    public static class GetPlayerDataExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Player player = resolvePlayer(inputs, context);
            if (player == null) {
                return outputs;
            }
            Object fieldsObj = config.get("fields");
            List<String> fields = new ArrayList<>();
            if (fieldsObj instanceof List) {
                for (Object f : (List<?>) fieldsObj) {
                    fields.add(f.toString().toLowerCase());
                }
            }

            if (fields.isEmpty() || fields.contains("health")) {
                outputs.put("health", player.getHealth());
            }
            if (fields.isEmpty() || fields.contains("level")) {
                outputs.put("level", player.getLevel());
            }
            if (fields.isEmpty() || fields.contains("food")) {
                outputs.put("food", player.getFoodLevel());
            }
            if (fields.isEmpty() || fields.contains("xp")) {
                outputs.put("xp", player.getExp());
            }
            if (fields.isEmpty() || fields.contains("location")) {
                Location loc = player.getLocation();
                Map<String, Object> location = new HashMap<>();
                location.put("world", loc.getWorld() != null ? loc.getWorld().getName() : "");
                location.put("x", loc.getBlockX());
                location.put("y", loc.getBlockY());
                location.put("z", loc.getBlockZ());
                outputs.put("location", location);
            }
            return outputs;
        }
    }

    public static class GetScoreboardExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            String objectiveName = config.get("objective") != null
                    ? config.get("objective").toString() : null;
            if (objectiveName == null || objectiveName.isEmpty()) {
                return outputs;
            }
            Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
            Objective objective = scoreboard.getObjective(objectiveName);
            if (objective == null) {
                return outputs;
            }
            Player player = resolvePlayer(inputs, context);
            Map<String, Integer> scores = new HashMap<>();
            if (player != null) {
                Score score = objective.getScore(player.getName());
                scores.put(player.getName(), score.getScore());
            } else {
                for (String entry : scoreboard.getEntries()) {
                    Score score = objective.getScore(entry);
                    scores.put(entry, score.getScore());
                }
            }
            outputs.put("scores", scores);
            return outputs;
        }
    }

    public static class ArithmeticExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            double a = toDouble(inputs.get("a"));
            double b = toDouble(inputs.get("b"));
            String op = config.get("op") != null
                    ? config.get("op").toString() : "+";
            double result;
            switch (op) {
                case "+":  result = a + b; break;
                case "-":  result = a - b; break;
                case "*":  result = a * b; break;
                case "/":  result = b != 0 ? a / b : 0; break;
                case "%":  result = b != 0 ? a % b : 0; break;
                case "^":  result = Math.pow(a, b); break;
                default:   result = 0;
            }
            outputs.put("result", result);
            return outputs;
        }
    }

    public static class SetVariableExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            String varName = config.get("name") != null
                    ? config.get("name").toString() : null;
            Object input = inputs.get("input");
            if (varName != null && !varName.isEmpty()) {
                context.setVariable(varName, input);
                outputs.put("output", input);
            } else if (input != null) {
                outputs.put("output", input);
            }
            return outputs;
        }
    }

    public static class GetVariableExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            String varName = config.get("name") != null
                    ? config.get("name").toString() : null;
            if (varName != null && context.hasVariable(varName)) {
                outputs.put("value", context.getVariable(varName));
            }
            return outputs;
        }
    }

    public static class TypeConvertExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object input = inputs.get("input");
            String targetType = config.get("targetType") != null
                    ? config.get("targetType").toString().toLowerCase() : "string";
            if (input == null) {
                return outputs;
            }
            try {
                switch (targetType) {
                    case "int":
                    case "integer":
                        outputs.put("output", toDouble(input));
                        break;
                    case "double":
                    case "number":
                        outputs.put("output", toDouble(input));
                        break;
                    case "string":
                        outputs.put("output", input.toString());
                        break;
                    case "boolean":
                    case "bool":
                        if (input instanceof Boolean) {
                            outputs.put("output", input);
                        } else {
                            String s = input.toString().toLowerCase();
                            outputs.put("output", s.equals("true") || s.equals("1"));
                        }
                        break;
                    default:
                        outputs.put("output", input);
                }
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "类型转换失败: " + e.getMessage());
                outputs.put("output", input);
            }
            return outputs;
        }
    }

    public static class StringConcatExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            String a = inputs.get("a") != null ? inputs.get("a").toString() : "";
            String b = inputs.get("b") != null ? inputs.get("b").toString() : "";
            String separator = config.get("separator") != null
                    ? config.get("separator").toString() : "";
            outputs.put("result", a + separator + b);
            return outputs;
        }
    }

    public static class StringReplaceExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            String input = inputs.get("input") != null
                    ? inputs.get("input").toString() : "";
            String search = config.get("search") != null
                    ? config.get("search").toString() : "";
            String replacement = config.get("replacement") != null
                    ? config.get("replacement").toString() : "";
            outputs.put("output", input.replace(search, replacement));
            return outputs;
        }
    }

    public static class StringFormatExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object inputObj = inputs.get("input");
            String template = config.get("template") != null
                    ? config.get("template").toString() : "{0}";
            if (inputObj == null) {
                outputs.put("output", template);
                return outputs;
            }

            String result = template;
            if (inputObj instanceof List) {
                List<?> list = (List<?>) inputObj;
                for (int i = 0; i < list.size(); i++) {
                    Object item = list.get(i);
                    result = result.replace("{" + i + "}",
                            item != null ? item.toString() : "");
                }
            } else {
                result = result.replace("{0}", inputObj.toString());
            }
            outputs.put("output", result);
            return outputs;
        }
    }

    public static class FilterExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object input = inputs.get("input");
            String field = config.get("field") != null
                    ? config.get("field").toString() : null;
            String condition = config.get("condition") != null
                    ? config.get("condition").toString() : "==";
            Object compareValue = config.get("value");

            if (input == null || field == null) {
                outputs.put("output", input);
                outputs.put("rejected", null);
                return outputs;
            }

            boolean passed = evaluateCondition(input, field, condition, compareValue);
            if (passed) {
                outputs.put("output", input);
            } else {
                outputs.put("output", null);
                outputs.put("rejected", input);
            }
            return outputs;
        }

        private boolean evaluateCondition(Object input, String field,
                                           String condition, Object compareValue) {
            Object fieldValue = extractField(input, field);
            if (fieldValue == null && compareValue == null) {
                return "==".equals(condition);
            }
            if (fieldValue == null) {
                return "!=".equals(condition);
            }
            double v1 = toDouble(fieldValue);
            double v2 = toDouble(compareValue);
            String s1 = fieldValue.toString();
            String s2 = compareValue != null ? compareValue.toString() : "";
            switch (condition) {
                case "==": return s1.equals(s2);
                case "!=": return !s1.equals(s2);
                case ">":  return v1 > v2;
                case "<":  return v1 < v2;
                case ">=": return v1 >= v2;
                case "<=": return v1 <= v2;
                case "contains": return s1.contains(s2);
                default: return false;
            }
        }

        private Object extractField(Object input, String field) {
            if (input instanceof Map) {
                return ((Map<?, ?>) input).get(field);
            }
            return input;
        }
    }

    public static class MathFunctionExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            double input = toDouble(inputs.get("input"));
            String function = config.get("function") != null
                    ? config.get("function").toString().toLowerCase() : "abs";
            double result;
            switch (function) {
                case "sin":   result = Math.sin(Math.toRadians(input)); break;
                case "cos":   result = Math.cos(Math.toRadians(input)); break;
                case "tan":   result = Math.tan(Math.toRadians(input)); break;
                case "sqrt":  result = Math.sqrt(Math.max(0, input)); break;
                case "abs":   result = Math.abs(input); break;
                case "floor": result = Math.floor(input); break;
                case "ceil":  result = Math.ceil(input); break;
                case "round": result = Math.round(input); break;
                case "log":   result = Math.log(Math.max(Double.MIN_VALUE, input)); break;
                case "exp":   result = Math.exp(input); break;
                default:      result = input;
            }
            outputs.put("output", result);
            return outputs;
        }
    }

    public static class AggregateExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object inputObj = inputs.get("input");
            String operation = config.get("operation") != null
                    ? config.get("operation").toString().toLowerCase() : "sum";

            if (!(inputObj instanceof List)) {
                outputs.put("result", 0);
                return outputs;
            }
            List<?> list = (List<?>) inputObj;
            if (list.isEmpty()) {
                outputs.put("result", operation.equals("count") ? 0 : 0.0);
                return outputs;
            }

            List<Double> numbers = new ArrayList<>();
            for (Object item : list) {
                numbers.add(toDouble(item));
            }

            double result;
            switch (operation) {
                case "sum":  result = numbers.stream().mapToDouble(Double::doubleValue).sum(); break;
                case "avg":  result = numbers.stream().mapToDouble(Double::doubleValue).average().orElse(0); break;
                case "min":  result = numbers.stream().mapToDouble(Double::doubleValue).min().orElse(0); break;
                case "max":  result = numbers.stream().mapToDouble(Double::doubleValue).max().orElse(0); break;
                case "count": result = numbers.size(); break;
                default:     result = 0;
            }
            outputs.put("result", result);
            return outputs;
        }
    }

    private static Player resolvePlayer(Map<String, Object> inputs, ExecutionContext context) {
        Object playerName = inputs.get("player");
        if (playerName != null) {
            return Bukkit.getPlayerExact(playerName.toString());
        }
        return context.getPlayer();
    }

    private static double toDouble(Object value) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        if (value instanceof String) {
            try {
                return Double.parseDouble((String) value);
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return 0;
    }
}
