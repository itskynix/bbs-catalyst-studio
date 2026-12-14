package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.BBSSettings;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandOutput;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public final class CineBridgeServer
{
    public static final int DEFAULT_PORT = 25599;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static HttpServer server;
    private static String token;

    private CineBridgeServer()
    {}

    public static synchronized void start()
    {
        if (server != null || !BBSSettings.cineBarBridge.get()) return;

        try
        {
            File config = new File(MinecraftClient.getInstance().runDirectory, "config/bbs/cinebar_bridge.json");
            JsonObject settings = config.exists() ? JsonParser.parseString(Files.readString(config.toPath())).getAsJsonObject() : new JsonObject();

            int port = settings.has("port") ? settings.get("port").getAsInt() : DEFAULT_PORT;

            token = settings.has("token") ? settings.get("token").getAsString() : newToken();
            settings.addProperty("port", port);
            settings.addProperty("token", token);
            settings.addProperty("info", "CineBar bridge for the MCP server (tools/cinebar-bridge-mcp.js). Localhost only. Turn it on or off from the CineBar header.");
            config.getParentFile().mkdirs();
            Files.writeString(config.toPath(), GSON.toJson(settings));

            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
            server.setExecutor(Executors.newSingleThreadExecutor((r) ->
            {
                Thread thread = new Thread(r, "CineBar bridge");

                thread.setDaemon(true);

                return thread;
            }));

            route("/status", (body) -> onClient(CineBridgeServer::status));
            route("/script", (body) -> onClient(() -> script(body)));
            route("/command", (body) -> command(body.has("command") ? body.get("command").getAsString() : ""));
            route("/demorph", (body) -> onClient(() ->
            {
                ClientNetwork.sendPlayerForm(null);

                return text("Demorph sent: the player is back to the normal skin.");
            }));
            route("/guide", (body) -> onClient(() -> text(CineGuide.build(selectedReplay()))));
            route("/clear", (body) -> onClient(() -> clearAll(body)));
            route("/import_blockbuster", (body) -> onClient(() -> importBlockbuster(body)));
            route("/film", (body) -> onClient(() -> film(body)));
            route("/screenshot", (body) -> screenshot(body));
            route("/log", (body) -> log(body.has("lines") ? body.get("lines").getAsInt() : 120));
            route("/inspect", (body) -> onClient(() -> inspect(body)));

            server.start();
            System.out.println("[BBS] CineBar bridge listening on 127.0.0.1:" + port);
        }
        catch (Exception e)
        {
            System.err.println("[BBS] CineBar bridge could not start: " + e);
            server = null;
        }
    }

    public static synchronized void stop()
    {
        if (server != null)
        {
            server.stop(0);
            server = null;
        }
    }

    private interface Handler
    {
        JsonObject handle(JsonObject body) throws Exception;
    }

    private static void route(String path, Handler handler)
    {
        server.createContext(path, (exchange) ->
        {
            JsonObject response;
            int code = 200;

            try
            {
                if (!exchange.getRemoteAddress().getAddress().isLoopbackAddress())
                {
                    throw new SecurityException("local connections only");
                }

                String auth = exchange.getRequestHeaders().getFirst("Authorization");

                if (auth == null || !auth.equals("Bearer " + token))
                {
                    code = 401;
                    throw new SecurityException("missing or wrong token (see config/bbs/cinebar_bridge.json)");
                }

                response = handler.handle(readBody(exchange));
            }
            catch (Throwable e)
            {
                code = code == 200 ? 500 : code;
                response = new JsonObject();
                response.addProperty("error", e.getClass().getSimpleName() + ": " + e.getMessage());
            }

            byte[] bytes = GSON.toJson(response).getBytes(StandardCharsets.UTF_8);

            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(code, bytes.length);

            try (OutputStream out = exchange.getResponseBody())
            {
                out.write(bytes);
            }
        });
    }

    private static JsonObject readBody(HttpExchange exchange) throws Exception
    {
        try (InputStream in = exchange.getRequestBody())
        {
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();

            return text.isEmpty() ? new JsonObject() : JsonParser.parseString(text).getAsJsonObject();
        }
    }

    private static JsonObject onClient(Supplier<JsonObject> task) throws Exception
    {
        CompletableFuture<JsonObject> future = MinecraftClient.getInstance().submit(task);

        return future.get(30, TimeUnit.SECONDS);
    }

    private static JsonObject text(String text)
    {
        JsonObject object = new JsonObject();

        object.addProperty("text", text);

        return object;
    }

    private static UIFilmPanel filmPanel()
    {
        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (menu instanceof UIDashboard dashboard)
        {
            return dashboard.getPanels().panel instanceof UIFilmPanel panel ? panel : null;
        }

        return null;
    }

    private static Replay selectedReplay()
    {
        UIFilmPanel panel = filmPanel();

        return panel == null || panel.replayEditor == null ? null : panel.replayEditor.getReplay();
    }

    private static JsonObject status()
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        JsonObject out = new JsonObject();
        PlayerEntity player = mc.player;

        out.addProperty("inWorld", mc.world != null);
        out.addProperty("screen", mc.currentScreen == null ? "game" : mc.currentScreen.getClass().getSimpleName());

        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (menu instanceof UIDashboard dashboard && dashboard.getPanels().panel != null)
        {
            out.addProperty("dashboardPanel", dashboard.getPanels().panel.getClass().getSimpleName());
        }

        if (player != null)
        {
            out.addProperty("player", String.format(java.util.Locale.ROOT, "%.2f %.2f %.2f yaw %.0f", player.getX(), player.getY(), player.getZ(), player.getYaw()));
        }

        if (mc.world != null)
        {
            out.addProperty("timeOfDay", Math.floorMod(mc.world.getTimeOfDay(), 24000L));
            out.addProperty("raining", mc.world.isRaining());
        }

        UIFilmPanel panel = filmPanel();

        if (panel != null && panel.getData() != null)
        {
            Film film = panel.getData();
            Replay selected = selectedReplay();
            JsonArray replays = new JsonArray();

            out.addProperty("film", film.getId());
            out.addProperty("cursorTick", panel.getCursor());
            out.addProperty("playing", panel.isRunning());

            for (Replay replay : film.replays.getList())
            {
                JsonObject r = new JsonObject();
                Form form = replay.form.get();

                r.addProperty("id", replay.getId());
                r.addProperty("name", replay.getName());
                r.addProperty("selected", replay == selected);
                r.addProperty("form", form == null ? "none" : form.getDisplayName());
                r.addProperty("actionClips", replay.actions.get().size());

                if (replay == selected && form != null)
                {
                    JsonArray bones = new JsonArray();

                    try { for (String bone : FormUtilsClient.getBones(form)) bones.add(bone); } catch (RuntimeException ignored) {}

                    r.add("bones", bones);

                    JsonArray parts = new JsonArray();

                    for (var part : form.parts.getAllTyped())
                    {
                        if (part.getForm() != null) parts.add(part.getForm().getDisplayName() + " @ " + part.bone.get() + " (" + FormUtils.getPath(part.getForm()) + ")");
                    }

                    r.add("bodyParts", parts);
                }

                replays.add(r);
            }

            out.add("replays", replays);
        }
        else
        {
            out.addProperty("film", "no film editor open (open the BBS dashboard > film to use scripts)");
        }

        return out;
    }

    private static JsonObject inspect(JsonObject body)
    {
        String target = body.has("target") ? body.get("target").getAsString().toLowerCase(java.util.Locale.ROOT) : "replay";
        int offset = body.has("offset") ? Math.max(0, body.get("offset").getAsInt()) : 0;
        int max = body.has("maxChars") ? Math.max(1000, Math.min(400000, body.get("maxChars").getAsInt())) : 60000;
        UIFilmPanel panel = filmPanel();
        String data;

        if (target.equals("world"))
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            if (mc.player == null) throw new IllegalStateException("Not in a world.");

            data = CineWorldScanner.describeEnvironment(mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getYaw());
        }
        else
        {
            if (panel == null || panel.getData() == null) throw new IllegalStateException("Open the film editor first.");

            Film film = panel.getData();
            Replay replay = selectedReplay();

            if (body.has("replay"))
            {
                String wanted = body.get("replay").getAsString();

                for (Replay r : film.replays.getList())
                {
                    if (r.getId().equals(wanted) || r.getName().equalsIgnoreCase(wanted)) replay = r;
                }
            }

            mchorse.bbs_mod.data.types.BaseType type = switch (target)
            {
                case "film" -> film.toData();
                case "replays" -> film.replays.toData();
                case "camera" -> film.camera.toData();
                case "markers" -> film.markers.toData();
                case "form" -> replay == null || replay.form.get() == null ? null : mchorse.bbs_mod.forms.FormUtils.toData(replay.form.get());
                default -> replay == null ? null : replay.toData();
            };

            if (type == null) throw new IllegalStateException("Nothing to inspect (select a character).");

            data = mchorse.bbs_mod.data.DataToString.toString(type, true);
        }

        int end = Math.min(data.length(), offset + max);
        JsonObject out = new JsonObject();

        out.addProperty("target", target);
        out.addProperty("totalChars", data.length());
        out.addProperty("offset", offset);
        out.addProperty("nextOffset", end < data.length() ? end : -1);
        out.addProperty("text", offset >= data.length() ? "" : data.substring(offset, end));

        return out;
    }

    private static JsonObject script(JsonObject body)
    {
        String script = body.has("script") ? body.get("script").getAsString() : "";
        boolean apply = body.has("apply") && body.get("apply").getAsBoolean();
        UIFilmPanel panel = filmPanel();

        if (panel == null || panel.replayEditor == null)
        {
            throw new IllegalStateException("Open the film editor (BBS dashboard) with the film first.");
        }

        if (body.has("tick"))
        {
            panel.setCursor(body.get("tick").getAsInt());
        }

        if (body.has("replay"))
        {
            String wanted = body.get("replay").getAsString();

            for (Replay replay : panel.getData().replays.getList())
            {
                if (replay.getId().equals(wanted) || replay.getName().equalsIgnoreCase(wanted))
                {
                    panel.replayEditor.setReplay(replay);
                    break;
                }
            }
        }

        UICineBar bar = panel.replayEditor.openCineBar();

        if (bar == null)
        {
            throw new IllegalStateException("No replay with a posable form is selected.");
        }

        String report;

        try
        {
            report = bar.runScript(script, apply);
        }
        catch (RuntimeException e)
        {
            report = "ERROR\n" + e;
        }

        return text(report);
    }

    private static JsonObject clearAll(JsonObject body)
    {
        UIFilmPanel panel = filmPanel();

        if (panel == null || panel.replayEditor == null || panel.replayEditor.getReplay() == null)
        {
            throw new IllegalStateException("Open the film editor and select a character first.");
        }

        Replay replay = panel.replayEditor.getReplay();
        boolean confirmed = body.has("confirm") && body.get("confirm").getAsBoolean();

        if (!confirmed)
        {
            return text("NOT CLEARED. Ask the user first and only call again with confirm=true after they explicitly agree.\n"
                + "Character: " + replay.getName() + "\n\n" + CineClearAll.RISKS);
        }

        UICineBar bar = panel.replayEditor.createCineBar();

        if (bar == null)
        {
            return text(CineClearAll.clear(replay, panel.getData()));
        }

        return text(bar.clearAllConfirmed());
    }

    private static JsonObject importBlockbuster(JsonObject body)
    {
        String nbt = body.has("nbt") ? body.get("nbt").getAsString() : "";
        boolean confirm = body.has("confirm") && body.get("confirm").getAsBoolean();
        boolean asModel = body.has("mode") && body.get("mode").getAsString().equalsIgnoreCase("model");

        if (!asModel)
        {
            if (!confirm)
            {
                CineBlockbusterImporter.Motion motion = CineBlockbusterImporter.motion(nbt);
                StringBuilder out = new StringBuilder("NOT APPLIED (animation only, model unchanged). Show this to the user and call again with confirm=true only after they agree.\n");

                out.append(motion.summary());
                for (String warning : motion.warnings()) out.append("\nUYARI: ").append(warning);

                return text(out.toString());
            }

            UIFilmPanel motionPanel = filmPanel();

            if (motionPanel == null || motionPanel.replayEditor == null) throw new IllegalStateException("Open the film editor and select a character first.");

            UICineBar motionBar = motionPanel.replayEditor.createCineBar();

            if (motionBar == null) throw new IllegalStateException("No character selected.");

            return text(motionBar.importMotion(nbt, true));
        }

        if (!confirm)
        {
            CineBlockbusterImporter.Result result = CineBlockbusterImporter.convert(nbt);
            StringBuilder out = new StringBuilder("NOT APPLIED. Show this to the user and call again with confirm=true only after they agree.\n");

            out.append(result.summary());
            for (String warning : result.warnings()) out.append("\nUYARI: ").append(warning);

            return text(out.toString());
        }

        UIFilmPanel panel = filmPanel();

        if (panel == null || panel.replayEditor == null)
        {
            throw new IllegalStateException("Open the film editor and select a character first.");
        }

        UICineBar bar = panel.replayEditor.createCineBar();

        if (bar == null)
        {
            throw new IllegalStateException("No character selected.");
        }

        return text(bar.importMorph(nbt, true));
    }

    private static JsonObject film(JsonObject body)
    {
        UIFilmPanel panel = filmPanel();

        if (panel == null)
        {
            throw new IllegalStateException("Open the film editor first.");
        }

        String action = body.has("action") ? body.get("action").getAsString() : "toggle";

        if (body.has("tick"))
        {
            panel.setCursor(body.get("tick").getAsInt());
        }

        switch (action)
        {
            case "play" -> { if (!panel.isRunning()) panel.togglePlayback(); }
            case "stop", "pause" -> { if (panel.isRunning()) panel.togglePlayback(); }
            case "seek" -> {}
            default -> panel.togglePlayback();
        }

        return text("Film " + action + " (playing: " + panel.isRunning() + ", tick " + panel.getCursor() + ")");
    }

    private static JsonObject command(String command) throws Exception
    {
        String cmd = command.startsWith("/") ? command.substring(1) : command;
        MinecraftServer integrated = MinecraftClient.getInstance().getServer();

        if (integrated == null)
        {
            onClient(() ->
            {
                if (MinecraftClient.getInstance().player != null)
                {
                    MinecraftClient.getInstance().player.networkHandler.sendChatCommand(cmd);
                }

                return new JsonObject();
            });

            return text("Sent to the server as the player (no output available on multiplayer).");
        }

        List<String> output = new ArrayList<>();
        CompletableFuture<Integer> result = integrated.submit(() ->
        {
            ServerPlayerEntity player = integrated.getPlayerManager().getPlayerList().isEmpty() ? null : integrated.getPlayerManager().getPlayerList().get(0);
            CommandOutput collector = new CommandOutput()
            {
                @Override
                public void sendMessage(Text message)
                {
                    output.add(message.getString());
                }

                @Override
                public boolean shouldReceiveFeedback()
                {
                    return true;
                }

                @Override
                public boolean shouldTrackOutput()
                {
                    return true;
                }

                @Override
                public boolean shouldBroadcastConsoleToOps()
                {
                    return false;
                }
            };
            ServerCommandSource source = new ServerCommandSource(collector,
                player == null ? Vec3d.ZERO : player.getPos(),
                player == null ? Vec2f.ZERO : new Vec2f(player.getPitch(), player.getYaw()),
                player == null ? integrated.getOverworld() : player.getServerWorld(),
                4, "CineBar", Text.literal("CineBar"), integrated, player);

            integrated.getCommandManager().executeWithPrefix(source, cmd);

            return output.size();
        });

        result.get(20, TimeUnit.SECONDS);

        return text(output.isEmpty() ? "Executed: /" + cmd : String.join("\n", output));
    }

    private static JsonObject screenshot(JsonObject body) throws Exception
    {
        int width = body.has("width") ? body.get("width").getAsInt() : 960;
        MinecraftClient mc = MinecraftClient.getInstance();
        File file = new File(mc.runDirectory, "screenshots/cinebar_bridge.png");

        CompletableFuture<Void> grab = mc.submit(() ->
        {
            try (NativeImage image = ScreenshotRecorder.takeScreenshot(mc.getFramebuffer()))
            {
                file.getParentFile().mkdirs();
                image.writeTo(file);
            }
            catch (Exception e)
            {
                throw new RuntimeException(e);
            }
        });

        grab.get(20, TimeUnit.SECONDS);

        BufferedImage source = ImageIO.read(file);
        int w = Math.min(width, source.getWidth());
        int h = Math.max(1, source.getHeight() * w / source.getWidth());
        BufferedImage scaled = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scaled.createGraphics();

        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(source, 0, 0, w, h, null);
        g.dispose();

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        ImageIO.write(scaled, "jpg", bytes);

        JsonObject out = new JsonObject();

        out.addProperty("path", file.getAbsolutePath());
        out.addProperty("mimeType", "image/jpeg");
        out.addProperty("image", Base64.getEncoder().encodeToString(bytes.toByteArray()));

        return out;
    }

    private static JsonObject log(int lines) throws Exception
    {
        File file = new File(MinecraftClient.getInstance().runDirectory, "logs/latest.log");
        List<String> all = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        int from = Math.max(0, all.size() - Math.max(1, Math.min(lines, 2000)));

        return text(String.join("\n", all.subList(from, all.size())));
    }

    private static String newToken()
    {
        byte[] bytes = new byte[24];

        new SecureRandom().nextBytes(bytes);

        return HexFormat.of().formatHex(bytes);
    }
}
