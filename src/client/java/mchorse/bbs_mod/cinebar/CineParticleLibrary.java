package mchorse.bbs_mod.cinebar;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.renderers.ParticleFormRenderer;
import mchorse.bbs_mod.utils.Ids;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class CineParticleLibrary
{
    public static final List<String> BUNDLED = List.of("default_placeholder", "cine_sparkle", "cine_dust", "cine_magic", "cine_star");

    public static final Map<String, String> VANILLA_ARGUMENTS = new LinkedHashMap<>();

    public static final Map<String, String> BBS_OPTIONS = new LinkedHashMap<>();

    public static final Map<String, String> VANILLA_OPTIONS = new LinkedHashMap<>();

    public static final Map<String, String> TIMELINE_OPTIONS = new LinkedHashMap<>();

    private static final Map<String, Preset> PRESETS = new LinkedHashMap<>();
    private static final Map<String, String> DEFAULTS = new LinkedHashMap<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public record Preset(String id, String description, Map<String, String> params)
    {}

    public record Resolved(boolean vanilla, String effect, String args, Map<String, String> options, String label)
    {}

    static
    {
        VANILLA_ARGUMENTS.put("minecraft:dust", "color=\"#RRGGBB\" size=0.5..4 (or args=\"r g b scale\")");
        VANILLA_ARGUMENTS.put("minecraft:dust_color_transition", "color=\"#RRGGBB\" color2=\"#RRGGBB\" size=1");
        VANILLA_ARGUMENTS.put("minecraft:block", "block=\"minecraft:stone\"");
        VANILLA_ARGUMENTS.put("minecraft:block_marker", "block=\"minecraft:barrier\"");
        VANILLA_ARGUMENTS.put("minecraft:falling_dust", "block=\"minecraft:sand\"");
        VANILLA_ARGUMENTS.put("minecraft:item", "item=\"minecraft:apple\"");
        VANILLA_ARGUMENTS.put("minecraft:sculk_charge", "args=\"0.0\" (roll angle)");
        VANILLA_ARGUMENTS.put("minecraft:shriek", "args=\"0\" (delay ticks)");

        BBS_OPTIONS.put("texture", "pixel | any vanilla particle texture name (flame, spark_3, glint, heart, glitter_4, big_smoke_5, soul_2, sga_a, cherry_3, explosion_6, sweep_3, note, bubble, ...) | full link like \"minecraft:textures/block/stone.png\"");
        BBS_OPTIONS.put("color", "start color \"#RRGGBB\" or \"random\"");
        BBS_OPTIONS.put("color2", "end color \"#RRGGBB\" (gradient over particle lifetime)");
        BBS_OPTIONS.put("fade", "true/false, fade alpha to 0 at the end (default true)");
        BBS_OPTIONS.put("alpha", "start opacity 0..1");
        BBS_OPTIONS.put("size", "start size in blocks, number or range \"0.05..0.2\"");
        BBS_OPTIONS.put("size2", "end size in blocks (default 0 = shrink away)");
        BBS_OPTIONS.put("stretch", "height multiplier of the quad (rain streaks, slashes)");
        BBS_OPTIONS.put("life", "particle lifetime in seconds, number or range \"0.5..1.5\"");
        BBS_OPTIONS.put("rate", "particles per second (continuous emitter)");
        BBS_OPTIONS.put("max", "max particles alive at once");
        BBS_OPTIONS.put("burst", "true = spawn count particles once at the trigger tick");
        BBS_OPTIONS.put("count", "particles per burst");
        BBS_OPTIONS.put("shape", "sphere | disc | box | point");
        BBS_OPTIONS.put("radius", "sphere/disc radius in blocks");
        BBS_OPTIONS.put("box", "box half size \"x,y,z\"");
        BBS_OPTIONS.put("normal", "disc plane normal \"x,y,z\" (default 0,1,0 = flat ring)");
        BBS_OPTIONS.put("surface", "true = spawn only on the shape surface");
        BBS_OPTIONS.put("direction", "outwards | inwards | up | down | \"x,y,z\"");
        BBS_OPTIONS.put("offset", "emitter shape offset \"x,y,z\" in blocks");
        BBS_OPTIONS.put("speed", "initial speed blocks/second, number or range");
        BBS_OPTIONS.put("gravity", "downward acceleration (negative rises)");
        BBS_OPTIONS.put("accel", "acceleration vector \"x,y,z\" (overrides gravity)");
        BBS_OPTIONS.put("drag", "air drag (0 = none, 2..5 = quickly slows down)");
        BBS_OPTIONS.put("spin", "rotation speed in degrees/second, number or range");
        BBS_OPTIONS.put("world", "true = particles stay in the world (trails, footprints); false = follow the bone");
        BBS_OPTIONS.put("collide", "true = particles collide with blocks");
        BBS_OPTIONS.put("bounce", "bounciness 0..1 when collide=true");
        BBS_OPTIONS.put("expire", "true = particles die when they hit a block");
        BBS_OPTIONS.put("light", "true = darkened by world lighting, false = glowing (default)");
        BBS_OPTIONS.put("facing", "rotate_xyz | rotate_y | lookat_xyz | lookat_y | direction_x | direction_y | direction_z");
        BBS_OPTIONS.put("material", "blend | alpha | opaque");
        BBS_OPTIONS.put("active", "emitter cycle length in seconds (looping)");
        BBS_OPTIONS.put("once", "true = emitter runs for 'active' seconds then stops");

        VANILLA_OPTIONS.put("count", "particles per emission (default 2)");
        VANILLA_OPTIONS.put("speed", "initial velocity (default 0.05)");
        VANILLA_OPTIONS.put("every", "emit every N ticks (default 2)");
        VANILLA_OPTIONS.put("spread", "random direction spread in degrees (or spreadyaw= / spreadpitch=)");
        VANILLA_OPTIONS.put("area", "random spawn area \"x,y,z\" or single number");
        VANILLA_OPTIONS.put("local", "true = area rotates with the bone");
        VANILLA_OPTIONS.put("color / color2 / size", "for minecraft:dust and dust_color_transition");
        VANILLA_OPTIONS.put("block / item", "for minecraft:block, falling_dust, block_marker, item");
        VANILLA_OPTIONS.put("args", "raw /particle arguments");

        TIMELINE_OPTIONS.put("duration", "auto particleStop after N ticks");
        TIMELINE_OPTIONS.put("burst", "true = one shot at the trigger tick (can be triggered again later)");
        TIMELINE_OPTIONS.put("id", "name for particleStop(id) when several effects share a bone");
        TIMELINE_OPTIONS.put("x / y / z", "offset from the bone in blocks (same as the 3 numbers after the bone)");

        DEFAULTS.put("texture", "pixel");
        DEFAULTS.put("material", "blend");
        DEFAULTS.put("color", "#FFFFFF");
        DEFAULTS.put("fade", "true");
        DEFAULTS.put("alpha", "1");
        DEFAULTS.put("size", "0.1");
        DEFAULTS.put("size2", "0");
        DEFAULTS.put("stretch", "1");
        DEFAULTS.put("facing", "rotate_xyz");
        DEFAULTS.put("life", "1");
        DEFAULTS.put("rate", "20");
        DEFAULTS.put("count", "20");
        DEFAULTS.put("burst", "false");
        DEFAULTS.put("active", "1");
        DEFAULTS.put("once", "false");
        DEFAULTS.put("shape", "sphere");
        DEFAULTS.put("radius", "0.2");
        DEFAULTS.put("box", "0.2,0.2,0.2");
        DEFAULTS.put("normal", "0,1,0");
        DEFAULTS.put("surface", "false");
        DEFAULTS.put("direction", "outwards");
        DEFAULTS.put("offset", "0,0,0");
        DEFAULTS.put("speed", "1");
        DEFAULTS.put("gravity", "0");
        DEFAULTS.put("drag", "0");
        DEFAULTS.put("spin", "0");
        DEFAULTS.put("world", "false");
        DEFAULTS.put("collide", "false");
        DEFAULTS.put("bounce", "0.3");
        DEFAULTS.put("expire", "false");
        DEFAULTS.put("light", "false");

        preset("fire", "rising flames", "texture=flame color=#FFFFFF color2=#FF4A00 size=0.12..0.2 size2=0.02 life=0.5..0.9 rate=45 radius=0.15 speed=0.2..0.5 gravity=-1.6 spin=-40..40");
        preset("flame_burst", "one-shot fireball burst", "texture=flame color=#FFF2B0 color2=#FF3300 burst=true count=45 size=0.2..0.3 size2=0 life=0.5..0.8 speed=2..4 drag=3 gravity=-1");
        preset("soul_fire", "blue soul flames", "texture=soul_fire_flame color=#FFFFFF color2=#2FD0FF size=0.12..0.2 size2=0.02 life=0.5..0.9 rate=40 radius=0.15 speed=0.2..0.4 gravity=-1.5");
        preset("embers", "small glowing embers drifting up", "texture=pixel color=#FFD27A color2=#FF3B00 size=0.03..0.05 size2=0 life=1.5..2.5 rate=12 radius=0.3 speed=0.2..0.6 gravity=-0.6 drag=0.5 world=true");
        preset("smoke", "grey smoke column", "texture=big_smoke_3 color=#6A6A6A color2=#2A2A2A alpha=0.8 size=0.25..0.35 size2=0.7 life=1.5..2.5 rate=14 radius=0.15 speed=0.2..0.4 gravity=-0.7 drag=0.6 spin=-30..30 world=true light=true");
        preset("smoke_puff", "quick smoke puff", "texture=big_smoke_6 color=#8A8A8A color2=#404040 burst=true count=18 size=0.3..0.5 size2=0.9 life=0.8..1.4 speed=0.8..1.6 drag=2.5 gravity=-0.4 world=true light=true");
        preset("campfire_smoke", "tall slow campfire smoke", "texture=big_smoke_9 color=#B0B0B0 color2=#505050 alpha=0.7 size=0.4 size2=1.2 life=4..6 rate=3 radius=0.2 direction=up speed=0.4..0.7 drag=0.2 world=true light=true");
        preset("steam", "white steam", "texture=generic_3 color=#FFFFFF alpha=0.6 size=0.15 size2=0.5 life=1..1.6 rate=18 radius=0.1 direction=up speed=0.5..1 drag=1 world=true");
        preset("explosion", "big explosion flash", "texture=explosion_4 color=#FFFFFF color2=#5A5A5A burst=true count=16 radius=0.6 size=0.6..1 size2=1.4 life=0.35..0.6 speed=1..3 drag=4 spin=-60..60 world=true");
        preset("ash", "falling ash", "texture=pixel color=#5C5C5C size=0.03 size2=0.03 fade=true life=3..5 rate=20 shape=box box=2,0.1,2 offset=0,2.5,0 speed=0 gravity=0.3 drag=0.5 world=true light=true");

        preset("sparks", "metal sparks that fall and bounce", "texture=spark_3 color=#FFF7C2 color2=#FF7B00 burst=true count=30 size=0.06 size2=0 life=0.5..1 speed=3..6 gravity=9 collide=true bounce=0.4 world=true");
        preset("spark_trail", "continuous spark stream", "texture=spark_5 color=#FFE9A6 color2=#FF5500 rate=60 size=0.05 size2=0 life=0.3..0.6 speed=1..2.5 gravity=6 world=true");
        preset("crit", "critical hit stars", "texture=critical_hit color=#FFFFFF color2=#FFD24A burst=true count=16 size=0.1..0.15 life=0.4..0.7 speed=2..4 drag=4 world=true");
        preset("hit", "damage hit flash", "texture=damage color=#FFFFFF color2=#FF5050 burst=true count=8 size=0.12 life=0.4 speed=1.5..2.5 drag=4 gravity=2 world=true");
        preset("slash", "single sword slash arc", "texture=sweep_3 color=#FFFFFF burst=true count=1 shape=point size=1.1 size2=1.4 life=0.25 speed=0 facing=rotate_xyz world=true");
        preset("sweep", "wide sweep attack", "texture=sweep_5 color=#E6F2FF burst=true count=1 shape=point size=1.6 size2=1.9 life=0.3 speed=0 world=true");
        preset("shockwave", "flat ring shockwave on the ground", "texture=pixel color=#FFFFFF color2=#A0D8FF shape=disc radius=0.3 surface=true normal=0,1,0 direction=outwards burst=true count=80 size=0.12 size2=0 life=0.5 speed=6 drag=3 world=true");
        preset("ring", "expanding glowing ring", "texture=glow color=#9EE7FF color2=#3A7BFF shape=disc radius=0.2 surface=true burst=true count=60 size=0.15 size2=0 life=0.6 speed=3 drag=2.5 world=true");
        preset("dust", "ground dust kick (follows the bone)", "texture=generic_5 color=#C8B08A color2=#6E5A40 rate=25 radius=0.25 size=0.12..0.2 size2=0.3 life=0.6..1 speed=0.5..1 gravity=2 drag=2 light=true");
        preset("dust_cloud", "dust cloud burst", "texture=big_smoke_4 color=#C2A982 color2=#7A6247 burst=true count=24 radius=0.3 size=0.3..0.5 size2=0.9 life=0.8..1.4 speed=1..2 drag=3 gravity=-0.2 world=true light=true");
        preset("footstep", "small dust puff for footsteps", "texture=generic_6 color=#B79C76 burst=true count=8 radius=0.15 size=0.08..0.14 size2=0.2 life=0.5..0.8 direction=up speed=0.5..1 drag=3 gravity=1.5 world=true light=true");
        preset("landing", "landing impact dust ring", "texture=generic_4 color=#BFA57F color2=#7A6247 shape=disc radius=0.3 direction=outwards burst=true count=30 size=0.12..0.2 size2=0.3 life=0.6..1 speed=2..3.5 drag=3 world=true light=true");
        preset("trail", "glowing trail left in the world", "texture=glow color=#FFFFFF color2=#7FD4FF shape=point rate=80 size=0.12 size2=0 life=0.5 speed=0 world=true");
        preset("speed_lines", "fast motion streaks", "texture=pixel color=#FFFFFF alpha=0.7 shape=sphere radius=0.4 rate=50 size=0.03 stretch=8 size2=0.03 life=0.2 speed=0 facing=lookat_y world=true");

        preset("magic", "purple-blue magic swirl", "texture=glitter_3 color=#C47BFF color2=#3AE0FF rate=40 radius=0.4 size=0.08..0.14 size2=0 life=0.8..1.4 speed=0.3..0.8 gravity=-0.6 spin=90..200");
        preset("magic_burst", "magic explosion", "texture=glitter_5 color=#E2A8FF color2=#4AD2FF burst=true count=60 size=0.1..0.16 size2=0 life=0.8..1.2 speed=2..4 drag=2.5 spin=120 world=true");
        preset("sparkle", "twinkling sparkles", "texture=glint color=#FFFFFF color2=#FFE27A rate=18 radius=0.4 size=0.12..0.2 size2=0 life=0.6..1 speed=0.1 spin=150..250");
        preset("star_burst", "burst of stars", "texture=glint color=#FFFFFF color2=#FFD34A burst=true count=20 size=0.15..0.25 size2=0 life=0.6..1 speed=2..3 drag=2.5 spin=200 world=true");
        preset("enchant", "enchanting glyphs flowing inwards", "texture=sga_k color=#FFFFFF color2=#9E7BFF shape=sphere radius=1.4 surface=true direction=inwards rate=25 size=0.1 size2=0.05 life=0.9 speed=1.4");
        preset("glow_aura", "golden aura around the body", "texture=glow color=#FFE89A color2=#FFB300 shape=sphere radius=0.6 surface=true rate=25 size=0.1..0.16 size2=0 life=0.8..1.2 speed=0.1 gravity=-0.8");
        preset("energy_ball", "glowing energy orb", "texture=glow color=#BFF6FF color2=#2C8CFF shape=sphere radius=0.25 surface=true rate=70 size=0.2 size2=0 life=0.3 speed=0");
        preset("charge", "energy gathering inwards", "texture=spark_1 color=#E6FFFF color2=#33B5FF shape=sphere radius=1.2 surface=true direction=inwards rate=45 size=0.07 size2=0.02 life=0.5 speed=2.4");
        preset("electric", "crackling electricity", "texture=spark_6 color=#E9FFFF color2=#33C8FF rate=50 radius=0.3 size=0.06..0.1 size2=0 life=0.15..0.3 speed=2..4 drag=6");
        preset("teleport", "teleport implosion", "texture=glitter_2 color=#FFFFFF color2=#B05CFF shape=sphere radius=1.3 surface=true direction=inwards burst=true count=60 size=0.1 size2=0 life=0.5 speed=2.6 world=true");
        preset("portal", "purple portal swirl", "texture=spell_3 color=#D9A6FF color2=#5A1E9E shape=sphere radius=0.6 direction=inwards rate=40 size=0.08 size2=0 life=0.8..1.2 speed=0.6 spin=180");
        preset("dark_aura", "dark smoke aura", "texture=spell_5 color=#2A1338 color2=#000000 rate=30 radius=0.5 size=0.15..0.25 size2=0.35 life=1..1.6 speed=0.2 gravity=-0.5 material=blend");
        preset("holy_beam", "light beam going up", "texture=glow color=#FFFFFF color2=#FFF1A8 shape=box box=0.25,0,0.25 direction=up rate=45 size=0.12 size2=0 life=0.6 speed=3..5");
        preset("soul", "floating souls", "texture=soul_3 color=#FFFFFF rate=4 radius=0.5 size=0.2 size2=0.15 life=1.5..2.5 direction=up speed=0.3..0.6 gravity=-0.2");
        preset("sculk", "sculk souls", "texture=sculk_soul_4 color=#FFFFFF rate=5 radius=0.5 size=0.2 size2=0.15 life=1.5..2 direction=up speed=0.3 gravity=-0.2");
        preset("poison", "green poison bubbles", "texture=effect_3 color=#7CFF5A color2=#1F7A10 rate=20 radius=0.4 size=0.1 size2=0 life=0.8..1.3 speed=0.2 gravity=-0.6");

        preset("hearts", "love hearts rising", "texture=heart color=#FFFFFF burst=true count=6 radius=0.3 size=0.15..0.2 size2=0.1 life=1..1.5 direction=up speed=0.5..1 gravity=-0.3 drag=1 world=true");
        preset("heal", "healing hearts and sparkles", "texture=heart color=#FFFFFF rate=6 radius=0.5 size=0.12 size2=0.06 life=1..1.4 direction=up speed=0.6 gravity=-0.5");
        preset("angry", "angry puffs", "texture=angry color=#FFFFFF burst=true count=5 radius=0.3 size=0.18 size2=0.12 life=0.8 direction=up speed=0.6 drag=2 world=true");
        preset("music", "music notes", "texture=note color=random rate=4 radius=0.4 size=0.14 size2=0.1 life=1.2 direction=up speed=0.6 gravity=-0.3 spin=-20..20");
        preset("tears", "falling tear drops", "texture=drip_fall color=#7FC8FF rate=4 radius=0.05 size=0.06 size2=0.06 fade=false life=1 speed=0 gravity=8 collide=true expire=true world=true");
        preset("sweat", "sweat drop burst", "texture=drip_fall color=#A8DDFF burst=true count=3 radius=0.1 size=0.07 size2=0.07 fade=false life=0.8 direction=up speed=1 gravity=6 world=true");

        preset("snow", "snowfall above the actor", "texture=pixel color=#FFFFFF size=0.05 size2=0.05 fade=false life=5..7 rate=40 shape=box box=3,0.1,3 offset=0,4,0 speed=0 gravity=0.4 drag=1 collide=true expire=true world=true");
        preset("rain", "rain streaks", "texture=pixel color=#9FC6FF alpha=0.7 size=0.025 stretch=10 size2=0.025 fade=false facing=lookat_y life=1.2 rate=150 shape=box box=4,0.1,4 offset=0,5,0 speed=0 gravity=25 collide=true expire=true world=true");
        preset("leaves", "falling green leaves", "texture=cherry_3 color=#7BC24A color2=#4E8A2A size=0.12 size2=0.12 fade=false life=4..6 rate=8 shape=box box=2,0.1,2 offset=0,3,0 speed=0 gravity=0.5 drag=1.5 spin=-120..120 world=true light=true");
        preset("cherry", "falling cherry petals", "texture=cherry_5 color=#FFFFFF size=0.12 size2=0.12 fade=false life=4..6 rate=10 shape=box box=2,0.1,2 offset=0,3,0 speed=0 gravity=0.4 drag=1.5 spin=-120..120 world=true light=true");
        preset("bubbles", "rising bubbles", "texture=bubble color=#FFFFFF rate=12 radius=0.3 size=0.08..0.12 size2=0.1 life=1..2 direction=up speed=0.5 gravity=-1.2");
        preset("splash", "water splash", "texture=splash_1 color=#FFFFFF burst=true count=30 radius=0.2 size=0.1 size2=0.05 life=0.6..1 direction=up speed=2..4 gravity=9 world=true");
        preset("fog", "low fog bank", "texture=big_smoke_1 color=#DDE3EA alpha=0.25 size=1.2..1.8 size2=2 life=5..7 rate=3 shape=box box=3,0.2,3 speed=0.1 world=true light=true");
        preset("fireflies", "glowing fireflies", "texture=glow color=#D8FF6A alpha=0.9 size=0.06 size2=0.06 life=3..5 rate=4 shape=box box=3,1.5,3 offset=0,1,0 speed=0.1..0.3 drag=0.5 world=true");

        preset("confetti", "colourful confetti", "texture=pixel color=random fade=false size=0.07 size2=0.07 burst=true count=80 radius=0.3 direction=up speed=4..7 gravity=6 drag=1.5 spin=-300..300 collide=true life=2..3 world=true light=true");
        preset("firework", "firework explosion", "texture=glitter_6 color=random burst=true count=90 shape=sphere radius=0.1 size=0.12 size2=0 life=1..1.6 speed=4..6 drag=2 gravity=1.5 world=true");
        preset("totem", "totem of undying burst", "texture=glitter_7 color=#F4FF8A color2=#3DDC5A burst=true count=60 size=0.12 size2=0 life=1..1.6 speed=3..5 drag=2 gravity=0.5 spin=180 world=true");
        preset("glitter", "falling glitter", "texture=glitter_1 color=random rate=30 radius=0.5 size=0.06 size2=0 life=1..1.5 speed=0.3 gravity=1 spin=200 world=true");
    }

    private CineParticleLibrary()
    {}

    private static void preset(String id, String description, String params)
    {
        PRESETS.put(id, new Preset(id, description, parseOptions(params)));
    }

    public static Map<String, String> parseOptions(String text)
    {
        Map<String, String> options = new LinkedHashMap<>();
        int i = 0;

        while (i < text.length())
        {
            while (i < text.length() && Character.isWhitespace(text.charAt(i))) i++;

            int keyStart = i;

            while (i < text.length() && text.charAt(i) != '=' && !Character.isWhitespace(text.charAt(i))) i++;

            String key = text.substring(keyStart, i).trim();

            if (i >= text.length() || text.charAt(i) != '=')
            {
                if (!key.isEmpty()) options.put(key.toLowerCase(Locale.ROOT), "true");

                continue;
            }

            i++;

            String value;

            if (i < text.length() && (text.charAt(i) == '"' || text.charAt(i) == '\''))
            {
                char quote = text.charAt(i);
                int end = text.indexOf(quote, i + 1);

                end = end < 0 ? text.length() : end;
                value = text.substring(i + 1, end);
                i = end + 1;
            }
            else
            {
                int start = i;

                while (i < text.length() && !Character.isWhitespace(text.charAt(i))) i++;

                value = text.substring(start, i);
            }

            if (!key.isEmpty()) options.put(key.toLowerCase(Locale.ROOT), value);
        }

        return options;
    }

    public static Collection<Preset> presets()
    {
        return PRESETS.values();
    }

    public static Preset preset(String id)
    {
        return PRESETS.get(id.toLowerCase(Locale.ROOT));
    }

    public static List<String> vanillaIds()
    {
        Set<String> ids = new TreeSet<>();

        try
        {
            for (Identifier id : Registries.PARTICLE_TYPE.getIds())
            {
                ids.add(id.toString());
            }
        }
        catch (Throwable e)
        {}

        return new ArrayList<>(ids);
    }

    public static List<String> userEffects()
    {
        Set<String> ids = new TreeSet<>();

        try
        {
            if (BBSModClient.getParticles() != null)
            {
                for (String key : BBSModClient.getParticles().getKeys())
                {
                    if (!key.endsWith("/") && !key.startsWith("cine_gen/") && !key.startsWith("cine_custom") && !key.contains("_ai") && !PRESETS.containsKey(key.replaceFirst("^ai_", "")))
                    {
                        ids.add(key);
                    }
                }
            }
        }
        catch (Throwable e)
        {}

        return new ArrayList<>(ids);
    }

    public static boolean isVanilla(String id)
    {
        try
        {
            return Registries.PARTICLE_TYPE.containsId(Ids.of(id));
        }
        catch (Throwable e)
        {
            return false;
        }
    }

    public static Resolved resolve(String effect, Map<String, String> options)
    {
        String name = effect == null ? "" : effect.trim();
        Map<String, String> opts = new LinkedHashMap<>(options == null ? Map.of() : options);

        if (name.isEmpty())
        {
            throw new IllegalArgumentException("particle needs an effect name. " + suggestions(""));
        }

        String lower = name.toLowerCase(Locale.ROOT);

        if (lower.startsWith("vanilla:"))
        {
            return vanilla("minecraft:" + lower.substring(8), opts);
        }

        if (lower.contains(":") && !lower.startsWith("bbs:"))
        {
            if (isVanilla(lower))
            {
                return vanilla(lower, opts);
            }

            throw new IllegalArgumentException("Unknown particle type '" + name + "'. " + suggestions(lower));
        }

        if (lower.startsWith("bbs:"))
        {
            name = name.substring(4);
            lower = lower.substring(4);
        }

        Map<String, String> schemeOptions = schemeOptions(opts);
        File folder = particlesFolder();

        if (new File(folder, name + ".json").exists() && !PRESETS.containsKey(lower.replaceFirst("^ai_", "")))
        {
            return schemeVariant(name, readJson(new File(folder, name + ".json")), schemeOptions, opts);
        }

        if (BUNDLED.contains(lower))
        {
            installBundled(lower);

            return schemeVariant(lower, readJson(new File(folder, lower + ".json")), schemeOptions, opts);
        }

        String presetId = lower.startsWith("cine_") ? lower.substring(3) : lower;
        Preset preset = PRESETS.get(presetId);

        if (preset != null)
        {
            Map<String, String> params = new LinkedHashMap<>(DEFAULTS);

            params.putAll(preset.params());
            params.putAll(schemeOptions);

            String id = schemeOptions.isEmpty() ? "cine_" + presetId : "cine_" + presetId + "_" + hash(schemeOptions);
            JsonObject json = build(id, params, null, true);

            write(id, json);

            return new Resolved(false, id, "", opts, presetId);
        }

        if (isVanilla("minecraft:" + lower))
        {
            return vanilla("minecraft:" + lower, opts);
        }

        if ((lower.equals("custom") || lower.equals("new")) && !schemeOptions.isEmpty())
        {
            Map<String, String> params = new LinkedHashMap<>(DEFAULTS);

            params.putAll(schemeOptions);

            String id = "cine_custom_" + hash(schemeOptions);

            write(id, build(id, params, null, true));

            return new Resolved(false, id, "", opts, "custom");
        }

        throw new IllegalArgumentException("Particle effect '" + name + "' not found. " + suggestions(lower));
    }

    public static String define(String name, Map<String, String> options)
    {
        String id = sanitize(name);
        Map<String, String> opts = new LinkedHashMap<>(options);
        String base = opts.remove("base");
        Map<String, String> params = new LinkedHashMap<>(DEFAULTS);

        if (base != null)
        {
            Preset preset = PRESETS.get(base.toLowerCase(Locale.ROOT).replaceFirst("^ai_", ""));

            if (preset != null)
            {
                params.putAll(preset.params());
            }
            else
            {
                File file = new File(particlesFolder(), base + ".json");

                if (!file.exists())
                {
                    throw new IllegalArgumentException("particleDef base '" + base + "' not found. " + suggestions(base));
                }

                JsonObject json = readJson(file);

                build(id, schemeOptions(opts), json, false);
                write(id, json);

                return id;
            }
        }

        params.putAll(schemeOptions(opts));
        write(id, build(id, params, null, true));

        return id;
    }

    public static String defineJson(String name, String json)
    {
        String id = sanitize(name);
        JsonElement element;

        try
        {
            element = JsonParser.parseString(json);
        }
        catch (Exception e)
        {
            throw new IllegalArgumentException("particleJson: invalid JSON (" + e.getMessage() + ")");
        }

        if (!element.isJsonObject())
        {
            throw new IllegalArgumentException("particleJson: root must be a JSON object");
        }

        JsonObject root = element.getAsJsonObject();

        if (!root.has("particle_effect"))
        {
            JsonObject effect = root.has("components") ? root : wrapComponents(root);
            JsonObject wrapped = new JsonObject();

            wrapped.addProperty("format_version", "1.10.0");
            wrapped.add("particle_effect", effect);
            root = wrapped;
        }

        JsonObject effect = root.getAsJsonObject("particle_effect");

        ensureDescription(effect, id);
        write(id, root);

        return id;
    }

    private static JsonObject wrapComponents(JsonObject components)
    {
        JsonObject effect = new JsonObject();

        effect.add("components", components);

        return effect;
    }

    private static Resolved schemeVariant(String name, JsonObject json, Map<String, String> schemeOptions, Map<String, String> opts)
    {
        if (schemeOptions.isEmpty())
        {
            return new Resolved(false, name, "", opts, name);
        }

        String id = sanitize(name) + "_ai" + hash(schemeOptions);

        build(id, schemeOptions, json, false);
        write(id, json);

        return new Resolved(false, id, "", opts, name);
    }

    private static Resolved vanilla(String id, Map<String, String> opts)
    {
        String args = opts.getOrDefault("args", "");

        if (args.isEmpty())
        {
            switch (id)
            {
                case "minecraft:dust" ->
                {
                    float[] c = rgb(opts.getOrDefault("color", "#FF0000"));
                    args = f(c[0]) + " " + f(c[1]) + " " + f(c[2]) + " " + opts.getOrDefault("size", "1");
                }
                case "minecraft:dust_color_transition" ->
                {
                    float[] c = rgb(opts.getOrDefault("color", "#FF0000"));
                    float[] c2 = rgb(opts.getOrDefault("color2", "#0000FF"));
                    args = f(c[0]) + " " + f(c[1]) + " " + f(c[2]) + " " + opts.getOrDefault("size", "1") + " " + f(c2[0]) + " " + f(c2[1]) + " " + f(c2[2]);
                }
                case "minecraft:block", "minecraft:block_marker", "minecraft:falling_dust" ->
                    args = withNamespace(opts.getOrDefault("block", "minecraft:stone"));
                case "minecraft:item" -> args = withNamespace(opts.getOrDefault("item", "minecraft:apple"));
                case "minecraft:sculk_charge" -> args = "0.0";
                case "minecraft:shriek" -> args = "0";
                case "minecraft:vibration" -> throw new IllegalArgumentException("minecraft:vibration needs a world target and can't be emitted from a bone; use 'charge' or 'trail' instead.");
                default -> {}
            }
        }

        return new Resolved(true, id, args, opts, id);
    }

    private static Map<String, String> schemeOptions(Map<String, String> opts)
    {
        Map<String, String> result = new LinkedHashMap<>();

        for (Map.Entry<String, String> entry : opts.entrySet())
        {
            if (BBS_OPTIONS.containsKey(entry.getKey()))
            {
                result.put(entry.getKey(), entry.getValue());
            }
        }

        return result;
    }

    private static JsonObject build(String id, Map<String, String> p, JsonObject root, boolean full)
    {
        if (root == null)
        {
            root = new JsonObject();
            root.addProperty("format_version", "1.10.0");
        }

        JsonObject effect = obj(root, "particle_effect");
        JsonObject components = obj(effect, "components");
        Map<String, String> v = new LinkedHashMap<>(DEFAULTS);

        v.putAll(p);
        ensureDescription(effect, id);

        JsonObject render = obj(obj(effect, "description"), "basic_render_parameters");

        if (full || has(p, "texture"))
        {
            render.addProperty("texture", textureLink(v.get("texture")));
        }

        if (full || has(p, "material"))
        {
            String material = v.get("material").toLowerCase(Locale.ROOT);

            render.addProperty("material", material.startsWith("particles_") ? material : "particles_" + material);
        }
        else if (!render.has("material"))
        {
            render.addProperty("material", "particles_blend");
        }

        if (full || has(p, "size", "size2", "stretch", "facing", "texture"))
        {
            JsonObject billboard = full ? new JsonObject() : obj(components, "minecraft:particle_appearance_billboard");
            boolean shrinks = !v.get("size2").equals(v.get("size"));
            String start = range(v.get("size"), 3);
            String end = range(v.get("size2"), 3);
            String size = shrinks ? "(" + start + " + (" + end + " - " + start + ") * variable.particle_age / variable.particle_lifetime)" : start;
            double stretch = number(v.get("stretch"), 1);
            JsonArray sizes = new JsonArray();

            sizes.add(size);
            sizes.add(stretch == 1 ? size : "(" + size + ") * " + f((float) stretch));

            if (full || has(p, "size", "size2", "stretch"))
            {
                billboard.add("size", sizes);
            }

            if (full || has(p, "facing"))
            {
                billboard.addProperty("facing_camera_mode", v.get("facing"));
            }

            if (full || has(p, "texture"))
            {
                JsonObject uv = new JsonObject();

                uv.addProperty("texture_width", 1);
                uv.addProperty("texture_height", 1);
                uv.add("uv", vec(0, 0));
                uv.add("uv_size", vec(1, 1));
                billboard.add("uv", uv);
            }

            components.add("minecraft:particle_appearance_billboard", billboard);
        }

        if (full || has(p, "color", "color2", "fade", "alpha"))
        {
            JsonObject tint = new JsonObject();
            boolean fade = bool(v.get("fade"));
            float alpha = (float) number(v.get("alpha"), 1);
            String color = v.get("color");

            if (color.equalsIgnoreCase("random"))
            {
                JsonArray list = new JsonArray();

                list.add("0.3 + variable.particle_random_1 * 0.7");
                list.add("0.3 + variable.particle_random_2 * 0.7");
                list.add("0.3 + variable.particle_random_3 * 0.7");
                list.add(fade ? f(alpha) + " * (1 - variable.particle_age / variable.particle_lifetime)" : f(alpha));
                tint.add("color", list);
            }
            else
            {
                float[] a = rgb(color);
                float[] b = rgb(v.getOrDefault("color2", color));
                JsonObject gradient = new JsonObject();
                JsonObject wrapper = new JsonObject();

                gradient.add("0.0", rgba(a, alpha));
                gradient.add("1.0", rgba(b, fade ? 0F : alpha));
                wrapper.add("gradient", gradient);
                wrapper.addProperty("interpolant", "variable.particle_age / variable.particle_lifetime");
                tint.add("color", wrapper);
            }

            components.add("minecraft:particle_appearance_tinting", tint);
        }

        if (full || has(p, "life"))
        {
            JsonObject life = new JsonObject();

            life.addProperty("max_lifetime", range(v.get("life"), 1));
            components.add("minecraft:particle_lifetime_expression", life);
        }

        boolean burst = bool(v.get("burst"));

        if (full || has(p, "rate", "max", "burst", "count"))
        {
            components.remove("minecraft:emitter_rate_instant");
            components.remove("minecraft:emitter_rate_steady");

            if (burst)
            {
                JsonObject instant = new JsonObject();

                instant.addProperty("num_particles", (int) number(v.get("count"), 20));
                components.add("minecraft:emitter_rate_instant", instant);
            }
            else
            {
                JsonObject steady = new JsonObject();
                double rate = number(v.get("rate"), 20);
                double max = v.containsKey("max") ? number(v.get("max"), 100) : Math.max(10, rate * maxLife(v.get("life")) * 1.5 + 5);

                steady.addProperty("spawn_rate", rate);
                steady.addProperty("max_particles", Math.min(5000, Math.round(max)));
                components.add("minecraft:emitter_rate_steady", steady);
            }
        }

        if (full || has(p, "active", "once", "burst"))
        {
            components.remove("minecraft:emitter_lifetime_looping");
            components.remove("minecraft:emitter_lifetime_once");
            components.remove("minecraft:emitter_lifetime_expression");

            JsonObject lifetime = new JsonObject();

            if (burst)
            {
                lifetime.addProperty("active_time", 0.05);
                components.add("minecraft:emitter_lifetime_once", lifetime);
            }
            else
            {
                lifetime.addProperty("active_time", number(v.get("active"), 1));
                components.add(bool(v.get("once")) ? "minecraft:emitter_lifetime_once" : "minecraft:emitter_lifetime_looping", lifetime);
            }
        }

        if (full || has(p, "shape", "radius", "box", "normal", "surface", "direction", "offset"))
        {
            String existing = null;

            for (String key : List.of("sphere", "disc", "box", "point", "entity_aabb"))
            {
                if (components.has("minecraft:emitter_shape_" + key))
                {
                    existing = key;
                }
            }

            String shape = has(p, "shape") || existing == null || full ? v.get("shape").toLowerCase(Locale.ROOT) : existing;
            JsonObject old = existing == null ? new JsonObject() : components.getAsJsonObject("minecraft:emitter_shape_" + existing);
            JsonObject json = full ? new JsonObject() : old.deepCopy();

            for (String key : List.of("sphere", "disc", "box", "point", "entity_aabb"))
            {
                components.remove("minecraft:emitter_shape_" + key);
            }

            if (full || has(p, "offset")) json.add("offset", vector(v.get("offset")));
            if ((full || has(p, "radius")) && (shape.equals("sphere") || shape.equals("disc"))) json.addProperty("radius", number(v.get("radius"), 0.2));
            if ((full || has(p, "box")) && shape.equals("box")) json.add("half_dimensions", vector(v.get("box")));
            if ((full || has(p, "normal")) && shape.equals("disc")) json.add("plane_normal", vector(v.get("normal")));
            if ((full || has(p, "surface")) && !shape.equals("point")) json.addProperty("surface_only", bool(v.get("surface")));
            if (full || has(p, "direction"))
            {
                String direction = v.get("direction").toLowerCase(Locale.ROOT);

                switch (direction)
                {
                    case "outwards", "inwards" -> json.addProperty("direction", direction);
                    case "up" -> json.add("direction", vec(0, 1, 0));
                    case "down" -> json.add("direction", vec(0, -1, 0));
                    default -> json.add("direction", vector(direction));
                }
            }

            if (!json.has("offset")) json.add("offset", vec(0, 0, 0));

            components.add("minecraft:emitter_shape_" + (List.of("sphere", "disc", "box", "point", "entity_aabb").contains(shape) ? shape : "sphere"), json);
        }

        if (full || has(p, "speed"))
        {
            components.addProperty("minecraft:particle_initial_speed", range(v.get("speed"), 2));
        }

        if (full || has(p, "gravity", "accel", "drag"))
        {
            JsonObject dynamic = full ? new JsonObject() : obj(components, "minecraft:particle_motion_dynamic");

            if (full || has(p, "gravity", "accel"))
            {
                dynamic.add("linear_acceleration", v.containsKey("accel") ? vector(v.get("accel")) : vec(0, -number(v.get("gravity"), 0), 0));
            }

            if (full || has(p, "drag"))
            {
                dynamic.addProperty("linear_drag_coefficient", number(v.get("drag"), 0));
            }

            components.add("minecraft:particle_motion_dynamic", dynamic);
        }

        if (full || has(p, "spin"))
        {
            JsonObject spin = new JsonObject();

            spin.addProperty("rotation", "variable.particle_random_1 * 360");
            spin.addProperty("rotation_rate", range(v.get("spin"), 4));
            components.add("minecraft:particle_initial_spin", spin);
        }

        if (full || has(p, "world"))
        {
            JsonObject local = new JsonObject();
            boolean world = bool(v.get("world"));

            local.addProperty("position", !world);
            local.addProperty("rotation", !world);
            components.add("minecraft:emitter_local_space", local);
        }

        if (full || has(p, "collide", "bounce", "expire"))
        {
            components.remove("minecraft:particle_motion_collision");

            if (bool(v.get("collide")) || bool(v.get("expire")))
            {
                JsonObject collision = new JsonObject();

                collision.addProperty("enabled", true);
                collision.addProperty("collision_radius", 0.05);
                collision.addProperty("coefficient_of_restitution", number(v.get("bounce"), 0.3));
                collision.addProperty("collision_drag", 2);
                collision.addProperty("expire_on_contact", bool(v.get("expire")));
                components.add("minecraft:particle_motion_collision", collision);
            }
        }

        if (full || has(p, "light"))
        {
            components.remove("minecraft:particle_appearance_lighting");

            if (bool(v.get("light")))
            {
                components.add("minecraft:particle_appearance_lighting", new JsonObject());
            }
        }

        return root;
    }

    private static void ensureDescription(JsonObject effect, String id)
    {
        JsonObject description = obj(effect, "description");
        JsonObject render = obj(description, "basic_render_parameters");

        description.addProperty("identifier", id);

        if (!render.has("material")) render.addProperty("material", "particles_blend");
        if (!render.has("texture")) render.addProperty("texture", textureLink("pixel"));
        if (!effect.has("components")) effect.add("components", new JsonObject());
    }

    public static String textureLink(String texture)
    {
        String t = texture == null ? "pixel" : texture.trim();

        if (t.isEmpty() || t.equals("pixel")) return "assets:textures/pixel.png";
        if (t.contains(":")) return t;
        if (t.endsWith(".png")) t = t.substring(0, t.length() - 4);

        return "minecraft:textures/particle/" + t + ".png";
    }

    public static File particlesFolder()
    {
        return new File(BBSMod.getAssetsFolder(), "particles");
    }

    public static void installBundled(String id)
    {
        File file = new File(particlesFolder(), id + ".json");

        if (file.exists()) return;

        try (InputStream in = CineParticleLibrary.class.getResourceAsStream("/assets/bbs/assets/particles/" + id + ".json"))
        {
            if (in == null) throw new IllegalStateException("bundled resource missing");

            file.getParentFile().mkdirs();
            Files.copy(in, file.toPath());
            ParticleFormRenderer.lastUpdate = System.currentTimeMillis();
        }
        catch (Exception e)
        {
            throw new IllegalArgumentException("Could not install particle '" + id + "': " + e.getMessage());
        }
    }

    private static JsonObject readJson(File file)
    {
        try
        {
            return JsonParser.parseString(Files.readString(file.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
        }
        catch (Exception e)
        {
            throw new IllegalArgumentException("Could not read particle file " + file.getName() + ": " + e.getMessage());
        }
    }

    private static void write(String id, JsonObject json)
    {
        File file = new File(particlesFolder(), id + ".json");
        String text = GSON.toJson(json);

        try
        {
            if (file.exists() && Files.readString(file.toPath(), StandardCharsets.UTF_8).equals(text))
            {
                return;
            }

            file.getParentFile().mkdirs();
            Files.writeString(file.toPath(), text, StandardCharsets.UTF_8);

            ParticleFormRenderer.lastUpdate = System.currentTimeMillis();
        }
        catch (Exception e)
        {
            throw new IllegalArgumentException("Could not write particle '" + id + "': " + e.getMessage());
        }
    }

    public static String suggestions(String query)
    {
        List<String> all = new ArrayList<>(PRESETS.keySet());

        all.addAll(BUNDLED);
        all.addAll(userEffects());

        for (String id : vanillaIds())
        {
            all.add(id);
        }

        String q = query.replace("minecraft:", "");
        List<String> close = new ArrayList<>();

        for (String id : all)
        {
            String plain = id.replace("minecraft:", "");

            if (!q.isEmpty() && (plain.contains(q) || q.contains(plain) || distance(plain, q) <= 2))
            {
                close.add(id);
            }
        }

        if (close.isEmpty())
        {
            return "Try: " + String.join(", ", PRESETS.keySet().stream().limit(20).toList()) + " ... or any vanilla id like minecraft:flame (" + vanillaIds().size() + " types).";
        }

        return "Did you mean: " + String.join(", ", close.stream().limit(12).toList()) + "?";
    }

    private static int distance(String a, String b)
    {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];

        for (int j = 0; j <= b.length(); j++) prev[j] = j;

        for (int i = 1; i <= a.length(); i++)
        {
            cur[0] = i;

            for (int j = 1; j <= b.length(); j++)
            {
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            }

            int[] t = prev;
            prev = cur;
            cur = t;
        }

        return prev[b.length()];
    }

    private static String sanitize(String name)
    {
        String id = name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_/.-]", "_");

        if (id.isEmpty()) throw new IllegalArgumentException("particle name is empty");

        return id;
    }

    private static String hash(Map<String, String> options)
    {
        return Integer.toHexString(new java.util.TreeMap<>(options).toString().hashCode());
    }

    private static String withNamespace(String id)
    {
        return id.contains(":") ? id : "minecraft:" + id;
    }

    private static boolean has(Map<String, String> map, String... keys)
    {
        for (String key : keys)
        {
            if (map.containsKey(key)) return true;
        }

        return false;
    }

    private static JsonObject obj(JsonObject parent, String key)
    {
        if (!parent.has(key) || !parent.get(key).isJsonObject())
        {
            parent.add(key, new JsonObject());
        }

        return parent.getAsJsonObject(key);
    }

    private static JsonArray vec(double... values)
    {
        JsonArray array = new JsonArray();

        for (double value : values) array.add(value);

        return array;
    }

    private static JsonArray vector(String text)
    {
        String[] parts = text.replace("[", "").replace("]", "").split("[,\\s]+");
        JsonArray array = new JsonArray();

        for (int i = 0; i < 3; i++)
        {
            String part = i < parts.length ? parts[i] : parts.length == 1 ? parts[0] : "0";

            try
            {
                array.add(Double.parseDouble(part));
            }
            catch (NumberFormatException e)
            {
                array.add(part);
            }
        }

        return array;
    }

    private static JsonArray rgba(float[] c, float alpha)
    {
        JsonArray array = new JsonArray();

        array.add(c[0]);
        array.add(c[1]);
        array.add(c[2]);
        array.add(alpha);

        return array;
    }

    public static float[] rgb(String hex)
    {
        String h = hex == null ? "" : hex.trim();

        if (h.startsWith("#")) h = h.substring(1);
        if (h.startsWith("0x")) h = h.substring(2);

        try
        {
            if (h.length() == 3)
            {
                h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
            }

            int value = (int) Long.parseLong(h.length() > 6 ? h.substring(0, 6) : h, 16);

            return new float[] {(value >> 16 & 255) / 255F, (value >> 8 & 255) / 255F, (value & 255) / 255F};
        }
        catch (NumberFormatException e)
        {
            Integer named = NAMED_COLORS.get(hex.trim().toLowerCase(Locale.ROOT));

            if (named != null)
            {
                return new float[] {(named >> 16 & 255) / 255F, (named >> 8 & 255) / 255F, (named & 255) / 255F};
            }

            throw new IllegalArgumentException("Invalid color '" + hex + "' (use #RRGGBB)");
        }
    }

    private static final Map<String, Integer> NAMED_COLORS = Map.ofEntries(
        Map.entry("white", 0xFFFFFF), Map.entry("black", 0x000000), Map.entry("red", 0xFF3030), Map.entry("green", 0x40D040),
        Map.entry("blue", 0x3070FF), Map.entry("yellow", 0xFFE040), Map.entry("orange", 0xFF8A20), Map.entry("purple", 0xA050FF),
        Map.entry("pink", 0xFF80C0), Map.entry("cyan", 0x40E0FF), Map.entry("gray", 0x808080), Map.entry("grey", 0x808080),
        Map.entry("gold", 0xFFC830), Map.entry("brown", 0x8A6040),
        Map.entry("beyaz", 0xFFFFFF), Map.entry("siyah", 0x000000), Map.entry("kirmizi", 0xFF3030), Map.entry("yesil", 0x40D040),
        Map.entry("mavi", 0x3070FF), Map.entry("sari", 0xFFE040), Map.entry("turuncu", 0xFF8A20), Map.entry("mor", 0xA050FF),
        Map.entry("pembe", 0xFF80C0), Map.entry("gri", 0x808080), Map.entry("altin", 0xFFC830), Map.entry("kahverengi", 0x8A6040)
    );

    private static boolean bool(String value)
    {
        return value != null && (value.equalsIgnoreCase("true") || value.equals("1") || value.equalsIgnoreCase("yes") || value.equalsIgnoreCase("evet"));
    }

    private static double number(String value, double fallback)
    {
        if (value == null) return fallback;

        String v = value.trim();

        if (v.contains(".."))
        {
            String[] parts = v.split("\\.\\.");

            try
            {
                return (Double.parseDouble(parts[0]) + Double.parseDouble(parts[1])) / 2D;
            }
            catch (Exception e)
            {
                return fallback;
            }
        }

        try
        {
            return Double.parseDouble(v);
        }
        catch (NumberFormatException e)
        {
            return fallback;
        }
    }

    private static double maxLife(String value)
    {
        if (value != null && value.contains(".."))
        {
            try
            {
                return Double.parseDouble(value.split("\\.\\.")[1]);
            }
            catch (Exception e)
            {}
        }

        return number(value, 1);
    }

    private static String range(String value, int random)
    {
        String v = value == null ? "0" : value.trim();

        if (v.contains(".."))
        {
            String[] parts = v.split("\\.\\.");

            try
            {
                double a = Double.parseDouble(parts[0]);
                double b = Double.parseDouble(parts[1]);

                return "(" + f((float) a) + " + " + f((float) (b - a)) + " * variable.particle_random_" + random + ")";
            }
            catch (Exception e)
            {}
        }

        return v;
    }

    private static String f(float value)
    {
        String text = String.format(Locale.ROOT, "%.4f", value);

        text = text.replaceAll("0+$", "");

        return text.endsWith(".") ? text + "0" : text;
    }
}
