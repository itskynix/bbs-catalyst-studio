package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.mc.ValueItemStack;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.factory.MapFactory;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class CineClipFields
{
    private static final Set<String> BASE = Set.of("enabled", "title", "layer", "tick", "duration", "envelope", "scripted");

    private CineClipFields()
    {}

    public static Clip create(String id, boolean action)
    {
        String clean = id.startsWith("bbs:") ? id.substring(4) : id;
        Clip clip = factory(action).create(Link.bbs(clean.toLowerCase(java.util.Locale.ROOT)));

        if (clip == null)
        {
            throw new IllegalArgumentException("There is no " + (action ? "action" : "camera") + " clip named '" + id + "'. Available: " + String.join(", ", names(action)));
        }

        return clip;
    }

    public static void set(Clip clip, String key, String raw, int duration)
    {
        BaseValue value = clip;

        for (String part : key.split("\\."))
        {
            BaseValue child = value instanceof ValueGroup group ? find(group, part) : null;

            if (child == null || BASE.contains(child.getId()) && value == clip)
            {
                throw new IllegalArgumentException("Unknown setting '" + key + "'. Available: " + String.join(", ", fields(clip)));
            }

            value = child;
        }

        apply(value, key, raw.trim(), duration);
    }

    @SuppressWarnings("unchecked")
    private static void apply(BaseValue value, String key, String raw, int duration)
    {
        if (value instanceof KeyframeChannel<?> channel)
        {
            if (channel.getFactory() != KeyframeFactories.DOUBLE && channel.getFactory() != KeyframeFactories.FLOAT)
            {
                throw new IllegalArgumentException("Setting '" + key + "' cannot be written from a script.");
            }

            String[] ends = raw.split(">");

            channel.removeAll();
            insert(channel, 0, number(key, ends[0]));

            if (ends.length > 1)
            {
                insert(channel, duration, number(key, ends[1]));
            }
        }
        else if (value instanceof ValueString string)
        {
            string.set(raw);
        }
        else if (value instanceof ValueBoolean bool)
        {
            bool.set(raw.equalsIgnoreCase("true") || raw.equals("1"));
        }
        else if (value instanceof ValueLink link)
        {
            link.set(Link.create(raw.contains(":") ? raw : "assets:" + raw));
        }
        else if (value instanceof ValueItemStack stack)
        {
            Item item = Registries.ITEM.get(Ids.of(raw.contains(":") ? raw : "minecraft:" + raw));

            stack.set(new ItemStack(item));
        }
        else
        {
            BaseType data = DataToString.fromString(raw);

            if (data == null || value instanceof ValueGroup && !data.isMap() && !data.isList())
            {
                throw new IllegalArgumentException("Setting '" + key + "' cannot take '" + raw + "'.");
            }

            value.fromData(data);
        }
    }

    @SuppressWarnings("unchecked")
    private static void insert(KeyframeChannel<?> channel, float tick, double number)
    {
        if (channel.getFactory() == KeyframeFactories.FLOAT)
        {
            ((KeyframeChannel<Float>) channel).insert(tick, (float) number);
        }
        else
        {
            ((KeyframeChannel<Double>) channel).insert(tick, number);
        }
    }

    private static double number(String key, String raw)
    {
        try
        {
            return Double.parseDouble(raw.trim());
        }
        catch (NumberFormatException e)
        {
            throw new IllegalArgumentException("Setting '" + key + "' expects a number, got '" + raw + "'.");
        }
    }

    private static BaseValue find(ValueGroup group, String id)
    {
        for (BaseValue child : group.getAll())
        {
            if (child.getId().equalsIgnoreCase(id))
            {
                return child;
            }
        }

        return null;
    }

    public static List<String> fields(Clip clip)
    {
        List<String> fields = new ArrayList<>();

        for (BaseValue child : clip.getAll())
        {
            if (!BASE.contains(child.getId()))
            {
                fields.add(child.getId());
            }
        }

        return fields;
    }

    public static List<String> names(boolean action)
    {
        List<String> names = new ArrayList<>();

        for (Link link : factory(action).getKeys())
        {
            names.add(link.path);
        }

        names.sort(String::compareTo);

        return names;
    }

    public static String describe(boolean action)
    {
        StringBuilder out = new StringBuilder();

        for (String name : names(action))
        {
            List<String> fields = fields(create(name, action));

            out.append("  ").append(name);

            if (!fields.isEmpty())
            {
                out.append(": ").append(String.join(", ", fields));
            }

            out.append('\n');
        }

        return out.toString();
    }

    private static MapFactory<Clip, ?> factory(boolean action)
    {
        return action ? BBSMod.getFactoryActionClips() : BBSMod.getFactoryCameraClips();
    }
}
