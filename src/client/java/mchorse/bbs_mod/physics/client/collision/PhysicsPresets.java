package mchorse.bbs_mod.physics.client.collision;

import mchorse.bbs_mod.cubic.model.ModelManager;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.presets.DataManager;

public class PhysicsPresets extends DataManager
{
    public static final PhysicsPresets COLLISION = new PhysicsPresets("collision_presets.json");
    public static final PhysicsPresets RAGDOLL = new PhysicsPresets("ragdoll_presets.json");

    private final String file;

    private PhysicsPresets(String file)
    {
        this.file = file;
    }

    @Override
    protected Link getFile(String group)
    {
        return Link.assets(ModelManager.MODELS_PREFIX + group + "/" + this.file);
    }
}
