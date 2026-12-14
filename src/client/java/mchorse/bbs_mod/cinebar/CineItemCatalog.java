package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.camera.clips.modifiers.OrbitClip;
import mchorse.bbs_mod.camera.clips.overwrite.DollyClip;
import mchorse.bbs_mod.camera.clips.overwrite.IdleClip;
import mchorse.bbs_mod.camera.clips.overwrite.KeyframeClip;
import mchorse.bbs_mod.camera.clips.overwrite.PathClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.ParticleForm;
import mchorse.bbs_mod.forms.forms.VanillaParticleForm;
import mchorse.bbs_mod.forms.forms.utils.ParticleSettings;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.Transform;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.graphics.texture.SkinDownloader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CineItemCatalog
{
    private static final Map<String, String> ITEMS = new LinkedHashMap<>();

    private static final Pattern CALL = Pattern.compile("^([A-Za-zÀ-ɏ][A-Za-z0-9À-ɏ]*)\\s*\\((.*)\\)$");

    private static final Pattern NAME_SHORT = Pattern.compile("^name\\s*-\\s*([^:\\s\"']+)(?:\\s*:\\s*([A-Za-z]+))?$", Pattern.CASE_INSENSITIVE);

    private static final Pattern CHAR_SHORT = Pattern.compile("^char\\s*-\\s*([A-Za-z0-9_-]+)$", Pattern.CASE_INSENSITIVE);

    private static final Pattern MOB_SHORT = Pattern.compile("^(?:mob|morph|canli|canl\u0131)\\s*-\\s*([A-Za-z0-9_:\\-\u00c0-\u024f]+)$", Pattern.CASE_INSENSITIVE);

    public static final List<String> NAME_TRANSITIONS = List.of("none", "pop", "spin", "flash");

    public static String normalizeNameSyntax(String statement)
    {
        Matcher character = CHAR_SHORT.matcher(statement.trim());

        if (character.matches())
        {
            return "char(\"" + character.group(1) + "\")";
        }

        Matcher mob = MOB_SHORT.matcher(statement.trim());

        if (mob.matches())
        {
            return "mob(\"" + mob.group(1) + "\")";
        }

        Matcher matcher = NAME_SHORT.matcher(statement.trim());

        if (!matcher.matches())
        {
            return statement;
        }

        String transition = matcher.group(2);

        return "name(\"" + matcher.group(1) + "\"" + (transition == null ? "" : ", transition=\"" + transition + "\"") + ")";
    }

    public static boolean isNameShorthand(String statement)
    {
        return statement != null && NAME_SHORT.matcher(statement.trim()).matches();
    }

    static
    {
        add("wooden_sword", "wooden sword", "wood sword", "tahta kılıç", "tahta kilic");
        add("stone_sword", "stone sword", "taş kılıç", "tas kilic");
        add("iron_sword", "sword", "iron sword", "kılıç", "kilic", "demir kılıç", "demir kilic");
        add("golden_sword", "gold sword", "golden sword", "altın kılıç", "altin kilic");
        add("diamond_sword", "diamond sword", "elmas kılıç", "elmas kilic");
        add("netherite_sword", "netherite sword", "netherit kılıç", "netherit kilic");
        add("wooden_pickaxe", "wooden pickaxe", "wood pickaxe", "tahta kazma");
        add("stone_pickaxe", "stone pickaxe", "taş kazma", "tas kazma");
        add("iron_pickaxe", "pickaxe", "iron pickaxe", "kazma", "demir kazma");
        add("golden_pickaxe", "golden pickaxe", "altın kazma", "altin kazma");
        add("diamond_pickaxe", "diamond pickaxe", "elmas kazma");
        add("netherite_pickaxe", "netherite pickaxe", "netherit kazma");
        add("iron_axe", "axe", "iron axe", "balta", "demir balta");
        add("bow", "yay");
        add("shield", "shield", "kalkan");
        add("torch", "torch", "meşale", "mesale", "fener");
        add("iron_shovel", "shovel", "kürek", "kurek");
        add("iron_hoe", "hoe", "çapa", "capa");
        add("crossbow", "crossbow", "arbalet");
        add("trident", "trident", "mızrak", "mizrak");
    }

    private CineItemCatalog()
    {}

    private static void add(String item, String... names)
    {
        ITEMS.put(item, item);

        for (String name : names)
        {
            ITEMS.put(normalize(name), item);
        }
    }

    private static String normalize(String value)
    {
        return value.trim().toLowerCase(Locale.ROOT).replace('_', ' ').replace('-', ' ');
    }

    public static Action parse(String statement, int line)
    {
        statement = normalizeNameSyntax(statement);

        Matcher matcher = CALL.matcher(statement.trim());

        if (!matcher.matches())
        {
            return null;
        }

        String name = matcher.group(1).toLowerCase(Locale.ROOT);
        String[] args = splitArgs(matcher.group(2));

        if (name.equals("item") || name.equals("give") || name.equals("equip") || name.equals("showitem") || name.equals("draw"))
        {
            Map<String, String> options = new LinkedHashMap<>();
            List<String> positional = named(args, options);
            require(positional.size() >= 1 && positional.size() <= 2, line, name + " expects an item and optional slot (options: sound=false)");
            return new Action("item", unquote(positional.get(0)), positional.size() == 2 ? unquote(positional.get(1)) : options.getOrDefault("slot", "main"), new double[0], options);
        }
        if (name.equals("hideitem") || name.equals("sheath"))
        {
            require(args.length <= 1, line, name + " expects an optional slot");
            return new Action("hide_item", "", args.length == 1 ? unquote(args[0]) : "main", new double[0]);
        }
        if (name.equals("char"))
        {
            require(args.length == 1, line, "char expects one saved character name, e.g. char(\"Hero\") or Char-Hero");
            String character = unquote(args[0]).trim();
            require(CineCharacterRegistry.isValidName(character), line, "invalid character name '" + character + "' (1-32 chars: letters, digits, _ and -)");
            require(CineCharacterRegistry.exists(character), line, "character '" + character + "' is not saved (Characters section -> Save Selected)");
            return new Action("form:char", character, "", new double[0]);
        }
        if (name.equals("mob") || name.equals("morph") || name.equals("canli") || name.equals("canl\u0131")
            || name.equals("donus") || name.equals("d\u00f6n\u00fc\u015f"))
        {
            require(args.length == 1, line, name + " expects one mob/entity name, e.g. mob(\"zombi\"), mob(\"iskelet\"), mob(\"enderman\") or Mob-zombie");
            String rawMob = unquote(args[0]).trim();
            String resolved = CineMobCatalog.resolve(rawMob);
            require(resolved != null, line, "unknown mob '" + rawMob + "' (examples: zombi, iskelet, enderman, creeper, villager, iron_golem, minecraft:zombie)");
            return new Action("form:mob", resolved, "", new double[0]);
        }
        if (name.equals("name") || name.equals("skin") || name.equals("karakter") || name.equals("character"))
        {
            Map<String, String> options = new LinkedHashMap<>();
            List<String> positional = named(args, options);
            require(positional.size() >= 1 && positional.size() <= 2, line, name + " expects a nickname and optional transition (none|pop|spin|flash)");
            String raw = unquote(positional.get(0));
            String nick = SkinDownloader.sanitizeNickname(raw);
            require(nick != null, line, "invalid Minecraft nickname '" + raw + "' (3-16 chars: letters, digits, _)");
            String transition = (positional.size() == 2 ? unquote(positional.get(1)) : options.getOrDefault("transition", "none")).trim().toLowerCase(Locale.ROOT);
            if (transition.isEmpty()) transition = "none";
            require(NAME_TRANSITIONS.contains(transition), line, "unknown transition '" + transition + "' (use none, pop, spin or flash)");
            options.put("transition", transition);
            return new Action("form:name", nick, "", new double[0], options);
        }
        if (name.equals("particle") || name.equals("particles") || name.equals("emit") || name.equals("partikel")
            || name.equals("particleburst") || name.equals("burst") || name.equals("vanillaparticle"))
        {
            Map<String, String> options = new LinkedHashMap<>();
            List<String> positional = named(args, options);
            require(positional.size() >= 1, line, name + " expects an effect, optional bone, optional x/y/z offset and key=value options");
            require(positional.size() <= 5, line, name + " expects at most effect, bone, x, y, z (use key=value for options)");
            if (name.equals("particleburst") || name.equals("burst")) options.putIfAbsent("burst", "true");
            String effect = unquote(positional.get(0));
            if (name.equals("vanillaparticle") && !effect.contains(":")) effect = "minecraft:" + effect;
            String bone = positional.size() > 1 ? unquote(positional.get(1)) : options.getOrDefault("bone", "head");
            options.remove("bone");
            return new Action("particle", effect, bone, numbers(positional.subList(Math.min(2, positional.size()), positional.size()).toArray(String[]::new), 0, line), options);
        }
        if (name.equals("particlestop") || name.equals("particleshow") || name.equals("particlehide") || name.equals("stopparticle") || name.equals("stopparticles"))
        {
            require(args.length >= 1 && args.length <= 2, line, name + " expects a bone, effect, id or \"all\" (and optionally an effect)");
            String target = unquote(args[0]);
            String effect = args.length == 2 ? unquote(args[1]) : target;
            String kind = name.equals("particleshow") ? "particle_show" : name.equals("particlehide") ? "particle_hide" : "particle_stop";
            return new Action(kind, effect, target, new double[0]);
        }
        if (name.equals("particledef") || name.equals("defineparticle"))
        {
            Map<String, String> options = new LinkedHashMap<>();
            List<String> positional = named(args, options);
            require(positional.size() == 1 || positional.size() == 2, line, "particleDef expects name [, base] and key=value options");
            if (positional.size() == 2) options.put("base", unquote(positional.get(1)));
            return new Action("particle_def", unquote(positional.get(0)), "", new double[0], options);
        }
        if (name.equals("particlejson"))
        {
            require(args.length == 2, line, "particleJson expects name and a one-line JSON string in single quotes");
            return new Action("particle_json", unquote(args[0]), unquote(args[1]), new double[0]);
        }
        if (name.equals("prop") || name.equals("property") || name.equals("setprop") || name.equals("keyframe"))
        {
            Map<String, String> options = new LinkedHashMap<>();
            List<String> positional = named(args, options);
            require(positional.size() >= 2 && positional.size() <= 4, line, "prop expects property, value [, target] [, easing]");
            options.put("value", unquote(positional.get(1)));
            if (positional.size() == 4) options.put("easing", unquote(positional.get(3)).toLowerCase(Locale.ROOT));
            return new Action("prop", unquote(positional.get(0)), positional.size() >= 3 ? unquote(positional.get(2)) : options.getOrDefault("target", ""), new double[0], options);
        }
        if (name.equals("camera") || name.equals("camfov") || name.equals("camdolly") || name.equals("camorbit") || name.equals("cammove") || name.equals("camorbitmove"))
        {
            require(!name.equals("camorbitmove") || args.length == 7 || args.length == 8, line, "camOrbitMove expects duration, dist1, yaw1, pitch1, dist2, yaw2, pitch2 [, lookHeight]");
            require(args.length >= 2, line, name + " expects a duration and numeric parameters");
            require(!name.equals("cammove") || args.length == 11 || args.length == 13, line, "camMove expects duration, x1, y1, z1, yaw1, pitch1, x2, y2, z2, yaw2, pitch2 [, fov1, fov2]");
            int offset = name.equals("camera") ? 1 : 0;
            String type = name.equals("camera") ? unquote(args[0]) : name.equals("camfov") ? "fov" : name.equals("camdolly") ? "dolly" : name.equals("cammove") ? "move" : name.equals("camorbitmove") ? "orbitmove" : "orbit";
            return new Action("camera:" + type, "", "", numbers(args, offset, line));
        }
        if (name.equals("walkforward") || name.equals("walkto") || name.equals("pos") || name.equals("turnto") || name.equals("gotoblock"))
        {
            String easing = "";
            String[] rest = args;
            int minimum = name.equals("gotoblock") ? 2 : name.equals("walkto") ? 3 : name.equals("pos") ? 2 : 2;
            if (args.length > minimum && !isNumber(unquote(args[args.length - 1])))
            {
                easing = unquote(args[args.length - 1]).toLowerCase(Locale.ROOT);
                rest = java.util.Arrays.copyOf(args, args.length - 1);
            }
            require(CineEasingSpec.isValid(easing), line, "unknown easing '" + easing + "'");

            switch (name)
            {
                case "walkforward" ->
                {
                    require(rest.length == 2, line, "walkForward expects blocks, duration [, easing]");
                    return new Action("move:forward", easing, "", numbers(rest, 0, line));
                }
                case "walkto" ->
                {
                    require(rest.length == 3, line, "walkTo expects x, z, duration [, easing]");
                    return new Action("move:to", easing, "", numbers(rest, 0, line));
                }
                case "pos" ->
                {
                    require(rest.length == 2 || rest.length == 3, line, "pos expects x, z or x, y, z");
                    double[] v = numbers(rest, 0, line);
                    return new Action("move:pos", easing, "", v.length == 2 ? new double[] {v[0], Double.NaN, v[1]} : v);
                }
                case "turnto" ->
                {
                    require(rest.length == 2, line, "turnTo expects yaw, duration [, easing]");
                    return new Action("move:turn", easing, "", numbers(rest, 0, line));
                }
                default ->
                {
                    require(rest.length == 2, line, "goToBlock expects block keyword (bed, stairs, slab, seat, chest...), duration [, easing]");
                    return new Action("move:block", easing, unquote(rest[0]).toLowerCase(Locale.ROOT), numbers(rest, 1, line));
                }
            }
        }
        if (name.equals("breakblock") || name.equals("mine") || name.equals("kir") || name.equals("blokkir"))
        {
            Map<String, String> options = new LinkedHashMap<>();
            List<String> positional = named(args, options);
            require(positional.size() == 3 || positional.size() == 4, line, "breakBlock expects x, y, z [, ticks] (x = right, y = up (0 = feet level, -1 = ground), z = in front) and options drop=, swing=");
            return new Action("world:break", "", "", numbers(positional.toArray(String[]::new), 0, line), options);
        }
        if (name.equals("placeblock") || name.equals("place") || name.equals("setblock"))
        {
            Map<String, String> options = new LinkedHashMap<>();
            List<String> positional = named(args, options);
            require(positional.size() == 4, line, "placeBlock expects block, x, y, z");
            CineWorldActions.blockState(unquote(positional.get(0)));
            return new Action("world:place", unquote(positional.get(0)), "", numbers(positional.subList(1, 4).toArray(String[]::new), 0, line), options);
        }
        if (name.equals("fill") || name.equals("fillblocks") || name.equals("build") || name.equals("buildblocks") || name.equals("breakblocks") || name.equals("clearblocks"))
        {
            Map<String, String> options = new LinkedHashMap<>();
            List<String> positional = named(args, options);
            boolean clearing = name.equals("breakblocks") || name.equals("clearblocks");
            if (clearing) positional.add(0, "\"air\"");
            require(positional.size() == 7 || positional.size() == 8, line, name + " expects " + (clearing ? "" : "block, ") + "x1, y1, z1, x2, y2, z2 [, ticks]");
            CineWorldActions.blockState(unquote(positional.get(0)));
            return new Action("world:fill", unquote(positional.get(0)), "", numbers(positional.subList(1, positional.size()).toArray(String[]::new), 0, line), options);
        }
        if (name.equals("sound") || name.equals("playsound") || name.equals("sfx") || name.equals("ses"))
        {
            require(args.length >= 1 && args.length <= 3, line, "sound expects id [, volume] [, pitch], e.g. sound(\"entity.player.levelup\", 1, 1.2)");
            return new Action("world:sound", unquote(args[0]), "", numbers(args, 1, line));
        }
        if (name.equals("time") || name.equals("settime") || name.equals("zaman"))
        {
            require(args.length == 1, line, "time expects day, noon, sunset, night, midnight, sunrise or ticks");
            CineWorldActions.timeValue(unquote(args[0]));
            return new Action("world:time", unquote(args[0]), "", new double[0]);
        }
        if (name.equals("weather") || name.equals("hava"))
        {
            require(args.length == 1, line, "weather expects clear, rain or thunder");
            CineWorldActions.weatherValue(unquote(args[0]));
            return new Action("world:weather", unquote(args[0]), "", new double[0]);
        }
        if (name.equals("atmosphere") || name.equals("atmosfer") || name.equals("ortam"))
        {
            require(args.length == 1, line, "atmosphere expects day, sunset, night, cave, storm, rain or dawn");
            return new Action("world:atmosphere", unquote(args[0]), "", new double[0]);
        }
        if (name.equals("command") || name.equals("cmd") || name.equals("run") || name.equals("komut"))
        {
            require(args.length == 1, line, "command expects one quoted Minecraft command, e.g. command(\"effect give @a minecraft:darkness 5\")");
            return new Action("world:command", unquote(args[0]), "", new double[0]);
        }
        if (name.equals("camlook") || name.equals("camat") || name.equals("camfocus"))
        {
            List<String> numbersOnly = new java.util.ArrayList<>();
            List<String> words = new java.util.ArrayList<>();
            for (String arg : args)
            {
                if (isNumber(arg)) numbersOnly.add(arg);
                else if (!arg.trim().isEmpty()) words.add(unquote(arg).toLowerCase(Locale.ROOT));
            }
            require(numbersOnly.size() == 4 || numbersOnly.size() == 7, line, "camLook expects ticks, x, y, z [, x2, y2, z2] [, \"head\"|\"chest\"|\"feet\"] [, \"easing\"] (x = right, y = up, z = in front of the actor)");
            String target = "chest";
            String easing = "sine_inout";
            for (String word : words)
            {
                if (List.of("head", "chest", "feet").contains(word)) target = word;
                else if (CineEasingSpec.isValid(word)) easing = word;
                else require(false, line, "camLook: unknown word '" + word + "' (use head/chest/feet or an easing)");
            }
            double[] values = numbers(numbersOnly.toArray(String[]::new), 0, line);
            require(values[0] > 0D, line, "camLook duration must be greater than zero");
            return new Action("camera:look", easing, target, values);
        }
        if (name.equals("camshot"))
        {
            require(args.length >= 2 && args.length <= 5, line, "camShot expects shot, duration [, target] [, yaw] [, easing]");
            String shot = unquote(args[0]).toLowerCase(Locale.ROOT);
            require(List.of("closeup", "medium", "wide", "follow", "orbit", "dollyin").contains(shot), line, "unknown camShot '" + shot + "'");
            String target = args.length >= 3 ? unquote(args[2]).toLowerCase(Locale.ROOT) : "chest";
            require(List.of("head", "chest", "feet").contains(target), line, "camShot target must be head, chest or feet");
            int easingIndex = -1;
            if (args.length == 4 && !isNumber(args[3])) easingIndex = 3;
            if (args.length == 5) easingIndex = 4;
            String easing = easingIndex >= 0 ? unquote(args[easingIndex]).toLowerCase(Locale.ROOT) : "sine_inout";
            require(!easing.isEmpty() && CineEasingSpec.isValid(easing), line, "unknown easing '" + easing + "'");
            double[] values = (args.length == 4 && easingIndex < 0) || args.length == 5
                ? new double[] {numbers(new String[] {args[1]}, 0, line)[0], numbers(new String[] {args[3]}, 0, line)[0]}
                : new double[] {numbers(new String[] {args[1]}, 0, line)[0]};
            require(values[0] > 0D, line, "camShot duration must be greater than zero");
            return new Action("camera:shot", shot + "|" + easing, target, values);
        }
        if (name.equals("campath"))
        {
            require(args.length >= 3, line, "camPath expects duration and at least two [x,y,z,yaw,pitch] points");
            String easing = "sine_inout";
            String[] pathArgs = args;
            String last = args[args.length - 1].trim();
            if (last.startsWith("\"") || last.startsWith("'"))
            {
                easing = unquote(last).toLowerCase(Locale.ROOT);
                pathArgs = java.util.Arrays.copyOf(args, args.length - 1);
            }
            require(!easing.isEmpty() && CineEasingSpec.isValid(easing), line, "unknown easing '" + easing + "'");
            double[] values = numbers(pathArgs, 0, line);
            require(values.length >= 11 && (values.length - 1) % 5 == 0, line, "camPath expects duration and at least two five-value points");
            require(values[0] > 0D, line, "camPath duration must be greater than zero");
            return new Action("camera:path", easing, "", values);
        }

        if (BLOCK_COMMANDS.contains(name)) return parseBlock(name, args, line);
        if (DAMAGE_COMMANDS.contains(name)) return parseDamage(name, args, line);

        if (MULTI_COMMANDS.contains(name))
        {
            try
            {
                CineMultiActorEngine.parse(statement);
            }
            catch (IllegalArgumentException exception)
            {
                throw new IllegalArgumentException("Line " + line + ": " + exception.getMessage());
            }

            return new Action("multi:" + name, statement.trim(), "", new double[0]);
        }

        CineCameraEngine.ParsedCinemaAction cinema;

        try
        {
            cinema = CineCameraEngine.parse(statement);
        }
        catch (IllegalArgumentException exception)
        {
            throw new IllegalArgumentException("Line " + line + ": " + exception.getMessage());
        }

        if (cinema != null)
        {
            return new Action("cinema:" + cinema.kind(), statement.trim(), "", new double[0]);
        }

        return null;
    }

    public static final java.util.Set<String> MULTI_COMMANDS = java.util.Set.of("spawnactor", "actorlabel", "faceactor", "walktoactor",
        "followactor", "actorinteract", "actorswap", "actoralign", "actorvisible", "actorscale", "actoraction");

    private static void applyMulti(Replay replay, Film film, Action action, float tick)
    {
        String result = CineMultiActorEngine.apply(replay, film, CineMultiActorEngine.parse(action.value), Math.round(tick));

        if (result != null && (result.startsWith("Could not") || result.startsWith("Unknown") || result.startsWith("No ")
            || result.startsWith("The active") || result.startsWith("Actor command")))
        {
            throw new IllegalArgumentException(result);
        }
    }

    private static String[] splitArgs(String source)
    {
        if (source.trim().isEmpty())
        {
            return new String[0];
        }

        java.util.List<String> values = new java.util.ArrayList<>();
        int depth = 0;
        boolean quoted = false;
        char quote = 0;
        int start = 0;

        for (int i = 0; i < source.length(); i++)
        {
            char c = source.charAt(i);
            if (quoted)
            {
                if (c == '\\') i++;
                else if (c == quote) quoted = false;
            }
            else if (c == '"' || c == '\'')
            {
                quoted = true;
                quote = c;
            }
            else if (c == '(' || c == '[') depth++;
            else if (c == ')' || c == ']') depth--;
            else if (c == ',' && depth == 0)
            {
                values.add(source.substring(start, i).trim());
                start = i + 1;
            }
        }

        values.add(source.substring(start).trim());
        return values.toArray(String[]::new);
    }

    private static final Pattern NAMED = Pattern.compile("^([A-Za-z_][A-Za-z0-9_]*)\\s*[=:]\\s*(.*)$", Pattern.DOTALL);

    private static List<String> named(String[] args, Map<String, String> options)
    {
        List<String> positional = new java.util.ArrayList<>();

        for (String arg : args)
        {
            Matcher matcher = NAMED.matcher(arg.trim());

            if (matcher.matches())
            {
                options.put(matcher.group(1).toLowerCase(Locale.ROOT), unquote(matcher.group(2)));
            }
            else if (!arg.trim().isEmpty())
            {
                positional.add(arg);
            }
        }

        return positional;
    }

    private static String unquote(String value)
    {
        String text = value.trim();
        if (text.startsWith("[") && text.endsWith("]"))
        {
            text = text.substring(1, text.length() - 1).trim();
        }
        return text.length() >= 2 && ((text.charAt(0) == '"' && text.charAt(text.length() - 1) == '"')
            || (text.charAt(0) == '\'' && text.charAt(text.length() - 1) == '\''))
            ? text.substring(1, text.length() - 1) : text;
    }

    private static double[] numbers(String[] args, int from, int line)
    {
        java.util.List<Double> parsed = new java.util.ArrayList<>();

        for (int i = from; i < args.length; i++)
        {
            for (String part : args[i].replace("[", "").replace("]", "").split(","))
            {
                try
                {
                    double value = Double.parseDouble(part.trim());
                    if (!Double.isFinite(value)) throw new NumberFormatException();
                    parsed.add(value);
                }
                catch (NumberFormatException exception)
                {
                    throw new IllegalArgumentException("Line " + line + ": expected finite numeric arguments");
                }
            }
        }

        return parsed.stream().mapToDouble(Double::doubleValue).toArray();
    }

    private static void require(boolean condition, int line, String message)
    {
        if (!condition)
        {
            throw new IllegalArgumentException("Line " + line + ": " + message);
        }
    }

    public static void apply(Replay replay, Film film, Action action, float tick)
    {
        if (action.kind.startsWith("camera:"))
        {
            applyCamera(replay, film, action, tick);
            return;
        }

        if (action.kind.startsWith("move:"))
        {
            applyMovement(replay, action, tick);
            return;
        }

        if (action.kind.equals("item") || action.kind.equals("hide_item"))
        {
            applyItem(replay, action, tick);
            return;
        }

        if (action.kind.equals("form:name"))
        {
            applyName(replay, action, tick);
            return;
        }

        if (action.kind.equals("form:char"))
        {
            applyCharacter(replay, action);
            return;
        }

        if (action.kind.equals("form:mob"))
        {
            applyMob(replay, action);
            return;
        }

        if (action.kind.startsWith("multi:"))
        {
            applyMulti(replay, film, action, tick);
            return;
        }

        if (action.kind.startsWith("block:"))
        {
            applyBlock(replay, film, action, tick);
            return;
        }

        if (action.kind.startsWith("damage:"))
        {
            applyDamageAction(replay, film, action, tick);
            return;
        }

        if (action.kind.startsWith("cinema:"))
        {
            CineCameraEngine.apply(replay, film, CineCameraEngine.parse(action.value), Math.round(tick));
            return;
        }

        if (action.kind.startsWith("world:"))
        {
            CineWorldActions.apply(replay, action, tick);
            return;
        }

        if (action.kind.equals("particle_def") || action.kind.equals("particle_json"))
        {
            return;
        }

        if (action.kind.equals("prop"))
        {
            applyProperty(replay, action, tick);
            return;
        }

        applyParticle(replay, action, tick);
    }

    static void clearGeneratedCameraClips(Film film, float from, float to)
    {
        if (film == null)
        {
            return;
        }

        float low = Math.min(from, to);
        float high = Math.max(from, to);
        BaseValue.edit(film, values ->
        {
            for (Clip clip : List.copyOf(film.camera.get()))
            {
                float clipStart = clip.tick.get();
                float clipEnd = clipStart + Math.max(1, clip.duration.get());
                if (CineCameraEngine.isGenerated(clip) && clipStart <= high && clipEnd >= low)
                {
                    film.camera.remove(clip);
                }
            }
        });
    }

    private static void applyMovement(Replay replay, Action action, float tick)
    {
        if (replay == null)
        {
            throw new IllegalArgumentException("Select a replay before using movement commands.");
        }

        double[] v = action.values;
        String easing = action.value;

        switch (action.kind)
        {
            case "move:forward" -> CineMovementEngine.walkForward(replay, tick, v[0], (int) Math.round(v[1]), easing.isEmpty() ? "sine_inout" : easing);
            case "move:to" -> CineMovementEngine.walkTo(replay, tick, v[0], v[1], (int) Math.round(v[2]), easing.isEmpty() ? "sine_inout" : easing);
            case "move:pos" -> CineMovementEngine.setPosition(replay, tick, v[0], v[1], v[2], easing.isEmpty() ? "linear" : easing);
            case "move:turn" -> CineMovementEngine.turnTo(replay, tick, v[0], (int) Math.round(v[1]), easing);
            case "move:block" -> CineMovementEngine.goToBlock(replay, tick, action.target, (int) Math.round(v[0]), easing.isEmpty() ? "sine_inout" : easing);
            default -> throw new IllegalArgumentException("Unknown movement command '" + action.kind + "'.");
        }
    }

    private static void applyItem(Replay replay, Action action, float tick)
    {
        if (replay == null)
        {
            throw new IllegalArgumentException("Select a replay before using item commands.");
        }

        String slot = normalize(action.target);
        int selected = replay.keyframes.selectedSlot.interpolate(tick, 0);
        int hotbarSlot = slot.matches("[0-8]") ? Integer.parseInt(slot) : Math.max(0, Math.min(8, selected));
        boolean offhand = slot.equals("off") || slot.equals("offhand");
        ItemStack stack = ItemStack.EMPTY;

        if (action.kind.equals("item"))
        {
            String requested = normalize(action.value);
            String id = ITEMS.getOrDefault(requested, requested.replace(' ', '_'));
            if (!id.contains(":")) id = "minecraft:" + id;
            Item item = Registries.ITEM.get(Ids.of(id));
            if (item == null || item == net.minecraft.item.Items.AIR)
            {
                throw new IllegalArgumentException("Unknown item '" + action.value + "'.");
            }
            stack = new ItemStack(item);
        }

        if (action.kind.equals("item") && !"false".equalsIgnoreCase(action.options().get("sound")))
        {
            try { CineWorldActions.command(replay, tick, "playsound minecraft:item.armor.equip_generic player @a ~ ~1 ~ 0.6 1.3"); } catch (RuntimeException ignored) {}
        }

        ItemStack value = stack;
        int destination = hotbarSlot;
        BaseValue.edit(replay, values ->
        {
            if (offhand)
            {
                replay.keyframes.offHand.insert(tick, value.copy());
            }
            else
            {
                replay.keyframes.hotbar.get(destination).insert(tick, value.copy());
                if (slot.equals("main"))
                {
                    replay.keyframes.selectedSlot.insert(tick, destination);
                }
            }
        });
    }

    public static boolean isFormReplaceAction(Action action)
    {
        return action != null && (action.kind.equals("form:char") || action.kind.equals("form:mob"));
    }

    private static void applyMob(Replay replay, Action action)
    {
        if (replay == null)
        {
            throw new IllegalArgumentException("mob(...) needs a selected replay.");
        }

        Form form = CineMobCatalog.createForm(action.value);
        String label = CineMobCatalog.displayName(action.value);

        BaseValue.edit(replay, values ->
        {
            replay.form.set(form);

            if (replay.label.get().isBlank() && !label.isEmpty())
            {
                replay.label.set(label);
            }
        });
    }

    private static void applyCharacter(Replay replay, Action action)
    {
        if (replay == null)
        {
            throw new IllegalArgumentException("char(...) needs a selected replay.");
        }

        Form form = CineCharacterRegistry.loadForm(action.value);

        BaseValue.edit(replay, values -> replay.form.set(form));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void applyName(Replay replay, Action action, float tick)
    {
        if (replay == null || !(replay.form.get() instanceof ModelForm form))
        {
            throw new IllegalArgumentException("Name-<nick> needs a replay whose form is a model (player) form.");
        }

        String nick = action.value;
        String transition = action.options().getOrDefault("transition", "none");
        KeyframeChannel textureChannel = propertyChannel(replay, form, form.texture);
        KeyframeChannel modelChannel = propertyChannel(replay, form, form.model);

        if (textureChannel == null || modelChannel == null)
        {
            throw new IllegalArgumentException("Texture/model of this form can't be keyframed.");
        }

        SkinDownloader.SkinResult local = SkinDownloader.findLocalSkin(nick);
        Link placeholder = local != null ? local.textureLink : SkinDownloader.defaultSkinLink(nick, false);
        String currentModel = form.model.get();
        String model = playerModel(currentModel, local != null && local.slim);
        Link originalTexture = form.texture.get();

        BaseValue.edit(replay, values ->
        {
            if (replay.label.get().isBlank())
            {
                replay.label.set(nick);
            }

            if (tick > 0F && textureChannel.isEmpty() && originalTexture != null) insertStepped(textureChannel, 0F, originalTexture);
            if (tick > 0F && modelChannel.isEmpty() && currentModel != null && !currentModel.isEmpty()) insertStepped(modelChannel, 0F, currentModel);

            insertStepped(textureChannel, tick, placeholder);
            insertStepped(modelChannel, tick, model);
            applyNameTransition(replay, form, transition, tick);
        });

        if (local != null)
        {
            SkinDownloader.reloadTextureOnClient(local.textureLink);
            return;
        }

        SkinDownloader.downloadAsync(nick, false).whenComplete((result, error) -> MinecraftClient.getInstance().execute(() ->
        {
            if (error != null || result == null)
            {
                BBSMod.LOGGER.warn("Name-" + nick + ": skin download failed", error);
                return;
            }

            SkinDownloader.reloadTextureOnClient(result.textureLink);

            String realModel = playerModel(currentModel, result.slim);

            BaseValue.edit(replay, values ->
            {
                replaceAt(textureChannel, tick, placeholder, result.textureLink);
                replaceAt(modelChannel, tick, model, realModel);
            });
        }));
    }

    private static String playerModel(String current, boolean slim)
    {
        String base = slim ? "alex" : "steve";
        Matcher matcher = Pattern.compile("^player/(?:steve|alex)(.*)$").matcher(current == null ? "" : current);

        return "player/" + base + (matcher.matches() ? matcher.group(1) : "");
    }

    @SuppressWarnings("rawtypes")
    private static KeyframeChannel propertyChannel(Replay replay, Form root, BaseValue property)
    {
        TrackId id = TrackId.parse(FormUtils.getPropertyPath(property));

        return id == null ? null : replay.properties.getOrCreate(root, id);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void insertStepped(KeyframeChannel channel, float tick, Object value)
    {
        insertKey(channel, tick, value, Interpolations.CONST);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void insertKey(KeyframeChannel channel, float tick, Object value, mchorse.bbs_mod.utils.interps.IInterp interp)
    {
        int index = channel.insert(tick, value);

        if (index >= 0 && index < channel.getKeyframes().size())
        {
            ((Keyframe) channel.get(index)).getInterpolation().setInterp(interp);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void replaceAt(KeyframeChannel channel, float tick, Object placeholder, Object value)
    {
        for (Object object : channel.getKeyframes())
        {
            Keyframe keyframe = (Keyframe) object;

            if (Math.abs(keyframe.getTick() - tick) < 0.001F && java.util.Objects.equals(keyframe.getValue(), placeholder))
            {
                keyframe.setValue(value);
                return;
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void applyNameTransition(Replay replay, Form form, String transition, float tick)
    {
        if (transition.equals("pop"))
        {
            KeyframeChannel channel = propertyChannel(replay, form, form.transformOverlay);
            if (channel == null) return;
            float t = Math.max(tick, 3F);
            Transform base = form.transformOverlay.get().copy();

            insertKey(channel, t - 3F, scaled(base, 1F), Interpolations.SINE_INOUT);
            insertKey(channel, t, scaled(base, 1.3F), Interpolations.SINE_INOUT);
            insertKey(channel, t + 3F, scaled(base, 0.9F), Interpolations.SINE_INOUT);
            insertKey(channel, t + 6F, scaled(base, 1F), Interpolations.SINE_INOUT);
        }
        else if (transition.equals("spin"))
        {
            KeyframeChannel channel = propertyChannel(replay, form, form.transformOverlay);
            if (channel == null) return;
            float t = Math.max(tick, 6F);
            Transform base = form.transformOverlay.get().copy();

            insertKey(channel, t - 6F, rotatedY(base, 0F), Interpolations.SINE_INOUT);
            insertKey(channel, t, rotatedY(base, (float) Math.PI), Interpolations.SINE_INOUT);

            insertKey(channel, t + 6F, rotatedY(base, (float) (Math.PI * 2)), Interpolations.CONST);
            insertKey(channel, t + 7F, rotatedY(base, 0F), Interpolations.SINE_INOUT);
        }
        else if (transition.equals("flash"))
        {
            KeyframeChannel channel = propertyChannel(replay, form, form.overlayColor);
            if (channel == null) return;
            float t = Math.max(tick, 2F);
            Color base = form.overlayColor.get().copy();

            insertKey(channel, t - 2F, base.copy(), Interpolations.LINEAR);
            insertKey(channel, t, new Color(1F, 1F, 1F, 1F), Interpolations.LINEAR);
            insertKey(channel, t + 5F, base.copy(), Interpolations.LINEAR);
        }
    }

    private static Transform scaled(Transform base, float factor)
    {
        Transform transform = base.copy();

        transform.scale.set(base.scale.x * factor, base.scale.y * factor, base.scale.z * factor);

        return transform;
    }

    private static Transform rotatedY(Transform base, float radians)
    {
        Transform transform = base.copy();

        transform.rotate.y = base.rotate.y + radians;

        return transform;
    }

    public static final List<String> BUILTIN_PARTICLES = CineParticleLibrary.BUNDLED;

    public static final String AI_PART_PREFIX = "ai: ";

    private static final Map<Action, CineParticleLibrary.Resolved> RESOLVED = new java.util.IdentityHashMap<>();

    private static String lastParticlePath;

    public static String lastParticlePath()
    {
        return lastParticlePath;
    }

    private static CineParticleLibrary.Resolved resolved(Action action)
    {
        return RESOLVED.computeIfAbsent(action, (a) -> CineParticleLibrary.resolve(a.value(), a.options()));
    }

    private static String tag(CineParticleLibrary.Resolved resolved, String bone, Map<String, String> options)
    {
        String id = options.get("id");
        String label = resolved.vanilla() ? resolved.effect() + (resolved.args().isEmpty() ? "" : " " + resolved.args()) : resolved.effect();

        return AI_PART_PREFIX + label + " @ " + (bone.isEmpty() ? "root" : bone) + (id == null || id.isEmpty() ? "" : " #" + id);
    }

    private static void applyParticle(Replay replay, Action action, float tick)
    {
        if (replay == null || replay.form.get() == null)
        {
            throw new IllegalArgumentException("Select a replay with a form before using particle commands.");
        }

        Form root = replay.form.get();
        String bone = action.target == null ? "" : action.target.trim();

        if (action.kind.equals("particle"))
        {
            CineParticleLibrary.Resolved resolved = resolved(action);
            BodyPart part = findTagged(root, tag(resolved, bone, action.options()));

            if (part == null)
            {
                part = createParticle(replay, root, action, resolved, bone);
            }

            configure(part.getForm(), action, resolved);

            Form form = part.getForm();
            lastParticlePath = FormUtils.getPath(form);
            Map<String, String> options = action.options();
            boolean burst = isTrue(options.get("burst"));
            int duration = (int) Math.round(number(options.get("duration"), 0));

            BaseValue.edit(replay, values ->
            {
                KeyframeChannel visible = channel(replay, root, form, "visible");
                KeyframeChannel paused = channel(replay, root, form, "paused");

                if (paused != null && tick > 0 && !hasKeyBefore(paused, tick)) insertBool(paused, 0, true);
                if (visible != null) insertBool(visible, tick, true);
                if (paused != null) insertBool(paused, tick, false);

                if (paused != null && burst && duration <= 0) insertBool(paused, tick + 4, true);
                if (paused != null && duration > 0) insertBool(paused, tick + duration, true);

                form.visible.set(true);
                setPaused(form, false);
            });

            return;
        }

        List<BodyPart> parts = findParticles(root, bone, action.value);

        if (parts.isEmpty())
        {
            throw new IllegalArgumentException("No particle matches '" + bone + "'. Start one first, e.g. particle(\"fire\", \"" + bone + "\").");
        }

        for (BodyPart part : parts)
        {
            Form form = part.getForm();

            BaseValue.edit(replay, values ->
            {
                KeyframeChannel visible = channel(replay, root, form, "visible");
                KeyframeChannel paused = channel(replay, root, form, "paused");

                switch (action.kind)
                {
                    case "particle_stop" -> { if (paused != null) insertBool(paused, tick, true); }

                    case "particle_hide" ->
                    {
                        if (visible != null) insertBool(visible, tick, false);
                        if (paused != null) insertBool(paused, tick, true);
                    }
                    default ->
                    {
                        if (visible != null) insertBool(visible, tick, true);
                        if (paused != null) insertBool(paused, tick, false);
                    }
                }

                form.visible.set(true);
                setPaused(form, false);
            });
        }
    }

    @SuppressWarnings("rawtypes")
    private static KeyframeChannel channel(Replay replay, Form root, Form form, String property)
    {
        BaseValue value = property.equals("visible") ? form.visible : form instanceof ParticleForm p ? p.paused : form instanceof VanillaParticleForm v ? v.paused : null;

        if (value == null) return null;

        TrackId id = TrackId.parse(FormUtils.getPropertyPath(value));

        return id == null ? null : replay.properties.getOrCreate(root, id);
    }

    private static void setPaused(Form form, boolean paused)
    {
        if (form instanceof ParticleForm p) p.paused.set(paused);
        else if (form instanceof VanillaParticleForm v) v.paused.set(paused);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void insertBool(KeyframeChannel channel, float tick, boolean value)
    {
        int index = channel.insert(tick, value);

        if (index >= 0 && index < channel.getKeyframes().size())
        {
            ((mchorse.bbs_mod.utils.keyframes.Keyframe) channel.get(index)).getInterpolation().setInterp(Interpolations.STEP);
        }
    }

    @SuppressWarnings("rawtypes")
    private static boolean hasKeyBefore(KeyframeChannel channel, float tick)
    {
        for (Object keyframe : channel.getKeyframes())
        {
            if (((mchorse.bbs_mod.utils.keyframes.Keyframe) keyframe).getTick() < tick) return true;
        }

        return false;
    }

    private static void configure(Form form, Action action, CineParticleLibrary.Resolved resolved)
    {
        Map<String, String> o = action.options();
        float x = (float) (o.containsKey("x") ? number(o.get("x"), 0) : component(action.values, 0));
        float y = (float) (o.containsKey("y") ? number(o.get("y"), 0) : component(action.values, 1));
        float z = (float) (o.containsKey("z") ? number(o.get("z"), 0) : component(action.values, 2));

        form.transform.get().translate.set(x, y, z);

        if (form instanceof ParticleForm particle)
        {
            particle.effect.set(resolved.effect());
        }
        else if (form instanceof VanillaParticleForm vanilla)
        {
            ParticleSettings settings = new ParticleSettings();
            boolean burst = isTrue(o.get("burst"));

            settings.particle = Ids.of(resolved.effect());
            settings.arguments = resolved.args();
            vanilla.settings.set(settings);
            vanilla.count.set((int) Math.round(number(o.get("count"), burst ? 12 : 2)));
            vanilla.velocity.set((float) number(o.get("speed"), 0.05));
            vanilla.frequency.set(Math.max(1, (int) Math.round(number(o.get("every"), burst ? 1 : 2))));

            float spread = (float) number(o.get("spread"), 30);

            vanilla.scatteringYaw.set((float) number(o.get("spreadyaw"), spread));
            vanilla.scatteringPitch.set((float) number(o.get("spreadpitch"), spread));

            String area = o.getOrDefault("area", "0.1");
            String[] parts = area.replace("[", "").replace("]", "").split("[,\\s]+");
            float ax = (float) number(parts[0], 0.1);
            float ay = parts.length > 1 ? (float) number(parts[1], ax) : ax;
            float az = parts.length > 2 ? (float) number(parts[2], ax) : ax;

            vanilla.offsetX.set(ax);
            vanilla.offsetY.set(ay);
            vanilla.offsetZ.set(az);
            vanilla.local.set(isTrue(o.get("local")));
        }
    }

    public static void prepare(Replay replay, List<Action> actions)
    {
        RESOLVED.clear();
        lastParticlePath = null;

        for (Action action : actions)
        {
            if (action.kind.equals("particle_def"))
            {
                CineParticleLibrary.define(action.value, action.options());
            }
            else if (action.kind.equals("particle_json"))
            {
                CineParticleLibrary.defineJson(action.value, action.target);
            }
        }

        if (replay == null || replay.form.get() == null) return;

        Form root = replay.form.get();

        for (Action action : actions)
        {
            if (action.kind.equals("particle"))
            {
                String bone = action.target == null ? "" : action.target.trim();
                CineParticleLibrary.Resolved resolved = resolved(action);

                if (findTagged(root, tag(resolved, bone, action.options())) == null)
                {
                    BodyPart part = createParticle(replay, root, action, resolved, bone);

                    configure(part.getForm(), action, resolved);
                }
            }
        }
    }

    public static java.util.Set<String> tags(List<Action> actions)
    {
        java.util.Set<String> tags = new java.util.HashSet<>();

        for (Action action : actions)
        {
            if (action.kind.equals("particle"))
            {
                try
                {
                    tags.add(tag(resolved(action), action.target == null ? "" : action.target.trim(), action.options()));
                }
                catch (RuntimeException e)
                {}
            }
        }

        return tags;
    }

    @SuppressWarnings("rawtypes")
    public static void clearParticles(Replay replay, float from, float to, java.util.Set<String> keep)
    {
        if (replay == null || replay.form.get() == null) return;

        Form root = replay.form.get();

        BaseValue.edit(replay, values ->
        {
            for (BodyPart part : List.copyOf(root.parts.getAllTyped()))
            {
                Form form = part.getForm();

                if (form == null || !form.name.get().startsWith(AI_PART_PREFIX)) continue;

                boolean empty = true;

                for (String property : List.of("visible", "paused"))
                {
                    KeyframeChannel channel = channel(replay, root, form, property);

                    if (channel == null) continue;

                    List keyframes = channel.getKeyframes();

                    for (int i = keyframes.size() - 1; i >= 0; i--)
                    {
                        float t = ((mchorse.bbs_mod.utils.keyframes.Keyframe) keyframes.get(i)).getTick();

                        if (t >= from - 0.001F && t <= to + 0.001F) channel.remove(i);
                    }

                    if (channel.getKeyframes().size() == 1 && property.equals("paused") && ((mchorse.bbs_mod.utils.keyframes.Keyframe) channel.getKeyframes().get(0)).getTick() == 0F)
                    {
                        channel.remove(0);
                    }

                    if (!channel.getKeyframes().isEmpty()) empty = false;
                }

                if (empty && !keep.contains(form.name.get()))
                {
                    String path = FormUtils.getPath(form);

                    for (TrackId id : List.copyOf(replay.properties.tracks.keySet()))
                    {
                        if (id.formPath().equals(path) || id.formPath().startsWith(path + FormUtils.PATH_SEPARATOR))
                        {
                            replay.properties.remove(id);
                        }
                    }

                    root.parts.removeBodyPart(part);
                }
            }
        });
    }

    private static BodyPart findTagged(Form root, String tag)
    {
        for (BodyPart candidate : root.parts.getAllTyped())
        {
            Form form = candidate.getForm();

            if (form != null && form.name.get().equals(tag)) return candidate;
        }

        return null;
    }

    private static List<BodyPart> findParticles(Form root, String target, String effect)
    {
        String key = target == null ? "" : target.trim().toLowerCase(Locale.ROOT);
        String fx = effect == null || effect.equals(target) ? "" : effect.trim().toLowerCase(Locale.ROOT);
        List<BodyPart> result = new java.util.ArrayList<>();

        for (BodyPart candidate : root.parts.getAllTyped())
        {
            Form form = candidate.getForm();

            if (!(form instanceof ParticleForm) && !(form instanceof VanillaParticleForm)) continue;

            String bone = candidate.bone.get().toLowerCase(Locale.ROOT);
            String name = form.name.get().toLowerCase(Locale.ROOT);
            String formEffect = form instanceof ParticleForm p ? String.valueOf(p.effect.get()).toLowerCase(Locale.ROOT)
                : ((VanillaParticleForm) form).settings.get().particle.toString();
            boolean all = key.equals("all") || key.equals("*");
            boolean matches = all || bone.equals(key) || name.endsWith("#" + key) || formEffect.equals(key)
                || formEffect.equals("minecraft:" + key) || formEffect.equals("cine_" + key) || formEffect.startsWith("cine_" + key + "_")
                || name.startsWith(AI_PART_PREFIX + key + " ");

            if (matches && !fx.isEmpty())
            {
                matches = formEffect.equals(fx) || formEffect.equals("minecraft:" + fx) || formEffect.equals("cine_" + fx) || formEffect.startsWith("cine_" + fx + "_") || name.startsWith(AI_PART_PREFIX + fx + " ");
            }

            if (matches) result.add(candidate);
        }

        return result;
    }

    private static BodyPart createParticle(Replay replay, Form root, Action action, CineParticleLibrary.Resolved resolved, String bone)
    {
        BodyPart part = new BodyPart("command_particle_" + root.parts.getAllTyped().size());
        Form form = resolved.vanilla() ? new VanillaParticleForm() : new ParticleForm();

        form.name.set(tag(resolved, bone, action.options()));
        part.setForm(form);
        part.bone.set(bone);
        part.useTarget.set(true);
        BaseValue.edit(replay, values -> root.parts.addBodyPart(part));

        return part;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void applyProperty(Replay replay, Action action, float tick)
    {
        if (replay == null || replay.form.get() == null)
        {
            throw new IllegalArgumentException("Select a replay with a form before using prop().");
        }

        Form root = replay.form.get();
        Form form = root;
        String target = action.target == null ? "" : action.target.trim();

        if (!target.isEmpty() && !target.equals("root") && !target.equals("actor"))
        {
            List<BodyPart> particles = findParticles(root, target, null);

            if (!particles.isEmpty())
            {
                form = particles.get(0).getForm();
            }
            else
            {
                Form found = null;

                for (BodyPart part : root.parts.getAllTyped())
                {
                    if (part.getForm() != null && (part.bone.get().equalsIgnoreCase(target) || part.getForm().getDisplayName().equalsIgnoreCase(target)))
                    {
                        found = part.getForm();
                        break;
                    }
                }

                if (found == null) found = FormUtils.getForm(root, target);
                if (found == null) throw new IllegalArgumentException("prop target '" + target + "' not found (use a bone with a body part, a particle id, or a form path).");

                form = found;
            }
        }

        BaseValue property = FormUtils.getProperty(form, action.value);

        if (property == null)
        {
            throw new IllegalArgumentException("Property '" + action.value + "' not found on " + form.getDisplayName() + ". Copy the CineBar guide to see animatable properties.");
        }

        TrackId id = TrackId.parse(FormUtils.getPropertyPath(property));
        KeyframeChannel channel = id == null ? null : replay.properties.getOrCreate(root, id);

        if (channel == null)
        {
            throw new IllegalArgumentException("Property '" + action.value + "' can't be keyframed.");
        }

        Object value = channel.getFactory().fromData(propertyData(action.options().getOrDefault("value", "")));
        String easing = action.options().getOrDefault("easing", "");

        BaseValue.edit(replay, values ->
        {
            int index = channel.insert(tick, value);

            if (!easing.isEmpty() && CineEasingSpec.isValid(easing) && index >= 0 && index < channel.getKeyframes().size())
            {
                CineEasingSpec.parse(easing).applyTo((mchorse.bbs_mod.utils.keyframes.Keyframe<?>) channel.get(index));
            }
        });
    }

    private static mchorse.bbs_mod.data.types.BaseType propertyData(String text)
    {
        String v = text.trim();

        if (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("false"))
        {
            return new mchorse.bbs_mod.data.types.ByteType(Boolean.parseBoolean(v));
        }

        if (v.startsWith("#"))
        {
            float[] c = CineParticleLibrary.rgb(v);
            int alpha = v.length() == 9 ? Integer.parseInt(v.substring(1, 3), 16) : 255;
            int rgb = ((int) (c[0] * 255) << 16) | ((int) (c[1] * 255) << 8) | (int) (c[2] * 255);

            if (v.length() == 9) rgb = (int) Long.parseLong(v.substring(3), 16);

            return new mchorse.bbs_mod.data.types.IntType(alpha << 24 | rgb);
        }

        if (v.startsWith("{") || v.startsWith("["))
        {
            mchorse.bbs_mod.data.types.BaseType data = mchorse.bbs_mod.data.DataToString.fromString(v);

            if (data != null) return data;
        }

        try
        {
            if (v.matches("-?\\d+")) return new mchorse.bbs_mod.data.types.IntType(Integer.parseInt(v));

            return new mchorse.bbs_mod.data.types.DoubleType(Double.parseDouble(v));
        }
        catch (NumberFormatException e)
        {
            return new mchorse.bbs_mod.data.types.StringType(v);
        }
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

    private static double component(double[] values, int index)
    {
        return index < values.length ? values[index] : 0D;
    }

    private static void applyCamera(Replay replay, Film film, Action action, float tick)
    {
        if (film == null)
        {
            throw new IllegalArgumentException("Camera commands require an open film.");
        }

        String[] parts = action.kind.split(":", 2);
        String type = parts[1];
        double[] values = action.values;
        int duration = Math.max(1, (int) Math.round(values[0]));
        double bodyYaw = bodyYaw(replay, tick);
        String easing = "sine_inout";

        if (type.equals("shot"))
        {
            String[] shotData = action.value.split("\\|", 2);
            applyShot(replay, film, action, shotData[0], shotData.length > 1 ? shotData[1] : easing, tick, duration, bodyYaw);
            return;
        }
        if (type.equals("path"))
        {
            applyPath(replay, film, action, tick, duration, bodyYaw, action.value.isEmpty() ? easing : action.value);
            return;
        }

        if (type.equals("orbitmove"))
        {
            applyOrbitMove(replay, film, values, tick, duration, bodyYaw, easing);
            return;
        }
        if (type.equals("look"))
        {
            applyLook(replay, film, values, tick, duration, action.target, action.value);
            return;
        }
        Clip clip = BBSMod.getFactoryCameraClips().create(Link.bbs(type.equals("fov") || type.equals("move") ? "keyframe" : type));
        if (clip == null)
        {
            throw new IllegalArgumentException("Unsupported camera clip '" + type + "'.");
        }

        clip.tick.set(Math.max(0, Math.round(tick)));
        clip.duration.set(duration);
        clip.title.set("ai:" + type);

        if (clip instanceof IdleClip idle && values.length >= 6)
        {
            Position pos = idle.position.get();
            double[] w = toWorld(replay, tick, values[1], values[2], values[3]);
            pos.point.set(w[0], w[1], w[2]);
            pos.angle.set((float) (values[4] + bodyYaw), clampPitch((float) values[5]));
        }
        else if (clip instanceof DollyClip dolly && values.length >= 4)
        {
            dolly.distance.set(Math.max(0.8F, (float) values[1]));
            dolly.yaw.set((float) (values[2] + bodyYaw));
            dolly.pitch.set(clampPitch((float) values[3]));

            if (values.length >= 9)
            {
                Position pos = dolly.position.get();
                double[] w = toWorld(replay, tick, values[4], values[5], values[6]);
                pos.point.set(w[0], w[1], w[2]);
                pos.angle.set((float) (values[7] + bodyYaw), clampPitch((float) values[8]));
            }
        }
        else if (clip instanceof OrbitClip orbit && values.length >= 4)
        {
            double elevation = clampPitch((float) values[3]);
            double lookHeight = values.length >= 6 ? values[5] : 1D;
            float distance = Math.max(0.8F, (float) values[1]);

            if (replay != null)
            {
                distance = safeOrbit(replay, new float[] {tick, tick + duration}, new double[] {values[2] + bodyYaw}, elevation, lookHeight, distance);
            }

            orbit.distance.set(distance);
            orbit.yaw.set((float) (values[2] + bodyYaw));
            orbit.pitch.set((float) -elevation);

            if (replay != null)
            {
                orbit.selector.set(replay.getId());
            }

            orbit.offset.get().set(component(values, 4), lookHeight, component(values, 6));
        }
        else if (clip instanceof KeyframeClip keyframe && type.equals("move") && values.length >= 11)
        {
            double[] a = toWorld(replay, tick, values[1], values[2], values[3]);
            double[] b = toWorld(replay, tick + duration, values[6], values[7], values[8]);
            keyframe.x.insert(0F, a[0]);
            keyframe.y.insert(0F, a[1]);
            keyframe.z.insert(0F, a[2]);
            insertDriver(keyframe.yaw, 0F, values[4] + bodyYaw);
            insertDriver(keyframe.pitch, 0F, clampPitch((float) values[5]));
            keyframe.x.insert(duration, b[0]);
            keyframe.y.insert(duration, b[1]);
            keyframe.z.insert(duration, b[2]);
            insertDriver(keyframe.yaw, duration, values[9] + bodyYaw);
            insertDriver(keyframe.pitch, duration, clampPitch((float) values[10]));

            if (values.length >= 13)
            {
                keyframe.fov.insert(0F, values[11]);
                keyframe.fov.insert(duration, values[12]);
            }
        }
        else if (clip instanceof KeyframeClip keyframe && type.equals("fov") && values.length >= 2)
        {
            keyframe.fov.insert(0F, values[1]);
            keyframe.fov.insert(duration, values[1]);
        }
        else if (clip instanceof KeyframeClip keyframe && values.length >= 6)
        {
            double[] a = toWorld(replay, tick, values[1], values[2], values[3]);
            keyframe.x.insert(0F, a[0]);
            keyframe.y.insert(0F, a[1]);
            keyframe.z.insert(0F, a[2]);
            insertDriver(keyframe.yaw, 0F, values[4] + bodyYaw);
            insertDriver(keyframe.pitch, 0F, clampPitch((float) values[5]));
            if (values.length > 6) keyframe.roll.insert(0F, values[6]);
            if (values.length > 7) keyframe.fov.insert(0F, values[7]);
        }
        else
        {
            throw new IllegalArgumentException("Not enough numeric arguments for camera command.");
        }

        BaseValue.edit(film, values1 ->
        {
            if (!type.equals("fov"))
            {
                trimOverlaps(film, clip.tick.get());
            }

            clip.layer.set(film.camera.findFreeLayer(clip));
            film.camera.addClip(clip);
        });
        if (clip instanceof KeyframeClip keyframe)
        {
            setDriverEasing(keyframe, easing);
        }
    }

    private static void applyOrbitMove(Replay replay, Film film, double[] values, float tick, int duration, double bodyYaw, String easing)
    {
        if (replay == null)
        {
            throw new IllegalArgumentException("camOrbitMove needs a selected replay to follow.");
        }

        int start = Math.max(0, Math.round(tick));
        KeyframeClip driver = (KeyframeClip) BBSMod.getFactoryCameraClips().create(Link.bbs("keyframe"));
        OrbitClip orbit = (OrbitClip) BBSMod.getFactoryCameraClips().create(Link.bbs("orbit"));

        driver.tick.set(start);
        driver.duration.set(duration);
        driver.title.set("ai:orbit driver");
        insertDriver(driver.yaw, 0F, 0D);
        insertDriver(driver.pitch, 0F, 0D);
        insertDriver(driver.z, 0F, 0D);
        insertDriver(driver.yaw, duration, values[5] - values[2]);

        double lookHeight = values.length >= 8 ? values[7] : 1D;
        double e1 = clampPitch((float) values[3]);
        double e2 = clampPitch((float) values[6]);
        double d1 = safeOrbit(replay, new float[] {tick}, new double[] {values[2] + bodyYaw}, e1, lookHeight, Math.max(0.8D, values[1]));
        double d2 = safeOrbit(replay, new float[] {tick + duration}, new double[] {values[5] + bodyYaw}, e2, lookHeight, Math.max(0.8D, values[4]));
        insertDriver(driver.pitch, duration, -(e2 - e1));
        insertDriver(driver.z, duration, d2 - d1);
        setDriverEasing(driver, easing);

        orbit.tick.set(start);
        orbit.duration.set(duration);
        orbit.title.set("ai:camOrbitMove");
        orbit.distance.set((float) d1);
        orbit.yaw.set((float) (values[2] + bodyYaw));
        orbit.pitch.set((float) -e1);
        orbit.selector.set(replay.getId());
        orbit.offset.get().set(0D, lookHeight, 0D);

        BaseValue.edit(film, v ->
        {
            trimOverlaps(film, start);
            driver.layer.set(film.camera.findFreeLayer(driver));
            film.camera.addClip(driver);
            orbit.layer.set(film.camera.findFreeLayer(orbit));
            film.camera.addClip(orbit);
        });
    }

    private static void applyShot(Replay replay, Film film, Action action, String shot, String easing, float tick, int duration, double bodyYaw)
    {
        if (replay == null)
        {
            throw new IllegalArgumentException("camShot needs a selected replay to follow.");
        }

        float baseYawOffset = shot.equals("follow") ? 180F : 0F;
        float yaw = (float) (bodyYaw + baseYawOffset + component(action.values, 1));
        float targetY = targetHeight(replay, action.target, tick);
        float distance = switch (shot)
        {
            case "closeup" -> 2.2F;
            case "medium", "follow", "orbit" -> 4F;
            case "wide" -> 7F;
            case "dollyin" -> 6F;
            default -> throw new IllegalArgumentException("Unknown camera shot '" + shot + "'.");
        };

        float elevation = switch (shot)
        {
            case "closeup" -> 5F;
            case "medium", "dollyin" -> 10F;
            default -> 15F;
        };
        if (action.target.equals("feet")) elevation = Math.max(elevation, 20F);
        if (action.values.length >= 3) elevation = clampPitch((float) action.values[2]);
        int start = Math.max(0, Math.round(tick));
        double[] checkYaws = shot.equals("orbit")
            ? new double[] {yaw, yaw + 60, yaw + 120, yaw + 180, yaw + 240, yaw + 300}
            : new double[] {yaw};
        distance = safeOrbit(replay, new float[] {tick, tick + duration / 2F, tick + duration}, checkYaws, elevation, targetY, distance);
        OrbitClip orbit = (OrbitClip) BBSMod.getFactoryCameraClips().create(Link.bbs("orbit"));
        orbit.tick.set(start);
        orbit.duration.set(duration);
        orbit.title.set("ai:shot " + shot);
        orbit.distance.set(Math.max(0.8F, distance));
        orbit.yaw.set(yaw);
        orbit.pitch.set(-elevation);
        orbit.selector.set(replay.getId());
        orbit.offset.get().set(0D, targetY, 0D);

        KeyframeClip driver = null;
        if (shot.equals("orbit") || shot.equals("dollyin"))
        {
            driver = (KeyframeClip) BBSMod.getFactoryCameraClips().create(Link.bbs("keyframe"));
            driver.tick.set(start);
            driver.duration.set(duration);
            driver.title.set("ai:shot driver");
            insertDriver(driver.yaw, 0F, 0D);
            insertDriver(driver.pitch, 0F, 0D);
            insertDriver(driver.z, 0F, 0D);

            if (shot.equals("orbit"))
            {
                insertDriver(driver.yaw, duration, 360D);
            }
            else
            {
                insertDriver(driver.z, duration, -Math.max(0D, distance - 2D));
            }
            setDriverEasing(driver, easing);
        }

        KeyframeClip shotDriver = driver;
        BaseValue.edit(film, values ->
        {
            trimOverlaps(film, start);
            if (shotDriver != null)
            {
                shotDriver.layer.set(film.camera.findFreeLayer(shotDriver));
                film.camera.addClip(shotDriver);
            }
            orbit.layer.set(film.camera.findFreeLayer(orbit));
            film.camera.addClip(orbit);
        });
    }

    private static void applyPath(Replay replay, Film film, Action action, float tick, int duration, double bodyYaw, String easing)
    {
        PathClip path = (PathClip) BBSMod.getFactoryCameraClips().create(Link.bbs("path"));
        if (path == null)
        {
            throw new IllegalArgumentException("Camera path clips are unavailable.");
        }

        path.tick.set(Math.max(0, Math.round(tick)));
        path.duration.set(duration);
        path.title.set("ai:path");
        CineEasingSpec pathEasing = CineEasingSpec.parseOrDefault(easing, CineEasingSpec.DEFAULT);
        pathEasing.applyTo(path.interpolationPoint);
        pathEasing.applyTo(path.interpolationAngle);

        double[] values = action.values;
        int points = (values.length - 1) / 5;
        for (int i = 1, n = 0; i < values.length; i += 5, n++)
        {
            float at = tick + (points <= 1 ? 0 : duration * n / (float) (points - 1));
            double[] w = toWorld(replay, at, values[i], values[i + 1], values[i + 2]);
            path.points.add(new Position((float) w[0], (float) w[1], (float) w[2],
                (float) (values[i + 3] + bodyYaw), clampPitch((float) values[i + 4])));
        }

        BaseValue.edit(film, values1 ->
        {
            trimOverlaps(film, path.tick.get());
            path.layer.set(film.camera.findFreeLayer(path));
            film.camera.addClip(path);
        });
    }

    public static boolean cameraRelative = true;

    private static double[] toWorld(Replay replay, float tick, double x, double y, double z)
    {
        if (!cameraRelative || replay == null)
        {
            return new double[] {x, y, z};
        }

        double[] p = CineMovementEngine.position(replay, tick);
        double yaw = Math.toRadians(p[3]);
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double rx = -Math.cos(yaw);
        double rz = -Math.sin(yaw);
        double wx = p[0] + rx * x + fx * z;
        double wy = p[1] + y;
        double wz = p[2] + rz * x + fz * z;

        return CineCameraSafety.safePoint(p[0], p[1] + 1.2D, p[2], wx, wy, wz);
    }

    private static void trimOverlaps(Film film, int start)
    {
        for (Clip clip : List.copyOf(film.camera.get()))
        {
            if (!isPositionCameraClip(clip))
            {
                continue;
            }

            int from = clip.tick.get();
            int end = from + clip.duration.get();

            if (clip.title.get().startsWith("ai:") && from < start && end > start)
            {
                clip.duration.set(Math.max(1, start - from));
            }
        }
    }

    private static boolean isPositionCameraClip(Clip clip)
    {
        if (clip instanceof IdleClip || clip instanceof DollyClip || clip instanceof OrbitClip || clip instanceof PathClip)
        {
            return true;
        }

        if (clip instanceof KeyframeClip keyframe)
        {
            return !keyframe.x.isEmpty() || !keyframe.y.isEmpty() || !keyframe.z.isEmpty();
        }

        return false;
    }

    private static void applyLook(Replay replay, Film film, double[] values, float tick, int duration, String target, String easing)
    {
        if (replay == null)
        {
            throw new IllegalArgumentException("camLook needs a selected replay to look at.");
        }

        int start = Math.max(0, Math.round(tick));
        KeyframeClip clip = (KeyframeClip) BBSMod.getFactoryCameraClips().create(Link.bbs("keyframe"));
        IInterpLike ease = new IInterpLike(easing);
        double x2 = values.length >= 7 ? values[4] : values[1];
        double y2 = values.length >= 7 ? values[5] : values[2];
        double z2 = values.length >= 7 ? values[6] : values[3];
        double previousYaw = Double.NaN;

        clip.tick.set(start);
        clip.duration.set(duration);
        clip.title.set("ai:look " + target);

        boolean relative = cameraRelative;
        cameraRelative = true;

        try
        {
            for (int t = 0; ; t = Math.min(duration, t + 2))
            {
                double f = ease.at(duration <= 0 ? 1D : t / (double) duration);
                double[] p = CineMovementEngine.position(replay, start + t);
                double lookY = p[1] + targetHeight(replay, target, start + t);
                double[] cam = toWorld(replay, start + t, values[1] + (x2 - values[1]) * f, values[2] + (y2 - values[2]) * f, values[3] + (z2 - values[3]) * f);

                cam = CineCameraSafety.safePoint(p[0], lookY, p[2], cam[0], cam[1], cam[2]);

                mchorse.bbs_mod.camera.data.Angle angle = mchorse.bbs_mod.camera.data.Angle.angle(p[0] - cam[0], lookY - cam[1], p[2] - cam[2]);
                double yaw = angle.yaw;

                if (!Double.isNaN(previousYaw))
                {
                    while (yaw - previousYaw > 180D) yaw -= 360D;
                    while (yaw - previousYaw < -180D) yaw += 360D;
                }

                previousYaw = yaw;
                insertLinear(clip.x, t, cam[0]);
                insertLinear(clip.y, t, cam[1]);
                insertLinear(clip.z, t, cam[2]);
                insertLinear(clip.yaw, t, yaw);
                insertLinear(clip.pitch, t, clampPitch(angle.pitch));

                if (t >= duration) break;
            }
        }
        finally
        {
            cameraRelative = relative;
        }

        BaseValue.edit(film, v ->
        {
            trimOverlaps(film, start);
            clip.layer.set(film.camera.findFreeLayer(clip));
            film.camera.addClip(clip);
        });
    }

    private static void insertLinear(mchorse.bbs_mod.utils.keyframes.KeyframeChannel<Double> channel, float tick, double value)
    {
        int index = channel.insert(tick, value);

        if (index >= 0 && index < channel.getKeyframes().size())
        {
            channel.getKeyframes().get(index).getInterpolation().setInterp(Interpolations.LINEAR);
        }
    }

    private record IInterpLike(String easing)
    {
        double at(double x)
        {
            CineEasingSpec spec = CineEasingSpec.parseOrDefault(this.easing, null);

            return spec == null ? x : spec.interp().interpolate(0D, 1D, x);
        }
    }

    private static float safeOrbit(Replay replay, float[] ticks, double[] yaws, double elevation, double lookHeight, double distance)
    {
        double safe = distance;

        for (float t : ticks)
        {
            double[] p = CineMovementEngine.position(replay, t);

            for (double yaw : yaws)
            {
                safe = Math.min(safe, CineCameraSafety.orbitDistance(p[0], p[1] + lookHeight, p[2], yaw, elevation, distance));
            }
        }

        return (float) Math.max(CineCameraSafety.MIN_DISTANCE, safe);
    }

    private static double bodyYaw(Replay replay, float tick)
    {
        return replay == null ? 0D : replay.keyframes.bodyYaw.interpolate(tick, 0D);
    }

    private static float targetHeight(Replay replay, String target, float tick)
    {
        if (target.equals("feet")) return 0.3F;
        float head = 1.60F;
        float chest = 1.05F;
        if (replay != null && replay.form.get() != null)
        {
            var channel = replay.properties.tracks.get(mchorse.bbs_mod.film.replays.tracks.TrackId.property(
                FormUtils.getPath(replay.form.get()), "pose"));
            Pose pose = channel == null ? null : channel.interpolate(tick) instanceof Pose sampled ? sampled : null;
            if (pose != null)
            {
                var anchor = pose.transforms.get("anchor");
                var headTransform = pose.transforms.get("head");
                if (anchor != null && anchor.translate.y <= -5F)
                {
                    head = 1.06F;
                    chest = 0.47F;
                }
                else if (headTransform != null && headTransform.translate.y <= -3F)
                {
                    head = 1.40F;
                }
            }
        }
        return target.equals("head") ? head : chest;
    }

    private static float clampPitch(float pitch)
    {
        return Math.max(-80F, Math.min(80F, pitch));
    }

    private static void insertDriver(mchorse.bbs_mod.utils.keyframes.KeyframeChannel<Double> channel, float tick, double value)
    {
        int index = channel.insert(tick, value);
        if (index >= 0 && index < channel.getKeyframes().size())
        {
            channel.getKeyframes().get(index).getInterpolation().setInterp(Interpolations.SINE_INOUT);
        }
    }

    private static void setDriverEasing(KeyframeClip keyframe, String easing)
    {
        CineEasingSpec spec = CineEasingSpec.parseOrDefault(easing, CineEasingSpec.DEFAULT);

        for (var channel : keyframe.channels)
        {
            for (var frame : channel.getKeyframes())
            {
                spec.applyTo(frame);
            }
        }
    }

    public static final java.util.Set<String> BLOCK_COMMANDS = java.util.Set.of("wearblock", "removeblock", "orbitblocks", "throwblock", "dropblock", "blockanim");
    public static final java.util.Set<String> DAMAGE_COMMANDS = java.util.Set.of("damage", "hurtflash", "knockback");

    private static String lastBlockId = "";

    private static Action parseBlock(String name, String[] args, int line)
    {
        Map<String, String> o = new LinkedHashMap<>();
        List<String> pos = named(args, o);
        String easing = o.getOrDefault("easing", "");
        require(CineEasingSpec.isValid(easing), line, "unknown easing '" + easing + "'");

        if (name.equals("removeblock"))
        {
            require(pos.size() <= 1, line, "removeBlock expects [slot] or slot=\"head\" [, duration=8]");
            if (pos.size() == 1)
            {
                String arg = unquote(pos.get(0));
                if (isNumber(arg)) o.putIfAbsent("duration", arg);
                else o.putIfAbsent("slot", arg.toLowerCase(Locale.ROOT));
            }
            requireSlot(o.get("slot"), line);
            double duration = option(o, line, 8D, "duration");
            o.put("duration", format(duration));
            return new Action("block:removeblock", "", "", new double[] {duration}, o);
        }

        if (name.equals("blockanim"))
        {
            require(pos.size() == 1 || pos.size() == 2, line, "blockAnim expects \"block\", \"effect\" or \"effect\" with block=\"...\"");
            String block = pos.size() == 2 ? unquote(pos.get(0)) : o.getOrDefault("block", "");
            String effect = unquote(pos.get(pos.size() - 1)).toLowerCase(Locale.ROOT);
            require(CineBlockEngine.isValidAnim(effect), line, "unknown block animation '" + effect + "'. Choose: " + String.join(", ", CineBlockEngine.BLOCK_ANIMS));
            require(option(o, line, 30D, "duration") > 0D, line, "blockAnim duration must be greater than zero");
            option(o, line, 0D, "x");
            option(o, line, 0D, "y");
            option(o, line, 0D, "z");
            option(o, line, 1D, "scale");
            o.put("animation", effect);
            o.putIfAbsent("duration", "30");
            return new Action("block:blockanim", block, effect, new double[0], o);
        }

        require(!pos.isEmpty(), line, name + " expects a block id first, e.g. " + name + "(\"minecraft:tnt\", ...)");
        String block = unquote(pos.get(0));
        require(!block.isBlank() && !isNumber(block), line, name + ": the first argument must be a block id like \"minecraft:tnt\"");
        double[] p = numbers(pos.subList(1, pos.size()).toArray(String[]::new), 0, line);

        switch (name)
        {
            case "wearblock" ->
            {
                require(p.length <= 2, line, "wearBlock expects \"block\" [, duration] [, scale] [, slot=\"head\"]");
                requireSlot(o.get("slot"), line);
                double duration = option(o, line, p.length > 0 ? p[0] : 8D, "duration");
                double scale = option(o, line, p.length > 1 ? p[1] : 1D, "scale");
                require(scale > 0D, line, "wearBlock scale must be greater than zero");
                o.put("duration", format(duration));
                o.put("scale", format(scale));
                return new Action("block:wearblock", block, "", new double[] {duration, scale}, o);
            }
            case "orbitblocks" ->
            {
                require(p.length <= 5, line, "orbitBlocks expects \"block\", count, radius, ticks [, speed] [, height] (or count=, radius=, duration=, speed=, height=)");
                double count = option(o, line, p.length > 0 ? p[0] : 4D, "count");
                double radius = option(o, line, p.length > 1 ? p[1] : 1.8D, "radius");
                double duration = option(o, line, p.length > 2 ? p[2] : 60D, "duration", "ticks");
                double speed = option(o, line, p.length > 3 ? p[3] : 1D, "speed");
                double height = option(o, line, p.length > 4 ? p[4] : 1.2D, "height", "offsety");
                option(o, line, 0D, "phase");
                require(count >= 1D && count <= 12D, line, "orbitBlocks count must be 1..12");
                require(radius > 0D, line, "orbitBlocks radius must be greater than zero");
                require(duration > 0D, line, "orbitBlocks duration must be greater than zero");
                o.put("duration", format(duration));
                o.put("speed", format(speed));
                o.put("height", format(height));
                return new Action("block:orbitblocks", block, "", new double[] {count, radius, duration, speed, height}, o);
            }
            case "throwblock" ->
            {
                require(p.length == 0 || (p.length >= 3 && p.length <= 6), line, "throwBlock expects \"block\", x, y, z [, ticks] [, spin] [, arc] or power=, yaw=, pitch=");
                double x;
                double y;
                double z;
                double arc;

                if (p.length >= 3 || o.containsKey("x") || o.containsKey("z"))
                {
                    x = p.length >= 3 ? p[0] : option(o, line, 0D, "x");
                    y = p.length >= 3 ? p[1] : option(o, line, 0D, "y");
                    z = p.length >= 3 ? p[2] : option(o, line, 5D, "z");
                    arc = option(o, line, p.length > 5 ? p[5] : 1D, "arc");
                }
                else
                {
                    double distance = 8D * Math.max(0.05D, option(o, line, 1D, "power"));
                    double yaw = Math.toRadians(option(o, line, 0D, "yaw"));
                    double pitch = Math.toRadians(Math.max(0D, Math.min(80D, option(o, line, 45D, "pitch"))));
                    x = Math.sin(yaw) * distance;
                    y = 0D;
                    z = Math.cos(yaw) * distance;
                    arc = option(o, line, Math.min(12D, distance * Math.tan(pitch) / 4D), "arc");
                }

                double duration = option(o, line, p.length > 3 ? p[3] : 20D, "duration", "ticks");
                double spin = option(o, line, p.length > 4 ? p[4] : 720D, "spin");
                double count = option(o, line, 1D, "count");
                require(duration > 0D, line, "throwBlock duration must be greater than zero");
                require(count >= 1D && count <= 8D, line, "throwBlock count must be 1..8");
                if (truthy(o.get("hitdamage"))) o.put("damage", "true");
                requireDamageOptions(o, line);
                o.put("duration", format(duration));
                o.put("count", format(count));
                return new Action("block:throwblock", block, "", new double[] {x, y, z, duration, spin, arc}, o);
            }
            default ->
            {
                require(p.length <= 2, line, "dropBlock expects \"block\", height [, duration] (or height=, duration=, offsetX=, offsetZ=, delay=, damage=true)");
                double height = option(o, line, p.length > 0 ? p[0] : 4D, "height");
                double duration = option(o, line, p.length > 1 ? p[1] : 20D, "duration", "ticks");
                double delay = option(o, line, 0D, "delay");
                option(o, line, 0D, "offsetx");
                option(o, line, 0D, "offsetz");
                require(height > 0D, line, "dropBlock height must be greater than zero");
                require(duration > 0D, line, "dropBlock duration must be greater than zero");
                require(delay >= 0D, line, "dropBlock delay can't be negative");
                requireDamageOptions(o, line);
                o.put("duration", format(duration + delay));
                return new Action("block:dropblock", block, "", new double[] {height, duration}, o);
            }
        }
    }

    private static Action parseDamage(String name, String[] args, int line)
    {
        Map<String, String> o = new LinkedHashMap<>();
        List<String> pos = named(args, o);

        switch (name)
        {
            case "damage" ->
            {
                require(pos.size() <= 1, line, "damage expects [\"type\" or amount] and options amount=, type=, knockback=, dir=, shake=, sound=");
                if (pos.size() == 1)
                {
                    String arg = unquote(pos.get(0));
                    if (isNumber(arg)) o.putIfAbsent("amount", arg);
                    else o.putIfAbsent("type", arg);
                }
                String type = o.getOrDefault("type", "hit").toLowerCase(Locale.ROOT);
                require(CineDamageEngine.isValidType(type), line, "unknown damage type '" + type + "'. Use: " + String.join(", ", CineDamageEngine.DAMAGE_TYPES));
                o.put("type", type);
                double amount = option(o, line, 1D, "amount", "strength");
                option(o, line, 0D, "knockback");
                option(o, line, 0D, "shake");
                option(o, line, 0D, "duration");
                o.putIfAbsent("duration", "20");
                return new Action("damage:damage", type, "", new double[] {amount}, o);
            }
            case "hurtflash" ->
            {
                require(pos.size() <= 2, line, "hurtFlash expects [duration] [, \"#RRGGBB\"] or duration=, color=");
                for (String arg : pos)
                {
                    String value = unquote(arg);
                    if (isNumber(value)) o.putIfAbsent("duration", value);
                    else o.putIfAbsent("color", value);
                }
                double duration = option(o, line, 10D, "duration");
                require(duration > 0D, line, "hurtFlash duration must be greater than zero");
                String color = o.getOrDefault("color", "#ff3333");
                require(color.matches("#?(?:[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})"), line, "hurtFlash color must be \"#RRGGBB\" or \"#AARRGGBB\"");
                o.put("duration", format(duration));
                return new Action("damage:hurtflash", color, "", new double[] {duration}, o);
            }
            default ->
            {
                require(pos.isEmpty() || pos.size() == 3, line, "knockback expects dx, dy, dz [, duration=16] [, easing=\"cubic_out\"] or power=, yaw=, lift=");
                String easing = o.getOrDefault("easing", "");
                require(CineEasingSpec.isValid(easing), line, "unknown easing '" + easing + "'");
                double duration = option(o, line, 16D, "duration");
                require(duration > 0D, line, "knockback duration must be greater than zero");
                double[] delta = pos.isEmpty() ? new double[0] : numbers(pos.toArray(String[]::new), 0, line);
                option(o, line, 1D, "power");
                option(o, line, 0D, "yaw");
                option(o, line, 0D, "lift");
                o.put("duration", format(duration));
                return new Action("damage:knockback", "", "", delta, o);
            }
        }
    }

    private static double option(Map<String, String> options, int line, double fallback, String... keys)
    {
        for (String key : keys)
        {
            String raw = options.get(key);
            if (raw == null || raw.isBlank()) continue;

            require(isNumber(raw), line, key + " must be a number (got '" + raw + "')");
            return Double.parseDouble(unquote(raw));
        }

        return fallback;
    }

    private static void requireSlot(String slot, int line)
    {
        require(slot == null || slot.isBlank() || slot.trim().toLowerCase(Locale.ROOT).matches("[a-z0-9_]+"), line, "invalid slot '" + slot + "' (use head, body, right_hand, left_hand or a bone name)");
    }

    private static void requireDamageOptions(Map<String, String> o, int line)
    {
        String type = o.get("type");
        require(type == null || CineDamageEngine.isValidType(type), line, "unknown damage type '" + type + "'. Use: " + String.join(", ", CineDamageEngine.DAMAGE_TYPES));
        option(o, line, 1D, "amount", "strength");
    }

    private static boolean truthy(String value)
    {
        return value != null && List.of("true", "1", "yes", "evet", "on").contains(value.trim().toLowerCase(Locale.ROOT));
    }

    private static String format(double value)
    {
        return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
    }

    private static void applyBlock(Replay replay, Film film, Action action, float tick)
    {
        Map<String, String> o = action.options;
        String easing = o.getOrDefault("easing", "");
        double[] v = action.values;

        switch (action.kind)
        {
            case "block:throwblock" ->
            {
                int count = (int) Math.round(v.length > 0 ? optionOr(o, "count", 1D) : 1D);
                int duration = (int) Math.round(v[3]);
                List<Replay> thrown = new java.util.ArrayList<>();

                for (int i = 0; i < count; i++)
                {
                    double spread = Math.toRadians((i - (count - 1) / 2D) * 12D);
                    double x = v[0] * Math.cos(spread) - v[2] * Math.sin(spread);
                    double z = v[0] * Math.sin(spread) + v[2] * Math.cos(spread);
                    thrown.add(CineBlockEngine.throwBlock(film, replay, action.value, x, v[1], z, duration, v[4], v[5], tick, easing.isEmpty() ? "cubic_out" : easing));
                }

                lastBlockId = action.value;

                if (truthy(o.get("damage")))
                {
                    float hit = tick + duration;

                    for (Replay block : thrown)
                    {
                        Replay target = hitTarget(film, replay, block, hit, o.get("target"));
                        if (target != null) CineDamageEngine.applyDamage(film, target, hit, optionOr(o, "amount", optionOr(o, "strength", 1D)), o.getOrDefault("type", "hit"), 0D, "back", 0.3D, true);
                    }
                }
            }
            case "block:dropblock" ->
            {
                int duration = (int) Math.round(v[1]);
                float start = tick + (float) optionOr(o, "delay", 0D);
                double offsetX = optionOr(o, "offsetx", 0D);
                double offsetZ = optionOr(o, "offsetz", 0D);

                CineBlockEngine.dropBlock(film, replay, action.value, v[0], duration, start, easing.isEmpty() ? "quad_in" : easing, offsetX, offsetZ);
                lastBlockId = action.value;

                if (truthy(o.get("damage")) && Math.abs(offsetX) < 1D && Math.abs(offsetZ) < 1D)
                {
                    CineDamageEngine.applyDamage(film, replay, start + duration, optionOr(o, "amount", optionOr(o, "strength", 1D)), o.getOrDefault("type", "crush"), 0D, "down", 0.35D, true);
                }
            }
            case "block:blockanim" ->
            {
                String block = action.value.isBlank() ? lastBlockId : action.value;

                if (block.isBlank())
                {
                    throw new IllegalArgumentException("blockAnim(\"" + action.target + "\"): give block=\"minecraft:...\" or put a block command (dropBlock, throwBlock...) before it.");
                }

                CineBlockEngine.apply(film, replay, new Action(action.kind, block, action.target, action.values, action.options), tick);
                lastBlockId = block;
            }
            default ->
            {
                CineBlockEngine.apply(film, replay, action, tick);
                if (!action.value.isBlank()) lastBlockId = action.value;
            }
        }
    }

    private static Replay hitTarget(Film film, Replay thrower, Replay block, float tick, String name)
    {
        if (film == null) return null;

        double[] land = CineMovementEngine.position(block, tick);
        Replay best = null;
        double bestDistance = 2D;

        for (Replay candidate : film.replays.getList())
        {
            if (candidate == block || candidate.label.get().startsWith(CineBlockEngine.PREFIX)) continue;

            if (name != null && !name.isBlank())
            {
                if (name.equalsIgnoreCase(candidate.label.get()) || name.equalsIgnoreCase(candidate.getName())) return candidate;
                continue;
            }

            if (candidate == thrower) continue;

            double[] p = CineMovementEngine.position(candidate, tick);
            double distance = Math.sqrt(Math.pow(p[0] - land[0], 2) + Math.pow(p[1] + 1D - land[1], 2) + Math.pow(p[2] - land[2], 2));

            if (distance < bestDistance)
            {
                best = candidate;
                bestDistance = distance;
            }
        }

        return best;
    }

    private static void applyDamageAction(Replay replay, Film film, Action action, float tick)
    {
        Map<String, String> o = action.options;

        switch (action.kind)
        {
            case "damage:damage" -> CineDamageEngine.applyDamage(film, replay, tick, action.values[0], action.value,
                optionOr(o, "knockback", 0D), o.getOrDefault("dir", "back"), optionOr(o, "shake", 0.35D), !o.containsKey("sound") || truthy(o.get("sound")));
            case "damage:hurtflash" -> CineDamageEngine.applyHurtFlash(replay, tick, (int) Math.round(action.values[0]), action.value);
            default ->
            {
                double[] d = action.values;

                if (d.length != 3)
                {
                    double facing = Math.toRadians(CineMovementEngine.position(replay, tick)[3]);
                    double push = facing + Math.PI + Math.toRadians(optionOr(o, "yaw", 0D));
                    double distance = 1.5D * Math.max(0D, optionOr(o, "power", 1D));
                    d = new double[] {-Math.sin(push) * distance, optionOr(o, "lift", 0D) * distance, Math.cos(push) * distance};
                }

                CineDamageEngine.applyKnockback(replay, tick, d[0], d[1], d[2], (int) Math.round(optionOr(o, "duration", 16D)),
                    CineEasingSpec.parseOrDefault(o.get("easing"), CineEasingSpec.of(Interpolations.CUBIC_OUT)));
            }
        }
    }

    private static double optionOr(Map<String, String> options, String key, double fallback)
    {
        try
        {
            String raw = options.get(key);
            return raw == null || raw.isBlank() ? fallback : Double.parseDouble(unquote(raw));
        }
        catch (NumberFormatException exception)
        {
            return fallback;
        }
    }

    private static boolean isNumber(String value)
    {
        try
        {
            return Double.isFinite(Double.parseDouble(unquote(value)));
        }
        catch (NumberFormatException exception)
        {
            return false;
        }
    }

    public record Action(String kind, String value, String target, double[] values, Map<String, String> options)
    {
        public Action(String kind, String value, String target, double[] values)
        {
            this(kind, value, target, values, Map.of());
        }

        public Action withTarget(String target)
        {
            return new Action(this.kind, this.value, target, this.values, this.options);
        }
    }
}
