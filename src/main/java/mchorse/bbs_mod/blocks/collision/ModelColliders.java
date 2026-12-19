package mchorse.bbs_mod.blocks.collision;

import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.blocks.entities.ModelBody;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Model shaped collisions reach far beyond their block, so vanilla's per block lookup can't find
 * them. Every loaded model block is tracked per world and queried separately.
 */
public class ModelColliders
{
    public static void add(World world, ModelBlockEntity entity)
    {
        if (world instanceof IModelColliderWorld colliders)
        {
            colliders.bbs$getModelColliders().add(entity);
        }
    }

    public static void remove(World world, ModelBlockEntity entity)
    {
        if (world instanceof IModelColliderWorld colliders)
        {
            colliders.bbs$getModelColliders().remove(entity);
        }
    }

    public static List<Hit> find(World world, Box box)
    {
        if (!(world instanceof IModelColliderWorld colliders))
        {
            return List.of();
        }

        Set<ModelBlockEntity> entities = colliders.bbs$getModelColliders();

        if (entities.isEmpty())
        {
            return List.of();
        }

        List<Hit> hits = new ArrayList<>();

        for (ModelBlockEntity entity : entities)
        {
            ModelProperties properties = entity.getProperties();
            ModelBody body = properties.getBody();

            if (!entity.isRemoved() && properties.isEnabled() && body.isSolid() && body.getHitboxMode() == ModelBody.HitboxMode.MODEL)
            {
                body.getCollision().collect(entity.getPos(), box, (pos, shape) -> hits.add(new Hit(pos, shape)));
            }
        }

        return hits;
    }

    public static record Hit(BlockPos pos, VoxelShape shape)
    {}
}
