package mchorse.bbs_mod.physics.engine;

import java.util.function.IntConsumer;

public class PhysicsTimeline
{
    private final PhysicsWorld world;

    private int tick;

    public PhysicsTimeline(PhysicsWorld world)
    {
        this.world = world;
    }

    public int getTick()
    {
        return this.tick;
    }

    public void start()
    {
        this.tick = 0;
    }

    public void resume(int tick)
    {
        this.tick = tick;
    }

    public int step(IntConsumer pose)
    {
        pose.accept(this.tick + 1);

        this.world.step();

        this.tick += 1;

        return this.tick;
    }

    public void begin(IntConsumer pose)
    {
        pose.accept(this.tick + 1);

        this.world.beginStep();
    }

    public int finish()
    {
        this.world.finishStep();

        this.tick += 1;

        return this.tick;
    }
}
