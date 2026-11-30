package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.physics.engine.PhysicsCache;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import mchorse.bbs_mod.physics.engine.RigMemory;
import org.joml.Vector3f;

public interface SceneRig
{
    default Form getForm()
    {
        return null;
    }

    default PoseEvaluation.Kind poseKind()
    {
        return PoseEvaluation.Kind.FORM;
    }

    default void captureFrame(RigUpdate update)
    {}

    void update(RigUpdate update);

    void remember(RigMemory memory);

    void recall(RigMemory memory, PhysicsWorld physics);

    default boolean needsRenderFrame()
    {
        return false;
    }

    default void renderFrame(RigUpdate update)
    {}

    default void record(PhysicsWorld physics, FilmScene scene, PhysicsCache cache, int tick)
    {}

    default void readCache(PhysicsCache cache, int tick, boolean teleport)
    {}

    default void bake(PhysicsCache cache, int tick, PhysicsBake bake)
    {}

    default void release()
    {}

    default void impulse(PhysicsWorld physics, SceneImpulse push)
    {}

    default boolean isLost()
    {
        return false;
    }

    default boolean isGhost()
    {
        return false;
    }

    default boolean getScenePosition(Vector3f out)
    {
        return false;
    }
}
