package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mchorse.bbs_mod.film.DoorCollision;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

@Mixin(Entity.class)
public class EntityDoorCollisionMixin
{
    @WrapOperation(method = "adjustMovementForCollisions(Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getEntityCollisions(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Box;)Ljava/util/List;"))
    private List<VoxelShape> bbs$doorCollisions(World world, Entity entity, Box box, Operation<List<VoxelShape>> original)
    {
        List<VoxelShape> shapes = original.call(world, entity, box);

        if (!world.isClient() || entity != MinecraftClient.getInstance().player)
        {
            return shapes;
        }

        List<Box> doors = DoorCollision.touching(box);

        if (doors.isEmpty())
        {
            return shapes;
        }

        List<VoxelShape> all = new ArrayList<>(shapes.size() + doors.size());

        all.addAll(shapes);

        for (Box door : doors)
        {
            all.add(VoxelShapes.cuboid(door));
        }

        return all;
    }
}
