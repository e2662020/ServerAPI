package com.moc.serverapi.server.http.auth;

import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.cookie.Cookie;
import io.netty.handler.codec.http.cookie.ServerCookieDecoder;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Token 认证过滤器，管理登录 Token 的生成、验证和销毁。
 * Token 存储在内存中，会话有效期内有效。
 */
public class AuthFilter {

    private static final Logger LOGGER = Logger.getLogger(
            AuthFilter.class.getName());
    private static final String TOKEN_PREFIX = "Bearer ";
    private static final String COOKIE_NAME = "serverapi_token";
    private static final int TOKEN_BYTE_LENGTH = 32;

    private final ConcurrentHashMap<String, String> tokenStore;
    private final SecureRandom secureRandom;

    public AuthFilter() {
        this.tokenStore = new ConcurrentHashMap<>();
        this.secureRandom = new SecureRandom();
    }

    /**
     * 生成一个新的随机 Token 并存入 token store。
     *
     * @return 新生成的 Token 字符串
     */
    public String generateToken() {
        byte[] tokenBytes = new byte[TOKEN_BYTE_LENGTH];
        secureRandom.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(tokenBytes);
        tokenStore.put(token, "valid");
        LOGGER.info("已生成新 Token");
        return token;
    }

    /**
     * 验证 Token 是否有效。
     *
     * @param token 待验证的 Token 字符串
     * @return true 如果 Token 有效
     */
    public boolean validateToken(String token) {
        if (token == null || token.isEmpty()) {
            return false;
        }
        return tokenStore.containsKey(token);
    }

    /**
     * 销毁指定 Token（注销）。
     *
     * @param token 待销毁的 Token
     */
    public void revokeToken(String token) {
        if (token != null) {
            tokenStore.remove(token);
            LOGGER.info("Token 已注销");
        }
    }

    /**
     * 从 HTTP 请求头中提取 Token。
     * 优先从 Authorization header 提取，然后从 Cookie 提取。
     *
     * @param authHeader   Authorization header 值（可为 null）
     * @param cookieHeader Cookie header 值（可为 null）
     * @return 提取到的 Token，未找到时返回 null
     */
    public String extractToken(String authHeader, String cookieHeader) {
        String token = extractFromAuthHeader(authHeader);
        if (token != null) {
            return token;
        }
        return extractFromCookie(cookieHeader);
    }

    /**
     * 从 Authorization header 中提取 Bearer token。
     */
    private String extractFromAuthHeader(String authHeader) {
        if (authHeader == null || !authHeader.startsWith(TOKEN_PREFIX)) {
            return null;
        }
        return authHeader.substring(TOKEN_PREFIX.length()).trim();
    }

    /**
     * 从 Cookie header 中提取 serverapi_token。
     */
    private String extractFromCookie(String cookieHeader) {
        if (cookieHeader == null || cookieHeader.isEmpty()) {
            return null;
        }
        try {
            Set<Cookie> cookies = ServerCookieDecoder.STRICT.decode(cookieHeader);
            for (Cookie cookie : cookies) {
                if (COOKIE_NAME.equals(cookie.name())) {
                    return cookie.value();
                }
            }
        } catch (Exception e) {
            LOGGER.warning("解析 Cookie 失败: " + e.getMessage());
        }
        return null;
    }

    /**
     * 获取当前有效 Token 数量。
     */
    public int getTokenCount() {
        return tokenStore.size();
    }
}
