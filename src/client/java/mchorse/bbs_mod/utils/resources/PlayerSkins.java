package mchorse.bbs_mod.utils.resources;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSResources;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public class PlayerSkins
{
    public static final String SOURCE = "player";

    private static final Pattern NICKNAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    private static final long TTL = 24L * 60L * 60L * 1000L;

    private static final String PROFILE_URL = "https://api.mojang.com/users/profiles/minecraft/";
    private static final String SESSION_URL = "https://sessionserver.mojang.com/session/minecraft/profile/";

    private static final String[] DEFAULT_SKINS = {"textures/entity/player/wide/steve.png", "textures/entity/steve.png"};

    private static File folder;
    private static File cacheFile;

    private static final Map<String, Entry> cache = new ConcurrentHashMap<>();

    private static final Set<String> pending = ConcurrentHashMap.newKeySet();

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor((runnable) ->
    {
        Thread thread = new Thread(runnable, "BBS player skins");

        thread.setDaemon(true);

        return thread;
    });

    private static class Entry
    {
        public final String name;
        public long time;

        public Entry(String name, long time)
        {
            this.name = name;
            this.time = time;
        }
    }

    public static void init(File folder)
    {
        PlayerSkins.folder = folder;
        PlayerSkins.cacheFile = new File(folder, "cache.json");

        folder.mkdirs();
        readCache();
    }

    public static String nickname(Link link)
    {
        if (link == null || !SOURCE.equals(link.source))
        {
            return null;
        }

        String path = link.path;

        if (path.endsWith(".png"))
        {
            path = path.substring(0, path.length() - 4);
        }

        return NICKNAME.matcher(path).matches() ? path : null;
    }

    public static boolean isNickname(String nickname)
    {
        return nickname != null && NICKNAME.matcher(nickname).matches();
    }

    public static Link link(String nickname)
    {
        return new Link(SOURCE, nickname);
    }

    public static InputStream open(Link link) throws IOException
    {
        String nickname = nickname(link);

        if (nickname == null)
        {
            throw new FileNotFoundException("\"" + link + "\" isn't a player skin link!");
        }

        File file = getFile(nickname);

        if (file != null)
        {
            if (isStale(nickname))
            {
                request(link, nickname, null);
            }

            return new FileInputStream(file);
        }

        request(link, nickname, null);

        return openDefaultSkin();
    }

    public static File getFile(String nickname)
    {
        Entry entry = cache.get(nickname.toLowerCase());

        if (entry == null)
        {
            return null;
        }

        File file = skinFile(nickname);

        return file.isFile() ? file : null;
    }

    private static boolean isStale(String nickname)
    {
        Entry entry = cache.get(nickname.toLowerCase());

        return entry == null || System.currentTimeMillis() - entry.time > TTL;
    }

    private static File skinFile(String nickname)
    {
        return new File(folder, nickname.toLowerCase() + ".png");
    }

    public static Collection<String> getNicknames()
    {
        List<String> nicknames = new ArrayList<>();

        for (Entry entry : cache.values())
        {
            if (skinFile(entry.name).isFile())
            {
                nicknames.add(entry.name);
            }
        }

        return nicknames;
    }

    public static void forget(String nickname)
    {
        String key = nickname.toLowerCase();

        if (cache.remove(key) != null)
        {
            skinFile(key).delete();
            saveCache();

            BBSResources.markAssetsChanged();
        }
    }

    public static boolean request(Link link, String nickname, Consumer<Boolean> callback)
    {
        if (folder == null || !isNickname(nickname) || !pending.add(nickname.toLowerCase()))
        {
            return false;
        }

        String url = skinUrlFromOnlinePlayers(nickname);

        EXECUTOR.execute(() ->
        {
            boolean loaded = false;

            try
            {
                loaded = fetch(link, nickname, url);
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }
            finally
            {
                pending.remove(nickname.toLowerCase());
            }

            if (callback != null)
            {
                boolean result = loaded;

                MinecraftClient.getInstance().execute(() -> callback.accept(result));
            }
        });

        return true;
    }

    private static boolean fetch(Link link, String nickname, String onlineUrl) throws Exception
    {
        String url = onlineUrl == null ? skinUrlFromMojang(nickname) : onlineUrl;

        if (url == null)
        {
            System.out.println("Player skin \"" + nickname + "\" couldn't be found!");

            return false;
        }

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(download(url)));

        if (image == null)
        {
            System.out.println("Player skin \"" + nickname + "\" wasn't a picture!");

            return false;
        }

        File file = skinFile(nickname);

        ImageIO.write(PlayerSkinImage.normalize(image), "png", file);

        MinecraftClient.getInstance().execute(() ->
        {
            cache.put(nickname.toLowerCase(), new Entry(nickname, System.currentTimeMillis()));
            saveCache();

            BBSResources.markAssetsChanged();

            upload(link, file);
        });

        return true;
    }

    private static void upload(Link link, File file)
    {
        try (InputStream stream = new FileInputStream(file))
        {
            Texture texture = BBSModClient.getTextures().createTexture(link);

            texture.bind();
            texture.uploadTexture(Pixels.fromPNGStream(stream));

            System.out.println("Player skin \"" + link + "\" was loaded!");
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    private static String skinUrlFromOnlinePlayers(String nickname)
    {
        try
        {
            ClientPlayNetworkHandler handler = MinecraftClient.getInstance().getNetworkHandler();

            if (handler == null)
            {
                return null;
            }

            for (PlayerListEntry entry : handler.getPlayerList())
            {
                GameProfile profile = entry.getProfile();

                if (nickname.equalsIgnoreCase(profile.getName()))
                {
                    return skinUrlFromProfile(profile);
                }
            }
        }
        catch (Exception e)
        {}

        return null;
    }

    private static String skinUrlFromProfile(GameProfile profile)
    {
        for (Property property : profile.getProperties().get("textures"))
        {
            //? if >=1.20.4 {
            String url = skinUrlFromTextures(property.value());
            //?} else {
            /*String url = skinUrlFromTextures(property.getValue());
            *///?}

            if (url != null)
            {
                return url;
            }
        }

        return null;
    }

    private static String skinUrlFromTextures(String base64)
    {
        try
        {
            String json = new String(Base64.getDecoder().decode(base64), StandardCharsets.UTF_8);
            JsonObject textures = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("textures");

            if (textures == null || !textures.has("SKIN"))
            {
                return null;
            }

            return textures.getAsJsonObject("SKIN").get("url").getAsString();
        }
        catch (Exception e)
        {
            return null;
        }
    }

    private static String skinUrlFromMojang(String nickname) throws IOException
    {
        String profile = get(PROFILE_URL + nickname);

        if (profile == null || profile.isEmpty())
        {
            return null;
        }

        JsonElement id = JsonParser.parseString(profile).getAsJsonObject().get("id");

        if (id == null)
        {
            return null;
        }

        String session = get(SESSION_URL + id.getAsString());

        if (session == null || session.isEmpty())
        {
            return null;
        }

        JsonArray properties = JsonParser.parseString(session).getAsJsonObject().getAsJsonArray("properties");

        if (properties == null)
        {
            return null;
        }

        for (JsonElement element : properties)
        {
            JsonObject property = element.getAsJsonObject();

            if ("textures".equals(property.get("name").getAsString()))
            {
                String url = skinUrlFromTextures(property.get("value").getAsString());

                if (url != null)
                {
                    return url;
                }
            }
        }

        return null;
    }

    private static String get(String url) throws IOException
    {
        HttpURLConnection connection = connect(url);

        if (connection.getResponseCode() != HttpURLConnection.HTTP_OK)
        {
            return null;
        }

        try (InputStream stream = connection.getInputStream())
        {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static byte[] download(String url) throws IOException
    {
        try (InputStream stream = connect(url).getInputStream())
        {
            return stream.readAllBytes();
        }
    }

    private static HttpURLConnection connect(String url) throws IOException
    {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();

        connection.setRequestProperty("User-Agent", "curl/8.9.0");
        connection.setRequestProperty("Accept", "*/*");
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(10000);

        return connection;
    }

    private static InputStream openDefaultSkin() throws IOException
    {
        for (String path : DEFAULT_SKINS)
        {
            try
            {
                InputStream stream = BBSMod.getProvider().getAsset(new Link("minecraft", path));

                if (stream != null)
                {
                    return stream;
                }
            }
            catch (Exception e)
            {}
        }

        throw new FileNotFoundException("Default player skin couldn't be found!");
    }

    private static void readCache()
    {
        try
        {
            MapType data = (MapType) DataToString.read(cacheFile);

            cache.clear();

            for (String key : data.keys())
            {
                MapType entry = data.getMap(key);

                cache.put(key, new Entry(entry.getString("name"), entry.getLong("time")));
            }
        }
        catch (Exception e)
        {}
    }

    private static void saveCache()
    {
        try
        {
            MapType data = new MapType();

            for (Map.Entry<String, Entry> entry : cache.entrySet())
            {
                MapType value = new MapType();

                value.putString("name", entry.getValue().name);
                value.putLong("time", entry.getValue().time);

                data.put(entry.getKey(), value);
            }

            DataToString.writeSilently(cacheFile, data, true);
        }
        catch (Exception e)
        {}
    }
}
