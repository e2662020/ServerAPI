package com.moc.serverapi.server.ws;

import io.netty.channel.Channel;
import io.netty.channel.group.ChannelGroup;
import io.netty.channel.group.DefaultChannelGroup;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.util.concurrent.GlobalEventExecutor;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * WebSocket 会话管理器，维护所有活跃连接的 ChannelGroup。
 * 线程安全，支持广播推送和连接数限制检查。
 */
public class WebSocketSessionManager {

    private static final Logger LOGGER = Logger.getLogger(
            WebSocketSessionManager.class.getName());

    private final ChannelGroup channels;
    private final AtomicInteger activeCount;

    public WebSocketSessionManager() {
        this.channels = new DefaultChannelGroup(GlobalEventExecutor.INSTANCE);
        this.activeCount = new AtomicInteger(0);
    }

    /**
     * 向所有活跃 WebSocket 连接广播 JSON 消息。
     * 每条消息为单行 JSON，末尾添加换行符。
     */
    public void broadcast(String json) {
        if (json == null || json.isEmpty()) {
            return;
        }
        TextWebSocketFrame frame = new TextWebSocketFrame(json + "\n");
        channels.writeAndFlush(frame);
    }

    /**
     * 添加新 WebSocket 连接到会话管理器。
     */
    public void addSession(Channel channel) {
        if (channel == null) {
            return;
        }
        channels.add(channel);
        activeCount.incrementAndGet();
        LOGGER.info("WebSocket 连接已建立: " + channel.remoteAddress()
                + " (活跃: " + activeCount.get() + ")");
    }

    /**
     * 从会话管理器中移除 WebSocket 连接。
     * 仅当 channel 确实在组中时才递减计数，防止重复移除导致负数。
     */
    public void removeSession(Channel channel) {
        if (channel == null) {
            return;
        }
        boolean wasRemoved = channels.remove(channel);
        if (wasRemoved) {
            activeCount.decrementAndGet();
        }
        LOGGER.info("WebSocket 连接已断开: " + channel.remoteAddress()
                + " (活跃: " + activeCount.get() + ")");
    }

    /**
     * 获取当前活跃连接数。
     */
    public int getActiveCount() {
        return activeCount.get();
    }

    /**
     * 检查当前连接数是否已达到上限。
     */
    public boolean isAtCapacity(int maxConnections) {
        return activeCount.get() >= maxConnections;
    }

    /**
     * 关闭所有活跃连接并清空会话。
     */
    public void closeAll() {
        try {
            channels.close().await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOGGER.log(Level.WARNING, "关闭 WebSocket 连接被中断", e);
        }
        channels.clear();
        activeCount.set(0);
    }
}
