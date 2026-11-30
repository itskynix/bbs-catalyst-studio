package mchorse.bbs_mod.nav;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class NavigationNetworks
{
    private static final long RESCAN_TICKS = 200L;

    private static class Entry
    {
        String text = "";
        long scanned = 0L;
        NavGrid grid;
    }

    private static final Map<String, Entry> MESHES = new java.util.LinkedHashMap<>();

    private static NavGrid lastVolume;
    private static NavGrid lastNetwork;
    private static NavGrid lastScene;

    private NavigationNetworks()
    {}

    public static Film activeFilm()
    {
        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();
        UIFilmPanel panel = dashboard == null ? null : dashboard.getPanel(UIFilmPanel.class);

        return panel == null ? null : panel.getData();
    }

    private static File file()
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        String name = "world";

        if (mc.getServer() != null)
        {
            name = mc.getServer().getSaveProperties().getLevelName();
        }
        else if (mc.getCurrentServerEntry() != null)
        {
            name = mc.getCurrentServerEntry().address;
        }

        return new File(new File(BBSMod.getSettingsFolder(), "navigation"), name.replaceAll("[^a-zA-Z0-9._-]", "_") + ".txt");
    }

    public static NavigationNetwork get(Film film)
    {
        if (film != null && !film.navigation.get().isEmpty())
        {
            return NavigationNetwork.fromText(film.navigation.get());
        }

        return NavigationNetwork.fromText(readWorld());
    }

    private static String readWorld()
    {
        try
        {
            File file = file();

            return file.exists() ? new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8) : "";
        }
        catch (Exception e)
        {
            return "";
        }
    }

    public static void save(Film film, NavigationNetwork network)
    {
        if (film != null)
        {
            film.navigation.set(network.toText());

            return;
        }

        writeWorld(network);
    }

    private static void writeWorld(NavigationNetwork network)
    {
        try
        {
            File file = file();

            file.getParentFile().mkdirs();
            Files.write(file.toPath(), network.toText().getBytes(StandardCharsets.UTF_8));
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    public static void update(java.util.function.Consumer<NavigationNetwork> change)
    {
        Film film = activeFilm();

        if (film != null)
        {
            NavigationNetwork network = NavigationNetwork.fromText(film.navigation.get());

            change.accept(network);
            film.navigation.set(network.toText());
        }

        NavigationNetwork world = NavigationNetwork.fromText(readWorld());

        change.accept(world);
        writeWorld(world);

        invalidate();
        AiSimulation.invalidate();
        ModelBlockAi.reset();
    }

    public static NavigationNetwork sceneNetwork(Film film)
    {
        return NavigationNetwork.fromText(sceneText(film));
    }

    private static String sceneText(Film film)
    {
        java.util.LinkedHashSet<String> lines = new java.util.LinkedHashSet<>();
        Film editor = activeFilm();

        for (String text : new String[] {film == null ? "" : film.navigation.get(), editor == null || editor == film ? "" : editor.navigation.get(), readWorldCached()})
        {
            for (String line : text.split("\n"))
            {
                if (!line.isBlank())
                {
                    lines.add(line.trim());
                }
            }
        }

        return String.join("\n", lines);
    }

    public static NavGrid grid(Film film)
    {
        ClientWorld world = MinecraftClient.getInstance().world;

        if (world == null)
        {
            return null;
        }

        String text = sceneText(film);

        if (text.isEmpty())
        {
            return null;
        }

        Entry entry = MESHES.get(text);
        long now = world.getTime();

        if (entry != null && entry.grid != null && now - entry.scanned < RESCAN_TICKS && now >= entry.scanned)
        {
            return entry.grid;
        }

        if (entry == null)
        {
            entry = new Entry();
            entry.text = text;
            MESHES.put(text, entry);

            while (MESHES.size() > 4)
            {
                MESHES.remove(MESHES.keySet().iterator().next());
            }
        }

        entry.scanned = now;
        entry.grid = build(world, NavigationNetwork.fromText(text));

        return entry.grid;
    }

    private static String cachedWorldText = "";
    private static long cachedWorldRead = 0L;

    private static String readWorldCached()
    {
        long now = System.currentTimeMillis();

        if (now - cachedWorldRead > 2000L)
        {
            cachedWorldText = readWorld();
            cachedWorldRead = now;
        }

        return cachedWorldText;
    }

    public static void invalidate()
    {
        cachedWorldRead = 0L;
        MESHES.clear();
        lastScene = null;
    }

    private static NavGrid build(ClientWorld world, NavigationNetwork network)
    {
        List<NavGrid> grids = new ArrayList<>();

        for (NavigationNetwork.Box box : network.boxes)
        {
            grids.add(NavGrid.build(world, box.x(), box.y() - 1, box.z(), box.sx(), box.sy() + 1, box.sz(), 0.3F, 1.8F, 1F));
        }

        if (!network.path.isEmpty())
        {
            grids.add(NavGrid.buildFromBlocks(world, network.path, 1.8F, 1F));
        }

        return grids.isEmpty() ? null : NavGrid.merge(grids);
    }

    public static NavGrid scene(Film film, NavGrid volume)
    {
        NavGrid network = grid(film);

        if (network == null || network.getNodes().isEmpty())
        {
            return volume;
        }

        if (volume == null || volume.getNodes().isEmpty())
        {
            return network;
        }

        if (volume != lastVolume || network != lastNetwork || lastScene == null)
        {
            lastScene = NavGrid.merge(List.of(volume, network));
            lastVolume = volume;
            lastNetwork = network;
        }

        return lastScene;
    }
}
