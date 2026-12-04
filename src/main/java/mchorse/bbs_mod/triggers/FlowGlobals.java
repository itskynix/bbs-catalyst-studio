package mchorse.bbs_mod.triggers;

import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class FlowGlobals extends PersistentState
{
    private static final String ID = "bbs_flow_variables";

    //? if >=1.21 {
    private static final Type<FlowGlobals> TYPE = new Type<>(FlowGlobals::new, (nbt, lookup) -> read(nbt), DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    //?} else {
    /*private static final Type<FlowGlobals> TYPE = new Type<>(FlowGlobals::new, FlowGlobals::read, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    *///?}

    private final Map<String, String> global = new HashMap<>();
    private final Map<String, String> entity = new HashMap<>();

    public static FlowGlobals get(MinecraftServer server)
    {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, ID);
    }

    public String getGlobal(String name)
    {
        return this.global.get(name);
    }

    public void setGlobal(String name, String value)
    {
        if (!value.equals(this.global.put(name, value)))
        {
            this.markDirty();
        }
    }

    public String getEntity(UUID uuid, String name)
    {
        return this.entity.get(uuid + "/" + name);
    }

    public void setEntity(UUID uuid, String name, String value)
    {
        if (!value.equals(this.entity.put(uuid + "/" + name, value)))
        {
            this.markDirty();
        }
    }

    private static FlowGlobals read(NbtCompound nbt)
    {
        FlowGlobals globals = new FlowGlobals();
        NbtCompound global = nbt.getCompound("global");
        NbtCompound entity = nbt.getCompound("entity");

        for (String key : global.getKeys()) globals.global.put(key, global.getString(key));
        for (String key : entity.getKeys()) globals.entity.put(key, entity.getString(key));

        return globals;
    }

    @Override
    //? if >=1.21 {
    public NbtCompound writeNbt(NbtCompound nbt, net.minecraft.registry.RegistryWrapper.WrapperLookup lookup)
    //?} else {
    /*public NbtCompound writeNbt(NbtCompound nbt)
    *///?}
    {
        NbtCompound global = new NbtCompound();
        NbtCompound entity = new NbtCompound();

        this.global.forEach(global::putString);
        this.entity.forEach(entity::putString);
        nbt.put("global", global);
        nbt.put("entity", entity);

        return nbt;
    }
}
