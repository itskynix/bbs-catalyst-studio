package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.RenderFrame;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SceneCast implements Iterable<SceneCast.Member>
{
    public static final class Member
    {
        public final IEntity entity;

        public final Replay replay;

        private final ActorState state = new ActorState();

        private Member(IEntity entity, Replay replay)
        {
            this.entity = entity;
            this.replay = replay;
        }
    }

    private final List<Member> members = new ArrayList<>();

    private List<Member> reached = this.members;

    private boolean movedAll = true;

    public SceneCast(BaseFilmController controller)
    {
        if (controller.film == null)
        {
            return;
        }

        Map<String, IEntity> entities = controller.getEntities();

        for (Replay replay : controller.film.replays.getList())
        {
            IEntity entity = entities.get(replay.getId());

            if (entity != null)
            {
                this.members.add(new Member(entity, replay));
            }
        }
    }

    @Override
    public Iterator<Member> iterator()
    {
        return this.members.iterator();
    }

    public IEntity first()
    {
        return this.members.isEmpty() ? null : this.members.get(0).entity;
    }

    public Member find(Replay replay)
    {
        for (Member member : this.members)
        {
            if (member.replay == replay)
            {
                return member;
            }
        }

        return null;
    }

    public Member find(IEntity entity)
    {
        for (Member member : this.members)
        {
            if (member.entity == entity)
            {
                return member;
            }
        }

        return null;
    }

    public void reach(Set<String> replays)
    {
        List<Member> reached = new ArrayList<>();

        for (Member member : this.members)
        {
            if (member.replay != null && replays.contains(member.replay.getId()))
            {
                reached.add(member);
            }
        }

        this.reached = reached;
    }

    public void borrow()
    {
        this.movedAll = false;

        for (Member member : this.members)
        {
            member.state.capture(member.entity);
        }
    }

    public void restore(int tick)
    {
        this.apply(tick, this.movedAll ? this.members : this.reached);

        for (Member member : this.members)
        {
            member.state.restore(member.entity);
        }
    }

    public void apply(int tick)
    {
        this.movedAll = true;
        this.apply(tick, this.members);
    }

    public void applyReached(int tick)
    {
        this.apply(tick, this.reached);
    }

    private void apply(int tick, List<Member> members)
    {
        RenderFrame.invalidate();

        for (Member member : members)
        {
            if (member.replay == null)
            {
                continue;
            }

            int local = member.replay.getTick(tick);
            Form root = member.entity.getForm();

            member.replay.keyframes.apply(local, member.entity);

            if (mchorse.bbs_mod.physics.ragdoll.DeathReplay.at(member.replay, Integer.MAX_VALUE) != null)
                member.entity.setDeathTime(0);

            if (root != null)
            {
                member.replay.properties.applyProperties(root, local);
            }
        }
    }

    public void clear()
    {
        this.members.clear();
        this.reached = this.members;
    }
}
