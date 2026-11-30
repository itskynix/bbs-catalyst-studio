package mchorse.bbs_mod.forms.renderers.mob;

import net.minecraft.client.model.ModelPart;

import java.util.Map;

public interface IBBSModelPart
{
    public static IBBSModelPart of(ModelPart part)
    {
        return (IBBSModelPart) (Object) part;
    }

    public String bbs$getName();

    public void bbs$setName(String name);

    public ModelPart bbs$getParent();

    public void bbs$setParent(ModelPart parent);

    public Map<String, ModelPart> bbs$children();
}
