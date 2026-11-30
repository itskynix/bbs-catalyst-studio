package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.physics.chain.ChainForm;
import mchorse.bbs_mod.physics.forms.FormTreeWalk;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

final class SceneReach
{
    private SceneReach()
    {}

    static Set<String> of(SceneCast cast, List<SceneActor> actors)
    {
        Map<String, SceneCast.Member> byId = new HashMap<>();

        for (SceneCast.Member member : cast)
        {
            if (member.replay != null)
            {
                byId.put(member.replay.getId(), member);
            }
        }

        Set<String> reached = new HashSet<>();
        ArrayDeque<SceneCast.Member> queue = new ArrayDeque<>();

        for (SceneActor actor : actors)
        {
            SceneCast.Member member = cast.find(actor.getEntity());

            if (member != null && member.replay != null && reached.add(member.replay.getId()))
            {
                queue.add(member);
            }
        }

        while (!queue.isEmpty())
        {
            targets(queue.poll(), (id) ->
            {
                SceneCast.Member target = byId.get(id);

                if (target != null && reached.add(id))
                {
                    queue.add(target);
                }
            });
        }

        for (SceneCast.Member member : cast)
        {
            if (member.replay != null && mchorse.bbs_mod.physics.forms.FormTreeWalk.any(member.entity.getForm(), (form) -> form instanceof mchorse.bbs_mod.forms.forms.PhysicsFieldForm))
            {
                reached.add(member.replay.getId());
            }
        }

        return reached;
    }

    static boolean anchored(SceneCast.Member member)
    {
        if (member.replay == null)
        {
            return false;
        }

        String self = member.replay.getId();
        boolean[] anchored = {false};

        actorAnchors(member.replay, (id) -> anchored[0] |= !id.equals(self));

        return anchored[0];
    }

    private static void targets(SceneCast.Member member, Consumer<String> out)
    {
        Replay replay = member.replay;

        actorAnchors(replay, out);

        for (KeyframeChannel<?> channel : replay.properties.tracks.values())
        {
            for (Keyframe<?> keyframe : channel.getKeyframes())
            {
                if (keyframe.getValue() instanceof Anchor anchor)
                {
                    anchor(anchor, out);
                }
            }
        }

        FormTreeWalk.walk(member.entity.getForm(), (form, path, bone) ->
        {
            if (form instanceof ChainForm chain)
            {
                anchor(chain.attach.get(), out);
                anchor(chain.attach.getOriginalValue(), out);
            }

            return true;
        });
    }

    private static void actorAnchors(Replay replay, Consumer<String> out)
    {
        mchorse.bbs_mod.forms.forms.Form form = replay.form.get();

        if (form != null)
        {
            anchor(form.anchor.get(), out);
            anchor(form.anchor.getOriginalValue(), out);
        }

        KeyframeChannel<?> channel = replay.properties.tracks.get("anchor");

        if (channel != null)
        {
            for (Keyframe<?> keyframe : channel.getKeyframes())
            {
                if (keyframe.getValue() instanceof Anchor anchor)
                {
                    anchor(anchor, out);
                }
            }
        }
    }

    private static void anchor(Anchor anchor, Consumer<String> out)
    {
        for (Anchor current = anchor; current != null; current = current.previous)
        {
            if (current.hasTarget())
            {
                out.accept(current.replay);
            }
        }
    }
}
