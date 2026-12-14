package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.types.SwipeActionClip;
import mchorse.bbs_mod.actions.types.blocks.BreakBlockActionClip;
import mchorse.bbs_mod.actions.types.blocks.PlaceBlockActionClip;
import mchorse.bbs_mod.actions.types.chat.CommandActionClip;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class CineWorldActions
{
    public static final String PREFIX = "ai:";
    private static final int MAX_BLOCKS = 512;

    private CineWorldActions()
    {}

    public static void apply(Replay replay, CineItemCatalog.Action action, float tick)
    {
        if (replay == null)
        {
            throw new IllegalArgumentException("Select a replay before using world commands.");
        }

        Map<String, String> o = action.options();
        double[] v = action.values();

        switch (action.kind())
        {
            case "world:break" ->
            {
                int ticks = Math.max(2, (int) Math.round(v.length >= 4 ? v[3] : number(o.get("ticks"), 20)));
                breakBlock(replay, tick, block(replay, tick, v[0], v[1], v[2]), ticks, isTrue(o.get("drop")), isTrue(o.getOrDefault("swing", "false")));
            }
            case "world:place" -> fill(replay, tick, blockState(action.value()), v[0], v[1], v[2], v[0], v[1], v[2], 1, o);
            case "world:fill" ->
            {
                int ticks = (int) Math.round(v.length >= 7 ? v[6] : number(o.get("ticks"), 20));
                fill(replay, tick, blockState(action.value()), v[0], v[1], v[2], v[3], v[4], v[5], Math.max(0, ticks), o);
            }
            case "world:sound" -> sound(replay, tick, action.value(), v.length >= 1 ? v[0] : 1D, v.length >= 2 ? v[1] : 1D);
            case "world:time" -> command(replay, tick, "time set " + timeValue(action.value()));
            case "world:weather" -> command(replay, tick, "weather " + weatherValue(action.value()));
            case "world:atmosphere" -> atmosphere(replay, tick, action.value());
            case "world:command" -> command(replay, tick, action.value().startsWith("/") ? action.value().substring(1) : action.value());
            default -> throw new IllegalArgumentException("Unknown world command '" + action.kind() + "'.");
        }
    }

    public static int span(CineItemCatalog.Action action)
    {
        double[] v = action.values();

        return switch (action.kind())
        {
            case "world:break" -> (int) Math.round(v.length >= 4 ? v[3] : number(action.options().get("ticks"), 20)) + 1;
            case "world:fill" -> (int) Math.round(v.length >= 7 ? v[6] : number(action.options().get("ticks"), 20)) + 1;
            default -> 1;
        };
    }

    private static BlockPos block(Replay replay, float tick, double x, double y, double z)
    {
        double[] p = CineMovementEngine.position(replay, tick);
        double yaw = Math.toRadians(p[3]);
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double rx = -Math.cos(yaw);
        double rz = -Math.sin(yaw);
        double wx = p[0] + rx * x + fx * z;
        double wz = p[2] + rz * x + fz * z;

        return BlockPos.ofFloored(wx, Math.floor(p[1] + 0.01D) + y, wz);
    }

    private static void breakBlock(Replay replay, float tick, BlockPos pos, int ticks, boolean drop, boolean swing)
    {
        World world = CineWorldScanner.world();
        BlockState state = world == null ? Blocks.STONE.getDefaultState() : world.getBlockState(pos);
        String hit = soundId(state, "hit");
        List<Clip> clips = new ArrayList<>();

        for (int stage = 0; stage < 10; stage++)
        {
            float at = tick + ticks * stage / 10F;
            BreakBlockActionClip crack = create("break_block");

            crack.x.set(pos.getX());
            crack.y.set(pos.getY());
            crack.z.set(pos.getZ());
            crack.progress.set(stage);
            clips.add(at(crack, at, "crack " + stage));

            if (stage % 2 == 0)
            {
                clips.add(at(commandClip("playsound " + hit + " block @a " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " 0.7 0.9"), at, "hit sound"));
            }

            if (swing && stage % 3 == 0)
            {
                clips.add(at(create("swipe"), at, "swing"));
            }
        }

        PlaceBlockActionClip air = create("place_block");

        air.x.set(pos.getX());
        air.y.set(pos.getY());
        air.z.set(pos.getZ());
        air.state.set(Blocks.AIR.getDefaultState());
        air.drop.set(drop);
        clips.add(at(air, tick + ticks, "break"));

        BreakBlockActionClip clear = create("break_block");

        clear.x.set(pos.getX());
        clear.y.set(pos.getY());
        clear.z.set(pos.getZ());
        clear.progress.set(-1);
        clips.add(at(clear, tick + ticks, "crack clear"));

        add(replay, clips);
    }

    private static void fill(Replay replay, float tick, BlockState state, double x1, double y1, double z1, double x2, double y2, double z2, int ticks, Map<String, String> o)
    {
        List<BlockPos> positions = new ArrayList<>();

        for (double x = Math.min(x1, x2); x <= Math.max(x1, x2) + 0.001; x++)
        {
            for (double y = Math.min(y1, y2); y <= Math.max(y1, y2) + 0.001; y++)
            {
                for (double z = Math.min(z1, z2); z <= Math.max(z1, z2) + 0.001; z++)
                {
                    BlockPos pos = block(replay, tick, x, y, z);

                    if (!positions.contains(pos)) positions.add(pos);
                }
            }
        }

        if (positions.size() > MAX_BLOCKS)
        {
            throw new IllegalArgumentException("Too many blocks (" + positions.size() + "), the limit is " + MAX_BLOCKS + ".");
        }

        boolean breaking = state.isAir();
        double[] actor = CineMovementEngine.position(replay, tick);

        positions.sort(Comparator.<BlockPos>comparingInt((p) -> breaking ? -p.getY() : p.getY())
            .thenComparingDouble((p) -> p.getSquaredDistance(actor[0], actor[1], actor[2])));

        World world = CineWorldScanner.world();
        boolean sounds = !"false".equalsIgnoreCase(o.get("sound"));
        boolean particles = !"false".equalsIgnoreCase(o.get("particles"));
        List<Clip> clips = new ArrayList<>();
        int n = positions.size();

        for (int i = 0; i < n; i++)
        {
            BlockPos pos = positions.get(i);
            float at = tick + (n <= 1 ? 0 : ticks * i / (float) (n - 1));
            PlaceBlockActionClip place = create("place_block");

            place.x.set(pos.getX());
            place.y.set(pos.getY());
            place.z.set(pos.getZ());
            place.state.set(state);
            place.drop.set(isTrue(o.get("drop")));
            clips.add(at(place, at, breaking ? "break" : "place"));

            if (!breaking)
            {
                String cx = (pos.getX() + 0.5) + " " + (pos.getY() + 0.5) + " " + (pos.getZ() + 0.5);

                if (sounds && (n < 40 || i % 2 == 0))
                {
                    clips.add(at(commandClip("playsound " + soundId(state, "place") + " block @a " + cx + " 0.8 1"), at, "place sound"));
                }

                if (particles)
                {
                    clips.add(at(commandClip("particle minecraft:block " + Registries.BLOCK.getId(state.getBlock()) + " " + cx + " 0.3 0.3 0.3 0 8"), at, "place dust"));
                }
            }
            else if (world != null && world.getBlockState(pos).isAir())
            {
                clips.remove(clips.size() - 1);
            }
        }

        add(replay, clips);
    }

    public static BlockState blockState(String id)
    {
        String name = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);

        if (name.isEmpty() || name.equals("air") || name.equals("minecraft:air") || name.equals("hava") || name.equals("none"))
        {
            return Blocks.AIR.getDefaultState();
        }

        Identifier identifier = Ids.of(name.contains(":") ? name : "minecraft:" + name.replace(' ', '_'));

        if (!Registries.BLOCK.containsId(identifier))
        {
            throw new IllegalArgumentException("Unknown block '" + id + "' (use ids like stone, oak_planks, minecraft:glass).");
        }

        Block block = Registries.BLOCK.get(identifier);

        return block.getDefaultState();
    }

    private static String soundId(BlockState state, String kind)
    {
        try
        {
            var group = state.getSoundGroup();
            var event = kind.equals("hit") ? group.getHitSound() : kind.equals("place") ? group.getPlaceSound() : group.getBreakSound();

            return event.getId().toString();
        }
        catch (Throwable e)
        {
            return kind.equals("place") ? "minecraft:block.stone.place" : "minecraft:block.stone.hit";
        }
    }

    public static void sound(Replay replay, float tick, String id, double volume, double pitch)
    {
        String name = id.trim().toLowerCase(Locale.ROOT);
        Identifier identifier = Ids.of(name.contains(":") ? name : "minecraft:" + name);

        if (!Registries.SOUND_EVENT.containsId(identifier))
        {
            throw new IllegalArgumentException("Unknown sound '" + id + "'. " + soundSuggestions(name));
        }

        command(replay, tick, "playsound " + identifier + " master @a ~ ~1 ~ " + fmt(volume) + " " + fmt(pitch));
    }

    private static String soundSuggestions(String query)
    {
        String q = query.replace("minecraft:", "");
        List<String> close = new ArrayList<>();

        for (Identifier id : Registries.SOUND_EVENT.getIds())
        {
            String path = id.getPath();
            String[] words = q.split("[._]");

            if (words.length > 0 && path.contains(words[words.length - 1]))
            {
                close.add(id.toString());
            }

            if (close.size() >= 10) break;
        }

        return close.isEmpty() ? "Examples: entity.player.levelup, block.stone.break, entity.generic.eat, item.armor.equip_generic." : "Did you mean: " + String.join(", ", close) + "?";
    }

    public static String timeValue(String value)
    {
        String v = value.trim().toLowerCase(Locale.ROOT);

        return switch (v)
        {
            case "day", "gun", "gündüz", "gunduz", "morning", "sabah" -> "1000";
            case "noon", "ogle", "öğle" -> "6000";
            case "sunset", "aksam", "akşam", "gunbatimi", "günbatımı", "dusk" -> "12500";
            case "night", "gece" -> "14500";
            case "midnight", "geceyarisi", "gece yarısı" -> "18000";
            case "sunrise", "dawn", "safak", "şafak" -> "23200";
            default ->
            {
                try
                {
                    yield String.valueOf((long) Double.parseDouble(v));
                }
                catch (NumberFormatException e)
                {
                    throw new IllegalArgumentException("time expects day, noon, sunset, night, midnight, sunrise or ticks (0..24000).");
                }
            }
        };
    }

    public static String weatherValue(String value)
    {
        String v = value.trim().toLowerCase(Locale.ROOT);

        return switch (v)
        {
            case "clear", "sun", "sunny", "acik", "açık", "gunesli", "güneşli" -> "clear";
            case "rain", "yagmur", "yağmur", "rainy" -> "rain";
            case "thunder", "storm", "firtina", "fırtına" -> "thunder";
            default -> throw new IllegalArgumentException("weather expects clear, rain or thunder.");
        };
    }

    private static void atmosphere(Replay replay, float tick, String preset)
    {
        String p = preset.trim().toLowerCase(Locale.ROOT);

        switch (p)
        {
            case "day", "gunduz", "gündüz" -> { command(replay, tick, "time set 1000"); command(replay, tick, "weather clear"); }
            case "sunset", "aksam", "akşam" -> { command(replay, tick, "time set 12500"); command(replay, tick, "weather clear"); }
            case "night", "gece" -> { command(replay, tick, "time set 14500"); command(replay, tick, "weather clear"); }
            case "cave", "dark", "karanlik", "karanlık", "magara", "mağara" -> { command(replay, tick, "time set 18000"); command(replay, tick, "weather clear"); }
            case "storm", "firtina", "fırtına" -> { command(replay, tick, "time set 14000"); command(replay, tick, "weather thunder"); }
            case "rain", "yagmur", "yağmur" -> { command(replay, tick, "time set 7000"); command(replay, tick, "weather rain"); }
            case "dawn", "sunrise", "safak", "şafak" -> { command(replay, tick, "time set 23200"); command(replay, tick, "weather clear"); }
            default -> throw new IllegalArgumentException("atmosphere expects day, sunset, night, cave, storm, rain or dawn.");
        }
    }

    public static void command(Replay replay, float tick, String command)
    {
        add(replay, List.of(at(commandClip(command), tick, command.split(" ")[0])));
    }

    public static long worldTime()
    {
        World world = CineWorldScanner.world();

        return world == null ? 6000L : Math.floorMod(world.getTimeOfDay(), 24000L);
    }

    private static CommandActionClip commandClip(String command)
    {
        CommandActionClip clip = create("command");

        clip.command.set(command);

        return clip;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Clip> T create(String id)
    {
        Clip clip = BBSMod.getFactoryActionClips().create(Link.bbs(id));

        if (clip == null)
        {
            throw new IllegalArgumentException("Action clip '" + id + "' is unavailable.");
        }

        return (T) clip;
    }

    private static Clip at(Clip clip, float tick, String title)
    {
        clip.tick.set(Math.max(0, Math.round(tick)));
        clip.duration.set(1);
        clip.title.set(PREFIX + title);

        return clip;
    }

    private static void add(Replay replay, List<Clip> clips)
    {
        BaseValue.edit(replay, (v) ->
        {
            for (Clip clip : clips)
            {
                clip.layer.set(replay.actions.findFreeLayer(clip));
                replay.actions.addClip(clip);
            }
        });
    }

    public static void clear(Replay replay, float from, float to)
    {
        if (replay == null) return;

        BaseValue.edit(replay, (v) ->
        {
            for (Clip clip : List.copyOf(replay.actions.get()))
            {
                int start = clip.tick.get();

                if (clip.title.get().startsWith(PREFIX) && start >= from - 0.001F && start <= to + 0.001F)
                {
                    replay.actions.remove(clip);
                }
            }
        });
    }

    private static boolean isTrue(String value)
    {
        return value != null && (value.equalsIgnoreCase("true") || value.equals("1") || value.equalsIgnoreCase("yes") || value.equalsIgnoreCase("evet"));
    }

    private static double number(String value, double fallback)
    {
        if (value == null) return fallback;

        try
        {
            return Double.parseDouble(value.trim());
        }
        catch (NumberFormatException e)
        {
            return fallback;
        }
    }

    private static String fmt(double value)
    {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
