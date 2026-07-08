package com.moc.serverapi.script.executor;

import com.moc.serverapi.script.engine.ExecutionContext;
import com.moc.serverapi.script.engine.NodeExecutor;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;

public class TriggerExecutors {

    private TriggerExecutors() {
    }

    public static class ChatTriggerExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Player player = context.getPlayer();
            if (player != null) {
                outputs.put("player", player.getName());
                World world = player.getWorld();
                if (world != null) {
                    outputs.put("world", world.getName());
                }
            }
            Object message = context.getVariable("__trigger_message");
            if (message != null) {
                outputs.put("message", message.toString());
            }
            return outputs;
        }
    }

    public static class PlayerJoinTriggerExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Player player = context.getPlayer();
            if (player != null) {
                outputs.put("player", player.getName());
                World world = player.getWorld();
                if (world != null) {
                    outputs.put("world", world.getName());
                }
            }
            return outputs;
        }
    }

    public static class PlayerQuitTriggerExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Player player = context.getPlayer();
            if (player != null) {
                outputs.put("player", player.getName());
                World world = player.getWorld();
                if (world != null) {
                    outputs.put("world", world.getName());
                }
            }
            return outputs;
        }
    }

    public static class PlayerDamageTriggerExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Player player = context.getPlayer();
            if (player != null) {
                outputs.put("player", player.getName());
                World world = player.getWorld();
                if (world != null) {
                    outputs.put("world", world.getName());
                }
            }
            Object damage = context.getVariable("__trigger_damage");
            if (damage != null) {
                outputs.put("damage", damage);
            }
            return outputs;
        }
    }

    public static class HealthChangeTriggerExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Player player = context.getPlayer();
            if (player != null) {
                outputs.put("player", player.getName());
                World world = player.getWorld();
                if (world != null) {
                    outputs.put("world", world.getName());
                }
                outputs.put("health", player.getHealth());
            }
            Object oldHealth = context.getVariable("__trigger_old_health");
            if (oldHealth != null) {
                outputs.put("oldHealth", oldHealth);
            }
            return outputs;
        }
    }

    public static class ScoreboardTriggerExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object objective = context.getVariable("__trigger_objective");
            if (objective != null) {
                outputs.put("objective", objective.toString());
            }
            Object scores = context.getVariable("__trigger_scores");
            if (scores != null) {
                outputs.put("scores", scores);
            }
            Player player = context.getPlayer();
            if (player != null) {
                outputs.put("player", player.getName());
            }
            return outputs;
        }
    }

    public static class TimerTriggerExecutor implements NodeExecutor {
        @Override
        public Map<String, Object> execute(Map<String, Object> inputs,
                                            Map<String, Object> config,
                                            ExecutionContext context) {
            Map<String, Object> outputs = new HashMap<>();
            Object tick = context.getVariable("__trigger_tick");
            outputs.put("tick", tick != null ? tick : System.currentTimeMillis());
            return outputs;
        }
    }
}
