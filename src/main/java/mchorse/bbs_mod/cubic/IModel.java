package mchorse.bbs_mod.cubic;

import mchorse.bbs_mod.bobj.BOBJBone;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.utils.pose.Pose;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface IModel extends IBoneHierarchy
{
    public Pose createPose();

    public void resetPose();

    public void applyPose(Pose pose);

    public void snapshotChannels();

    public void restoreChannels();

    public Set<String> getShapeKeys();

    public String getAnchor();

    public Collection<String> getAllGroupKeys();

    public RigBone getBone(String name);

    public default boolean isFacingFlipped()
    {
        return false;
    }

    public Collection<? extends RigBone> getRigBones();

    public Collection<ModelGroup> getAllGroups();

    public Collection<BOBJBone> getAllBOBJBones();

    public void apply(IEntity target, Animation action, float tick, float blend, float transition, boolean skipInitial);

    public void postApply(IEntity target, Animation action, float tick, float transition);
}