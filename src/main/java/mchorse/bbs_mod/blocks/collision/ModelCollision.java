package mchorse.bbs_mod.blocks.collision;

import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ByteArrayType;
import mchorse.bbs_mod.data.types.MapType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * Collision voxels baked from the geometry of a model block's form, relative to the block's minimum
 * corner. Boxes are only built for the parts something comes close to.
 */
public class ModelCollision implements IMapSerializable
{
    private float unit = 0.125F;
    private byte[] data = new byte[0];
    private int source;

    private CollisionSections sections;
    private Box bounds;
    private Cache cache;

    public boolean isEmpty()
    {
        return this.sections == null || this.sections.isEmpty();
    }

    /**
     * Fingerprint of the form and transform these voxels were baked from.
     */
    public int getSource()
    {
        return this.source;
    }

    public void set(CollisionVoxelizer.Result result, int source)
    {
        this.set(result.unit(), result.sections(), result.data(), source);
    }

    public void clear()
    {
        this.set(this.unit, null, new byte[0], 0);
    }

    private void set(float unit, CollisionSections sections, byte[] data, int source)
    {
        this.unit = unit;
        this.sections = sections;
        this.data = data;
        this.source = source;
        this.cache = null;
        this.bounds = sections == null || sections.isEmpty() ? null : this.computeBounds(sections);
    }

    private Box computeBounds(CollisionSections sections)
    {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;

        for (long key : sections.keys())
        {
            minX = Math.min(minX, CollisionSections.keyX(key));
            minY = Math.min(minY, CollisionSections.keyY(key));
            minZ = Math.min(minZ, CollisionSections.keyZ(key));
            maxX = Math.max(maxX, CollisionSections.keyX(key));
            maxY = Math.max(maxY, CollisionSections.keyY(key));
            maxZ = Math.max(maxZ, CollisionSections.keyZ(key));
        }

        double size = CollisionSections.SIZE * (double) this.unit;

        return new Box(minX * size, minY * size, minZ * size, (maxX + 1) * size, (maxY + 1) * size, (maxZ + 1) * size);
    }

    public void collect(BlockPos pos, Box query, BiConsumer<BlockPos, VoxelShape> consumer)
    {
        CollisionSections sections = this.sections;
        Box bounds = this.bounds;

        if (sections == null || bounds == null)
        {
            return;
        }

        Box local = query.offset(-pos.getX(), -pos.getY(), -pos.getZ());

        if (!bounds.intersects(local))
        {
            return;
        }

        Cache cache = this.getCache(pos);
        double size = CollisionSections.SIZE * (double) this.unit;
        int x1 = MathHelper.floor(Math.max(local.minX, bounds.minX) / size);
        int y1 = MathHelper.floor(Math.max(local.minY, bounds.minY) / size);
        int z1 = MathHelper.floor(Math.max(local.minZ, bounds.minZ) / size);
        int x2 = MathHelper.floor(Math.min(local.maxX, bounds.maxX) / size);
        int y2 = MathHelper.floor(Math.min(local.maxY, bounds.maxY) / size);
        int z2 = MathHelper.floor(Math.min(local.maxZ, bounds.maxZ) / size);

        for (int x = x1; x <= x2; x++)
        {
            for (int y = y1; y <= y2; y++)
            {
                for (int z = z1; z <= z2; z++)
                {
                    long key = CollisionSections.key(x, y, z);
                    long[] words = sections.section(key);

                    if (words == null)
                    {
                        continue;
                    }

                    int sx = x;
                    int sy = y;
                    int sz = z;

                    for (Part part : cache.parts().computeIfAbsent(key, (k) -> this.build(pos, words, sx, sy, sz)))
                    {
                        if (part.box().intersects(local))
                        {
                            consumer.accept(cache.pos(), part.shape());
                        }
                    }
                }
            }
        }
    }

    private Cache getCache(BlockPos pos)
    {
        Cache cache = this.cache;

        if (cache == null || !cache.pos().equals(pos))
        {
            cache = new Cache(pos.toImmutable(), new ConcurrentHashMap<>());
            this.cache = cache;
        }

        return cache;
    }

    /* Greedy merge along X, then Z, then Y. A row of 16 voxels along X is one 16 bit mask. */
    private List<Part> build(BlockPos pos, long[] words, int sectionX, int sectionY, int sectionZ)
    {
        int size = CollisionSections.SIZE;
        int[] rows = new int[size * size];
        List<Part> parts = new ArrayList<>();
        double unit = this.unit;

        for (int i = 0; i < rows.length; i++)
        {
            rows[i] = (int) (words[i >> 2] >>> ((i & 3) * size)) & 0xFFFF;
        }

        for (int y = 0; y < size; y++)
        {
            for (int z = 0; z < size; z++)
            {
                while (rows[y * size + z] != 0)
                {
                    int row = rows[y * size + z];
                    int x = Integer.numberOfTrailingZeros(row);
                    int width = Integer.numberOfTrailingZeros(~(row >>> x));
                    int mask = ((1 << width) - 1) << x;
                    int depth = 1;
                    int height = 1;

                    while (z + depth < size && (rows[y * size + z + depth] & mask) == mask)
                    {
                        depth += 1;
                    }

                    while (y + height < size && this.isLayerFull(rows, y + height, z, depth, mask))
                    {
                        height += 1;
                    }

                    for (int dy = 0; dy < height; dy++)
                    {
                        for (int dz = 0; dz < depth; dz++)
                        {
                            rows[(y + dy) * size + z + dz] &= ~mask;
                        }
                    }

                    int bx = sectionX * size + x;
                    int by = sectionY * size + y;
                    int bz = sectionZ * size + z;
                    Box box = new Box(bx * unit, by * unit, bz * unit, (bx + width) * unit, (by + height) * unit, (bz + depth) * unit);

                    parts.add(new Part(box, VoxelShapes.cuboid(box.offset(pos.getX(), pos.getY(), pos.getZ()))));
                }
            }
        }

        return parts;
    }

    private boolean isLayerFull(int[] rows, int y, int z, int depth, int mask)
    {
        for (int dz = 0; dz < depth; dz++)
        {
            if ((rows[y * CollisionSections.SIZE + z + dz] & mask) != mask)
            {
                return false;
            }
        }

        return true;
    }

    @Override
    public void fromData(MapType map)
    {
        BaseType type = map.get("voxels");
        float unit = map.getFloat("unit");

        if (!(type instanceof ByteArrayType array) || unit <= 0F)
        {
            this.clear();

            return;
        }

        /* The same data arrives with every update of the block, don't unpack it again */
        if (unit == this.unit && Arrays.equals(array.value, this.data))
        {
            this.source = map.getInt("source");

            return;
        }

        CollisionSections sections = CollisionSections.decompress(array.value);

        if (sections == null)
        {
            this.clear();

            return;
        }

        this.set(unit, sections, array.value, map.getInt("source"));
    }

    @Override
    public void toData(MapType map)
    {
        if (this.isEmpty())
        {
            return;
        }

        map.putFloat("unit", this.unit);
        map.putInt("source", this.source);
        map.put("voxels", new ByteArrayType(this.data));
    }

    private static record Part(Box box, VoxelShape shape)
    {}

    private static record Cache(BlockPos pos, Map<Long, List<Part>> parts)
    {}
}
