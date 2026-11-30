package mchorse.bbs_mod.cubic.jem;

import mchorse.bbs_mod.forms.entities.IEntity;

public interface ICemVanillaStage
{
    public void tick(IEntity entity);

    public CemVanillaSeed seed(IEntity entity, float transition);
}
