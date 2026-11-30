package mchorse.bbs_mod.physics.engine;

import com.github.stephengold.joltjni.BroadPhaseLayerInterfaceTable;
import com.github.stephengold.joltjni.ObjectLayerPairFilterTable;
import com.github.stephengold.joltjni.ObjectVsBroadPhaseLayerFilterTable;

public final class PhysicsLayers
{
    public static final int STATIC = 0;

    public static final int MOVING = 1;

    public static final int BONE = 2;

    public static final int GHOST = 3;

    public static final int CLOTH = 4;

    public static final int CLOTH_PROXY = 5;

    public static final int OBJECT_LAYERS = 6;

    private static final int BP_STATIC = 0;

    public static final int BROAD_PHASE_STATIC = BP_STATIC;
    private static final int BP_MOVING = 1;
    private static final int BROAD_PHASE_LAYERS = 2;

    private PhysicsLayers()
    {}

    public static ObjectLayerPairFilterTable newPairFilter()
    {
        ObjectLayerPairFilterTable filter = new ObjectLayerPairFilterTable(OBJECT_LAYERS);

        filter.enableCollision(STATIC, MOVING);
        filter.enableCollision(MOVING, MOVING);
        filter.enableCollision(MOVING, BONE);

        filter.enableCollision(CLOTH, STATIC);
        filter.enableCollision(CLOTH, MOVING);
        filter.enableCollision(CLOTH, BONE);

        filter.enableCollision(CLOTH, CLOTH_PROXY);

        return filter;
    }

    public static BroadPhaseLayerInterfaceTable newBroadPhaseLayers()
    {
        BroadPhaseLayerInterfaceTable table = new BroadPhaseLayerInterfaceTable(OBJECT_LAYERS, BROAD_PHASE_LAYERS);

        table.mapObjectToBroadPhaseLayer(STATIC, BP_STATIC);
        table.mapObjectToBroadPhaseLayer(MOVING, BP_MOVING);
        table.mapObjectToBroadPhaseLayer(BONE, BP_MOVING);
        table.mapObjectToBroadPhaseLayer(GHOST, BP_MOVING);
        table.mapObjectToBroadPhaseLayer(CLOTH, BP_MOVING);
        table.mapObjectToBroadPhaseLayer(CLOTH_PROXY, BP_MOVING);

        return table;
    }

    public static ObjectVsBroadPhaseLayerFilterTable newBroadPhaseFilter(BroadPhaseLayerInterfaceTable layers, ObjectLayerPairFilterTable pairs)
    {
        return new ObjectVsBroadPhaseLayerFilterTable(layers, OBJECT_LAYERS, pairs, BROAD_PHASE_LAYERS);
    }
}
