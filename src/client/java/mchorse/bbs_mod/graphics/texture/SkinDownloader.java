package mchorse.bbs_mod.graphics.texture;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSResources;
import mchorse.bbs_mod.resources.Link;
import net.minecraft.client.MinecraftClient;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.regex.Pattern;

public class SkinDownloader
{
    private static final Pattern NICKNAME = Pattern.compile("^[A-Za-z0-9_]{1,16}$");
    private static final String USER_AGENT = "BBS-Catalyst-Studio SkinDownloader/1.0";
    private static final HttpClient CLIENT = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build();
    private static final ConcurrentMap<String, CompletableFuture<SkinResult>> DOWNLOADS = new ConcurrentHashMap<>();

    public static final class SkinResult
    {
        public final String username;
        public final Link textureLink;
        public final boolean slim;
        public final boolean fromCache;

        private SkinResult(String username, Link textureLink, boolean slim, boolean fromCache)
        {
            this.username = username;
            this.textureLink = textureLink;
            this.slim = slim;
            this.fromCache = fromCache;
        }

        public String getModelName()
        {
            return this.slim ? "player/alex" : "player/steve";
        }
    }

    private static final class Profile
    {
        private final String username;
        private final String uuid;
        private final Boolean slim;

        private Profile(String username, String uuid, Boolean slim)
        {
            this.username = username;
            this.uuid = uuid;
            this.slim = slim;
        }
    }

    public static String sanitizeNickname(String raw)
    {
        if (raw == null)
        {
            return null;
        }

        String clean = raw.trim();

        return NICKNAME.matcher(clean).matches() ? clean : null;
    }

    public static SkinResult findLocalSkin(String nickname)
    {
        String clean = sanitizeNickname(nickname);

        if (clean == null)
        {
            return null;
        }

        for (String model : new String[] {"alex", "steve"})
        {
            java.io.File folder = BBSMod.getProvider().getFile(Link.assets("models/player/" + model));
            java.io.File[] files = folder == null ? null : folder.listFiles();

            if (files == null)
            {
                continue;
            }

            for (java.io.File file : files)
            {
                String filename = file.getName();

                if (file.isFile() && filename.toLowerCase(Locale.ROOT).endsWith(".png")
                    && filename.substring(0, filename.length() - 4).equalsIgnoreCase(clean))
                {
                    return new SkinResult(clean, Link.assets("models/player/" + model + "/" + filename), model.equals("alex"), true);
                }
            }
        }

        return null;
    }

    public static Link defaultSkinLink(String nickname, boolean slim)
    {
        String clean = sanitizeNickname(nickname);

        return clean == null ? null : Link.assets("models/player/" + (slim ? "alex" : "steve") + "/" + clean + ".png");
    }

    public static CompletableFuture<SkinResult> downloadAsync(String nickname, boolean forceRefresh)
    {
        String clean = sanitizeNickname(nickname);

        if (clean == null)
        {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Invalid Minecraft username."));
        }

        if (!forceRefresh)
        {
            SkinResult local = findLocalSkin(clean);

            if (local != null)
            {
                return CompletableFuture.completedFuture(local);
            }
        }

        String key = clean.toLowerCase(Locale.ROOT);

        CompletableFuture<SkinResult> future = DOWNLOADS.computeIfAbsent(key, (ignored) -> CompletableFuture.supplyAsync(() -> download(clean)));

        future.whenComplete((result, error) -> DOWNLOADS.remove(key, future));

        return future;
    }

