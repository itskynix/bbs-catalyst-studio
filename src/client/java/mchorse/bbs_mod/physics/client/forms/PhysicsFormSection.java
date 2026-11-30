package mchorse.bbs_mod.physics.client.forms;

import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.categories.FormCategory;
import mchorse.bbs_mod.forms.sections.FormSection;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.balloon.BalloonForm;
import mchorse.bbs_mod.physics.chain.ChainForm;
import mchorse.bbs_mod.physics.cloth.ClothForm;
import mchorse.bbs_mod.physics.forms.PhysicsForms;

import java.util.Collections;
import java.util.List;

public class PhysicsFormSection extends FormSection
{
    private FormCategory category;

    public PhysicsFormSection(FormCategories parent)
    {
        super(parent);
    }

    @Override
    public void initiate()
    {
        ClothForm cloth = new ClothForm();

        cloth.texture.set(new Link(BBSPhysics.ASSETS, "textures/cloth.png"));

        BalloonForm balloon = new BalloonForm();

        balloon.texture.set(new Link(BBSPhysics.ASSETS, "textures/balloon.png"));

        ChainForm chain = new ChainForm();

        PhysicsForms.setAuthority(chain, 0F);

        this.category = new FormCategory(PhysicsKeys.CATEGORY, this.parent.preferences.visible("bbs_physics")).icon(Icons.PHYSICS);
        this.category.addForm(cloth);
        this.category.addForm(balloon);
        this.category.addForm(chain);
    }

    @Override
    public List<FormCategory> getCategories()
    {
        return this.category == null ? Collections.emptyList() : Collections.singletonList(this.category);
    }
}
