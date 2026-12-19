package mchorse.bbs_mod.mixin;

import mchorse.bbs_mod.blocks.collision.ModelColliders;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockCollisionSpliterator;
import net.minecraft.world.CollisionView;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Iterator;
import java.util.function.BiFunction;

@Mixin(BlockCollisionSpliterator.class)
public class BlockCollisionSpliteratorMixin
{
    @Shadow
    @Final
    private Box box;

    @Shadow
    @Final
    private BlockPos.Mutable pos;

    @Shadow
    @Final
    private CollisionView world;

    @Shadow
    @Final
    private boolean forEntity;

    @Shadow
    @Final
    private BiFunction<BlockPos.Mutable, VoxelShape, Object> resultFunction;

    @Unique
    private Iterator<ModelColliders.Hit> bbs$hits;

    /* forEntity lookups are suffocation checks, which would push players away from model walls */
    @Inject(method = "computeNext", at = @At("HEAD"), cancellable = true)
    private void bbs$modelColliders(CallbackInfoReturnable<Object> info)
    {
        if (this.forEntity || !(this.world instanceof World world))
        {
            return;
        }

        if (this.bbs$hits == null)
        {
            this.bbs$hits = ModelColliders.find(world, this.box).iterator();
        }

        if (this.bbs$hits.hasNext())
        {
            ModelColliders.Hit hit = this.bbs$hits.next();

            info.setReturnValue(this.resultFunction.apply(this.pos.set(hit.pos()), hit.shape()));
        }
    }
}
