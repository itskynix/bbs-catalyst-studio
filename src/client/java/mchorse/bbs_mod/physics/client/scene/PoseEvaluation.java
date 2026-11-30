package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.physics.chain.FormChains;
import mchorse.bbs_mod.physics.forms.FormTreeWalk;
import mchorse.bbs_mod.physics.forms.PhysicsBodyState;
import mchorse.bbs_mod.physics.forms.PhysicsForms;
import mchorse.bbs_mod.physics.ragdoll.FormRagdolls;
import mchorse.bbs_mod.physics.ragdoll.RagdollState;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

public final class PoseEvaluation implements AutoCloseable
{
    public enum Kind { FORM, BODY, RAGDOLL, CHAIN }

    private static PoseEvaluation current;

    private PoseEvaluation previous;
    private final Form target;
    private final Kind kind;
    private final Set<Form> descendants = Collections.newSetFromMap(new IdentityHashMap<>());

    private boolean tookIn;

    public PoseEvaluation(Form target, Kind kind)
    {
        this.target = target;
        this.kind = kind;

        FormTreeWalk.walk(target, (form, path, anchor) ->
        {
            if (form != target)
            {
                this.descendants.add(form);
            }

            return true;
        });
    }

    public PoseEvaluation enter()
    {
        this.previous = current;
        this.tookIn = false;
        current = this;
        return this;
    }

    public static boolean allows(Form form, Kind component)
    {
        return current == null || current.allowsHere(form, component);
    }

    private boolean allowsHere(Form form, Kind component)
    {
        if (this.descendants.contains(form))
        {
            return false;
        }

        if (form != this.target)
        {
            return true;
        }

        return this.kind != Kind.BODY && (component == Kind.BODY
            || this.kind == Kind.CHAIN && component == Kind.RAGDOLL);
    }

    public boolean takesIn(List<Form> forms)
    {
        for (Form form : forms)
        {
            PhysicsBodyState body = PhysicsForms.getState(form);

            if (body != null && body.isSimulated() && body.getWeight(1F) > 0F && this.allowsHere(form, Kind.BODY))
            {
                return true;
            }

            if (draws(FormRagdolls.getState(form)) && this.allowsHere(form, Kind.RAGDOLL))
            {
                return true;
            }

            if (draws(FormChains.getState(form)) && this.allowsHere(form, Kind.CHAIN))
            {
                return true;
            }
        }

        return false;
    }

    private static boolean draws(RagdollState state)
    {
        return state != null && state.isActive() && state.getWeight(1F) > 0F;
    }

    public static void noteTakenIn()
    {
        if (current != null)
        {
            current.tookIn = true;
        }
    }

    public boolean tookIn()
    {
        return this.tookIn;
    }

    @Override
    public void close()
    {
        current = this.previous;
    }
}
