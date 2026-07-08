package com.moc.serverapi.config;

import com.moc.serverapi.ServerApiPlugin;
import org.bukkit.configuration.file.FileConfiguration;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.logging.Level;

public class PluginConfig {

    private static final int DEFAULT_WS_PORT = 9001;
    private static final int DEFAULT_HTTP_PORT = 9002;
    private static final int DEFAULT_MAX_CONNECTIONS = 50;
    private static final String DEFAULT_BIND_ADDRESS = "0.0.0.0";
    private static final String DEFAULT_EDITOR_TITLE = "ServerAPI Editor";
    private static final String PASSWORD_HASH_PREFIX = "sha256:";

    private final ServerApiPlugin plugin;
    private int wsPort;
    private int httpPort;
    private int maxConnections;
    private String bindAddress;
    private String passwordHash;
    private String editorTitle;

    public PluginConfig(ServerApiPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        FileConfiguration config = plugin.getConfig();
        setDefaults(config);
        wsPort = config.getInt("websocket.port", DEFAULT_WS_PORT);
        httpPort = config.getInt("http.port", DEFAULT_HTTP_PORT);
        maxConnections = config.getInt("websocket.max-connections", DEFAULT_MAX_CONNECTIONS);
        bindAddress = config.getString("http.bind-address", DEFAULT_BIND_ADDRESS);
        editorTitle = config.getString("editor.title", DEFAULT_EDITOR_TITLE);
        loadOrGeneratePassword(config);
    }

    public void save() {
        FileConfiguration config = plugin.getConfig();
        config.set("websocket.port", wsPort);
        config.set("http.port", httpPort);
        config.set("websocket.max-connections", maxConnections);
        config.set("http.bind-address", bindAddress);
        config.set("auth.password-hash", passwordHash);
        config.set("editor.title", editorTitle);
        plugin.saveConfig();
    }

    public String generateNewPassword() {
        String rawPassword = generateRandomString(16);
        passwordHash = hashPassword(rawPassword);
        save();
        return rawPassword;
    }

    private void setDefaults(FileConfiguration config) {
        config.addDefault("websocket.port", DEFAULT_WS_PORT);
        config.addDefault("http.port", DEFAULT_HTTP_PORT);
        config.addDefault("websocket.max-connections", DEFAULT_MAX_CONNECTIONS);
        config.addDefault("http.bind-address", DEFAULT_BIND_ADDRESS);
        config.addDefault("editor.title", DEFAULT_EDITOR_TITLE);
        config.options().copyDefaults(true);
    }

    private void loadOrGeneratePassword(FileConfiguration config) {
        passwordHash = config.getString("auth.password-hash", "");
        if (passwordHash == null || passwordHash.isEmpty()) {
            String rawPassword = generateRandomString(16);
            passwordHash = hashPassword(rawPassword);
            config.set("auth.password-hash", passwordHash);
            plugin.saveConfig();
            plugin.getLogger().info("已生成随机密码: " + rawPassword);
            plugin.getLogger().info("请使用此密码登录 Web 编辑器，或使用 /serverapi password 重新生成");
        }
    }

    private String hashPassword(String rawPassword) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return PASSWORD_HASH_PREFIX + HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            plugin.getLogger().log(Level.SEVERE, "SHA-256 不可用", e);
            return rawPassword;
        }
    }

    public boolean verifyPassword(String rawPassword) {
        if (passwordHash == null || !passwordHash.startsWith(PASSWORD_HASH_PREFIX)) {
            return false;
        }
        String expectedHash = passwordHash.substring(PASSWORD_HASH_PREFIX.length());
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            String actualHash = HexFormat.of().formatHex(hash);
            return MessageDigest.isEqual(expectedHash.getBytes(), actualHash.getBytes());
        } catch (NoSuchAlgorithmException e) {
            plugin.getLogger().log(Level.SEVERE, "SHA-256 不可用", e);
            return false;
        }
    }

    private String generateRandomString(int length) {
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(length);
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
        for (int i = 0; i < length; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }

    // --- Getters ---

    public int getWsPort() {
        return wsPort;
    }

    public int getHttpPort() {
        return httpPort;
    }

    public int getMaxConnections() {
        return maxConnections;
    }

    public String getBindAddress() {
        return bindAddress;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getEditorTitle() {
        return editorTitle;
    }

    // --- Setters ---

    public void setWsPort(int wsPort) {
        this.wsPort = wsPort;
        save();
    }

    public void setHttpPort(int httpPort) {
        this.httpPort = httpPort;
        save();
    }
}
