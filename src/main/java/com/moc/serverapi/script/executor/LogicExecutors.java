package com.moc.serverapi.script.executor;

import com.moc.serverapi.script.engine.ExecutionContext;
import com.moc.serverapi.script.engine.NodeExecutor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class LogicExecutors {

    private LogicExecutors() {
    }

    public static class IfElseExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object input = inputs.get("input");
            String field = config.get("field") != null
                    ? config.get("field").toString() : null;
            String operator = config.get("operator") != null
                    ? config.get("operator").toString() : "==";
            Object compareValue = config.get("value");

            boolean result = evaluateCondition(input, field, operator, compareValue);
            outputs.put("__branch", result ? "true" : "false");
            return outputs;
        }
    }

    public static class ComparisonExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            double a = toDouble(inputs.get("a"));
            double b = toDouble(inputs.get("b"));
            String op = config.get("op") != null
                    ? config.get("op").toString() : "==";
            boolean result;
            switch (op) {
                case "==": result = a == b; break;
                case "!=": result = a != b; break;
                case ">":  result = a > b; break;
                case "<":  result = a < b; break;
                case ">=": result = a >= b; break;
                case "<=": result = a <= b; break;
                default:   result = false;
            }
            outputs.put("result", result);
            return outputs;
        }
    }

    public static class LogicalGateExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            boolean a = toBoolean(inputs.get("a"));
            boolean b = toBoolean(inputs.get("b"));
            String gate = config.get("gate") != null
                    ? config.get("gate").toString().toLowerCase() : "and";
            boolean result;
            switch (gate) {
                case "and": result = a && b; break;
                case "or":  result = a || b; break;
                case "not": result = !a; break;
                case "xor": result = a ^ b; break;
                case "nand": result = !(a && b); break;
                case "nor":  result = !(a || b); break;
                default:    result = false;
            }
            outputs.put("result", result);
            return outputs;
        }
    }

    public static class SwitchExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object input = inputs.get("input");
            String field = config.get("field") != null
                    ? config.get("field").toString() : null;
            Object casesObj = config.get("cases");

            if (input == null) {
                outputs.put("__branch", "default");
                return outputs;
            }

            Object fieldValue = extractField(input, field);
            List<String> caseValues = parseCases(casesObj);

            for (int i = 0; i < caseValues.size(); i++) {
                if (caseValues.get(i).equals(fieldValue != null
                        ? fieldValue.toString() : "")) {
                    outputs.put("__branch", "case_" + i);
                    return outputs;
                }
            }
            outputs.put("__branch", "default");
            return outputs;
        }
    }

    private static boolean evaluateCondition(Object input, String field,
                                              String operator, Object compareValue) {
        Object fieldValue = extractField(input, field);
        if (fieldValue == null && compareValue == null) {
            return "==".equals(operator);
        }
        if (fieldValue == null) {
            return "!=".equals(operator);
        }
        double v1 = toDouble(fieldValue);
        double v2 = toDouble(compareValue);
        String s1 = fieldValue.toString();
        String s2 = compareValue != null ? compareValue.toString() : "";
        switch (operator) {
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

    private static Object extractField(Object input, String field) {
        if (field == null || field.isEmpty()) {
            return input;
        }
        if (input instanceof Map) {
            return ((Map<?, ?>) input).get(field);
        }
        return input;
    }

    private static List<String> parseCases(Object casesObj) {
        List<String> result = new ArrayList<>();
        if (casesObj instanceof List) {
            for (Object item : (List<?>) casesObj) {
                result.add(item != null ? item.toString() : "");
            }
        } else if (casesObj instanceof String) {
            String s = (String) casesObj;
            for (String part : s.split(",")) {
                result.add(part.trim());
            }
        }
        return result;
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
