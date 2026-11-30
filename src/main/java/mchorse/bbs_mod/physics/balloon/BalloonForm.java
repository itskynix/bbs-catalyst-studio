package mchorse.bbs_mod.physics.balloon;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.physics.forms.ITexturedForm;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.misc.ValueVector4f;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.colors.Color;
import org.joml.Vector3f;
import org.joml.Vector4f;

public class BalloonForm extends Form implements ITexturedForm
{
    public final ValueLink texture = new ValueLink("texture", null);
    public final ValueColor color = new ValueColor("color", Color.white());
    public final ValueBoolean linear = new ValueBoolean("linear", false);
    public final ValueBoolean mipmap = new ValueBoolean("mipmap", false);
    public final ValueBoolean shading = new ValueBoolean("shading", true);

    public final ValueVector4f crop = new ValueVector4f("crop", new Vector4f(0F, 0F, 0F, 0F));

    public final ValueFloat radius = new ValueFloat("radius", 0.5F, 0.1F, 8F);
    public final ValueInt segments = new ValueInt("segments", 16, 3, 32);
    public final ValueInt rings = new ValueInt("rings", 9, 2, 24);

    public final ValueFloat inflation = new ValueFloat("inflation", 0.5F, 0F, 1F);

    public final ValueFloat stiffness = new ValueFloat("stiffness", 0.6F, 0F, 1F);
    public final ValueFloat mass = new ValueFloat("mass", 1F, 0.01F, 1000F);
    public final ValueFloat friction = new ValueFloat("friction", 0.5F, 0F, 1F);
    public final ValueFloat restitution = new ValueFloat("restitution", 0.3F, 0F, 1F);

    public final ValueFloat damping = new ValueFloat("damping", 0.05F, 0F, 1F);

    public final ValueFloat gravity = new ValueFloat("gravity", 1F, -2F, 2F);

    public BalloonState state;

    public BalloonForm()
    {
        super();

        this.add(this.texture);
        this.add(this.color);
        this.add(this.linear);
        this.add(this.mipmap);
        this.add(this.shading);
        this.add(this.crop);
        this.add(this.radius);
        this.add(this.segments);
        this.add(this.rings);
        this.add(this.inflation);
        this.add(this.stiffness);
        this.add(this.mass);
        this.add(this.friction);
        this.add(this.restitution);
        this.add(this.damping);
        this.add(this.gravity);
    }

    public static int minimumRings(int segments)
    {
        return Math.max(2, (int) Math.ceil(segments / 4D) - 1);
    }

    public int getRings()
    {
        return Math.max(this.rings.get(), minimumRings(this.segments.get()));
    }

    public int getVertexCount()
    {
        return this.getRings() * this.segments.get() + 2;
    }

    public int getSouthPole()
    {
        return this.getVertexCount() - 1;
    }

    public void spherePoint(int v, Vector3f out)
    {
        float radius = this.radius.get();
        int segments = this.segments.get();
        int rings = this.getRings();

        if (v == 0)
        {
            out.set(0F, radius, 0F);

            return;
        }

        if (v == rings * segments + 1)
        {
            out.set(0F, -radius, 0F);

            return;
        }

        int ring = (v - 1) / segments;
        int segment = (v - 1) % segments;

        double theta = Math.PI * (ring + 1) / (rings + 1);
        double phi = 2D * Math.PI * segment / segments;

        out.set(
            (float) (Math.sin(theta) * Math.cos(phi)) * radius,
            (float) Math.cos(theta) * radius,
            (float) (Math.sin(theta) * Math.sin(phi)) * radius);
    }

    @Override
    public ValueLink getTexture()
    {
        return this.texture;
    }

    @Override
    public ValueColor getColor()
    {
        return this.color;
    }

    @Override
    public ValueBoolean getLinear()
    {
        return this.linear;
    }

    @Override
    public ValueBoolean getMipmap()
    {
        return this.mipmap;
    }

    @Override
    public ValueBoolean getShading()
    {
        return this.shading;
    }

    @Override
    public ValueVector4f getCrop()
    {
        return this.crop;
    }

    @Override
    public String getDefaultDisplayName()
    {
        return "balloon";
    }
}
