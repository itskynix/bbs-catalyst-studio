package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BoxShape;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.ShapeResult;
import com.github.stephengold.joltjni.StaticCompoundShapeSettings;
import com.github.stephengold.joltjni.Vec3;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import com.github.stephengold.joltjni.readonly.ConstShape;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.engine.PhysicsLayers;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import mchorse.bbs_mod.physics.engine.JoltRelease;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class WorldCollider
{
    public static final int SECTION = 16;

    public static final class Section
    {
        public final int sx;
        public final int sy;
        public final int sz;
        ConstShape shape;
        int boxes;
        int generation = -1;

        Section(int sx, int sy, int sz)
        {
            this.sx = sx;
            this.sy = sy;
            this.sz = sz;
        }

        public boolean holds(int x, int y, int z)
        {
            return Math.floorDiv(x, SECTION) == this.sx && Math.floorDiv(y, SECTION) == this.sy && Math.floorDiv(z, SECTION) == this.sz;
        }
    }

    public static final class Window
    {
        private final int radius;
        private final int below;
        private final int above;
        private int boxes;
        private final List<int[]> areas;
        private final List<int[]> accepted;
        private final List<Section> sections;
        private byte[] ground;
        private final double originX;
        private final double originY;
        private final double originZ;

        Window(int radius, int below, int above, int boxes, List<int[]> areas, List<int[]> accepted, List<Section> sections, byte[] ground, double originX, double originY, double originZ)
        {
            this.radius = radius;
            this.below = below;
            this.above = above;
            this.boxes = boxes;
            this.areas = areas;
            this.accepted = accepted;
            this.sections = sections;
            this.ground = ground;
            this.originX = originX;
            this.originY = originY;
            this.originZ = originZ;
        }

        public int radius()
        {
            return this.radius;
        }

        public int below()
        {
            return this.below;
        }

        public int above()
        {
            return this.above;
        }

        public int boxes()
        {
            return this.boxes;
        }

        public List<int[]> areas()
        {
            return this.areas;
        }

        public List<Section> sections()
        {
            return this.sections;
        }

        public byte[] ground()
        {
            return this.ground;
        }

        public void release()
        {
            for (Section section : this.sections)
            {
                JoltRelease.release(section.shape);
                section.shape = null;
            }
        }

        public boolean covers(List<double[]> centers, double originX, double originY, double originZ)
        {
            for (double[] center : centers)
            {
                int x = (int) Math.floor(center[0]) - (int) Math.floor(originX);
                int y = (int) Math.floor(center[1]) - (int) Math.floor(originY);
                int z = (int) Math.floor(center[2]) - (int) Math.floor(originZ);

                if (!isCovered(this.areas, x, y, z, this.radius, this.below, this.above))
                {
                    return false;
                }
            }

            return true;
        }

        public boolean contains(double x, double y, double z)
        {
            for (int[] area : this.areas)
            {
                if (x >= area[0] - this.radius && x <= area[0] + this.radius + 1
                    && z >= area[2] - this.radius && z <= area[2] + this.radius + 1
                    && y >= area[1] - this.below && y <= area[1] + this.above + 1)
                {
                    return true;
                }
            }

            return false;
        }

        public boolean collects(int x, int y, int z)
        {
            return claimedBy(this.accepted, this.accepted.size(), x, y, z, this.radius);
        }

        public int sectionOf(int x, int y, int z)
        {
            for (int i = 0; i < this.sections.size(); i++)
            {
                if (this.sections.get(i).holds(x, y, z))
                {
                    return i;
                }
            }

            return -1;
        }

        public ConstShape shapeFor(World world, int index, int generation)
        {
            Section section = this.sections.get(index);

            if (section.generation != generation)
            {
                section.generation = generation;

                return this.rebuild(world, index);
            }

            return section.shape;
        }

        public ConstShape rebuild(World world, int index)
        {
            Section section = this.sections.get(index);
            Fingerprint edit = new Fingerprint().put(this.ground).put(section.sx).put(section.sy).put(section.sz);
            StaticCompoundShapeSettings compound = new StaticCompoundShapeSettings();
            BlockPos.Mutable pos = new BlockPos.Mutable();
            BlockPos.Mutable probe = new BlockPos.Mutable();
            int boxes = 0;
            int x0 = section.sx * SECTION;
            int y0 = section.sy * SECTION;
            int z0 = section.sz * SECTION;

            for (int y = y0; y < y0 + SECTION; y++)
            {
                for (int x = x0; x < x0 + SECTION; x++)
                {
                    for (int z = z0; z < z0 + SECTION; z++)
                    {
                        if (!this.collects(x, y, z))
                        {
                            continue;
                        }

                        pos.set(x, y, z);

                        BlockState state = world.getBlockState(pos);

                        if (state.isAir())
                        {
                            continue;
                        }

                        VoxelShape shape = state.getCollisionShape(world, pos);

                        if (shape.isEmpty() || (Block.isShapeFullCube(shape) && isBuried(world, probe, x, y, z)))
                        {
                            continue;
                        }

                        for (Box box : shape.getBoundingBoxes())
                        {
                            if (addBox(compound, edit, box, x - this.originX, y - this.originY, z - this.originZ))
                            {
                                boxes += 1;
                            }
                        }
                    }
                }
            }

            if (boxes == 0)
            {
                addPlaceholder(compound, section, world, this.originX, this.originY, this.originZ);
            }

            ShapeResult result = compound.create();

            if (result.hasError())
            {
                BBSPhysics.LOGGER.error("Could not rebuild a section of world collision: {}", result.getError());
                JoltRelease.release(result, compound);

                return null;
            }

            ConstShape shape = JoltRelease.take(result);

            JoltRelease.release(compound, section.shape);
            this.boxes += boxes - section.boxes;
            section.shape = shape;
            section.boxes = boxes;
            this.ground = edit.put(boxes).digest();

            return shape;
        }
    }

    private static final float CONVEX_RADIUS = 0.05F;

    private static final float MIN_HALF_EXTENT = 0.005F;

    private static final int PLACEHOLDER_DEPTH = 256;

    private WorldCollider()
    {}

    public static Window build(PhysicsWorld physics, World world, double originX, double originY, double originZ, List<double[]> centers,
        int radius, int below, int above, List<Integer> bodies)
    {
        List<int[]> areas = new ArrayList<>(1);
        Fingerprint ground = new Fingerprint().put(radius).put(below).put(above);

        if (world == null)
        {
            return new Window(radius, below, above, 0, areas, new ArrayList<>(0), new ArrayList<>(0), ground.put("no world").digest(), originX, originY, originZ);
        }

        List<int[]> accepted = new ArrayList<>(1);

        for (double[] center : centers)
        {
            int baseX = (int) Math.floor(center[0]);
            int baseY = (int) Math.floor(center[1]);
            int baseZ = (int) Math.floor(center[2]);

            if (isCovered(accepted, baseX, baseY, baseZ, radius, below, above))
            {
                continue;
            }

            int minY = Math.max(baseY - below, world.getBottomY());
            int maxY = Math.min(baseY + above, world.getTopY() - 1);

            if (minY <= maxY)
            {
                accepted.add(new int[] {baseX, baseY, baseZ, minY, maxY});
            }
        }

        if (accepted.isEmpty())
        {
            return new Window(radius, below, above, 0, areas, accepted, new ArrayList<>(0), ground.put("nothing accepted").digest(), originX, originY, originZ);
        }

        Map<Long, Section> sections = new LinkedHashMap<>();
        Map<Long, StaticCompoundShapeSettings> compounds = new LinkedHashMap<>();

        for (int[] area : accepted)
        {
            for (int sy = Math.floorDiv(area[3], SECTION); sy <= Math.floorDiv(area[4], SECTION); sy++)
            {
                for (int sx = Math.floorDiv(area[0] - radius, SECTION); sx <= Math.floorDiv(area[0] + radius, SECTION); sx++)
                {
                    for (int sz = Math.floorDiv(area[2] - radius, SECTION); sz <= Math.floorDiv(area[2] + radius, SECTION); sz++)
                    {
                        long key = key(sx, sy, sz);

                        if (!sections.containsKey(key))
                        {
                            sections.put(key, new Section(sx, sy, sz));
                            compounds.put(key, new StaticCompoundShapeSettings());
                        }
                    }
                }
            }
        }

        BlockPos.Mutable pos = new BlockPos.Mutable();
        BlockPos.Mutable probe = new BlockPos.Mutable();
        int boxes = 0;

        for (int at = 0; at < accepted.size(); at++)
        {
            int[] area = accepted.get(at);
            int baseX = area[0];
            int baseZ = area[2];
            int minY = area[3];
            int maxY = area[4];

            int spanX = radius * 2 + 1;
            int spanY = maxY - minY + 1;
            int spanZ = radius * 2 + 1;

            boolean[] full = new boolean[spanX * spanY * spanZ];

            for (int y = minY; y <= maxY; y++)
            {
                for (int x = baseX - radius; x <= baseX + radius; x++)
                {
                    for (int z = baseZ - radius; z <= baseZ + radius; z++)
                    {
                        pos.set(x, y, z);

                        BlockState state = world.getBlockState(pos);

                        if (state.isAir())
                        {
                            continue;
                        }

                        full[index(x - baseX, y - minY, z - baseZ, spanX, spanZ, radius)] = Block.isShapeFullCube(state.getCollisionShape(world, pos));
                    }
                }
            }

            for (int y = minY; y <= maxY; y++)
            {
                for (int x = baseX - radius; x <= baseX + radius; x++)
                {
                    for (int z = baseZ - radius; z <= baseZ + radius; z++)
                    {
                        if (claimedBy(accepted, at, x, y, z, radius))
                        {
                            continue;
                        }

                        if (full[index(x - baseX, y - minY, z - baseZ, spanX, spanZ, radius)]
                            && isBuried(world, probe, full, baseX, minY, baseZ, x, y, z, spanX, spanY, spanZ, radius))
                        {
                            continue;
                        }

                        pos.set(x, y, z);

                        BlockState state = world.getBlockState(pos);

                        if (state.isAir())
                        {
                            continue;
                        }

                        VoxelShape shape = state.getCollisionShape(world, pos);

                        if (shape.isEmpty())
                        {
                            continue;
                        }

                        long key = key(Math.floorDiv(x, SECTION), Math.floorDiv(y, SECTION), Math.floorDiv(z, SECTION));
                        StaticCompoundShapeSettings compound = compounds.get(key);
                        Section section = sections.get(key);

                        for (Box box : shape.getBoundingBoxes())
                        {
                            if (addBox(compound, ground, box, x - originX, y - originY, z - originZ))
                            {
                                boxes += 1;
                                section.boxes += 1;
                            }
                        }
                    }
                }
            }

            areas.add(new int[] {baseX - (int) Math.floor(originX), area[1] - (int) Math.floor(originY), baseZ - (int) Math.floor(originZ)});
        }

        if (boxes == 0)
        {
            for (StaticCompoundShapeSettings compound : compounds.values())
            {
                JoltRelease.release(compound);
            }

            return new Window(radius, below, above, 0, areas, accepted, new ArrayList<>(0), ground.put("no boxes").digest(), originX, originY, originZ);
        }

        List<Section> list = new ArrayList<>(sections.size());

        for (Map.Entry<Long, Section> entry : sections.entrySet())
        {
            Section section = entry.getValue();
            StaticCompoundShapeSettings compound = compounds.get(entry.getKey());

            if (section.boxes == 0)
            {
                addPlaceholder(compound, section, world, originX, originY, originZ);
            }

            ShapeResult result = compound.create();

            if (result.hasError())
            {
                BBSPhysics.LOGGER.error("Could not build world collision for a physics scene: {}", result.getError());
                JoltRelease.release(result, compound);

                for (Section done : list)
                {
                    JoltRelease.release(done.shape);
                }

                return new Window(radius, below, above, 0, new ArrayList<>(0), accepted, new ArrayList<>(0), ground.put("failed").digest(), originX, originY, originZ);
            }

            section.shape = JoltRelease.take(result);
            JoltRelease.release(compound);
            list.add(section);
        }

        for (Section section : list)
        {
            bodies.add(addGround(physics, section.shape));
        }

        int[] first = accepted.get(0);

        BBSPhysics.LOGGER.debug("World collision built from {} boxes in {} area(s) and {} sections, the first around ({}, {}, {}).",
            boxes, accepted.size(), list.size(), first[0], first[1], first[2]);

        return new Window(radius, below, above, boxes, areas, accepted, list, ground.put(boxes).digest(), originX, originY, originZ);
    }

    public static Window adopt(PhysicsWorld physics, Window window, List<Integer> bodies)
    {
        for (Section section : window.sections)
        {
            bodies.add(addGround(physics, section.shape));
        }

        return window;
    }

    private static int addGround(PhysicsWorld physics, ConstShape shape)
    {
        BodyCreationSettings settings = new BodyCreationSettings(shape, new RVec3(0D, 0D, 0D), Quat.sIdentity(), EMotionType.Static, PhysicsLayers.STATIC);

        settings.setFriction(0.6F);

        int id = physics.getBodies().createAndAddBody(settings, EActivation.DontActivate);

        JoltRelease.release(settings);

        return id;
    }

    private static void addPlaceholder(StaticCompoundShapeSettings compound, Section section, World world, double originX, double originY, double originZ)
    {
        BoxShape leaf = new BoxShape(new Vec3(0.25F, 0.25F, 0.25F), 0.05F);

        compound.addShape(new Vec3(
            (float) (section.sx * SECTION + SECTION / 2 - originX),
            (float) (world.getBottomY() - PLACEHOLDER_DEPTH - originY),
            (float) (section.sz * SECTION + SECTION / 2 - originZ)), Quat.sIdentity(), leaf);
        JoltRelease.release(leaf);
    }

    private static long key(int sx, int sy, int sz)
    {
        return ((long) (sx & 0x3FFFFF) << 42) | ((long) (sy & 0xFFFFF) << 22) | (sz & 0x3FFFFF);
    }

    private static boolean isCovered(List<int[]> accepted, int baseX, int baseY, int baseZ, int radius, int below, int above)
    {
        int margin = radius / 4;

        for (int[] area : accepted)
        {
            if (Math.abs(baseX - area[0]) <= radius - margin
                && Math.abs(baseZ - area[2]) <= radius - margin
                && baseY - area[1] >= -(below - below / 4)
                && baseY - area[1] <= above - above / 4)
            {
                return true;
            }
        }

        return false;
    }

    private static boolean claimedBy(List<int[]> accepted, int count, int x, int y, int z, int radius)
    {
        for (int i = 0; i < count; i++)
        {
            int[] area = accepted.get(i);

            if (Math.abs(x - area[0]) <= radius && Math.abs(z - area[2]) <= radius && y >= area[3] && y <= area[4])
            {
                return true;
            }
        }

        return false;
    }

    private static int index(int x, int y, int z, int spanX, int spanZ, int radius)
    {
        return ((y * spanX) + (x + radius)) * spanZ + (z + radius);
    }

    private static boolean isBuried(World world, BlockPos.Mutable probe, boolean[] full, int baseX, int minY, int baseZ, int x, int y, int z, int spanX, int spanY, int spanZ, int radius)
    {
        for (Direction direction : Direction.values())
        {
            int nx = x + direction.getOffsetX();
            int ny = y + direction.getOffsetY();
            int nz = z + direction.getOffsetZ();

            int lx = nx - baseX;
            int ly = ny - minY;
            int lz = nz - baseZ;

            boolean neighbour;

            if (lx < -radius || lx > radius || lz < -radius || lz > radius || ly < 0 || ly >= spanY)
            {
                probe.set(nx, ny, nz);

                neighbour = Block.isShapeFullCube(world.getBlockState(probe).getCollisionShape(world, probe));
            }
            else
            {
                neighbour = full[index(lx, ly, lz, spanX, spanZ, radius)];
            }

            if (!neighbour)
            {
                return false;
            }
        }

        return true;
    }

    private static boolean isBuried(World world, BlockPos.Mutable probe, int x, int y, int z)
    {
        for (Direction direction : Direction.values())
        {
            probe.set(x + direction.getOffsetX(), y + direction.getOffsetY(), z + direction.getOffsetZ());

            if (!Block.isShapeFullCube(world.getBlockState(probe).getCollisionShape(world, probe)))
            {
                return false;
            }
        }

        return true;
    }

    private static boolean addBox(StaticCompoundShapeSettings compound, Fingerprint ground, Box box, double blockX, double blockY, double blockZ)
    {
        float halfX = (float) (box.maxX - box.minX) * 0.5F;
        float halfY = (float) (box.maxY - box.minY) * 0.5F;
        float halfZ = (float) (box.maxZ - box.minZ) * 0.5F;

        if (halfX < MIN_HALF_EXTENT || halfY < MIN_HALF_EXTENT || halfZ < MIN_HALF_EXTENT)
        {
            return false;
        }

        float radius = Math.min(CONVEX_RADIUS, Math.min(halfX, Math.min(halfY, halfZ)));

        float centerX = (float) (blockX + (box.minX + box.maxX) * 0.5D);
        float centerY = (float) (blockY + (box.minY + box.maxY) * 0.5D);
        float centerZ = (float) (blockZ + (box.minZ + box.maxZ) * 0.5D);

        ground.put(centerX).put(centerY).put(centerZ).put(halfX).put(halfY).put(halfZ).put(radius);

        BoxShape leaf = new BoxShape(new Vec3(halfX, halfY, halfZ), radius);

        compound.addShape(new Vec3(centerX, centerY, centerZ), Quat.sIdentity(), leaf);
        JoltRelease.release(leaf);

        return true;
    }
}
