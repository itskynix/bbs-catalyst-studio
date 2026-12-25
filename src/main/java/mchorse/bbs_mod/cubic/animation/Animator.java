package mchorse.bbs_mod.cubic.animation;

import mchorse.bbs_mod.cubic.IModelInstance;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.Animations;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.RestPose;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

public class Animator implements IAnimator
{
    private static final double HARD_LANDING = -0.95D;
    private static final double CLIMB_STILL = 0.01D;
    private static final int HURT_AGAIN = 4;

    public ActionPlayback idle;
    public ActionPlayback running;
    public ActionPlayback sprinting;
    public ActionPlayback crouching;
    public ActionPlayback crouchingIdle;
    public ActionPlayback dying;
    public ActionPlayback falling;

    public ActionPlayback swimming;
    public ActionPlayback swimmingIdle;
    public ActionPlayback riding;
    public ActionPlayback ridingIdle;
    public ActionPlayback flying;
    public ActionPlayback flyingIdle;

    public ActionPlayback jump1;
    public ActionPlayback jump2;
    public ActionPlayback swipe;
    public ActionPlayback hurt;
    public ActionPlayback land;
    public ActionPlayback swipeLeft;
    public ActionPlayback landHard;
    public ActionPlayback climb;

    public ActionPlayback basePre;
    public ActionPlayback basePost;

    public ActionPlayback active;
    public ActionPlayback lastActive;
    public List<ActionPlayback> actions = new ArrayList<>();

    public double prevX = Float.MAX_VALUE;
    public double prevZ = Float.MAX_VALUE;
    public double prevMY;
    public float prevHandSwing;

    public boolean wasOnGround = true;
    public int jumpingCounter;
    public int prevHurt;
    public double prevY = Double.MAX_VALUE;

    private final ItemUseAnimator uses = new ItemUseAnimator();

    private IModelInstance model;

    @Override
    public List<String> getActions()
    {
        List<String> actions = new ArrayList<>(Arrays.asList(
            "idle", "running", "sprinting", "crouching", "crouching_idle", "dying", "falling",
            "swimming", "swimming_idle", "riding", "riding_idle", "flying", "flying_idle",
            "swipe", "swipe_left", "jump", "hurt", "land", "land_hard", "climb", "base_pre", "base_post"
        ));

        actions.addAll(ItemUseAnimator.NAMES);

        return actions;
    }

    @Override
    public void setup(IModelInstance model, ActionsConfig actions, boolean fade)
    {
        this.model = model;

        this.idle = this.createAction(this.idle, actions.getConfig("idle"), true);
        this.running = this.createAction(this.running, actions.getConfig("running"), true);
        this.sprinting = this.createAction(this.sprinting, actions.getConfig("sprinting"), true);
        this.crouching = this.createAction(this.crouching, actions.getConfig("crouching"), true);
        this.crouchingIdle = this.createAction(this.crouchingIdle, actions.getConfig("crouching_idle"), true);
        this.dying = this.createAction(this.dying, actions.getConfig("dying"), false);
        this.falling = this.createAction(this.falling, actions.getConfig("falling"), true);

        this.swimming = this.createAction(this.swimming, actions.getConfig("swimming"), true);
        this.swimmingIdle = this.createAction(this.swimmingIdle, actions.getConfig("swimming_idle"), true);
        this.riding = this.createAction(this.riding, actions.getConfig("riding"), true);
        this.ridingIdle = this.createAction(this.ridingIdle, actions.getConfig("riding_idle"), true);
        this.flying = this.createAction(this.flying, actions.getConfig("flying"), true);
        this.flyingIdle = this.createAction(this.flyingIdle, actions.getConfig("flying_idle"), true);

        this.swipe = this.createAction(this.swipe, actions.getConfig("swipe"), false);
        this.jump1 = this.createAction(this.jump1, actions.getConfig("jump"), false, 2);
        this.jump2 = this.createAction(this.jump2, actions.getConfig("jump_alt"), false, 2);
        this.hurt = this.createAction(this.hurt, actions.getConfig("hurt"), false, 3);
        this.land = this.createAction(this.land, actions.getConfig("land"), false);
        this.landHard = this.createAction(this.landHard, actions.getConfig("land_hard"), false);
        this.swipeLeft = this.createAction(this.swipeLeft, actions.getConfig("swipe_left"), false);
        this.climb = this.createAction(this.climb, actions.getConfig("climb"), true);
        this.uses.setup((name) -> this.createAction(null, actions.getConfig(name), true));

        this.basePre = this.createAction(this.basePre, actions.getConfig("base_pre"), true);
        this.basePost = this.createAction(this.basePost, actions.getConfig("base_post"), true);

        if (!fade)
        {
            this.setActiveAction(this.idle);

            if (this.idle != null)
            {
                this.idle.resetFade();
            }
        }
    }

