package mchorse.bbs_mod.physics.chain;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.forms.values.ValueAnchor;
import mchorse.bbs_mod.settings.values.core.ValueForm;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

public class ChainForm extends Form
{
    public final ValueForm link = new ValueForm("link");

    public final ValueFloat length = new ValueFloat("length", 2F, 0.2F, 32F);
    public final ValueInt segments = new ValueInt("segments", 8, 1, 64);
    public final ValueFloat radius = new ValueFloat("radius", 0.05F, 0.01F, 0.5F);

    public final ValueFloat mass = new ValueFloat("mass", 2F, 0.01F, 1000F);
    public final ValueFloat stiffness = new ValueFloat("stiffness", 0F, 0F, 1F);
    public final ValueFloat damping = new ValueFloat("damping", 0.2F, 0F, 1F);
    public final ValueFloat friction = new ValueFloat("friction", 0.5F, 0F, 1F);

    public final ValueFloat gravity = new ValueFloat("gravity", 1F, -2F, 2F);

    public final ValueBoolean heldStart = new ValueBoolean("heldStart", true);

    public final ValueAnchor attach = new ValueAnchor("attach", new Anchor());

    public ChainState state;

    public ChainForm()
    {
        super();

        this.add(this.link);
        this.add(this.length);
        this.add(this.segments);
        this.add(this.radius);
        this.add(this.mass);
        this.add(this.stiffness);
        this.add(this.damping);
        this.add(this.friction);
        this.add(this.gravity);
        this.add(this.heldStart);
        this.add(this.attach);
    }

    public float getSegmentLength()
    {
        return this.length.get() / Math.max(this.segments.get(), 1);
    }

    public float restY(int i)
    {
        return -(i + 0.5F) * this.getSegmentLength();
    }

    @Override
    public String getDefaultDisplayName()
    {
        return "chain";
    }
}
