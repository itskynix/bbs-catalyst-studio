package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.function.Supplier;

public class PhysicsFieldForm extends Form
{
    public static final Icon ICON = Icons.PHYSICS_FIELD;

    public static final int MODE_ZERO_G = 0;
    public static final int MODE_BIG_RIP = 1;

    public static final int SHAPE_SPHERE = 0;
    public static final int SHAPE_BOX = 1;
    public static final int SHAPE_SCENE = 2;

    public static Supplier<String> displayNameSupplier = () -> "Physics Field";

    public final ValueInt mode = new ValueInt("mode", MODE_ZERO_G, MODE_ZERO_G, MODE_BIG_RIP);
    public final ValueInt shape = new ValueInt("shape", SHAPE_SPHERE, SHAPE_SPHERE, SHAPE_SCENE);

    public final ValueFloat radius = new ValueFloat("radius", 8F, 0.5F, 512F);
    public final ValueFloat width = new ValueFloat("width", 10F, 0.5F, 512F);
    public final ValueFloat length = new ValueFloat("length", 10F, 0.5F, 512F);
    public final ValueFloat height = new ValueFloat("height", 10F, 0.5F, 512F);

    public final ValueFloat gravityScale = new ValueFloat("gravity_scale", 0F, -2F, 2F);
    public final ValueFloat damping = new ValueFloat("damping", 0.3F, 0F, 5F);

    public final ValueFloat pullStrength = new ValueFloat("pull_strength", 20F, -200F, 200F);
    public final ValueFloat falloff = new ValueFloat("falloff", 1F, 0F, 4F);
    public final ValueFloat turbulence = new ValueFloat("turbulence", 4F, 0F, 50F);

    public final ValueBoolean releaseBodies = new ValueBoolean("release_bodies", true);

    public final ValueBoolean showGuides = new ValueBoolean("show_guides", true);

    public PhysicsFieldForm()
    {
        super();

        this.mode.invisible();
        this.shape.invisible();
        this.add(this.mode);
        this.add(this.shape);
        this.add(this.radius);
        this.add(this.width);
        this.add(this.length);
        this.add(this.height);
        this.add(this.gravityScale);
        this.add(this.damping);
        this.add(this.pullStrength);
        this.add(this.falloff);
        this.add(this.turbulence);
        this.releaseBodies.invisible();
        this.add(this.releaseBodies);
        this.add(this.showGuides);
    }

    @Override
    public String getDefaultDisplayName()
    {
        return displayNameSupplier.get();
    }

    @Override
    public Icon getIcon()
    {
        return ICON;
    }
}
