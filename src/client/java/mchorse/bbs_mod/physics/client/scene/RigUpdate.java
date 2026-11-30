package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import org.joml.Matrix4f;


public final class RigUpdate
{
    public final PhysicsWorld physics;
    public final FilmScene scene;

    public MatrixCache matrices;

    public Matrix4f actorWorld;

    public boolean reset;

    public RigUpdate(PhysicsWorld physics, FilmScene scene)
    {
        this.physics = physics;
        this.scene = scene;
    }

    public RigUpdate on(MatrixCache matrices, Matrix4f actorWorld, boolean reset)
    {
        this.matrices = matrices;
        this.actorWorld = actorWorld;
        this.reset = reset;

        return this;
    }
}
