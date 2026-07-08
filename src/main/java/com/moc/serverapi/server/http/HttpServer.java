package com.moc.serverapi.server.http;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.moc.serverapi.ServerApiPlugin;
import com.moc.serverapi.rule.model.RuleSet;
import com.moc.serverapi.script.model.Script;
import com.moc.serverapi.script.model.ScriptFile;
import com.moc.serverapi.server.http.auth.AuthFilter;
import com.moc.serverapi.server.ws.WebSocketSessionManager;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpMethod;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.HttpVersion;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Netty HTTP 服务端，提供编辑器静态页面和 REST API。
 * 路由:
 *   GET    /                  → 编辑器首页
 *   GET    /api/rules         → 获取规则 JSON
 *   PUT    /api/rules         → 保存规则 JSON
 *   POST   /api/login         → 密码登录
 *   GET    /api/status        → 插件状态
 *   GET    /api/scripts       → 获取所有脚本
 *   PUT    /api/scripts       → 保存所有脚本
 *   GET    /api/scripts/:id   → 获取单条脚本
 *   PATCH  /api/scripts/:id   → 启用/禁用脚本
 *   DELETE /api/scripts/:id   → 删除脚本
 *   GET    /api/node-types    → 获取可用操作类型
 */
public class HttpServer {

    private static final Logger LOGGER = Logger.getLogger(
            HttpServer.class.getName());
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();
    private static final int MAX_CONTENT_LENGTH = 65536;
    private static final String STATIC_ROOT = "/web/";

    private final ServerApiPlugin plugin;
    private final AuthFilter authFilter;
    private Channel serverChannel;

    public HttpServer(ServerApiPlugin plugin, AuthFilter authFilter) {
        this.plugin = plugin;
        this.authFilter = authFilter;
    }

    /**
     * 启动 HTTP 服务端并绑定端口和地址。
     */
    public void start(EventLoopGroup bossGroup, EventLoopGroup workerGroup)
            throws InterruptedException {
        int port = plugin.getPluginConfig().getHttpPort();
        String address = plugin.getPluginConfig().getBindAddress();
        ServerBootstrap bootstrap = createBootstrap(bossGroup, workerGroup);
        ChannelFuture future = bootstrap.bind(
                new InetSocketAddress(address, port)).sync();
        serverChannel = future.channel();
        LOGGER.info("HTTP 服务已启动，地址: " + address + ":" + port);
    }

    /**
     * 关闭 HTTP 服务端。
     */
    public void shutdown() {
        if (serverChannel != null) {
            serverChannel.close();
            serverChannel = null;
        }
        LOGGER.info("HTTP 服务已停止");
    }

    /**
     * 创建 ServerBootstrap 并配置管道。
     */
    private ServerBootstrap createBootstrap(EventLoopGroup bossGroup,
                                             EventLoopGroup workerGroup) {
        ServerBootstrap bootstrap = new ServerBootstrap();
        bootstrap.group(bossGroup, workerGroup)
                .channel(NioServerSocketChannel.class)
                .childHandler(new HttpChannelInitializer());
        return bootstrap;
    }

    /**
     * HTTP Channel 初始化器。
     */
    private class HttpChannelInitializer
            extends ChannelInitializer<SocketChannel> {
        @Override
        protected void initChannel(SocketChannel ch) {
            ch.pipeline().addLast(new HttpServerCodec());
            ch.pipeline().addLast(new HttpObjectAggregator(MAX_CONTENT_LENGTH));
            ch.pipeline().addLast(new HttpServerHandler());
        }
    }