    private static SkinResult download(String nickname)
    {
        try
        {
            Profile profile = lookupProfile(nickname);
            BufferedImage image;

            try
            {
                image = fetchSkin(profile.uuid);
            }
            catch (IOException error)
            {
                image = fetchSkin(profile.username);
            }

            boolean slim = profile.slim != null ? profile.slim : detectSlim(image);
            Link link = defaultSkinLink(nickname, slim);
            java.io.File targetFile = BBSMod.getProvider().getFile(link);

            if (targetFile == null)
            {
                throw new IOException("Could not resolve the skin destination file.");
            }

            Path target = targetFile.toPath();
            Path folder = target.getParent();

            if (folder == null)
            {
                throw new IOException("Could not resolve the skin destination folder.");
            }

            Files.createDirectories(folder);
            Path temporary = Files.createTempFile(folder, nickname + "---", ".tmp");

            try
            {
                if (!ImageIO.write(image, "png", temporary.toFile()))
                {
                    throw new IOException("No PNG writer is available.");
                }

                try
                {
                    Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                }
                catch (AtomicMoveNotSupportedException error)
                {
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            finally
            {
                Files.deleteIfExists(temporary);
            }

            return new SkinResult(profile.username, link, slim, false);
        }
        catch (InterruptedException error)
        {
            Thread.currentThread().interrupt();
            throw new java.util.concurrent.CompletionException("Skin download was interrupted.", error);
        }
        catch (Exception error)
        {
            throw new java.util.concurrent.CompletionException("Could not download skin for " + nickname + ".", error);
        }
    }

    private static Profile lookupProfile(String nickname) throws IOException, InterruptedException
    {
        IOException ashconError;

        try
        {
            return lookupAshcon(nickname);
        }
        catch (IOException error)
        {
            ashconError = error;
        }

        try
        {
            return lookupPlayerDb(nickname);
        }
        catch (IOException error)
        {
            error.addSuppressed(ashconError);
            throw new IOException("Could not resolve the Minecraft account.", error);
        }
    }

    private static Profile lookupAshcon(String nickname) throws IOException, InterruptedException
    {
        String response = getText("https://api.ashcon.app/mojang/v2/user/" + nickname);

        try
        {
            JsonObject json = JsonParser.parseString(response).getAsJsonObject();
            JsonObject textures = json.getAsJsonObject("textures");

            return new Profile(
                json.get("username").getAsString(),
                json.get("uuid").getAsString(),
                textures != null && textures.has("slim") ? textures.get("slim").getAsBoolean() : null
            );
        }
        catch (RuntimeException error)
        {
            throw new IOException("Ashcon returned an invalid account response.", error);
        }
    }

    private static Profile lookupPlayerDb(String nickname) throws IOException, InterruptedException
    {
        String response = getText("https://playerdb.co/api/player/minecraft/" + nickname);

        try
        {
            JsonObject player = JsonParser.parseString(response).getAsJsonObject()
                .getAsJsonObject("data").getAsJsonObject("player");

            return new Profile(player.get("username").getAsString(), player.get("id").getAsString(), null);
        }
        catch (RuntimeException error)
        {
            throw new IOException("PlayerDB returned an invalid account response.", error);
        }
    }

    private static String getText(String url) throws IOException, InterruptedException
    {
        HttpResponse<String> response = CLIENT.send(request(url).build(), HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200)
        {
            throw new IOException("Account service returned HTTP " + response.statusCode() + ".");
        }

        return response.body();
    }

    private static BufferedImage fetchSkin(String usernameOrUuid) throws IOException, InterruptedException
    {
        HttpResponse<byte[]> response = CLIENT.send(
            request("https://mc-heads.net/skin/" + usernameOrUuid).header("Accept", "image/png").build(),
            HttpResponse.BodyHandlers.ofByteArray()
        );

        if (response.statusCode() != 200)
        {
            throw new IOException("Skin service returned HTTP " + response.statusCode() + ".");
        }

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(response.body()));

        if (image == null || !((image.getWidth() == 64 && image.getHeight() == 64) || (image.getWidth() == 64 && image.getHeight() == 32)))
        {
            throw new IOException("Skin image must be 64x64 or 64x32 pixels.");
        }

        return image;
    }

    private static HttpRequest.Builder request(String url)
    {
        return HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(15))
            .header("User-Agent", USER_AGENT)
            .GET();
    }

    private static boolean detectSlim(BufferedImage image)
    {
        if (image.getHeight() == 32)
        {
            return false;
        }

        for (int x = 54; x <= 55; x++)
        {
            for (int y = 20; y <= 31; y++)
            {
                if ((image.getRGB(x, y) >>> 24) != 0)
                {
                    return false;
                }
            }
        }

        return true;
    }

    public static void reloadTextureOnClient(Link link)
    {
        MinecraftClient.getInstance().execute(() ->
        {
            BBSModClient.getTextures().delete(link);
            BBSResources.markAssetsChanged();
        });
    }
}
