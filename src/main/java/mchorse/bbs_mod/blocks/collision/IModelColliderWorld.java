package mchorse.bbs_mod.blocks.collision;

import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;

import java.util.Set;

public interface IModelColliderWorld
{
    public Set<ModelBlockEntity> bbs$getModelColliders();
}
