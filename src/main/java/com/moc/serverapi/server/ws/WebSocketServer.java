package com.moc.serverapi.server.ws;

import com.moc.serverapi.ServerApiPlugin;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.codec.http.websocketx.extensions.compression.WebSocketServerCompressionHandler;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Netty WebSocket 服务端，监听指定端口并处理 WebSocket 连接。
 */
public class WebSocketServer {

    private static final Logger LOGGER = Logger.getLogger(
            WebSocketServer.class.getName());
    private static final String WS_PATH = "/ws";
    private static final int MAX_FRAME_SIZE = 65536;

    private final ServerApiPlugin plugin;
    private final WebSocketSessionManager sessionManager;
    private Channel serverChannel;

    public WebSocketServer(ServerApiPlugin plugin,
                            WebSocketSessionManager sessionManager) {
        this.plugin = plugin;
        this.sessionManager = sessionManager;
    }

    /**
     * 启动 WebSocket 服务端并绑定端口。
     */
    public void start(EventLoopGroup bossGroup, EventLoopGroup workerGroup)
            throws InterruptedException {
        int port = plugin.getPluginConfig().getWsPort();
        int maxConnections = plugin.getPluginConfig().getMaxConnections();
        ServerBootstrap bootstrap = createBootstrap(bossGroup, workerGroup,
                maxConnections);
        ChannelFuture future = bootstrap.bind(port).sync();
        serverChannel = future.channel();
        LOGGER.info("WebSocket 服务已启动，端口: " + port);
    }

    /**
     * 关闭 WebSocket 服务端。
     */
    public void shutdown() {
        sessionManager.closeAll();
        if (serverChannel != null) {
            serverChannel.close();
            serverChannel = null;
        }
        LOGGER.info("WebSocket 服务已停止");
    }

    /**
     * 创建并配置 ServerBootstrap。
     */
    private ServerBootstrap createBootstrap(EventLoopGroup bossGroup,
            EventLoopGroup workerGroup, int maxConnections) {
        ServerBootstrap bootstrap = new ServerBootstrap();
        bootstrap.group(bossGroup, workerGroup)
                .channel(NioServerSocketChannel.class)
                .childHandler(new WsChannelInitializer(maxConnections));
        return bootstrap;
    }

    /**
     * WebSocket Channel 初始化器，配置 Netty 管道。
     */
    private class WsChannelInitializer
            extends ChannelInitializer<SocketChannel> {

        private final int maxConnections;

        WsChannelInitializer(int maxConnections) {
            this.maxConnections = maxConnections;
        }

        @Override
        protected void initChannel(SocketChannel ch) {
            ChannelPipeline pipeline = ch.pipeline();
            pipeline.addLast(new HttpServerCodec());
            pipeline.addLast(new HttpObjectAggregator(MAX_FRAME_SIZE));
            pipeline.addLast(new WebSocketServerCompressionHandler());
            pipeline.addLast(new WebSocketServerProtocolHandler(
                    WS_PATH, null, true));
            pipeline.addLast(new WsFrameHandler(maxConnections));
        }
    }

    /**
     * WebSocket 帧处理器，管理连接生命周期和消息中转。
     */
    private class WsFrameHandler
            extends SimpleChannelInboundHandler<TextWebSocketFrame> {

        private final int maxConnections;

        WsFrameHandler(int maxConnections) {
            this.maxConnections = maxConnections;
        }

        @Override
        public void userEventTriggered(ChannelHandlerContext ctx, Object evt)
                throws Exception {
            if (isHandshakeComplete(evt)) {
                handleHandshakeComplete(ctx);
            }
            super.userEventTriggered(ctx, evt);
        }

        @Override
        public void channelInactive(ChannelHandlerContext ctx) {
            sessionManager.removeSession(ctx.channel());
        }

        @Override
        protected void channelRead0(ChannelHandlerContext ctx,
                                     TextWebSocketFrame frame) {
            String text = frame.text();
            if (text != null && !text.isEmpty()) {
                LOGGER.fine("收到 WebSocket 消息: "
                        + text.substring(0, Math.min(100, text.length())));
            }
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx,
                                     Throwable cause) {
            LOGGER.log(Level.WARNING, "WebSocket 连接异常: "
                    + ctx.channel().remoteAddress(), cause);
            ctx.close();
        }

        private boolean isHandshakeComplete(Object evt) {
            return evt instanceof WebSocketServerProtocolHandler.HandshakeComplete;
        }

        private void handleHandshakeComplete(ChannelHandlerContext ctx) {
            if (sessionManager.isAtCapacity(maxConnections)) {
                LOGGER.warning("WebSocket 连接数已达上限 ("
                        + maxConnections + ")，拒绝新连接");
                ctx.close();
                return;
            }
            sessionManager.addSession(ctx.channel());
        }
    }
}
