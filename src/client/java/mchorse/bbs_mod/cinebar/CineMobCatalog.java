package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.forms.ModelForm;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class CineMobCatalog
{
    public static final String SPEC_PREFIX = "mob:";

    private static final Pattern ID_CHARS = Pattern.compile("^[a-z0-9_.-]+(?::[a-z0-9_./-]+)?$");

    private static final Map<String, String> ALIASES = new LinkedHashMap<>();

    public static final Set<String> HUMANOID_MOBS = Set.of(
        "minecraft:zombie",
        "minecraft:husk",
        "minecraft:drowned",
        "minecraft:zombie_villager",
        "minecraft:skeleton",
        "minecraft:stray",
        "minecraft:wither_skeleton",
        "minecraft:enderman",
        "minecraft:piglin",
        "minecraft:piglin_brute",
        "minecraft:zombified_piglin",
        "minecraft:pillager",
        "minecraft:vindicator",
        "minecraft:evoker",
        "minecraft:illusioner",
        "minecraft:villager",
        "minecraft:wandering_trader",
        "minecraft:witch",
        "minecraft:iron_golem",
        "minecraft:snow_golem",
        "minecraft:warden",
        "minecraft:giant"
    );

    static
    {
        add("player/steve", "player", "oyuncu", "steve", "minecraft:player");
        add("player/alex", "alex");

        add("minecraft:zombie", "zombie", "zombi");
        add("minecraft:husk", "husk", "kurak zombi", "col zombisi");
        add("minecraft:drowned", "drowned", "boguk", "su zombisi");
        add("minecraft:zombie_villager", "zombie villager", "zombi koylu");
        add("minecraft:skeleton", "skeleton", "iskelet");
        add("minecraft:stray", "stray", "serseri iskelet", "buz iskeleti");
        add("minecraft:wither_skeleton", "wither skeleton", "wither iskelet", "kara iskelet");
        add("minecraft:enderman", "enderman", "ender adam", "endermani");
        add("minecraft:piglin", "piglin");
        add("minecraft:piglin_brute", "piglin brute", "vahsi piglin");
        add("minecraft:zombified_piglin", "zombified piglin", "zombie pigman", "zombi piglin");
        add("minecraft:pillager", "pillager", "yagmaci");
        add("minecraft:vindicator", "vindicator", "intikamci", "baltaci");
        add("minecraft:evoker", "evoker", "cagirici", "buyucu");
        add("minecraft:villager", "villager", "koylu");
        add("minecraft:wandering_trader", "wandering trader", "gezgin tuccar", "tuccar");
        add("minecraft:witch", "witch", "cadi");
        add("minecraft:iron_golem", "iron golem", "demir golem", "golem");
        add("minecraft:snow_golem", "snow golem", "kar golemi", "kardan adam");
        add("minecraft:warden", "warden", "gardiyan");
        add("minecraft:giant", "giant", "dev", "dev zombi");

        add("minecraft:creeper", "creeper", "kriper");
        add("minecraft:spider", "spider", "orumcek");
        add("minecraft:cave_spider", "cave spider", "magara orumcegi");
        add("minecraft:slime", "slime", "balcik");
        add("minecraft:magma_cube", "magma cube", "magma kubu");
        add("minecraft:blaze", "blaze", "alaz");
        add("minecraft:ghast", "ghast", "hortlak");
        add("minecraft:wither", "wither");
        add("minecraft:ender_dragon", "ender dragon", "dragon", "ejderha", "ender ejderhasi");
        add("minecraft:phantom", "phantom", "hayalet");
        add("minecraft:ravager", "ravager", "yikici");
        add("minecraft:vex", "vex", "sinir bozucu");
        add("minecraft:guardian", "guardian", "muhafiz");
        add("minecraft:elder_guardian", "elder guardian", "yasli muhafiz");
        add("minecraft:shulker", "shulker");
        add("minecraft:silverfish", "silverfish", "gumuscun");
        add("minecraft:endermite", "endermite");
        add("minecraft:hoglin", "hoglin");
        add("minecraft:zoglin", "zoglin");
        add("minecraft:allay", "allay", "yardimci");

        add("minecraft:wolf", "wolf", "kurt", "kopek");
        add("minecraft:cat", "cat", "kedi");
        add("minecraft:ocelot", "ocelot", "oselo");
        add("minecraft:cow", "cow", "inek");
        add("minecraft:mooshroom", "mooshroom", "mantar inek");
        add("minecraft:pig", "pig", "domuz");
        add("minecraft:sheep", "sheep", "koyun");
        add("minecraft:chicken", "chicken", "tavuk");
        add("minecraft:horse", "horse", "at");
        add("minecraft:donkey", "donkey", "esek");
        add("minecraft:mule", "mule", "katir");
        add("minecraft:skeleton_horse", "skeleton horse", "iskelet at");
        add("minecraft:zombie_horse", "zombie horse", "zombi at");
        add("minecraft:llama", "llama", "lama");
        add("minecraft:camel", "camel", "deve");
        add("minecraft:fox", "fox", "tilki");
        add("minecraft:bee", "bee", "ari");
        add("minecraft:axolotl", "axolotl", "aksolotl");
        add("minecraft:panda", "panda");
        add("minecraft:polar_bear", "polar bear", "kutup ayisi", "ayi");
        add("minecraft:dolphin", "dolphin", "yunus");
        add("minecraft:squid", "squid", "murekkep baligi");
        add("minecraft:glow_squid", "glow squid", "parlayan murekkep baligi");
        add("minecraft:bat", "bat", "yarasa");
        add("minecraft:frog", "frog", "kurbaga");
        add("minecraft:goat", "goat", "keci");
        add("minecraft:parrot", "parrot", "papagan");
        add("minecraft:rabbit", "rabbit", "tavsan");
        add("minecraft:turtle", "turtle", "kaplumbaga");
        add("minecraft:strider", "strider", "lav yuruyucusu");
        add("minecraft:sniffer", "sniffer", "koklayici");
        add("minecraft:cod", "cod", "morina");
        add("minecraft:salmon", "salmon", "somon");
        add("minecraft:pufferfish", "pufferfish", "kirpi baligi");
        add("minecraft:tropical_fish", "tropical fish", "tropik balik");
        add("minecraft:armor_stand", "armor stand", "zirh askisi");
    }

    private CineMobCatalog()
    {}

    private static void add(String id, String... names)
    {
        ALIASES.put(normalize(id), id);

        int colon = id.indexOf(':');
        if (colon >= 0)
        {
            ALIASES.put(normalize(id.substring(colon + 1)), id);
        }

        for (String name : names)
        {
            ALIASES.put(normalize(name), id);
        }
    }

    public static String normalize(String raw)
    {
        if (raw == null) return "";

        String lower = raw.trim().toLowerCase(Locale.ROOT)
            .replace('\u0131', 'i').replace('\u0130', 'i')
            .replace('\u015f', 's').replace('\u011f', 'g')
            .replace('\u00fc', 'u').replace('\u00f6', 'o')
            .replace('\u00e7', 'c');

        if (lower.startsWith(SPEC_PREFIX))
        {
            lower = lower.substring(SPEC_PREFIX.length()).trim();
        }

        return lower.replace('_', ' ').replace('-', ' ').replaceAll("\\s+", " ").trim();
    }

    public static String specName(String raw)
    {
        if (raw == null) return null;
        String trimmed = raw.trim();

        if (trimmed.toLowerCase(Locale.ROOT).startsWith(SPEC_PREFIX))
        {
            String rest = trimmed.substring(SPEC_PREFIX.length()).trim();
            return rest.isEmpty() ? null : rest;
        }

        return null;
    }

    public static String resolve(String raw)
    {
        if (raw == null || raw.isBlank())
        {
            return null;
        }

        String trimmed = raw.trim();
        if (trimmed.toLowerCase(Locale.ROOT).startsWith(SPEC_PREFIX))
        {
            trimmed = trimmed.substring(SPEC_PREFIX.length()).trim();
        }

        String norm = normalize(trimmed);
        String mapped = ALIASES.get(norm);

        if (mapped != null)
        {
            return mapped;
        }

        String candidate = trimmed.toLowerCase(Locale.ROOT).replace(' ', '_');

        if (!ID_CHARS.matcher(candidate).matches())
        {
            return null;
        }

        String fullId = candidate.contains(":") ? candidate : "minecraft:" + candidate;

        if (isRegisteredEntity(fullId))
        {
            return fullId;
        }

        if (candidate.contains(":") && !isRegistryPopulated())
        {
            return fullId;
        }

        return null;
    }

    public static boolean isKnownMob(String raw)
    {
        String resolved = resolve(raw);
        return resolved != null && !resolved.startsWith("player/");
    }

    public static boolean isHumanoid(String resolvedId)
    {
        return resolvedId != null && HUMANOID_MOBS.contains(resolvedId);
    }

    public static Form createForm(String nameOrId)
    {
        String resolved = resolve(nameOrId);

        if (resolved == null)
        {
            throw new IllegalArgumentException(
                "Unknown mob '" + nameOrId + "'. Examples: zombi, iskelet, enderman, creeper, villager, iron_golem, minecraft:zombie."
            );
        }

        if (resolved.startsWith("player/"))
        {
            ModelForm player = new ModelForm();
            player.model.set(resolved);
            return player;
        }

        MobForm mob = new MobForm();
        mob.mobID.set(resolved);
        return mob;
    }

    public static String displayName(String resolvedId)
    {
        if (resolvedId == null) return "";
        int sep = Math.max(resolvedId.lastIndexOf(':'), resolvedId.lastIndexOf('/'));
        return sep >= 0 ? resolvedId.substring(sep + 1) : resolvedId;
    }

    public static List<String> defaultHumanoidBones()
    {
        return List.of("head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg");
    }

    private static boolean isRegistryPopulated()
    {
        try
        {
            return Registries.ENTITY_TYPE != null && Registries.ENTITY_TYPE.size() > 0;
        }
        catch (Throwable ignored)
        {
            return false;
        }
    }

    private static boolean isRegisteredEntity(String fullId)
    {
        try
        {
            if (Registries.ENTITY_TYPE == null || Registries.ENTITY_TYPE.size() == 0)
            {
                return false;
            }

            Identifier id = Identifier.tryParse(fullId);
            return id != null && Registries.ENTITY_TYPE.containsId(id);
        }
        catch (Throwable ignored)
        {
            return false;
        }
    }
}
