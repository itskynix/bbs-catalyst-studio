package mchorse.bbs_mod.client;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;

import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;

public final class RainGround
{
    public static final int SIZE = 192;

    private static final long REFRESH = 3000L;
    private static final int REFRESH_PER_FRAME = 4;
    private static final int MAX_CHUNKS = 1024;
    private static final float UNKNOWN = -100000F;

    private static final Map<Long, Column> COLUMNS = new HashMap<>();
    private static final FloatBuffer DATA = BufferUtils.createFloatBuffer(SIZE * SIZE * 2);

    private static ClientWorld owner;
    private static int texture = -1;
    private static int originX = Integer.MIN_VALUE;
    private static int originZ;

    public static int getOriginX()
    {
        return originX;
    }

    public static int getOriginZ()
    {
        return originZ;
    }

    public static float height(World world, int x, int z)
    {
        return world.isChunkLoaded(x >> 4, z >> 4) ? world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z) : Float.NaN;
    }

    public static int update(ClientWorld world, Vec3d camera)
    {
        int x = (int) Math.floor(camera.x) - SIZE / 2;
        int z = (int) Math.floor(camera.z) - SIZE / 2;
        boolean changed = x != originX || z != originZ || texture < 0;

        if (owner != world || COLUMNS.size() > MAX_CHUNKS)
        {
            COLUMNS.clear();

            owner = world;
            changed = true;
        }

        changed |= refresh(world, x, z);

        if (changed)
        {
            originX = x;
            originZ = z;

            fill();
            upload();
        }

        return texture;
    }

    private static boolean refresh(ClientWorld world, int x, int z)
    {
        long now = System.currentTimeMillis();
        int stale = 0;
        boolean changed = false;

        for (int cz = z >> 4; cz <= (z + SIZE - 1) >> 4; cz++)
        {
            for (int cx = x >> 4; cx <= (x + SIZE - 1) >> 4; cx++)
            {
                long key = BlockPos.asLong(cx, 0, cz);
                Column column = COLUMNS.get(key);

                if (column != null && (now - column.time < REFRESH || stale >= REFRESH_PER_FRAME))
                {
                    continue;
                }

                if (!world.isChunkLoaded(cx, cz))
                {
                    continue;
                }

                if (column != null)
                {
                    stale += 1;
                }

                COLUMNS.put(key, new Column(world, cx, cz, now));

                changed = true;
            }
        }

        return changed;
    }

    private static void fill()
    {
        for (int z = 0; z < SIZE; z++)
        {
            int blockZ = originZ + z;
            Column column = null;

            for (int x = 0; x < SIZE; x++)
            {
                int blockX = originX + x;

                if (x == 0 || (blockX & 15) == 0)
                {
                    column = COLUMNS.get(BlockPos.asLong(blockX >> 4, 0, blockZ >> 4));
                }

                int index = (x + z * SIZE) * 2;
                int cell = ((blockX & 15) + (blockZ & 15) * 16) * 2;

                DATA.put(index, column == null ? UNKNOWN : column.data[cell]);
                DATA.put(index + 1, column == null ? 0F : column.data[cell + 1]);
            }
        }
    }

    private static void upload()
    {
        boolean created = texture < 0;

        if (created)
        {
            texture = GL11.glGenTextures();
        }

        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int unpack = GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING);

        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
        GlStateManager._bindTexture(texture);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);

        if (created)
        {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RG32F, SIZE, SIZE, 0, GL30.GL_RG, GL11.GL_FLOAT, DATA);
        }
        else
        {
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, SIZE, SIZE, GL30.GL_RG, GL11.GL_FLOAT, DATA);
        }

        GlStateManager._bindTexture(previous);
        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, unpack);
    }

    private static class Column
    {
        private final float[] data = new float[512];
        private final long time;

        private Column(ClientWorld world, int cx, int cz, long time)
        {
            this.time = time;

            BlockPos.Mutable pos = new BlockPos.Mutable();

            for (int i = 0; i < 256; i++)
            {
                int x = (cx << 4) + (i & 15);
                int z = (cz << 4) + (i >> 4);
                int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
                BlockState state = world.getBlockState(pos.set(x, top - 1, z));

                this.data[i * 2] = top;
                this.data[i * 2 + 1] = state.getFluidState().isEmpty() && !state.isIn(BlockTags.LEAVES) ? 1F : 0F;
            }
        }
    }
}
