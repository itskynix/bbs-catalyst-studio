package mchorse.bbs_mod.utils.resources;

import mchorse.bbs_mod.utils.Ids;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mchorse.bbs_mod.cubic.jem.CemNames;
import mchorse.bbs_mod.resources.ISourcePack;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.IOUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

public class CemSourcePack implements ISourcePack
{
    public static final String NAME = "cem";

    public static final String FOLDER = "models/" + NAME + "/";

    private static final String CEM = "optifine/cem";

    private static final String TEXTURES = "textures/entity";

    private static final String TEXTURE = "model.png";

    private final ResourceManager manager;

    private volatile Map<String, Identifier> assets = new HashMap<>();

    public CemSourcePack()
    {
        this.manager = MinecraftClient.getInstance().getResourceManager();

        this.reindex();
    }

    public void reindex()
    {
        Map<String, Identifier> assets = new TreeMap<>();
        Map<String, Map<String, Identifier>> layers = new TreeMap<>();
        Textures textures = this.textures();

        for (Identifier jem : this.manager.findResources(CEM, (id) -> isMinecraft(id) && id.getPath().endsWith(".jem")).keySet())
        {
            String model = jem.getPath().substring(CEM.length() + 1, jem.getPath().length() - 4);
            String name = model.substring(model.lastIndexOf('/') + 1);
            CemNames.Layer layer = CemNames.layer(name);
            String folder = FOLDER + (layer == null ? model : model.substring(0, model.length() - name.length()) + layer.base()) + "/";
            String subfolder = layer == null ? "" : "textures/" + layer.name() + "/";
            Map<String, Identifier> own = new TreeMap<>();

            own.put(folder + name + ".jem", jem);

            this.collectParts(jem, folder, own);

            Identifier texture = this.resolveTexture(textures, name);

            if (texture != null)
            {
                own.put(folder + subfolder + TEXTURE, texture);

                for (Identifier alternative : alternatives(textures, texture))
                {
                    own.put(folder + subfolder + fileName(alternative) + ".png", alternative);
                }
            }

            assets.putAll(own);

            if (layer != null)
            {
                layers.computeIfAbsent(folder, (key) -> new TreeMap<>()).putAll(own);
            }
        }

        this.dressTheYoung(assets, layers);

        this.assets = assets;
    }

    private void dressTheYoung(Map<String, Identifier> assets, Map<String, Map<String, Identifier>> layers)
    {
        for (Map.Entry<String, Map<String, Identifier>> layer : layers.entrySet())
        {
            String folder = layer.getKey();
            String name = folder.substring(folder.lastIndexOf('/', folder.length() - 2) + 1, folder.length() - 1);
            String babyFolder = folder.substring(0, folder.length() - 1) + BABY + "/";

            if (!assets.containsKey(babyFolder + name + BABY + ".jem"))
            {
                continue;
            }

            for (Map.Entry<String, Identifier> asset : layer.getValue().entrySet())
            {
                assets.putIfAbsent(babyFolder + asset.getKey().substring(folder.length()), asset.getValue());
            }
        }
    }

    private void collectParts(Identifier jem, String folder, Map<String, Identifier> assets)
    {
        Set<String> visited = new HashSet<>();
        Set<String> queue = new HashSet<>(this.references(jem));

        while (!queue.isEmpty())
        {
            String reference = queue.iterator().next();

            queue.remove(reference);

            if (!visited.add(reference))
            {
                continue;
            }

            Identifier part = this.resolve(jem, reference);

            if (part == null)
            {
                continue;
            }

            assets.put(folder + reference.substring(reference.lastIndexOf('/') + 1), part);

            queue.addAll(this.references(part));
        }
    }

    private Set<String> references(Identifier id)
    {
        Set<String> references = new HashSet<>();

        try (InputStream stream = this.open(id))
        {
            if (stream == null)
            {
                return references;
            }

            collectReferences(JsonParser.parseString(IOUtils.readText(stream)), references);
        }
        catch (Exception e)
        {
            System.err.println("CEM model " + id + " could not be read for its part models: " + e);
        }

        return references;
    }

    private static void collectReferences(JsonElement element, Set<String> references)
    {
        if (element instanceof JsonObject object)
        {
            for (Map.Entry<String, JsonElement> entry : object.entrySet())
            {
                if (entry.getKey().equals("model") && entry.getValue().isJsonPrimitive())
                {
                    references.add(entry.getValue().getAsString());
                }
                else
                {
                    collectReferences(entry.getValue(), references);
                }
            }
        }
        else if (element instanceof JsonArray array)
        {
            for (JsonElement child : array)
            {
                collectReferences(child, references);
            }
        }
    }

    private Identifier resolve(Identifier jem, String reference)
    {
        String path = jem.getPath();
        String beside = path.substring(0, path.lastIndexOf('/') + 1) + reference;

        for (String candidate : new String[] {beside, CEM + "/" + reference})
        {
            Identifier id = tryIdentifier(candidate);

            if (id != null && this.manager.getResource(id).isPresent())
            {
                return id;
            }
        }

        return null;
    }

