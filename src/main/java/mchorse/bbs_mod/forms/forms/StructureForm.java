package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.misc.ValueVector3f;
import mchorse.bbs_mod.utils.colors.Color;
import org.joml.Vector3f;

public class StructureForm extends Form
{
    public static final Link FORM_ID = Link.bbs("structure");

    public static final String DEFAULT_STRUCTURE = "assets:portal";

    public final ValueString structure = new ValueString("structure", DEFAULT_STRUCTURE);

    public final ValueString biome = new ValueString("biome", "minecraft:plains");

    public final ValueColor color = new ValueColor("color", Color.white());

    public final ValueVector3f origin = new ValueVector3f("origin", new Vector3f());

    public StructureForm()
    {
        this.add(this.structure);
        this.add(this.biome);
        this.add(this.color);
        this.add(this.origin);
    }

    @Override
    protected String getDefaultDisplayName()
    {
        String id = this.structure.get();

        return id.isEmpty() ? "Structure" : id;
    }
}
