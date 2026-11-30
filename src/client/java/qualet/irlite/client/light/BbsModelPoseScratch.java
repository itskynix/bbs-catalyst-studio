package qualet.irlite.client.light;

import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.List;

final class BbsModelPoseScratch
{
    private BbsModelPoseScratch nested;
    private boolean active;
    private State[] states = new State[0];
    private int captured;

    BbsModelPoseScratch acquire(int capacity)
    {
        if (active)
        {
            if (nested == null) nested = new BbsModelPoseScratch();
            return nested.acquire(capacity);
        }
        if (states.length < capacity)
        {
            State[] grown = Arrays.copyOf(states, Math.max(capacity, states.length * 2 + 8));
            for (int i = states.length; i < grown.length; i++) grown[i] = new State();
            states = grown;
        }
        active = true;
        return this;
    }

    void capture(List<ModelGroup> groups, int count)
    {
        for (int i = 0; i < count; i++)
        {
            ModelGroup group = groups.get(i);
            if (group.getClass() != ModelGroup.class) throw new IllegalArgumentException("Unsupported model group");
            State state = states[i];
            state.group = group;
            state.current = group.current;
            state.color = group.color;
            state.overlay = group.overlay;
            state.poseVisible = group.poseVisible;
            state.lighting = group.lighting;
            state.orient = group.orient;
            state.offset = BbsSilhouetteBridge.offset(group);
            captured = i + 1;
            group.current = state.isolatedTransform;
            group.color = state.isolatedColor;
            group.overlay = state.isolatedOverlay;
        }
    }

    void release()
    {
        while (captured > 0)
        {
            State state = states[--captured];
            state.group.current = state.current;
            state.group.color = state.color;
            state.group.overlay = state.overlay;
            state.group.poseVisible = state.poseVisible;
            state.group.lighting = state.lighting;
            state.group.orient = state.orient;
            BbsSilhouetteBridge.setOffset(state.group, state.offset);
            state.group = null;
            state.current = null;
            state.color = null;
            state.overlay = null;
            state.orient = null;
            state.offset = null;
        }
        active = false;
    }

    private static final class State
    {
        final Transform isolatedTransform = new Transform();
        final Color isolatedColor = new Color();
        final Color isolatedOverlay = new Color();
        ModelGroup group;
        Transform current;
        Color color;
        Color overlay;
        boolean poseVisible;
        float lighting;
        Quaternionf orient;
        Vector3f offset;
    }
}
