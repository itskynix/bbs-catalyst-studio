package mchorse.bbs_mod.blocks.entities;

import net.minecraft.registry.RegistryWrapper;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.blocks.ModelBlock;
import mchorse.bbs_mod.blocks.collision.ModelColliders;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.api.events.ModelBlockEntityUpdateCallback;
import mchorse.bbs_mod.cubic.animation.ActionConfig;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

public class ModelBlockEntity extends BlockEntity
{
    private ModelProperties properties = new ModelProperties();
    private IEntity entity = new StubEntity();

    private float lastYaw = Float.NaN;
    private float currentYaw = Float.NaN;
    private boolean initializedRedstone;
    private boolean lastRedstonePowered;
    private boolean redstoneActive;

    public ModelBlockEntity(BlockPos pos, BlockState state)
    {
        super(BBSMod.MODEL_BLOCK_ENTITY, pos, state);
    }

    public String getName()
    {
        BlockPos pos = this.getPos();
        Form form = this.getProperties().getForm();
        String s = "(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")";

        if (form != null)
        {
            s += " " + form.getDisplayName();
        }

        return s;
    }

    public ModelProperties getProperties()
    {
        return this.properties;
    }

    public IEntity getEntity()
    {
        return this.entity;
    }

    public void setLookYaw(float yaw)
    {
        this.lastYaw = yaw;
        this.currentYaw = yaw;
    }

    public float updateLookYawContinuous(float yaw)
    {
        if (Float.isNaN(this.currentYaw))
        {
            this.setLookYaw(yaw);

            return this.currentYaw;
        }

        float diff = yaw - this.lastYaw;

        while (diff > Math.PI) diff -= (float) (Math.PI * 2);
        while (diff < -Math.PI) diff += (float) (Math.PI * 2);

        this.currentYaw += diff;
        this.lastYaw = yaw;

        return this.currentYaw;
    }

    public void resetLookYaw()
    {
        this.lastYaw = this.currentYaw = Float.NaN;
    }

    public void snapLookYawToBase(float lastYaw, float currentYaw)
    {
        this.lastYaw = lastYaw;
        this.currentYaw = currentYaw;
    }

    public static java.util.function.BiConsumer<ModelBlockEntity, IEntity> CLIENT_AI;

    public void tick(World world, BlockPos pos, BlockState state)
    {
        ModelBlockEntityUpdateCallback.EVENT.invoker().update(this);

        this.properties.getEquipment().apply(this.entity);

        mchorse.bbs_mod.utils.pose.Transform transform = this.properties.getTransform();
        double x = pos.getX() + 0.5D + transform.translate.x;
        double y = pos.getY() + transform.translate.y;
        double z = pos.getZ() + 0.5D + transform.translate.z;

        this.entity.setPrevX(x);
        this.entity.setPrevY(y);
        this.entity.setPrevZ(z);
        this.entity.setPosition(x, y, z);

        if (CLIENT_AI != null && world.isClient())
        {
            CLIENT_AI.accept(this, this.entity);
        }

        this.entity.update();
        this.entity.setWorld(world);
        this.updateRedstoneAnimation(world, pos);
        this.properties.update(this.entity);
    }

    private void updateRedstoneAnimation(World world, BlockPos pos)
    {
        if (this.properties.getAnimationName().isEmpty())
        {
            return;
        }

        if (!this.properties.isRedstoneTrigger())
        {
            this.initializedRedstone = false;
            this.redstoneActive = false;
            this.properties.applyAnimationToForm(false);

            return;
        }

        boolean powered = world.isReceivingRedstonePower(pos);

        if (!this.initializedRedstone)
        {
            this.initializedRedstone = true;
            this.lastRedstonePowered = powered;
            this.redstoneActive = powered;

            if (powered && this.properties.getForm() instanceof ModelForm modelForm)
            {
                modelForm.restartActions();
            }
        }
        else if (powered && !this.lastRedstonePowered)
        {
            this.redstoneActive = true;

            if (this.properties.getForm() instanceof ModelForm modelForm)
            {
                modelForm.restartActions();
            }
        }

        this.lastRedstonePowered = powered;

        ActionConfig.PlaybackMode mode = this.properties.getAnimationMode();
        boolean paused = (mode == ActionConfig.PlaybackMode.LOOP || mode == ActionConfig.PlaybackMode.PING_PONG) ? !powered : !this.redstoneActive;

        this.properties.applyAnimationToForm(paused);
    }

    @Override
    public void setWorld(World world)
    {
        super.setWorld(world);

        ModelColliders.add(world, this);
    }

    @Override
    public void cancelRemoval()
    {
        super.cancelRemoval();

        ModelColliders.add(this.world, this);
    }

    @Override
    public void markRemoved()
    {
        super.markRemoved();

        ModelColliders.remove(this.world, this);

        this.entity.setWorld(null);
    }

    public VoxelShape getShape()
    {
        return this.properties.getBody().buildShape(this.properties.getForm(), this.properties.getTransform());
    }

    @Nullable
    @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket()
    {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    //? if >=1.21 {
    /*@Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registryLookup)
    {
        return createNbt(registryLookup);
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup)
    {
        super.writeNbt(nbt, registryLookup);
    *///?} else {
    @Override
    public NbtCompound toInitialChunkDataNbt()
    {
        return createNbt();
    }

    @Override
    protected void writeNbt(NbtCompound nbt)
    {
        super.writeNbt(nbt);
    //?}

        MapType data = this.properties.toData();

        DataStorageUtils.writeToNbtCompound(nbt, "Properties", data);
    }

    //? if >=1.21 {
    /*@Override
    public void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup)
    {
        super.readNbt(nbt, registryLookup);
    *///?} else {
    @Override
    public void readNbt(NbtCompound nbt)
    {
        super.readNbt(nbt);
    //?}

        BaseType baseType = DataStorageUtils.readFromNbtCompound(nbt, "Properties");

        mchorse.bbs_mod.utils.pose.Transform held = null;

        if (this.world != null && this.world.isClient() && CLIENT_HELD.test(this.pos))
        {
            held = new mchorse.bbs_mod.utils.pose.Transform();
            held.copy(this.properties.getTransform());
        }

        if (baseType instanceof MapType mapType)
        {
            this.properties.fromData(mapType);
        }

        if (held != null)
        {
            this.properties.getTransform().copy(held);
        }
    }

    public static java.util.function.Predicate<BlockPos> CLIENT_HELD = (pos) -> false;

    public void updateForm(MapType data, World world)
    {
        this.properties.fromData(data);

        BlockPos pos = this.getPos();

        if (!world.isClient())
        {
            ModelBlock.mirrorBlockState(world, pos);
        }

        BlockState blockState = world.getBlockState(pos);

        world.updateListeners(pos, blockState, blockState, Block.NOTIFY_LISTENERS);
        world.markDirty(pos);
    }
}