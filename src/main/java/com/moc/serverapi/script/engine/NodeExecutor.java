package com.moc.serverapi.script.engine;

import java.util.Map;

public interface NodeExecutor {

    Map<String, Object> execute(
            Map<String, Object> inputs,
            Map<String, Object> config,
            ExecutionContext context
    );
}