    /**
     * HTTP 请求核心处理器，路由分发所有请求。
     */
    private class HttpServerHandler
            extends SimpleChannelInboundHandler<FullHttpRequest> {

        @Override
        protected void channelRead0(ChannelHandlerContext ctx,
                                     FullHttpRequest request) {
            String path = sanitizePath(request.uri());
            HttpMethod method = request.method();

            if (HttpMethod.GET.equals(method)) {
                handleGet(ctx, request, path);
            } else if (HttpMethod.PUT.equals(method)) {
                handlePut(ctx, request, path);
            } else if (HttpMethod.POST.equals(method)) {
                handlePost(ctx, request, path);
            } else if (HttpMethod.PATCH.equals(method)) {
                handlePatch(ctx, request, path);
            } else if (HttpMethod.DELETE.equals(method)) {
                handleDelete(ctx, request, path);
            } else {
                sendError(ctx, HttpResponseStatus.METHOD_NOT_ALLOWED,
                        "Method not allowed");
            }
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx,
                                     Throwable cause) {
            LOGGER.log(Level.WARNING, "HTTP 请求处理异常", cause);
            ctx.close();
        }

        // --- GET 路由 ---

        private void handleGet(ChannelHandlerContext ctx,
                                FullHttpRequest request, String path) {
            if ("/".equals(path) || "/login".equals(path)) {
                serveStaticFile(ctx, "/web/index.html");
                return;
            }
            if ("/api/rules".equals(path)) {
                handleGetRules(ctx, request);
                return;
            }
            if ("/api/status".equals(path)) {
                handleStatus(ctx, request);
                return;
            }
            if ("/api/scripts".equals(path)) {
                handleGetScripts(ctx, request);
                return;
            }
            if ("/api/node-types".equals(path)) {
                handleGetNodeTypes(ctx, request);
                return;
            }
            if (path.startsWith("/api/scripts/")) {
                String id = path.substring("/api/scripts/".length());
                if (!id.isEmpty() && !id.contains("/")) {
                    handleGetScript(ctx, request, id);
                    return;
                }
            }
            if (isUnsafePath(path)) {
                sendError(ctx, HttpResponseStatus.FORBIDDEN,
                        "Forbidden");
                return;
            }
            serveStaticFile(ctx, STATIC_ROOT + path.substring(1));
        }

        // --- PUT 路由 ---

        private void handlePut(ChannelHandlerContext ctx,
                                FullHttpRequest request, String path) {
            if ("/api/rules".equals(path)) {
                handlePutRules(ctx, request);
                return;
            }
            if ("/api/scripts".equals(path)) {
                handlePutScripts(ctx, request);
                return;
            }
            sendError(ctx, HttpResponseStatus.NOT_FOUND, "Not found");
        }

        // --- PATCH 路由 ---

        private void handlePatch(ChannelHandlerContext ctx,
                                  FullHttpRequest request, String path) {
            if (path.startsWith("/api/scripts/")) {
                String id = path.substring("/api/scripts/".length());
                if (!id.isEmpty() && !id.contains("/")) {
                    handlePatchScript(ctx, request, id);
                    return;
                }
            }
            sendError(ctx, HttpResponseStatus.NOT_FOUND, "Not found");
        }

        // --- DELETE 路由 ---

        private void handleDelete(ChannelHandlerContext ctx,
                                   FullHttpRequest request, String path) {
            if (path.startsWith("/api/scripts/")) {
                String id = path.substring("/api/scripts/".length());
                if (!id.isEmpty() && !id.contains("/")) {
                    handleDeleteScript(ctx, request, id);
                    return;
                }
            }
            sendError(ctx, HttpResponseStatus.NOT_FOUND, "Not found");
        }

        // --- POST 路由 ---

        private void handlePost(ChannelHandlerContext ctx,
                                 FullHttpRequest request, String path) {
            if ("/api/login".equals(path)) {
                handleLogin(ctx, request);
                return;
            }
            sendError(ctx, HttpResponseStatus.NOT_FOUND, "Not found");
        }

        // --- API 处理器 ---

        private void handleLogin(ChannelHandlerContext ctx,
                                  FullHttpRequest request) {
            String body = request.content().toString(StandardCharsets.UTF_8);
            String password = extractPassword(body);
            if (password == null) {
                sendError(ctx, HttpResponseStatus.BAD_REQUEST,
                        "Missing password");
                return;
            }
            if (!plugin.getPluginConfig().verifyPassword(password)) {
                sendError(ctx, HttpResponseStatus.UNAUTHORIZED,
                        "Invalid password");
                return;
            }
            String token = authFilter.generateToken();
            JsonObject json = new JsonObject();
            json.addProperty("token", token);
            sendJson(ctx, HttpResponseStatus.OK, json.toString());
        }

        private void handleGetRules(ChannelHandlerContext ctx,
                                     FullHttpRequest request) {
            if (!isAuthenticated(request)) {
                sendError(ctx, HttpResponseStatus.UNAUTHORIZED,
                        "Authentication required");
                return;
            }
            RuleSet ruleSet = plugin.getRuleManager().getRuleSet();
            if (ruleSet == null) {
                sendError(ctx, HttpResponseStatus.NOT_FOUND,
                        "No rules loaded");
                return;
            }
            sendJson(ctx, HttpResponseStatus.OK, GSON.toJson(ruleSet));
        }

        private void handlePutRules(ChannelHandlerContext ctx,
                                     FullHttpRequest request) {
            if (!isAuthenticated(request)) {
                sendError(ctx, HttpResponseStatus.UNAUTHORIZED,
                        "Authentication required");
                return;
            }
            String body = request.content().toString(StandardCharsets.UTF_8);
            try {
                RuleSet newRules = GSON.fromJson(body, RuleSet.class);
                if (newRules == null) {
                    sendError(ctx, HttpResponseStatus.BAD_REQUEST,
                            "Invalid JSON");
                    return;
                }
                plugin.getRuleManager().saveRules(newRules);
                JsonObject json = new JsonObject();
                json.addProperty("status", "ok");
                json.addProperty("message", "Rules saved successfully");
                sendJson(ctx, HttpResponseStatus.OK, json.toString());
            } catch (JsonSyntaxException e) {
                sendError(ctx, HttpResponseStatus.BAD_REQUEST,
                        "Invalid JSON: " + e.getMessage());
            }
        }

        private void handleStatus(ChannelHandlerContext ctx,
                                   FullHttpRequest request) {
            if (!isAuthenticated(request)) {
                sendError(ctx, HttpResponseStatus.UNAUTHORIZED,
                        "Authentication required");
                return;
            }
            WebSocketSessionManager sessionManager = getSessionManager();
            JsonObject json = new JsonObject();
            json.addProperty("status", "running");
            json.addProperty("wsConnections",
                    sessionManager != null ? sessionManager.getActiveCount() : 0);
            json.addProperty("tokens", authFilter.getTokenCount());
            json.addProperty("scriptCount", plugin.getScriptManager() != null
                    ? plugin.getScriptManager().getScriptCount() : 0);
            json.addProperty("ruleCount", countRules());
            sendJson(ctx, HttpResponseStatus.OK, json.toString());
        }

        // --- Script API 处理器 ---

        private void handleGetScripts(ChannelHandlerContext ctx,
                                       FullHttpRequest request) {
            if (!isAuthenticated(request)) {
                sendError(ctx, HttpResponseStatus.UNAUTHORIZED,
                        "Authentication required");
                return;
            }
            if (plugin.getScriptManager() == null) {
                sendError(ctx, HttpResponseStatus.INTERNAL_SERVER_ERROR,
                        "Script manager not available");
                return;
            }
            ScriptFile file = new ScriptFile();
            file.setScripts(plugin.getScriptManager().getScripts());
            sendJson(ctx, HttpResponseStatus.OK, GSON.toJson(file));
        }

        private void handleGetScript(ChannelHandlerContext ctx,
                                      FullHttpRequest request, String id) {
            if (!isAuthenticated(request)) {
                sendError(ctx, HttpResponseStatus.UNAUTHORIZED,
                        "Authentication required");
                return;
            }
            if (plugin.getScriptManager() == null) {
                sendError(ctx, HttpResponseStatus.INTERNAL_SERVER_ERROR,
                        "Script manager not available");
                return;
            }
            Optional<Script> script = plugin.getScriptManager().getScript(id);
            if (script.isPresent()) {
                sendJson(ctx, HttpResponseStatus.OK, GSON.toJson(script.get()));
            } else {
                sendError(ctx, HttpResponseStatus.NOT_FOUND, "Script not found");
            }
        }

        private void handlePutScripts(ChannelHandlerContext ctx,
                                       FullHttpRequest request) {
            if (!isAuthenticated(request)) {
                sendError(ctx, HttpResponseStatus.UNAUTHORIZED,
                        "Authentication required");
                return;
            }
            if (plugin.getScriptManager() == null) {
                sendError(ctx, HttpResponseStatus.INTERNAL_SERVER_ERROR,
                        "Script manager not available");
                return;
            }
            String body = request.content().toString(StandardCharsets.UTF_8);
            try {
                ScriptFile newScripts = GSON.fromJson(body, ScriptFile.class);
                if (newScripts == null) {
                    sendError(ctx, HttpResponseStatus.BAD_REQUEST, "Invalid JSON");
                    return;
                }
                plugin.getScriptManager().setScripts(newScripts);
                JsonObject json = new JsonObject();
                json.addProperty("status", "ok");
                sendJson(ctx, HttpResponseStatus.OK, json.toString());
            } catch (JsonSyntaxException e) {
                sendError(ctx, HttpResponseStatus.BAD_REQUEST,
                        "Invalid JSON: " + e.getMessage());
            }
        }

        private void handlePatchScript(ChannelHandlerContext ctx,
                                        FullHttpRequest request, String id) {
            if (!isAuthenticated(request)) {
                sendError(ctx, HttpResponseStatus.UNAUTHORIZED,
                        "Authentication required");
                return;
            }
            if (plugin.getScriptManager() == null) {
                sendError(ctx, HttpResponseStatus.INTERNAL_SERVER_ERROR,
                        "Script manager not available");
                return;
            }
            String body = request.content().toString(StandardCharsets.UTF_8);
            try {
                JsonObject patch = GSON.fromJson(body, JsonObject.class);
                if (patch == null || !patch.has("enabled")) {
                    sendError(ctx, HttpResponseStatus.BAD_REQUEST,
                            "Missing 'enabled' field");
                    return;
                }
                boolean enabled = patch.get("enabled").getAsBoolean();
                boolean success = enabled
                        ? plugin.getScriptManager().enableScript(id)
                        : plugin.getScriptManager().disableScript(id);
                if (success) {
                    JsonObject json = new JsonObject();
                    json.addProperty("status", "ok");
                    sendJson(ctx, HttpResponseStatus.OK, json.toString());
                } else {
                    sendError(ctx, HttpResponseStatus.NOT_FOUND, "Script not found");
                }
            } catch (JsonSyntaxException e) {
                sendError(ctx, HttpResponseStatus.BAD_REQUEST,
                        "Invalid JSON: " + e.getMessage());
            }
        }

        private void handleDeleteScript(ChannelHandlerContext ctx,
                                         FullHttpRequest request, String id) {
            if (!isAuthenticated(request)) {
                sendError(ctx, HttpResponseStatus.UNAUTHORIZED,
                        "Authentication required");
                return;
            }
            if (plugin.getScriptManager() == null) {
                sendError(ctx, HttpResponseStatus.INTERNAL_SERVER_ERROR,
                        "Script manager not available");
                return;
            }
            boolean deleted = plugin.getScriptManager().deleteScript(id);
            if (deleted) {
                JsonObject json = new JsonObject();
                json.addProperty("status", "ok");
                sendJson(ctx, HttpResponseStatus.OK, json.toString());
            } else {
                sendError(ctx, HttpResponseStatus.NOT_FOUND, "Script not found");
            }
        }

        // --- Node Types API ---

        private void handleGetNodeTypes(ChannelHandlerContext ctx,
                                         FullHttpRequest request) {
            if (!isAuthenticated(request)) {
                sendError(ctx, HttpResponseStatus.UNAUTHORIZED,
                        "Authentication required");
                return;
            }
            JsonObject nodeTypes = buildNodeTypesResponse();
            sendJson(ctx, HttpResponseStatus.OK, nodeTypes.toString());
        }

        private JsonObject buildNodeTypesResponse() {
            JsonObject root = new JsonObject();

            JsonArray triggers = new JsonArray();
            addType(triggers, "chat_trigger", "聊天消息触发", new String[][]{
                    {"message", "string"}, {"player", "string"}, {"world", "string"}},
                    new String[][]{}, new String[][]{{"pattern", "string"}});
            addType(triggers, "player_join", "玩家加入触发", new String[][]{
                    {"player", "string"}, {"world", "string"}},
                    new String[][]{}, new String[][]{});
            addType(triggers, "player_quit", "玩家离开触发", new String[][]{
                    {"player", "string"}, {"world", "string"}},
                    new String[][]{}, new String[][]{});
            addType(triggers, "player_damage", "受伤触发", new String[][]{
                    {"player", "string"}, {"damage", "number"}, {"world", "string"}},
                    new String[][]{}, new String[][]{});
            addType(triggers, "health_change", "血量变化触发", new String[][]{
                    {"player", "string"}, {"health", "number"},
                    {"oldHealth", "number"}, {"world", "string"}},
                    new String[][]{}, new String[][]{{"threshold", "number"}});
            addType(triggers, "scoreboard_trigger", "计分板变化触发", new String[][]{
                    {"objective", "string"}, {"scores", "object"}, {"player", "string"}},
                    new String[][]{}, new String[][]{{"objective", "string"}});
            addType(triggers, "timer", "定时器触发", new String[][]{
                    {"tick", "number"}},
                    new String[][]{}, new String[][]{
                    {"interval", "number"}, {"once", "boolean"}});
            root.add("trigger", triggers);

            JsonArray processors = new JsonArray();
            addType(processors, "get_player_data", "获取玩家数据",
                    new String[][]{}, new String[][]{
                    {"health", "number"}, {"level", "number"}, {"food", "number"},
                    {"xp", "number"}, {"location", "object"}},
                    new String[][]{{"player", "string"}, {"fields", "array"}});
            addType(processors, "get_scoreboard", "获取计分板",
                    new String[][]{}, new String[][]{{"scores", "object"}},
                    new String[][]{{"player", "string"}, {"objective", "string"}});
            addType(processors, "arithmetic", "算术运算",
                    new String[][]{{"a", "number"}, {"b", "number"}},
                    new String[][]{{"result", "number"}},
                    new String[][]{{"op", "string"}});
            addType(processors, "set_variable", "设置变量",
                    new String[][]{{"input", "any"}},
                    new String[][]{{"output", "any"}},
                    new String[][]{{"name", "string"}});
            addType(processors, "get_variable", "获取变量",
                    new String[][]{},
                    new String[][]{{"value", "any"}},
                    new String[][]{{"name", "string"}});
            addType(processors, "type_convert", "类型转换",
                    new String[][]{{"input", "any"}},
                    new String[][]{{"output", "any"}},
                    new String[][]{{"targetType", "string"}});
            addType(processors, "string_concat", "字符串拼接",
                    new String[][]{{"a", "string"}, {"b", "string"}},
                    new String[][]{{"result", "string"}},
                    new String[][]{{"separator", "string"}});
            addType(processors, "string_replace", "字符串替换",
                    new String[][]{{"input", "string"}},
                    new String[][]{{"output", "string"}},
                    new String[][]{{"search", "string"}, {"replacement", "string"}});
            addType(processors, "string_format", "字符串格式化",
                    new String[][]{{"input", "any"}},
                    new String[][]{{"output", "string"}},
                    new String[][]{{"template", "string"}});
            addType(processors, "filter", "条件过滤",
                    new String[][]{{"input", "any"}},
                    new String[][]{{"output", "any"}, {"rejected", "any"}},
                    new String[][]{{"field", "string"}, {"condition", "string"}, {"value", "any"}});
            addType(processors, "math_function", "数学函数",
                    new String[][]{{"input", "number"}},
                    new String[][]{{"output", "number"}},
                    new String[][]{{"function", "string"}});
            addType(processors, "aggregate", "聚合运算",
                    new String[][]{{"input", "array"}},
                    new String[][]{{"result", "number"}},
                    new String[][]{{"operation", "string"}});
            root.add("processor", processors);

            JsonArray logic = new JsonArray();
            addType(logic, "if_else", "条件判断",
                    new String[][]{{"input", "any"}},
                    new String[][]{{"true", "any"}, {"false", "any"}},
                    new String[][]{{"field", "string"}, {"operator", "string"}, {"value", "any"}});
            addType(logic, "comparison", "比较运算",
                    new String[][]{{"a", "any"}, {"b", "any"}},
                    new String[][]{{"result", "boolean"}},
                    new String[][]{{"op", "string"}});
            addType(logic, "logical_gate", "逻辑门",
                    new String[][]{{"a", "boolean"}, {"b", "boolean"}},
                    new String[][]{{"result", "boolean"}},
                    new String[][]{{"gate", "string"}});
            addType(logic, "switch", "多路分支",
                    new String[][]{{"input", "any"}},
                    new String[][]{{"default", "any"}},
                    new String[][]{{"field", "string"}, {"cases", "array"}});
            root.add("logic", logic);

            JsonArray loops = new JsonArray();
            addType(loops, "for_each", "遍历循环",
                    new String[][]{{"list", "array"}},
                    new String[][]{{"item", "any"}, {"index", "number"}, {"done", "boolean"}},
                    new String[][]{});
            addType(loops, "repeat", "重复执行",
                    new String[][]{},
                    new String[][]{{"item", "number"}, {"done", "boolean"}},
                    new String[][]{{"count", "number"}});
            addType(loops, "while_loop", "条件循环",
                    new String[][]{{"condition", "boolean"}},
                    new String[][]{{"item", "any"}, {"done", "boolean"}},
                    new String[][]{{"maxIterations", "number"}});
            addType(loops, "loop_counter", "计数器",
                    new String[][]{},
                    new String[][]{{"current", "number"}},
                    new String[][]{{"start", "number"}, {"end", "number"}, {"step", "number"}});
            root.add("loop", loops);

            JsonArray outputs = new JsonArray();
            addType(outputs, "websocket_output", "WebSocket推送",
                    new String[][]{{"data", "any"}},
                    new String[][]{},
                    new String[][]{{"channel", "string"}, {"format", "string"}});
            addType(outputs, "http_output", "HTTP请求",
                    new String[][]{{"data", "any"}},
                    new String[][]{},
                    new String[][]{{"url", "string"}, {"method", "string"}, {"headers", "object"}});
            addType(outputs, "sql_output", "SQL执行",
                    new String[][]{{"data", "any"}},
                    new String[][]{},
                    new String[][]{{"connection", "string"}, {"query", "string"}});
            addType(outputs, "chat_output", "发送聊天消息",
                    new String[][]{{"message", "string"}},
                    new String[][]{},
                    new String[][]{{"target", "string"}, {"permission", "string"}, {"format", "string"}});
            addType(outputs, "actionbar_output", "动作栏消息",
                    new String[][]{{"message", "string"}},
                    new String[][]{},
                    new String[][]{{"target", "string"}});
            addType(outputs, "title_output", "标题消息",
                    new String[][]{{"title", "string"}, {"subtitle", "string"}},
                    new String[][]{},
                    new String[][]{{"target", "string"}, {"fadeIn", "number"},
                            {"stay", "number"}, {"fadeOut", "number"}});
            addType(outputs, "console_output", "控制台输出",
                    new String[][]{{"message", "string"}},
                    new String[][]{},
                    new String[][]{{"prefix", "string"}});
            root.add("output", outputs);

            return root;
        }

        private void addType(JsonArray array, String type, String description,
                              String[][] inputs, String[][] outputs, String[][] configs) {
            JsonObject obj = new JsonObject();
            obj.addProperty("type", type);
            obj.addProperty("description", description);

            JsonArray inputArray = new JsonArray();
            for (String[] in : inputs) {
                JsonObject port = new JsonObject();
                port.addProperty("name", in[0]);
                port.addProperty("type", in[1]);
                inputArray.add(port);
            }
            obj.add("inputs", inputArray);

            JsonArray outputArray = new JsonArray();
            for (String[] out : outputs) {
                JsonObject port = new JsonObject();
                port.addProperty("name", out[0]);
                port.addProperty("type", out[1]);
                outputArray.add(port);
            }
            obj.add("outputs", outputArray);

            JsonArray configArray = new JsonArray();
            for (String[] cfg : configs) {
                JsonObject c = new JsonObject();
                c.addProperty("name", cfg[0]);
                c.addProperty("type", cfg[1]);
                configArray.add(c);
            }
            obj.add("config", configArray);

            array.add(obj);
        }

        // --- 认证 ---

        private boolean isAuthenticated(FullHttpRequest request) {
            String authHeader = request.headers().get(
                    HttpHeaderNames.AUTHORIZATION);
            String cookieHeader = request.headers().get(HttpHeaderNames.COOKIE);
            String token = authFilter.extractToken(authHeader, cookieHeader);
            return authFilter.validateToken(token);
        }

        // --- 静态文件服务 ---

        private void serveStaticFile(ChannelHandlerContext ctx,
                                      String resourcePath) {
            InputStream stream = getClass().getResourceAsStream(resourcePath);
            if (stream == null) {
                sendError(ctx, HttpResponseStatus.NOT_FOUND, "Not found");
                return;
            }
            try {
                byte[] data = readAllBytes(stream);
                String contentType = getContentType(resourcePath);
                FullHttpResponse response = new DefaultFullHttpResponse(
                        HttpVersion.HTTP_1_1, HttpResponseStatus.OK,
                        Unpooled.wrappedBuffer(data));
                response.headers().set(HttpHeaderNames.CONTENT_TYPE,
                        contentType);
                response.headers().set(HttpHeaderNames.CONTENT_LENGTH,
                        data.length);
                response.headers().set(HttpHeaderNames.CACHE_CONTROL,
                        "no-cache, no-store, must-revalidate");
                ctx.writeAndFlush(response);
            } catch (IOException e) {
                LOGGER.log(Level.WARNING, "读取静态资源失败: "
                        + resourcePath, e);
                sendError(ctx, HttpResponseStatus.INTERNAL_SERVER_ERROR,
                        "Internal error");
            }
        }

        // --- 工具方法 ---

        private boolean isUnsafePath(String path) {
            return path.contains("..") || path.contains("//");
        }

        private String sanitizePath(String uri) {
            int queryIndex = uri.indexOf('?');
            String path = queryIndex >= 0 ? uri.substring(0, queryIndex) : uri;
            if (path.endsWith("/") && path.length() > 1) {
                path = path.substring(0, path.length() - 1);
            }
            return path;
        }

        private String extractPassword(String body) {
            try {
                JsonObject loginReq = GSON.fromJson(body, JsonObject.class);
                if (loginReq != null && loginReq.has("password")) {
                    return loginReq.get("password").getAsString();
                }
            } catch (JsonSyntaxException e) {
                LOGGER.warning("登录请求 JSON 解析失败");
            }
            return null;
        }

        private int countRules() {
            RuleSet ruleSet = plugin.getRuleManager().getRuleSet();
            if (ruleSet == null || ruleSet.getRules() == null) {
                return 0;
            }
            int count = 0;
            RuleSet.Rules rules = ruleSet.getRules();
            if (rules.getMessages() != null) {
                count += rules.getMessages().size();
            }
            if (rules.getScoreboard() != null) {
                count += rules.getScoreboard().size();
            }
            if (rules.getPlayerInfo() != null) {
                count += rules.getPlayerInfo().size();
            }
            return count;
        }

        private WebSocketSessionManager getSessionManager() {
            try {
                return plugin.getNettyServer().getSessionManager();
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "获取 WebSocket 会话管理器失败", e);
                return null;
            }
        }

