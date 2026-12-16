package mchorse.bbs_mod.forms.effects;

import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.colors.Color;

public class TextureTransitionEffect extends FormEffect
{
    public static final String TYPE = "texture_transition";

    public static final int MODE_PIXELS = 0;
    public static final int MODE_BLEND = 1;
    public static final int MODE_LINEAR = 2;
    public static final int MODES = 3;

    public static final int DIRECTIONS = 4;

    public final ValueLink target = new ValueLink("target", null);
    public final ValueFloat progress = new ValueFloat("progress", 0F, 0F, 1F);
    public final ValueInt mode = new ValueInt("mode", MODE_PIXELS, 0, MODES - 1);
    public final ValueInt direction = new ValueInt("direction", 0, 0, DIRECTIONS - 1);
    public final ValueInt blockSize = new ValueInt("blockSize", 1, 1, 32);
    public final ValueFloat edge = new ValueFloat("edge", 0.1F, 0F, 1F);
    public final ValueColor edgeColor = new ValueColor("edgeColor", new Color(1F, 0.85F, 0.4F));
    public final ValueInt seed = new ValueInt("seed", 0, 0, 9999);

    public TextureTransitionEffect(String id)
    {
        super(id);

        this.add(this.target);
        this.add(this.progress);
        this.add(this.mode);
        this.add(this.direction);
        this.add(this.blockSize);
        this.add(this.edge);
        this.add(this.edgeColor);
        this.add(this.seed);
    }

    @Override
    public String getType()
    {
        return TYPE;
    }

    public boolean hasTarget()
    {
        Link link = this.target.get();

        return link != null && !link.toString().isEmpty();
    }

    public float getProgress()
    {
        return this.progress.get() * this.getStrength();
    }
}
