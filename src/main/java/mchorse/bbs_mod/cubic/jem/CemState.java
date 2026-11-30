package mchorse.bbs_mod.cubic.jem;

import mchorse.bbs_mod.math.Variable;

import java.util.List;

public class CemState
{
    static final double MAX_TICK_CATCHUP = 4;

    static final double MAX_FRAME_TIME = 0.5;

    private static final int FRAME_COUNTER_PERIOD = 27720;

    private final CemVariables variables;

    double lastFrameStamp = Double.NaN;

    long lastNanos;

    int frameCounter;

    boolean warmed;

    public CemState(CemVariables variables)
    {
        this.variables = variables;
    }

    double advance(double stamp)
    {
        if (Double.isNaN(stamp))
        {
            long now = System.nanoTime();
            double frameTime = this.lastNanos == 0 ? 0 : Math.min(MAX_FRAME_TIME, (now - this.lastNanos) / 1.0e9D);

            this.lastNanos = now;
            this.frameCounter = (this.frameCounter + 1) % FRAME_COUNTER_PERIOD;

            return frameTime;
        }

        double frameTime = 0;

        if (!Double.isNaN(this.lastFrameStamp))
        {
            double delta = stamp - this.lastFrameStamp;

            if (delta <= 0 && delta > -1)
            {
                return 0;
            }

            if (delta < 0 || delta > MAX_TICK_CATCHUP)
            {
                this.reseed();
            }
            else
            {
                frameTime = Math.min(MAX_FRAME_TIME, delta / 20D);
            }
        }

        this.lastFrameStamp = stamp;
        this.frameCounter = (this.frameCounter + 1) % FRAME_COUNTER_PERIOD;

        return frameTime;
    }

    void reseed()
    {
        this.variables.clear();
        this.frameCounter = 0;
        this.warmed = false;
    }

    void load(List<Variable> variables)
    {
        this.variables.load(variables);
    }

    void store(List<Variable> variables)
    {
        this.variables.store(variables);
    }
}
