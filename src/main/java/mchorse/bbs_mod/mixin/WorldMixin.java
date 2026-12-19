package mchorse.bbs_mod.mixin;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.ActionManager;
import mchorse.bbs_mod.blocks.collision.IModelColliderWorld;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Mixin(World.class)
public class WorldMixin implements IModelColliderWorld
{
    @Unique
    private final Set<ModelBlockEntity> bbs$modelColliders = ConcurrentHashMap.newKeySet();

    @Override
    public Set<ModelBlockEntity> bbs$getModelColliders()
    {
        return this.bbs$modelColliders;
    }

    @Inject(method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;II)Z", at = @At("HEAD"))
    public void onSetBlockState(BlockPos pos, BlockState state, int flags, int maxUpdateDepth, CallbackInfoReturnable<Boolean> info)
    {
        if ((Object) this instanceof ServerWorld world)
        {
            ActionManager actions = BBSMod.getActions();

            if (actions == null || !actions.isTracking())
            {
                return;
            }

            actions.changedBlock(pos, world.getBlockState(pos), world.getBlockEntity(pos));
        }
    }
}
