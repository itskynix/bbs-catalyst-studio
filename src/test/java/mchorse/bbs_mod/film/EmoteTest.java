package mchorse.bbs_mod.film;

import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.forms.entities.Emote;
import mchorse.bbs_mod.forms.entities.EmoteLayer;
import mchorse.bbs_mod.forms.entities.EmoteState;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;

import java.util.List;

public class EmoteTest
{
    private static final float BLEND = Emote.Kind.GESTURE.blend;

    private static void check(boolean condition, String message)
    {
        if (!condition)
        {
            throw new AssertionError(message);
        }
    }

    private static float weight(KeyframeChannel<String> channel, float tick, Emote emote)
    {
        for (EmoteLayer layer : EmoteLayer.sample(channel, tick, BLEND))
        {
            if (layer.emote() == emote)
            {
                return layer.weight();
            }
        }

        return 0F;
    }

    public static void main(String[] args)
    {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        KeyframeFactories.setup();

        KeyframeChannel<String> channel = new KeyframeChannel<>("gesture", KeyframeFactories.STRING);

        check(EmoteLayer.sample(channel, 10F, BLEND).isEmpty(), "empty track");

        channel.insert(20F, "wave");
        channel.insert(60F, "shrug");
        channel.insert(110F, "clap");
        channel.insert(113F, "point");
        channel.insert(150F, "");
        channel.insert(200F, "unknown");

        check(EmoteLayer.sample(channel, 19F, BLEND).isEmpty(), "starts early");
        check(weight(channel, 40F, Emote.WAVE) == 1F, "wave is full");
        check(weight(channel, 60F + Emote.SHRUG.duration, Emote.SHRUG) == 0F, "shrug ends on its own");
        check(weight(channel, 160F, Emote.POINT) == 0F, "point is released");
        check(EmoteLayer.sample(channel, 220F, BLEND).isEmpty(), "unknown is nothing");

        for (Emote emote : List.of(Emote.WAVE, Emote.SHRUG, Emote.CLAP, Emote.POINT))
        {
            float last = 0F;

            for (float tick = 0F; tick < 230F; tick += 0.05F)
            {
                float now = weight(channel, tick, emote);
                boolean covered = now == 0F && EmoteLayer.sample(channel, tick, BLEND).stream().anyMatch((layer) -> layer.weight() > 0.99F);

                check(covered || Math.abs(now - last) < 0.03F, emote.id + " jumps at " + tick + " " + last + " to " + now);

                last = now;
            }
        }

        KeyframeChannel<String> first = new KeyframeChannel<>("gesture", KeyframeFactories.STRING);

        first.insert(0F, "wave");
        check(weight(first, 0F, Emote.WAVE) == 1F, "a film can start inside a gesture");

        ReplayKeyframes keyframes = new ReplayKeyframes("keyframes");
        StubEntity entity = new StubEntity(null);

        for (int i = 0; i < 40; i++)
        {
            entity.getEmotes().gesture = i >= 10 && i < 30 ? "clap" : "";
            entity.getEmotes().style = i >= 5 ? "one_knee" : "";
            keyframes.record(i, entity, null);
        }

        keyframes.compressItemChannels();
        check(keyframes.gesture.getKeyframes().size() == 2, "gesture keys " + keyframes.gesture.getKeyframes().size());
        check(keyframes.gesture.getKeyframes().get(0).getTick() == 10F && keyframes.gesture.getKeyframes().get(1).getValue().isEmpty(), "gesture start and end");
        check(keyframes.restStyle.getKeyframes().size() == 1 && keyframes.restStyle.getKeyframes().get(0).getTick() == 5F, "style start");

        ReplayKeyframes loaded = new ReplayKeyframes("keyframes");

        loaded.fromData(keyframes.toData());
        check(loaded.gesture.interpolate(20F, "").equals("clap") && loaded.restStyle.interpolate(20F, "").equals("one_knee"), "saved and loaded");
        check(EmoteState.is(loaded.gesture.getId()) && EmoteState.is(loaded.restStyle.getId()), "track names");

        System.out.println("EmoteTest passed");
    }
}
