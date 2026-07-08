package com.moc.serverapi.server;

import com.moc.serverapi.ServerApiPlugin;
import com.moc.serverapi.server.http.HttpServer;
import com.moc.serverapi.server.http.auth.AuthFilter;
import com.moc.serverapi.server.ws.WebSocketServer;
import com.moc.serverapi.server.ws.WebSocketSessionManager;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Netty 服务器统一生命周期管理器。
 * 持有 EventLoopGroup，管理 WebSocket 和 HTTP 两个子服务器的启动和关闭。
 */
public class NettyServer {

    private static final Logger LOGGER = Logger.getLogger(
            NettyServer.class.getName());
    private static final int BOSS_THREADS = 1;
    private static final int WORKER_THREADS = 4;

    private final ServerApiPlugin plugin;
    private final WebSocketSessionManager sessionManager;
    private final AuthFilter authFilter;
    private final WebSocketServer wsServer;
    private final HttpServer httpServer;

    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private boolean running;

    public NettyServer(ServerApiPlugin plugin) {
        this.plugin = plugin;
        this.sessionManager = new WebSocketSessionManager();
        this.authFilter = new AuthFilter();
        this.wsServer = new WebSocketServer(plugin, sessionManager);
        this.httpServer = new HttpServer(plugin, authFilter);
        this.running = false;
    }

    /**
     * 启动 WebSocket 和 HTTP 两个 Netty 服务。
     */
    public void start() {
        if (running) {
            return;
        }
        bossGroup = new NioEventLoopGroup(BOSS_THREADS);
        workerGroup = new NioEventLoopGroup(WORKER_THREADS);
        try {
            wsServer.start(bossGroup, workerGroup);
            httpServer.start(bossGroup, workerGroup);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            shutdownEventLoops();
            LOGGER.log(Level.SEVERE, "Netty 服务启动被中断", e);
            throw new RuntimeException("Netty 服务启动被中断", e);
        }
        running = true;
        LOGGER.info("Netty 服务器已启动 (WS + HTTP)");
    }

    /**
     * 优雅关闭所有 Netty 资源。
     */
    public void shutdown() {
        if (!running) {
            return;
        }
        running = false;
        wsServer.shutdown();
        httpServer.shutdown();
        shutdownEventLoops();
        LOGGER.info("Netty 服务器已停止");
    }

    /**
     * 关闭 EventLoopGroup 并等待完成。
     */
    private void shutdownEventLoops() {
        if (workerGroup != null) {
            workerGroup.shutdownGracefully();
        }
        if (bossGroup != null) {
            bossGroup.shutdownGracefully();
        }
    }

    /**
     * 获取 WebSocket 会话管理器（供数据采集层广播使用）。
     */
    public WebSocketSessionManager getSessionManager() {
        return sessionManager;
    }

    /**
     * 获取认证过滤器。
     */
    public AuthFilter getAuthFilter() {
        return authFilter;
    }

    /**
     * 检查服务器是否正在运行。
     */
    public boolean isRunning() {
        return running;
    }
}