    private static final class Textures
    {
        final Map<String, Identifier> byPath = new LinkedHashMap<>();

        final Map<String, List<Identifier>> byName = new LinkedHashMap<>();
        final Map<String, List<Identifier>> byFolder = new LinkedHashMap<>();
    }

    private static final String[] PREFIXES = {"cold_", "warm_"};

    private static final String EMISSIVE = "_e";

    private static final String BABY = "_baby";

    private static final String[] LAYERS = {
        "_outer", "_saddle", "_armor", "_decor", "_patch", "_collar", "_wool", "_charge",
        "_undercoat", "_harness", "_ropes", "_big", "_medium", "_small", "_pattern_a", "_pattern_b",
        "_a", "_b", "_left", "_right", "_layer"
    };

    private static final Map<String, String> ALIASES = Map.ofEntries(
        Map.entry("bogged_outer", "skeleton/bogged_overlay.png"),
        Map.entry("chest", "chest/normal.png"),
        Map.entry("chest_large", "chest/normal_left.png"),
        Map.entry("chest_raft", "chest_boat/bamboo.png"),
        Map.entry("drowned_outer", "zombie/drowned_outer_layer.png"),
        Map.entry("ender_chest", "chest/ender.png"),
        Map.entry("trapped_chest", "chest/trapped.png"),
        Map.entry("trapped_chest_large", "chest/trapped_left.png"),
        Map.entry("elder_guardian", "guardian_elder.png"),
        Map.entry("giant", "zombie/zombie.png"),
        Map.entry("horse_armor", "horse/armor/horse_armor_iron.png"),
        Map.entry("llama_decor", "llama/decor/white.png"),
        Map.entry("magma_cube", "slime/magmacube.png"),
        Map.entry("mooshroom", "cow/red_mooshroom.png"),
        Map.entry("player", "player/wide/steve.png"),
        Map.entry("player_slim", "player/slim/steve.png"),
        Map.entry("puffer_fish", "fish/pufferfish.png"),
        Map.entry("raft", "boat/bamboo.png"),
        Map.entry("sheep_wool", "sheep/sheep_fur.png"),
        Map.entry("shulker_box", "shulker/shulker.png"),
        Map.entry("skeleton_horse", "horse/horse_skeleton.png"),
        Map.entry("stray_outer", "skeleton/stray_overlay.png"),
        Map.entry("trader_llama", "llama/creamy.png"),
        Map.entry("trader_llama_decor", "llama/decor/trader_llama.png"),
        Map.entry("tropical_fish", "fish/tropical_a.png"),
        Map.entry("zombie_horse", "horse/horse_zombie.png")
    );

    private Textures textures()
    {
        Textures textures = new Textures();

        for (Identifier id : new TreeMap<>(this.manager.findResources(TEXTURES, (l) -> isMinecraft(l) && l.getPath().endsWith(".png"))).keySet())
        {
            String path = id.getPath().substring(TEXTURES.length() + 1);
            String name = path.substring(path.lastIndexOf('/') + 1, path.length() - 4);

            textures.byPath.putIfAbsent(path, id);
            textures.byName.computeIfAbsent(name, (k) -> new ArrayList<>()).add(id);

            for (int slash = path.indexOf('/'); slash >= 0; slash = path.indexOf('/', slash + 1))
            {
                textures.byFolder.computeIfAbsent(path.substring(0, slash), (k) -> new ArrayList<>()).add(id);
            }
        }

        return textures;
    }

    private Identifier resolveTexture(Textures textures, String entity)
    {
        Collection<String> names = variants(entity);

        for (String name : names)
        {
            Identifier id = textures.byPath.get(ALIASES.getOrDefault(name, ""));

            if (id != null)
            {
                return id;
            }
        }

        for (String name : names)
        {
            Identifier id = pickByName(textures, name);

            if (id != null)
            {
                return id;
            }
        }

        for (String name : names)
        {
            Identifier id = pickFromFolder(textures, name);

            if (id != null)
            {
                return id;
            }
        }

        return null;
    }

    private static Identifier pickByName(Textures textures, String name)
    {
        List<Identifier> all = textures.byName.get(name);

        if (all == null)
        {
            return null;
        }

        for (Identifier id : all)
        {
            if (folderName(id).equals(name))
            {
                return id;
            }
        }

        for (Identifier id : all)
        {
            if (folderName(id).isEmpty())
            {
                return id;
            }
        }

        return all.get(0);
    }

    private static String folderName(Identifier id)
    {
        String path = id.getPath().substring(TEXTURES.length() + 1);
        int slash = path.lastIndexOf('/');

        return slash < 0 ? "" : path.substring(path.lastIndexOf('/', slash - 1) + 1, slash);
    }

