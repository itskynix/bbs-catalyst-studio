package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.CollisionGroup;
import com.github.stephengold.joltjni.GroupFilterTable;

import java.util.ArrayList;
import java.util.List;
import mchorse.bbs_mod.physics.engine.JoltRelease;

public class ActorCollisionGroup
{
    private final GroupFilterTable filter;
    private final int id;

    private int next;

    private final List<Integer> parts = new ArrayList<>();
    private final List<Integer> bones = new ArrayList<>();

    public ActorCollisionGroup(int id, int bodies)
    {
        this.id = id;

        this.filter = new GroupFilterTable(Math.max(1, bodies));
    }

    public int claimPart()
    {
        int sub = this.next++;

        this.parts.add(sub);

        return sub;
    }

    public int claimBone()
    {
        int sub = this.next++;

        this.bones.add(sub);

        return sub;
    }

    public int claimChain()
    {
        return this.next++;
    }

    public CollisionGroup of(int sub)
    {
        return new CollisionGroup(this.filter, this.id, sub);
    }

    public void release()
    {
        JoltRelease.release(this.filter);
    }

    public void excuse(int a, int b)
    {
        this.filter.disableCollision(a, b);
    }

    public void seal()
    {
        for (int part : this.parts)
        {
            for (int bone : this.bones)
            {
                this.filter.disableCollision(part, bone);
            }
        }
    }
}
