package mchorse.bbs_mod.items;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public class PhysicsToolItem extends Item
{
    public enum Kind
    {
        PHYSICS("physics_gun"),
        GRAVITY("gravity_gun");

        public final String id;

        Kind(String id)
        {
            this.id = id;
        }
    }

    public final Kind kind;

    public PhysicsToolItem(Kind kind, Settings settings)
    {
        super(settings);

        this.kind = kind;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand)
    {
        return TypedActionResult.pass(user.getStackInHand(hand));
    }
}
