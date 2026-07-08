package com.moc.serverapi.script.engine;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

public class NodeRegistry {

    private static final Logger LOGGER = Logger.getLogger(NodeRegistry.class.getName());

    private final Map<String, NodeExecutor> executors;

    public NodeRegistry() {
        this.executors = new HashMap<>();
    }

    public void register(String nodeType, NodeExecutor executor) {
        if (nodeType == null || executor == null) {
            LOGGER.warning("拒绝注册空的操作类型或执行器");
            return;
        }
        executors.put(nodeType, executor);
        LOGGER.fine("已注册操作执行器: " + nodeType);
    }

    public NodeExecutor getExecutor(String nodeType) {
        return executors.get(nodeType);
    }

    public boolean hasExecutor(String nodeType) {
        return executors.containsKey(nodeType);
    }
}
