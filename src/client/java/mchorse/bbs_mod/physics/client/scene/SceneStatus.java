package mchorse.bbs_mod.physics.client.scene;

public record SceneStatus(
    int filmTick,
    int computed,
    int end,
    boolean ready,
    boolean waiting,
    boolean full,
    int lostAt,
    int bodies,
    int ghosts,
    int outside,
    int lost)
{
    public boolean hasWarnings()
    {
        return !this.ready || this.ghosts > 0 || this.outside > 0 || this.lost > 0;
    }

    public boolean computing()
    {
        return !this.waiting && !this.full && this.computed < this.end;
    }

    public float progress()
    {
        if (this.end <= 0)
        {
            return this.computed >= 0 ? 1F : 0F;
        }

        return Math.min(1F, Math.max(0F, (this.computed + 1F) / (this.end + 1F)));
    }
}
