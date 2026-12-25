package mchorse.bbs_mod.forms.entities;

import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public record EmoteLayer(Emote emote, float weight, float time, float fade)
{
    public EmoteLayer(Emote emote, float weight, float time)
    {
        this(emote, weight, time, 1F);
    }

    public static List<EmoteLayer> sample(KeyframeChannel<String> channel, float tick, float blend)
    {
        List<Keyframe<String>> keyframes = channel.getKeyframes();
        int last = -1;

        for (int i = 0; i < keyframes.size() && keyframes.get(i).getTick() <= tick; i++)
        {
            last = i;
        }

        if (last < 0)
        {
            return List.of();
        }

        int first = last;

        while (first > 0 && tick - keyframes.get(first).getTick() < blend)
        {
            first -= 1;
        }

        List<EmoteLayer> layers = new ArrayList<>();

        for (int i = first; i <= last; i++)
        {
            Keyframe<String> keyframe = keyframes.get(i);
            Emote emote = Emote.get(keyframe.getValue());
            float time = tick - keyframe.getTick();
            float weight = keyframe.getTick() <= 0F ? 1F : HandHold.ease(time / blend);

            if (emote == null)
            {
                layers.replaceAll((layer) -> new EmoteLayer(layer.emote, layer.weight * (1F - weight), layer.time, layer.fade));
            }
            else
            {
                layers.replaceAll((layer) -> new EmoteLayer(layer.emote, layer.weight, layer.time, layer.fade * (1F - weight)));
                layers.add(new EmoteLayer(emote, weight * (emote.duration > 0F ? HandHold.ease((emote.duration - time) / blend) : 1F), time));
            }
        }

        layers.removeIf((layer) -> layer.weight <= 0F);

        return layers;
    }

    public float fading()
    {
        return this.weight * this.fade;
    }

    public float part(List<EmoteLayer> layers, Predicate<Emote> used)
    {
        for (int i = layers.indexOf(this) + 1; i < layers.size(); i++)
        {
            if (used.test(layers.get(i).emote))
            {
                return this.weight;
            }
        }

        return this.fading();
    }
}
