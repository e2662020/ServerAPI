package com.moc.serverapi.rule.model;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

/**
 * 规则集顶层模型，对应 rules.json 完整结构。
 */
public class RuleSet {

    private int version;

    @SerializedName("global_enabled")
    private boolean globalEnabled;

    private Rules rules;

    public RuleSet() {
        this.version = 1;
        this.globalEnabled = true;
        this.rules = new Rules();
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public boolean isGlobalEnabled() {
        return globalEnabled;
    }

    public void setGlobalEnabled(boolean globalEnabled) {
        this.globalEnabled = globalEnabled;
    }

    public Rules getRules() {
        return rules;
    }

    public void setRules(Rules rules) {
        this.rules = rules;
    }

    /**
     * 内部分组规则容器。
     */
    public static class Rules {

        private List<MessageRule> messages;

        private List<ScoreboardRule> scoreboard;

        @SerializedName("player_info")
        private List<PlayerInfoRule> playerInfo;

        public Rules() {
            this.messages = new ArrayList<>();
            this.scoreboard = new ArrayList<>();
            this.playerInfo = new ArrayList<>();
        }

        public List<MessageRule> getMessages() {
            return messages;
        }

        public void setMessages(List<MessageRule> messages) {
            this.messages = messages;
        }

        public List<ScoreboardRule> getScoreboard() {
            return scoreboard;
        }

        public void setScoreboard(List<ScoreboardRule> scoreboard) {
            this.scoreboard = scoreboard;
        }

        public List<PlayerInfoRule> getPlayerInfo() {
            return playerInfo;
        }

        public void setPlayerInfo(List<PlayerInfoRule> playerInfo) {
            this.playerInfo = playerInfo;
        }
    }
}
