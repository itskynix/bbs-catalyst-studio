package mchorse.bbs_mod.forms.structure;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;

public class StructurePreview
{
    public static final long LIMIT = 200_000;

    public static StructureRenderData capture(String id, BlockPos min, Vec3i size)
    {
        ClientWorld world = MinecraftClient.getInstance().world;

        if (world == null)
        {
            return null;
        }

        StructureTemplate template = new StructureTemplate();

        template.saveFromWorld(world, min, size, false, Blocks.STRUCTURE_VOID);

        return StructureRenderData.parse(id, template.writeNbt(new NbtCompound()));
    }
}
