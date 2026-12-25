package mchorse.bbs_mod.film;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.utils.MathUtils;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;

public class MotionSound extends MovingSoundInstance
{
    public static final String CREAK = "creak";
    public static final String SCRAPE = "scrape";

    private static final int QUIET = 12;
    private static final float ATTACK = 0.5F;
    private static final float RELEASE = 0.25F;

    private float wantedVolume;
    private float wantedPitch = 1F;
    private int quiet;

    public MotionSound(String sound)
    {
        super(SoundEvent.of(Ids.of(BBSMod.MOD_ID, sound)), SoundCategory.BLOCKS, SoundInstance.createRandom());

        this.repeat = true;
        this.repeatDelay = 0;
        this.volume = 0F;
    }

    public void drive(double x, double y, double z, float volume, float pitch)
    {
        this.x = x;
        this.y = y;
        this.z = z;
        this.wantedVolume = volume;

        if (volume > 0F)
        {
            this.wantedPitch = MathUtils.clamp(pitch, 0.5F, 2F);
        }
    }

    public void stop()
    {
        this.setDone();
    }

    @Override
    public boolean shouldAlwaysPlay()
    {
        return true;
    }

    @Override
    public void tick()
    {
        this.volume += (this.wantedVolume - this.volume) * (this.wantedVolume > this.volume ? ATTACK : RELEASE);
        this.pitch += (this.wantedPitch - this.pitch) * ATTACK;
        this.quiet = this.wantedVolume > 0F ? 0 : this.quiet + 1;

        if (this.quiet > QUIET)
        {
            this.setDone();
        }
    }
}
