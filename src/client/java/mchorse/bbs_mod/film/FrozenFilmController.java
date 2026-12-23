package mchorse.bbs_mod.film;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;

import java.util.Map;

public class FrozenFilmController extends BaseFilmController
{
    private final int tick;
    private final boolean animated;
    private final float partialTick;

    public FrozenFilmController(Film film, int tick, boolean animated)
    {
        this(film, tick, 0.0F, animated);
    }

    public FrozenFilmController(Film film, int tick, float partialTick, boolean animated)
    {
        super(film);

        this.tick = tick;
        this.partialTick = partialTick;
        this.animated = animated;

        this.createEntities();
    }

    @Override
    public Map<String, Integer> getActors()
    {
        return null;
    }

    @Override
    public int getTick()
    {
        return this.tick;
    }

    @Override
    protected void updateEntityAndForm(IEntity entity, int tick)
    {
        if (this.animated)
        {
            super.updateEntityAndForm(entity, tick);
        }
    }

    @Override
    protected void applyReplay(Replay replay, float ticks, IEntity entity)
    {
        super.applyReplay(replay, ticks, entity);

        if (!this.animated)
        {
            if (this.partialTick > 0.0F && replay != null)
            {
                entity.setPrevX(entity.getX());
                entity.setPrevY(entity.getY());
                entity.setPrevZ(entity.getZ());
                entity.setPrevYaw(entity.getYaw());
                entity.setPrevHeadYaw(entity.getHeadYaw());
                entity.setPrevBodyYaw(entity.getBodyYaw());
                entity.snapRest();
                entity.setPrevPitch(entity.getPitch());

                replay.keyframes.apply(this.replayTime(replay, this.getTick() + 1, 0F), entity);
            }
            else
            {
                entity.setPrevX(entity.getX());
                entity.setPrevY(entity.getY());
                entity.setPrevZ(entity.getZ());
                entity.setPrevYaw(entity.getYaw());
                entity.setPrevHeadYaw(entity.getHeadYaw());
                entity.setPrevBodyYaw(entity.getBodyYaw());
                entity.snapRest();
                entity.setPrevPitch(entity.getPitch());
            }
        }
    }

    @Override
    protected float getTransition(IEntity entity, float transition)
    {
        if (this.partialTick > 0.0F)
        {
            return this.partialTick;
        }

        return this.animated ? transition : 0F;
    }
}
