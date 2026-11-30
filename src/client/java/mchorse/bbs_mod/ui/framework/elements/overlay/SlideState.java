package mchorse.bbs_mod.ui.framework.elements.overlay;

public class SlideState
{
    private double progress;
    private double target;
    private long last;

    public SlideState(double progress, double target)
    {
        this.progress = progress;
        this.target = target;
        this.last = System.nanoTime();
    }

    public static SlideState opening()
    {
        return new SlideState(0D, 1D);
    }

    public static SlideState closing()
    {
        return new SlideState(1D, 0D);
    }

    public void setTarget(double target)
    {
        if (this.target != target)
        {
            this.target = target;
            this.last = System.nanoTime();
        }
    }

    public boolean isClosing()
    {
        return this.target < 0.5D;
    }

    public boolean update()
    {
        long now = System.nanoTime();

        if (!OverlayAnimation.isEnabled())
        {
            this.progress = this.target;
        }
        else
        {
            double step = (now - this.last) / (double) OverlayAnimation.duration();

            this.progress = this.target > this.progress
                ? Math.min(this.target, this.progress + step)
                : Math.max(this.target, this.progress - step);
        }

        this.last = now;

        return this.progress == this.target;
    }

    public double shown()
    {
        if (this.isClosing())
        {
            return OverlayAnimation.progress(1D - this.progress, true);
        }

        return OverlayAnimation.progress(this.progress, false);
    }
}
