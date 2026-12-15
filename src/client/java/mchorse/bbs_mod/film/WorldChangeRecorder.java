package mchorse.bbs_mod.film;

import mchorse.bbs_mod.film.world.WorldBlockChange;
import mchorse.bbs_mod.film.world.WorldEventBlock;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.recap.RecapWorldOverlay;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class WorldChangeRecorder
{
    private static final int LIMIT = 200000;
    private static final int GAP = 40;
    private static final int INTERACT_WINDOW = 3;
    private static final int INTERACT_RADIUS_SQ = 16;

    private static final int OTHER = 0;
    private static final int TREE = 1;
    private static final int CROP = 2;
    private static final int FIRE = 3;
    private static final int FLUID = 4;
    private static final int EXPLOSION = 5;
    private static final int CATEGORIES = 6;
    private static final int EXPLOSION_MIN = 8;
    private static final int DEATH_RADIUS_SQ = 64 * 64;
    private static final int DEATH_LEAD = 20;
    private static final int DEATH_TAIL = 30;

    private static WorldChangeRecorder current;

    private final List<MobDeath> deaths = new ArrayList<>();
    private final Set<Integer> seenDead = new HashSet<>();

    private final List<WorldBlockChange> pending = new ArrayList<>();

    private boolean enabled;
    private int tick = -1;
    private int interactTick = -1000;
    private BlockPos interactPos;
    private BlockPos placePos;

    public void start(mchorse.bbs_mod.film.Film film)
    {
        this.pending.clear();
        this.deaths.clear();
        this.seenDead.clear();
        this.enabled = film != null && film.recordWorldEvents.get();
        this.tick = -1;
        this.interactTick = -1000;

        if (this.enabled)
        {
            current = this;
        }
    }

    public void update(int tick)
    {
        if (!this.enabled)
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        this.tick = tick;

        this.scanDeaths(mc, tick);

        if (mc.options.attackKey.isPressed() || mc.options.useKey.isPressed())
        {
            this.interactTick = tick;

            if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK)
            {
                this.interactPos = hit.getBlockPos();
                this.placePos = hit.getBlockPos().offset(hit.getSide());
            }
            else
            {
                this.interactPos = mc.player == null ? null : mc.player.getBlockPos();
                this.placePos = this.interactPos;
            }
        }
    }

    public void stop()
    {
        if (current == this)
        {
            current = null;
        }
    }

    public static void onBlockChanged(ClientWorld world, BlockPos pos, BlockState from, BlockState to)
    {
        WorldChangeRecorder recorder = current;

        if (recorder == null || recorder.tick < 0 || WorldChangePlayer.isApplying() || RecapWorldOverlay.isApplying())
        {
            return;
        }

        recorder.add(pos, from, to);
    }

    private boolean isPlayerInteraction(BlockPos pos)
    {
        if (this.tick - this.interactTick > INTERACT_WINDOW)
        {
            return false;
        }

        return this.near(pos, this.interactPos) || this.near(pos, this.placePos);
    }

    private boolean near(BlockPos pos, BlockPos other)
    {
        return other != null && pos.getSquaredDistance(other) <= INTERACT_RADIUS_SQ;
    }

    private void add(BlockPos pos, BlockState from, BlockState to)
    {
        if (this.pending.size() >= LIMIT || this.isPlayerInteraction(pos))
        {
            return;
        }

        this.pending.add(new WorldBlockChange(this.tick, pos.getX(), pos.getY(), pos.getZ(), from, to));
    }

    private void scanDeaths(MinecraftClient mc, int tick)
    {
        if (mc.world == null || mc.player == null)
        {
            return;
        }

        for (Entity entity : mc.world.getEntities())
        {
            if (!(entity instanceof LivingEntity living) || entity instanceof PlayerEntity || !living.isDead())
            {
                continue;
            }

            if (entity.squaredDistanceTo(mc.player) > DEATH_RADIUS_SQ || !this.seenDead.add(entity.getId()))
            {
                continue;
            }

            if (this.deaths.size() < 512)
            {
                this.deaths.add(new MobDeath(tick, Registries.ENTITY_TYPE.getId(entity.getType()).toString(), entity.getX(), entity.getY(), entity.getZ(), entity.getYaw()));
            }
        }
    }

    public boolean isEmpty()
    {
        return this.pending.isEmpty() && this.deaths.isEmpty();
    }

    private static int categorize(WorldBlockChange change)
    {
        BlockState from = change.from;
        BlockState to = change.to;

        if (from.isIn(BlockTags.FIRE) || to.isIn(BlockTags.FIRE))
        {
            return FIRE;
        }

        if (from.isIn(BlockTags.SAPLINGS) || to.isIn(BlockTags.LOGS) || to.isIn(BlockTags.LEAVES) || from.isIn(BlockTags.LEAVES) && !to.isAir())
        {
            return TREE;
        }

        if (from.isIn(BlockTags.CROPS) || to.isIn(BlockTags.CROPS))
        {
            return CROP;
        }

        if (!from.getFluidState().isEmpty() || !to.getFluidState().isEmpty())
        {
            return FLUID;
        }

        return OTHER;
    }

    private static boolean isRemoval(WorldBlockChange change)
    {
        BlockState from = change.from;

        return change.to.isAir() && !from.isAir() && from.getFluidState().isEmpty() && !from.isIn(BlockTags.LEAVES) && !from.isIn(BlockTags.LOGS);
    }

    private int[] classify()
    {
        int[] categories = new int[this.pending.size()];

        for (int i = 0; i < categories.length; i++)
        {
            categories[i] = categorize(this.pending.get(i));
        }

        int i = 0;

        while (i < categories.length)
        {
            if (categories[i] != OTHER || !isRemoval(this.pending.get(i)))
            {
                i++;

                continue;
            }

            int end = i;
            int count = 1;

            for (int j = i + 1; j < categories.length; j++)
            {
                WorldBlockChange next = this.pending.get(j);

                if (next.tick - this.pending.get(end).tick > 2)
                {
                    break;
                }

                if (categories[j] == OTHER && isRemoval(next))
                {
                    end = j;
                    count++;
                }
            }

            if (count >= EXPLOSION_MIN)
            {
                for (int j = i; j <= end; j++)
                {
                    if (categories[j] == OTHER && isRemoval(this.pending.get(j)))
                    {
                        categories[j] = EXPLOSION;
                    }
                }
            }

            i = end + 1;
        }

        return categories;
    }

    private static String typeOf(int category)
    {
        return switch (category)
        {
            case TREE -> WorldEventBlock.TYPE_TREE_GROWTH;
            case CROP -> WorldEventBlock.TYPE_CROP_GROWTH;
            case FIRE -> WorldEventBlock.TYPE_FIRE;
            case FLUID -> WorldEventBlock.TYPE_FLUID;
            case EXPLOSION -> WorldEventBlock.TYPE_EXPLOSION;
            default -> WorldEventBlock.TYPE_BLOCK_BATCH;
        };
    }

    private static String keyOf(int category)
    {
        return switch (category)
        {
            case TREE -> "tree";
            case CROP -> "crop";
            case FIRE -> "fire";
            case FLUID -> "fluid";
            case EXPLOSION -> "explosion";
            default -> "batch";
        };
    }

    public void commitToFilm(Film film)
    {
        if (film == null || film.worldTimeline == null || this.isEmpty())
        {
            return;
        }

        int[] categories = this.classify();

        for (int category = 0; category < CATEGORIES; category++)
        {
            List<WorldBlockChange> burst = null;
            int last = 0;
            int gap = category == EXPLOSION ? 10 : GAP;

            for (int i = 0; i < categories.length + 1; i++)
            {
                WorldBlockChange change = i < categories.length && categories[i] == category ? this.pending.get(i) : null;

                if (i < categories.length && change == null)
                {
                    continue;
                }

                if (burst != null && (change == null || change.tick - last > gap))
                {
                    this.addEvent(film, category, burst);
                    burst = null;
                }

                if (change != null)
                {
                    if (burst == null)
                    {
                        burst = new ArrayList<>();
                    }

                    burst.add(change);
                    last = change.tick;
                }
            }
        }

        for (MobDeath death : this.deaths)
        {
            int start = Math.max(0, death.tick - DEATH_LEAD);
            int deathAt = death.tick - start;
            WorldEventBlock block = WorldEventBlock.createWorldEvent(WorldEventBlock.TYPE_MOB_DEATH, L10n.lang("bbs.ui.world.event.mob_death").get(), start, deathAt + DEATH_TAIL, this.freeLayer(film, start, start + deathAt + DEATH_TAIL));

            block.entityType = death.type;
            block.originX = death.x;
            block.originY = death.y;
            block.originZ = death.z;
            block.originYaw = death.yaw;
            block.deathAt = deathAt;
            film.worldTimeline.addBlock(block);
        }

        this.pending.clear();
        this.deaths.clear();
    }

    private void addEvent(Film film, int category, List<WorldBlockChange> group)
    {
        int start = group.get(0).tick;
        int end = group.get(group.size() - 1).tick;
        int duration = Math.max(10, end - start + 1);
        String title = L10n.lang("bbs.ui.world.event." + keyOf(category)).get() + " " + group.size();
        WorldEventBlock block = WorldEventBlock.createWorldEvent(typeOf(category), title, start, duration, this.freeLayer(film, start, start + duration));
        double x = 0D;
        double y = 0D;
        double z = 0D;

        for (WorldBlockChange change : group)
        {
            block.changes.add(new WorldBlockChange(change.tick - start, change.x, change.y, change.z, change.from, change.to));
            x += change.x + 0.5D;
            y += change.y + 0.5D;
            z += change.z + 0.5D;
        }

        block.originX = x / group.size();
        block.originY = y / group.size();
        block.originZ = z / group.size();
        film.worldTimeline.addBlock(block);
    }

    private int freeLayer(Film film, int start, int end)
    {
        for (int layer = 0; layer < 64; layer++)
        {
            boolean free = true;

            for (WorldEventBlock other : film.worldTimeline.getBlocks())
            {
                if (other != null && other.layer == layer && other.startTick < end && other.getEndTick() > start)
                {
                    free = false;

                    break;
                }
            }

            if (free)
            {
                return layer;
            }
        }

        return 0;
    }

    private record MobDeath(int tick, String type, double x, double y, double z, float yaw)
    {}
}
