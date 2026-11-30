package mchorse.bbs_mod.physics.cloth;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.physics.forms.ITexturedForm;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.misc.ValueVector4f;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.colors.Color;
import org.joml.Vector4f;

public class ClothForm extends Form implements ITexturedForm
{
    public final ValueLink texture = new ValueLink("texture", null);
    public final ValueColor color = new ValueColor("color", Color.white());
    public final ValueBoolean linear = new ValueBoolean("linear", false);
    public final ValueBoolean mipmap = new ValueBoolean("mipmap", false);
    public final ValueBoolean shading = new ValueBoolean("shading", true);

    public final ValueVector4f crop = new ValueVector4f("crop", new Vector4f(0F, 0F, 0F, 0F));

    public final ValueFloat width = new ValueFloat("width", 1F, 0.1F, 16F);
    public final ValueFloat height = new ValueFloat("height", 1.5F, 0.1F, 16F);
    public final ValueInt segmentsX = new ValueInt("segmentsX", 8, 1, 32);
    public final ValueInt segmentsY = new ValueInt("segmentsY", 12, 1, 32);

    public final ValueString edge = new ValueString("edge", ClothEdge.TOP.name());

    public final ValueBoolean selfCollision = new ValueBoolean("selfCollision", false);

    public final ValueFloat mass = new ValueFloat("mass", 1F, 0.01F, 1000F);
    public final ValueFloat stiffness = new ValueFloat("stiffness", 0.5F, 0F, 1F);
    public final ValueFloat damping = new ValueFloat("damping", 0.2F, 0F, 1F);
    public final ValueFloat friction = new ValueFloat("friction", 0.5F, 0F, 1F);

    public ClothState state;

    public ClothForm()
    {
        super();

        this.add(this.texture);
        this.add(this.color);
        this.add(this.linear);
        this.add(this.mipmap);
        this.add(this.shading);
        this.add(this.crop);
        this.add(this.width);
        this.add(this.height);
        this.add(this.segmentsX);
        this.add(this.segmentsY);
        this.add(this.edge);
        this.add(this.selfCollision);
        this.add(this.mass);
        this.add(this.stiffness);
        this.add(this.damping);
        this.add(this.friction);
    }

    public ClothEdge getEdge()
    {
        return ClothEdge.of(this.edge.get());
    }

    public int getColumns()
    {
        return this.segmentsX.get() + 1;
    }

    public int getRows()
    {
        return this.segmentsY.get() + 1;
    }

    public float flatX(int c)
    {
        float width = this.width.get();

        return c * (width / (this.getColumns() - 1)) - width / 2F;
    }

    public float flatY(int r)
    {
        return -r * (this.height.get() / (this.getRows() - 1));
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
        return "cloth";
    }
}