        private byte[] readAllBytes(InputStream stream) throws IOException {
            try (InputStream is = stream) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[4096];
                int bytesRead;
                while ((bytesRead = is.read(chunk)) != -1) {
                    buffer.write(chunk, 0, bytesRead);
                }
                return buffer.toByteArray();
            }
        }

        private void sendJson(ChannelHandlerContext ctx,
                               HttpResponseStatus status, String json) {
            ByteBuf content = Unpooled.copiedBuffer(json,
                    StandardCharsets.UTF_8);
            FullHttpResponse response = new DefaultFullHttpResponse(
                    HttpVersion.HTTP_1_1, status, content);
            response.headers().set(HttpHeaderNames.CONTENT_TYPE,
                    "application/json; charset=UTF-8");
            response.headers().set(HttpHeaderNames.CONTENT_LENGTH,
                    content.readableBytes());
            ctx.writeAndFlush(response);
        }

        private void sendError(ChannelHandlerContext ctx,
                                HttpResponseStatus status, String message) {
            JsonObject error = new JsonObject();
            error.addProperty("error", message);
            sendJson(ctx, status, error.toString());
        }

        private String getContentType(String path) {
            if (path.endsWith(".html")) {
                return "text/html; charset=UTF-8";
            }
            if (path.endsWith(".css")) {
                return "text/css; charset=UTF-8";
            }
            if (path.endsWith(".js")) {
                return "application/javascript; charset=UTF-8";
            }
            if (path.endsWith(".json")) {
                return "application/json; charset=UTF-8";
            }
            if (path.endsWith(".svg")) {
                return "image/svg+xml";
            }
            if (path.endsWith(".png")) {
                return "image/png";
            }
            if (path.endsWith(".ico")) {
                return "image/x-icon";
            }
            return "application/octet-stream";
        }
    }
}
