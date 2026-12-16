package mchorse.bbs_mod.forms.effects;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class FormEffectTypes
{
    public static final String GROUP_MOTION = "motion";
    public static final String GROUP_TEXTURE = "texture";
    public static final String GROUP_COLOR = "color";
    public static final String GROUP_SURFACE = "surface";
    public static final String GROUP_LINK = "link";

    private static final Map<String, Entry> TYPES = new LinkedHashMap<>();

    public static class Entry
    {
        public final String type;
        public final String group;
        public final Function<String, FormEffect> factory;

        public Entry(String type, String group, Function<String, FormEffect> factory)
        {
            this.type = type;
            this.group = group;
            this.factory = factory;
        }
    }

    static
    {
        register(ShakeEffect.TYPE, GROUP_MOTION, ShakeEffect::new);
        register(TextureTransitionEffect.TYPE, GROUP_TEXTURE, TextureTransitionEffect::new);
        register(GlowEffect.TYPE, GROUP_COLOR, GlowEffect::new);
        register(GlintEffect.TYPE, GROUP_SURFACE, GlintEffect::new);
    }

    public static void register(String type, String group, Function<String, FormEffect> factory)
    {
        TYPES.put(type, new Entry(type, group, factory));
    }

    public static Entry get(String type)
    {
        return TYPES.get(type);
    }

    public static List<Entry> all()
    {
        return new ArrayList<>(TYPES.values());
    }

    public static List<String> groups()
    {
        List<String> groups = new ArrayList<>();

        for (Entry entry : TYPES.values())
        {
            if (!groups.contains(entry.group))
            {
                groups.add(entry.group);
            }
        }

        return groups;
    }

    public static FormEffect create(String type, String id)
    {
        Entry entry = TYPES.get(type);

        return entry == null ? new UnknownFormEffect(id, type) : entry.factory.apply(id);
    }
}
