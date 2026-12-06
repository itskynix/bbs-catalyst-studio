package mchorse.bbs_mod.cubic.animation;

import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.forms.entities.IEntity;

public class ActionPlayback
{
    public Animation action;
    public ActionConfig config;

    private int fade;
    private float ticks;
    private int duration;
    private double speed = 1;

    private boolean looping;
    private boolean pingPongReverse;
    private Fade fading = Fade.FINISHED;
    public boolean playing = true;
    public int priority;

    public ActionPlayback(Animation action, ActionConfig config, boolean looping)
    {
        this.action = action;
        this.config = config;
        this.duration = action.getLengthInTicks();
        this.looping = looping;
        this.setSpeed(1);
    }

    public ActionPlayback(Animation action, ActionConfig config, boolean looping, int priority)
    {
        this(action, config, looping);
        this.priority = priority;
    }

    public void rewind()
    {
        ActionConfig.PlaybackMode mode = this.config.effectiveMode();

        this.pingPongReverse = false;

        if (mode == ActionConfig.PlaybackMode.LOOP)
        {
            this.ticks = Math.copySign(1, this.speed) < 0 ? this.duration : 0;
        }
        else
        {
            this.ticks = Math.copySign(1, this.speed) < 0 && mode == ActionConfig.PlaybackMode.HOLD ? this.duration : 0;
        }

        this.stopFade();
    }

    public boolean finishedFading()
    {
        return this.fading != Fade.FINISHED && this.fade <= 0;
    }

    public boolean isFadingModeOut()
    {
        return this.fading == Fade.OUT;
    }

    public boolean isFadingModeIn()
    {
        return this.fading == Fade.IN;
    }

    public boolean isFading()
    {
        return this.fading != Fade.FINISHED && this.fade > 0;
    }

    public void fadeOut()
    {
        this.fade = (int) this.config.fade;
        this.fading = Fade.OUT;
    }

    public void fadeIn()
    {
        this.fade = (int) this.config.fade;
        this.fading = Fade.IN;
    }

    public void stopFade()
    {
        this.fade = 0;
        this.fading = Fade.FINISHED;
    }

    public void resetFade()
    {
        this.fade = 0;
        this.fading = Fade.FINISHED;
    }

    public int getFade()
    {
        return this.fade;
    }

    public float getFadeFactor(float transition)
    {
        float factor = (this.fade - transition) / this.config.fade;

        return this.fading == Fade.OUT ? factor : 1 - factor;
    }

    public void setSpeed(double speed)
    {
        this.speed = speed * this.config.speed;
    }

    public void update()
    {
        if (this.fading != Fade.FINISHED && this.fade > 0)
        {
            this.fade--;
        }

        if (!this.playing) return;

        ActionConfig.PlaybackMode mode = this.config.effectiveMode();

        if (!this.looping && mode == ActionConfig.PlaybackMode.LOOP)
        {
            mode = ActionConfig.PlaybackMode.ONE_SHOT;
        }

        if (mode == ActionConfig.PlaybackMode.PING_PONG)
        {
            double step = this.pingPongReverse ? -this.speed : this.speed;

            this.ticks += step;

            if (this.duration > 0)
            {
                if (this.ticks >= this.duration)
                {
                    this.ticks = Math.max(0F, this.duration - (this.ticks - this.duration));
                    this.pingPongReverse = !this.pingPongReverse;
                }
                else if (this.ticks <= 0F)
                {
                    this.ticks = Math.min(this.duration, -this.ticks);
                    this.pingPongReverse = !this.pingPongReverse;
                }
            }
            else
            {
                this.ticks = 0F;
            }
        }
        else if (mode == ActionConfig.PlaybackMode.HOLD)
        {
            this.ticks += this.speed;

            if (this.speed > 0 && this.ticks >= this.duration)
            {
                this.ticks = this.duration;
            }
            else if (this.speed < 0 && this.ticks <= 0F)
            {
                this.ticks = 0F;
            }
        }
        else if (mode == ActionConfig.PlaybackMode.ONE_SHOT)
        {
            this.ticks += this.speed;

            if (this.fading != Fade.OUT && this.ticks >= this.duration)
            {
                this.fadeOut();
            }
        }
        else
        {
            this.ticks += this.speed;

            if (this.ticks >= this.duration && this.speed > 0)
            {
                this.ticks -= this.duration;
                this.ticks += this.config.tick;
            }
            else if (this.ticks < 0 && this.speed < 0)
            {
                this.ticks = this.duration + this.ticks;
                this.ticks -= this.config.tick;
            }
        }
    }

    public float getTick(float transition)
    {
        ActionConfig.PlaybackMode mode = this.config.effectiveMode();

        if (!this.looping && mode == ActionConfig.PlaybackMode.LOOP)
        {
            mode = ActionConfig.PlaybackMode.ONE_SHOT;
        }

        if (mode == ActionConfig.PlaybackMode.PING_PONG)
        {
            double step = this.pingPongReverse ? -this.speed : this.speed;
            float ticks = this.ticks + (float) (transition * step);

            if (this.duration <= 0)
            {
                return 0F;
            }

            if (ticks >= this.duration)
            {
                ticks = Math.max(0F, this.duration - (ticks - this.duration));
            }
            else if (ticks < 0F)
            {
                ticks = Math.min(this.duration, -ticks);
            }

            return ticks;
        }

        float ticks = this.ticks + (float) (transition * this.speed);

        if (mode == ActionConfig.PlaybackMode.HOLD)
        {
            return Math.max(0F, Math.min(this.duration, ticks));
        }

        if (mode == ActionConfig.PlaybackMode.LOOP)
        {
            if (ticks >= this.duration && this.speed > 0)
            {
                ticks -= this.duration;
            }
            else if (this.ticks < 0 && this.speed < 0)
            {
                ticks = this.duration + ticks;
            }
        }

        return ticks;
    }

    public void apply(IEntity target, IModel armature, float transition, float blend, boolean skipInitial)
    {
        float tick = this.getTick(transition);

        armature.apply(target, this.action, tick, blend, transition, skipInitial);
    }

    public void postApply(IEntity target, IModel armature, float transition)
    {
        float tick = this.getTick(transition);

        armature.postApply(target, this.action, tick, transition);
    }

    public static enum Fade
    {
        OUT, FINISHED, IN
    }
}