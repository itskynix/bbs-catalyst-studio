package mchorse.bbs_mod.forms.structure;

import com.mojang.logging.LogUtils;
//? if >=1.21 {
import net.minecraft.component.type.MapIdComponent;
import net.minecraft.recipe.BrewingRecipeRegistry;
//?}
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.map.MapState;
import net.minecraft.recipe.RecipeManager;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.resource.featuretoggle.FeatureSet;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.MutableWorldProperties;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkManager;
import net.minecraft.world.entity.EntityLookup;
import net.minecraft.world.event.GameEvent;
import net.minecraft.world.tick.QueryableTickScheduler;
//? if >=1.20.4
import net.minecraft.world.tick.TickManager;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.List;
import java.util.Map;

public class StructureWorld extends World
{
    private static final Logger LOGGER = LogUtils.getLogger();

    private static boolean reportedFailure;

    private final ClientWorld delegate;
    private final StructureRenderData data;
    private final Map<BlockPos, BlockEntity> blockEntities;

    private StructureWorld(ClientWorld delegate, StructureRenderData data, Map<BlockPos, BlockEntity> blockEntities)
    {
        super(
            (MutableWorldProperties) delegate.getLevelProperties(),
            delegate.getRegistryKey(),
            delegate.getRegistryManager(),
            delegate.getDimensionEntry(),
            delegate.getProfilerSupplier(),
            true,
            false,
            0L,
            0
        );

        this.delegate = delegate;
        this.data = data;
        this.blockEntities = blockEntities;
    }

    @Nullable
    public static World create(StructureRenderData data, Map<BlockPos, BlockEntity> blockEntities)
    {
        ClientWorld world = MinecraftClient.getInstance().world;

        if (world == null)
        {
            return null;
        }

        try
        {
            return new StructureWorld(world, data, blockEntities);
        }
        catch (Exception e)
        {
            if (!reportedFailure)
            {
                reportedFailure = true;

                LOGGER.warn("Couldn't build a structure-backed world, block entities will see the real world instead", e);
            }

            return null;
        }
    }

    @Override
    public BlockState getBlockState(BlockPos pos)
    {
        return this.data.getBlockState(pos);
    }

    @Override
    public FluidState getFluidState(BlockPos pos)
    {
        return this.data.getBlockState(pos).getFluidState();
    }

    @Nullable
    @Override
    public BlockEntity getBlockEntity(BlockPos pos)
    {
        return this.blockEntities.get(pos);
    }

    @Override
    public ChunkManager getChunkManager()
    {
        return this.delegate.getChunkManager();
    }

    @Override
    public QueryableTickScheduler<net.minecraft.block.Block> getBlockTickScheduler()
    {
        return this.delegate.getBlockTickScheduler();
    }

    @Override
    public QueryableTickScheduler<net.minecraft.fluid.Fluid> getFluidTickScheduler()
    {
        return this.delegate.getFluidTickScheduler();
    }

    //? if >=1.20.4 {
    @Override
    public TickManager getTickManager()
    {
        return this.delegate.getTickManager();
    }
    //?}

    @Override
    public RecipeManager getRecipeManager()
    {
        return this.delegate.getRecipeManager();
    }

    @Override
    public Scoreboard getScoreboard()
    {
        return this.delegate.getScoreboard();
    }

    @Override
    public FeatureSet getEnabledFeatures()
    {
        return this.delegate.getEnabledFeatures();
    }

    @Override
    public float getBrightness(Direction direction, boolean shaded)
    {
        return StructureLighting.getBrightness(direction, shaded);
    }

    @Override
    public int getLightLevel(LightType type, BlockPos pos)
    {
        return this.data.getLighting().getLightLevel(type, pos);
    }

    @Override
    public RegistryEntry<Biome> getGeneratorStoredBiome(int biomeX, int biomeY, int biomeZ)
    {
        return this.delegate.getGeneratorStoredBiome(biomeX, biomeY, biomeZ);
    }

    @Override
    public List<? extends PlayerEntity> getPlayers()
    {
        return List.of();
    }

    @Override
    protected EntityLookup<Entity> getEntityLookup()
    {
        return null;
    }

    @Nullable
    @Override
    public Entity getEntityById(int id)
    {
        return null;
    }

    //? if >=1.21 {
    @Nullable
    @Override
    public MapState getMapState(MapIdComponent id)
    {
        return null;
    }

    @Override
    public void putMapState(MapIdComponent id, MapState state)
    {
    }

    @Override
    public MapIdComponent increaseAndGetMapId()
    {
        return new MapIdComponent(0);
    }

    @Override
    public BrewingRecipeRegistry getBrewingRecipeRegistry()
    {
        return this.delegate.getBrewingRecipeRegistry();
    }
    //?} else {
    /*@Nullable
    @Override
    public MapState getMapState(String id)
    {
        return null;
    }

    @Override
    public void putMapState(String id, MapState state)
    {
    }

    @Override
    public int getNextMapId()
    {
        return 0;
    }
    *///?}

    @Override
    public void updateListeners(BlockPos pos, BlockState oldState, BlockState newState, int flags)
    {
    }

    @Override
    public void setBlockBreakingInfo(int entityId, BlockPos pos, int progress)
    {
    }

    @Override
    public void playSound(@Nullable PlayerEntity except, double x, double y, double z, RegistryEntry<SoundEvent> sound, SoundCategory category, float volume, float pitch, long seed)
    {
    }

    @Override
    public void playSoundFromEntity(@Nullable PlayerEntity except, Entity entity, RegistryEntry<SoundEvent> sound, SoundCategory category, float volume, float pitch, long seed)
    {
    }

    @Override
    public void syncWorldEvent(@Nullable PlayerEntity player, int eventId, BlockPos pos, int data)
    {
    }

    @Override
    public void emitGameEvent(/*$ ge*/RegistryEntry<GameEvent>/**/ event, Vec3d emitterPos, GameEvent.Emitter emitter)
    {
    }

    @Override
    public String asString()
    {
        return "StructureWorld";
    }
}