    private static Collection<String> variants(String entity)
    {
        Set<String> names = new LinkedHashSet<>();
        String name = entity;

        names.add(name);
        names.add(name = stripDigits(name.replace(BABY, "")));

        for (String prefix : PREFIXES)
        {
            if (name.startsWith(prefix))
            {
                names.add(name = name.substring(prefix.length()));
            }
        }

        for (String shorter = peel(name); shorter != null; shorter = peel(name))
        {
            names.add(name = shorter);
        }

        if (name.endsWith("_minecart"))
        {
            names.add("minecart");
        }

        return names;
    }

    private static String peel(String name)
    {
        for (String suffix : LAYERS)
        {
            if (name.endsWith(suffix) && name.length() > suffix.length())
            {
                return stripDigits(name.substring(0, name.length() - suffix.length()));
            }
        }

        return name.startsWith("head_") ? name.substring(5) : null;
    }

    private static List<Identifier> alternatives(Textures textures, Identifier texture)
    {
        String path = texture.getPath().substring(TEXTURES.length() + 1);
        int slash = path.lastIndexOf('/');

        if (slash < 0)
        {
            return Collections.emptyList();
        }

        List<Identifier> alternatives = new ArrayList<>();

        for (Identifier id : direct(textures, path.substring(0, slash)))
        {
            String name = fileName(id);

            if (!id.equals(texture) && !isLayer(name) && !name.endsWith(EMISSIVE))
            {
                alternatives.add(id);
            }
        }

        return alternatives;
    }

    private static Identifier pickFromFolder(Textures textures, String folder)
    {
        List<Identifier> all = textures.byFolder.get(folder);

        if (all == null)
        {
            return null;
        }

        List<Identifier> direct = direct(textures, folder);
        List<Identifier> pool = direct.isEmpty() ? all : direct;
        String name = folder.substring(folder.lastIndexOf('/') + 1);

        for (Identifier id : pool)
        {
            if (fileName(id).equals(name))
            {
                return id;
            }
        }

        for (Identifier id : pool)
        {
            String file = fileName(id);

            if (file.startsWith(name) && !isLayer(file))
            {
                return id;
            }
        }

        return pool.get(0);
    }

    private static List<Identifier> direct(Textures textures, String folder)
    {
        List<Identifier> direct = new ArrayList<>();
        List<Identifier> all = textures.byFolder.get(folder);

        if (all == null)
        {
            return direct;
        }

        int depth = folder.length() - folder.replace("/", "").length();

        for (Identifier id : all)
        {
            String path = id.getPath().substring(TEXTURES.length() + 1);

            if (path.length() - path.replace("/", "").length() == depth + 1)
            {
                direct.add(id);
            }
        }

        return direct;
    }

    private static String fileName(Identifier id)
    {
        String path = id.getPath();

        return path.substring(path.lastIndexOf('/') + 1, path.length() - 4);
    }

    private static boolean isLayer(String name)
    {
        for (String suffix : LAYERS)
        {
            if (name.endsWith(suffix))
            {
                return true;
            }
        }

        return false;
    }

    private static String stripDigits(String name)
    {
        int end = name.length();

        while (end > 0 && Character.isDigit(name.charAt(end - 1)))
        {
            end -= 1;
        }

        return name.substring(0, end);
    }

    private static boolean isMinecraft(Identifier id)
    {
        return id.getNamespace().equals("minecraft");
    }

    private static Identifier tryIdentifier(String path)
    {
        try
        {
            return Ids.of("minecraft", path);
        }
        catch (Exception e)
        {
            return null;
        }
    }

    private InputStream open(Identifier id) throws IOException
    {
        Optional<Resource> resource = this.manager.getResource(id);

        return resource.isPresent() ? resource.get().getInputStream() : null;
    }

    @Override
    public String getPrefix()
    {
        return Link.ASSETS;
    }

    @Override
    public boolean hasAsset(Link link)
    {
        return this.assets.containsKey(link.path);
    }

    @Override
    public InputStream getAsset(Link link) throws IOException
    {
        Identifier id = this.assets.get(link.path);

        return id == null ? null : this.open(id);
    }

    @Override
    public File getFile(Link link)
    {
        return null;
    }

    @Override
    public Link getLink(File file)
    {
        return null;
    }

    @Override
    public void getLinksFromPath(Collection<Link> links, Link link, boolean recursive)
    {
        String path = link.path.isEmpty() || link.path.equals("/") ? "" : link.path.endsWith("/") ? link.path : link.path + "/";

        if (!path.isEmpty() && !FOLDER.startsWith(path) && !path.startsWith(FOLDER))
        {
            return;
        }

        for (String asset : this.assets.keySet())
        {
            if (!asset.startsWith(path))
            {
                continue;
            }

            String rest = asset.substring(path.length());
            int slash = rest.indexOf('/');

            if (slash < 0)
            {
                links.add(Link.assets(asset));
            }
            else if (recursive)
            {
                links.add(Link.assets(asset));
                links.add(Link.assets(path + rest.substring(0, slash) + "/"));
            }
            else
            {
                links.add(Link.assets(path + rest.substring(0, slash) + "/"));
            }
        }
    }
}