    public ActionPlayback createAction(ActionPlayback old, ActionConfig config, boolean looping)
    {
        return this.createAction(old, config, looping, 1);
    }

    public ActionPlayback createAction(ActionPlayback old, ActionConfig config, boolean looping, int priority)
    {
        Animations animations = this.model == null ? null : this.model.getAnimations();

        if (animations == null)
        {
            return null;
        }

        Animation action = animations.get(config.name);

        if (action == null)
        {
            return null;
        }

        if (old != null && old.action == action)
        {
            old.config = config;
            old.setSpeed(1);

            return old;
        }

        return new ActionPlayback(action, config, looping, priority);
    }

    @Override
    public void update(IEntity target)
    {
        if (this.prevX == Float.MAX_VALUE)
        {
            this.prevX = target.getX();
            this.prevZ = target.getZ();
            this.prevY = target.getY();
        }

        this.controlActions(target);

        if (this.basePre != null)
        {
            this.basePre.update();
        }

        if (this.basePost != null)
        {
            this.basePost.update();
        }

        if (this.active != null)
        {
            this.active.update();
        }

        if (this.lastActive != null)
        {
            this.lastActive.update();
        }

        Iterator<ActionPlayback> it = this.actions.iterator();

        while (it.hasNext())
        {
            ActionPlayback action = it.next();

            action.update();

            if (action.finishedFading() && action.isFadingModeOut())
            {
                action.stopFade();
                it.remove();
            }
        }
    }

    public ActionPlayback getUse(UseAction action, boolean mainHand)
    {
        return this.uses.get(action, mainHand);
    }

    protected ActionPlayback pickState(IEntity target, boolean moves)
    {
        if (target.isRiding())
        {
            return either(moves ? this.riding : this.ridingIdle, moves ? this.ridingIdle : this.riding);
        }
        else if (target.isSwimming())
        {
            return either(moves ? this.swimming : this.swimmingIdle, moves ? this.swimmingIdle : this.swimming);
        }
        else if (target.isFlying() || target.isFallFlying())
        {
            return either(moves ? this.flying : this.flyingIdle, moves ? this.flyingIdle : this.flying);
        }
        else if (this.climb != null && target.isClimbing() && !target.isOnGround())
        {
            double rise = target.getY() - this.prevY;

            this.climb.setSpeed(Math.abs(rise) < CLIMB_STILL ? 0D : Math.signum(rise));

            return this.climb;
        }

        return null;
    }

    private static ActionPlayback either(ActionPlayback preferred, ActionPlayback fallback)
    {
        return preferred == null ? fallback : preferred;
    }

    protected void controlActions(IEntity target)
    {
        Vec3d velocity = target.getVelocity();
        double dx = target.getX() - this.prevX;
        double dz = target.getZ() - this.prevZ;
        final float threshold = 0.01F;
        RestPose rest = target.getRest();
        boolean resting = rest != null && rest.isActive();
        boolean moves = !resting && (Math.abs(dx) > threshold || Math.abs(dz) > threshold);

        ActionPlayback state = this.pickState(target, moves);

        if (state != null)
        {
            this.setActiveAction(state);
        }
        else
        {
            if (target.isSneaking())
            {
                this.setActiveAction(!moves ? this.crouchingIdle : this.crouching);
            }
            else if (!target.isOnGround() && velocity.y < 0 && target.getFallDistance() > 1.25
                && !target.isFlying() && !target.isFallFlying())
            {
                this.setActiveAction(this.falling);
            }
            else if (target.isSprinting() && this.sprinting != null)
            {
                this.setActiveAction(this.sprinting);
            }
            else
            {
                this.setActiveAction(!moves ? this.idle : this.running);
            }

            if (target.isOnGround() && !this.wasOnGround && this.prevMY < -0.5)
            {
                this.addAction(this.prevMY < HARD_LANDING && this.landHard != null ? this.landHard : this.land);
            }
        }

        if (!target.isOnGround() && this.wasOnGround && Math.abs(velocity.y) > 0.2F)
        {
            ActionPlayback jump = this.jump1;

            if (this.jumpingCounter % 2 == 0 && this.jump2 != null)
            {
                jump = this.jump2;
            }

            this.addAction(jump);
            this.wasOnGround = false;

            this.jumpingCounter += 1;
        }

        float handSwingProgress = target.getHandSwingProgress(0F);

        if (handSwingProgress < this.prevHandSwing)
        {
            this.prevHandSwing = 0;
        }

        if (handSwingProgress > 0 && this.prevHandSwing == 0)
        {
            this.addAction(this.swipeLeft != null && target.isSwingingOffHand() ? this.swipeLeft : this.swipe);
        }

        int hurt = target.getHurtTimer();

        if (hurt > 0 && (this.prevHurt <= 0 || hurt > this.prevHurt + HURT_AGAIN))
        {
            this.addAction(this.hurt);
        }

        this.prevHurt = hurt;

        this.prevX = target.getX();
        this.prevZ = target.getZ();
        this.prevY = target.getY();
        this.prevMY = velocity.y;
        this.prevHandSwing = handSwingProgress;

        this.wasOnGround = target.isOnGround();
    }

    public void setActiveAction(ActionPlayback action)
    {
        if (this.active == action || action == null)
        {
            return;
        }

        if (this.active != null && action.priority < this.active.priority)
        {
            return;
        }

        if (this.active != null)
        {
            this.lastActive = this.active;
        }

        this.active = action;
        this.active.rewind();
        this.active.fadeIn();
    }

    public void addAction(ActionPlayback action)
    {
        this.addAction(action, true);
    }

    public void addAction(ActionPlayback action, boolean rewind)
    {
        if (action == null)
        {
            return;
        }

        if (this.actions.contains(action))
        {
            if (rewind)
            {
                action.rewind();
            }

            return;
        }

        action.rewind();
        action.fadeIn();
        this.actions.add(action);
    }

    @Override
    public void applyActions(IEntity target, IModelInstance armature, float transition)
    {
        if (this.basePre != null)
        {
            this.basePre.apply(target, armature.getModel(), transition, 1F, false);
        }

        if (this.lastActive != null && this.active.isFading())
        {
            this.lastActive.apply(target, armature.getModel(), transition, 1F, false);
        }

        if (this.active != null)
        {
            float fade = this.active.isFading() ? this.active.getFadeFactor(transition) : 1F;

            this.active.apply(target, armature.getModel(), transition, fade, false);
        }

        if (this.basePost != null)
        {
            this.basePost.apply(target, armature.getModel(), transition, 1F, false);
        }

        for (ActionPlayback action : this.actions)
        {
            if (action.isFading())
            {
                action.apply(target, armature.getModel(), transition, action.getFadeFactor(transition), true);
            }
            else
            {
                action.apply(target, armature.getModel(), transition, 1F, true);
            }
        }

        this.uses.apply(target, armature.getModel(), transition);
    }

    @Override
    public void playAnimation(String name)
    {
        Animation animation = this.model.getAnimations().get(name);

        this.addAction(new ActionPlayback(animation, new ActionConfig(), false, -1));
    }
}