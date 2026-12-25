package mchorse.bbs_mod.cubic.animation;

import mchorse.bbs_mod.forms.entities.Emote;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import org.joml.Vector3f;

public class EmoteShape
{
    public static final float SHOULDER_SIDE = 5F;
    public static final float SHOULDER_HEIGHT = 10F;

    public Arm right;
    public Arm left;
    public boolean aimed;
    public float nod;
    public float tilt;
    public float turn;
    public float bend;
    public float sway;
    public float twist;
    public float sink;
    public float shoulders;
    public float wall;

    public static EmoteShape of(Emote emote, float time)
    {
        EmoteShape shape = new EmoteShape();

        switch (emote)
        {
            case ARMS_CROSSED -> shape.cross();
            case WALL_LEAN ->
            {
                shape.cross();
                shape.wall = 1F;
            }
            case HANDS_ON_HIPS -> shape.both(new Arm(4.8F, 2F, 1.2F, 1F, 0F, -0.45F));
            case THINKING ->
            {
                shape.right = new Arm(1.4F, 11.2F + 0.25F * wave(time, 34F), 5.6F, 0.35F, -1F, 0F);
                shape.left = new Arm(-1F, 5.4F, 5F, 0.6F, -1F, 0F);
                shape.nod = 7F;
                shape.tilt = 6F;
            }
            case WAVE ->
            {
                shape.right = new Arm(8.8F + 2.6F * wave(time, 11F), 17.8F, 2F, 1F, -0.6F, 0F);
                shape.tilt = -4F;
            }
            case SHRUG ->
            {
                float up = pulse(time, 0F, 8F, 24F, 34F);

                shape.both(new Arm(9.2F, 4F + 2.4F * up, 5F, 0.2F, -1F, -0.7F));
                shape.shoulders = 1.2F * up;
                shape.tilt = 9F * up;
            }
            case CLAP ->
            {
                float open = 1F - wave(time, 7F);

                shape.right = new Arm(0.6F + 1.9F * open, 8F + 0.3F * open, 7.2F, 0.8F, -1F, 0F);
                shape.left = new Arm(0.6F + 1.3F * open, 7.2F, 7F, 0.8F, -1F, 0F);
                shape.nod = 2F + wave(time - 1F, 14F);
                shape.tilt = 2F * wave(time, 56F);
                shape.sink = 0.2F * open;
            }
            case POINT ->
            {
                shape.right = new Arm(5F, 10F, 9F, 0.4F, -1F, 0F);
                shape.aimed = true;
            }
            case COVER_FACE ->
            {
                float breath = wave(time, 44F);

                shape.both(new Arm(1.9F, 14.2F + 0.15F * breath, 6.2F, 0.7F, -1F, 0F));
                shape.nod = 20F - breath;
                shape.bend = -6F + 1.2F * breath;
                shape.shoulders = 0.3F + 0.3F * breath;
            }
            case STRETCH -> shape.stretch(time);
            case DISMISS -> shape.dismiss(time);
            case TAP_CARD -> shape.tapCard(time);
            case SHAKE_COAT -> shape.shakeCoat(time);
            case PRESS_BUTTON ->
            {
                shape.right = new Arm(0.8F, 9.2F, 10.8F, 0.7F, -1F, 0F);
                shape.left = new Arm(3.4F, 8.8F, 7.2F, 1F, -0.7F, 0F);
                shape.nod = 6F;
                shape.bend = -7F;
            }
            case SIP -> shape.sip(time);
            case RADIO ->
            {
                shape.right = new Arm(1.8F, 12.4F + 0.15F * wave(time, 41F), 6.2F, 0.8F, -1F, 0F);
                shape.nod = 5F;
                shape.tilt = 4F;
                shape.turn = -7F;
            }
            case WRITE ->
            {
                float line = time % 46F / 46F;
                float slide = line < 0.85F ? line / 0.85F : 1F - HandHold.ease((line - 0.85F) / 0.15F);

                shape.right = new Arm(3.4F - 3F * slide + 0.25F * wave(time, 5F), 9.1F + 0.15F * wave(time, 3.6F), 7.4F + 0.2F * wave(time, 4.3F), 1F, -0.7F, 0F);
                shape.left = new Arm(3.6F, 8.8F, 7.4F, 1F, -0.7F, 0F);
                shape.nod = 14F;
                shape.turn = 3F - 6F * slide;
                shape.bend = -8F;
            }
            case STARTLE -> shape.startle(time);
            case RUB_HEAD ->
            {
                float rub = wave(time, 24F);

                shape.both(new Arm(4.3F, 16.6F + 1.3F * rub, 1.4F + 1.2F * wave(time + 5F, 24F), 1F, -0.1F, 0.5F));
                shape.nod = 17F + 3F * rub;
                shape.bend = -7F;
            }
            case NOD -> shape.nod = 5F + 11F * (0.5F - 0.5F * (float) Math.cos(time * MathUtils.PI * 2F / 10F)) * pulse(time, 0F, 3F, 24F, 32F);
            case SHAKE_HEAD ->
            {
                shape.turn = 19F * wave(time, 14F) * pulse(time, 0F, 5F, 24F, 36F);
                shape.nod = 5F;
            }
            case TALK -> shape.talk(time);
            case BECKON ->
            {
                float call = 0.5F - 0.5F * (float) Math.cos(time * MathUtils.PI * 2F / 15F);

                shape.right = new Arm(3.4F, 9F + 4.4F * call, 9.6F - 3.6F * call, 0.7F, -1F, 0F);
                shape.nod = -3F - 3F * call;
                shape.tilt = 4F;
                shape.twist = 3F * call;
            }
            case HALT ->
            {
                shape.right = new Arm(4F, 11F + 0.2F * wave(time, 52F), 10.4F, 0.8F, -1F, 0F);
                shape.twist = 7F;
                shape.turn = -7F;
                shape.bend = 3F;
            }
            case BOW ->
            {
                float down = pulse(time, 0F, 16F, 30F, 48F);

                shape.right = new Arm(-1.4F, 4.8F, 5F, 0.8F, -1F, 0F, HandHold.ease(time / 9F) * (1F - HandHold.ease((time - 40F) / 12F)));
                shape.left = new Arm(5.8F, 0.4F, -2.6F, 0.6F, 0F, -0.8F, shape.right.weight());
                shape.bend = -36F * down;
                shape.nod = 12F * down;
            }
            case SALUTE ->
            {
                shape.right = new Arm(4F, 18.2F, 4F, 1F, -0.1F, 0F);
                shape.left = new Arm(5.4F, -1.4F, 0F, 1F, 0F, -0.3F);
                shape.bend = 3F;
                shape.nod = -3F;
            }
            case WHISPER ->
            {
                shape.right = new Arm(2.6F, 13.6F + 0.15F * wave(time, 37F), 6.4F, 1F, -0.7F, 0F);
                shape.bend = -11F - wave(time, 70F);
                shape.twist = 7F;
                shape.nod = -4F + 1.5F * wave(time, 19F);
                shape.tilt = -6F;
            }
            case SCOUT ->
            {
                float look = (float) Math.tanh(2F * wave(time, 96F));

                shape.right = new Arm(2.2F, 18.4F, 5.2F, 1F, -0.1F, 0F);
                shape.turn = 17F * look;
                shape.twist = 9F * (float) Math.tanh(2F * wave(time - 4F, 96F));
                shape.bend = -5F;
                shape.nod = -3F;
            }
            case CHECK_WATCH ->
            {
                float up = pulse(time, 0F, 10F, 40F, 54F);

                shape.left = new Arm(1.4F, 9.4F + 0.2F * wave(time, 31F), 7.8F, 1F, -0.5F, 0F, up);
                shape.nod = 17F * up;
                shape.turn = 6F * up;
                shape.bend = -3F * up;
            }
            case PHONE ->
            {
                shape.right = new Arm(5.3F, 15.4F + 0.15F * wave(time, 41F), 1.6F, 1F, -0.6F, 0.3F);
                shape.tilt = 5F;
                shape.nod = 3F + 2F * wave(time, 47F) * wave(time, 17F);
                shape.turn = 4F * wave(time, 113F);
                shape.sway = 1.2F * wave(time, 90F);
            }
            case CHEER ->
            {
                float pump = wave(time, 13F);

                shape.right = new Arm(6.4F, 19F + 2.2F * pump, 2.6F, 1F, -0.2F, 0.2F);
                shape.left = new Arm(6.4F, 19F + 2.2F * wave(time - 1F, 13F), 2.6F, 1F, -0.2F, 0.2F);
                shape.bend = 4F + 2F * pump;
                shape.nod = -9F - 3F * wave(time - 2F, 13F);
                shape.sink = 1.1F * (1F - pump);
            }
            case LAUGH -> shape.laugh(time);
            case CRY ->
            {
                float sob = (float) Math.pow(0.5F + 0.5F * wave(time, 13F), 3D) * (0.6F + 0.4F * wave(time, 83F));

                shape.right = new Arm(1.9F + 1F * wave(time, 27F), 16.2F + 0.3F * sob, 5.7F, 0.9F, -0.9F, 0F);
                shape.left = new Arm(-1.6F, 4.6F + 0.3F * sob, 5F, 0.7F, -1F, 0F);
                shape.nod = 19F - 3F * sob;
                shape.bend = -9F + 2F * sob;
                shape.shoulders = 0.9F * sob;
            }
            case FACEPALM ->
            {
                float sigh = pulse(time, 14F, 30F, 38F, 56F);

                shape.right = new Arm(0.9F, 17.2F, 5.7F, 0.9F, -0.7F, 0F);
                shape.nod = 17F + 4F * sigh;
                shape.turn = 5F * wave(time - 56F, 34F) * pulse(time, 56F, 62F, 96F, 110F);
                shape.bend = -5F - 3F * sigh;
                shape.shoulders = 0.8F * pulse(time, 8F, 18F, 24F, 40F);
            }
            case ANGER ->
            {
                float tremble = 0.16F * wave(time, 3.3F);
                float breath = 0.5F + 0.5F * wave(time, 26F);

                shape.both(new Arm(6.4F + tremble, 0.4F + 0.3F * breath, 2.4F, 1F, 0.2F, -0.6F));
                shape.bend = -6F + 1.6F * breath;
                shape.nod = 9F;
                shape.shoulders = 0.7F + 0.5F * breath;
            }
            case SHIVER ->
            {
                float shake = wave(time, 3.4F) * (0.65F + 0.35F * wave(time, 47F));

                shape.right = new Arm(-1.9F + 0.2F * shake, 7.4F, 4.8F, 0.7F, -1F, 0F);
                shape.left = new Arm(-1.5F - 0.2F * shake, 5.8F, 4.4F, 0.7F, -1F, 0F);
                shape.shoulders = 1.3F;
                shape.nod = 11F + 0.8F * shake;
                shape.bend = -7F;
                shape.sway = 0.8F * shake;
                shape.sink = 1.4F;
            }
            case PLEAD ->
            {
                float beg = wave(time, 20F);

                shape.both(new Arm(0.4F, 8.4F + 0.6F * beg, 7.4F + 0.9F * beg, 0.9F, -0.9F, 0F));
                shape.nod = -5F + 3F * beg;
                shape.tilt = 4F * wave(time, 80F);
                shape.bend = -6F - 1.5F * beg;
                shape.sink = 1.6F + 0.4F * beg;
            }
            case DANCE -> shape.dance(time);
            case LEG_OVER ->
            {
                shape.right = new Arm(1.6F, 5F, 6.6F, 0.6F, -1F, 0F);
                shape.left = new Arm(0.6F, 5.4F, 5.4F, 0.6F, -1F, 0F);
                shape.nod = 1F + wave(time, 76F);
            }
            case KNEES_HUGGED ->
            {
                shape.both(new Arm(0.8F, 3.4F + 0.12F * wave(time, 72F), 8.4F, 1F, -0.4F, 0F));
                shape.nod = 8F + 1.2F * wave(time, 72F);
            }
            case ELBOWS_ON_KNEES ->
            {
                shape.both(new Arm(0.9F, 2.6F, 9.6F, 0.7F, -0.6F, -0.4F));
                shape.nod = 8F + 1.4F * wave(time, 68F);
            }
            case ONE_KNEE ->
            {
                shape.right = new Arm(2.4F, 6.6F, 7.8F, 1F, -0.6F, 0F);
                shape.left = new Arm(4.2F, 2.6F, 4F, 0.8F, -0.6F, -0.6F);
            }
            case ARMS_SPREAD -> shape.both(new Arm(14.6F, 9.6F, -2F, 0F, -1F, -0.6F));
            case HAND_ON_CHEST ->
            {
                shape.right = new Arm(2.6F, 6F, 5F + 0.2F * wave(time, 78F), 1F, -0.2F, -0.35F);
                shape.left = new Arm(6.6F, -0.4F, 0.8F, 1F, 0F, -0.4F);
            }
            case HANDS_BEHIND_HEAD -> shape.both(new Arm(3.4F, 15.4F, -1.4F, 1F, 0.3F, 0F));
            case FACE_DOWN -> shape.both(new Arm(5.4F, 15.2F, 0.4F, 1F, 0F, 0F));
            case FETAL ->
            {
                shape.both(new Arm(1F, 8.2F, 5.6F, 0.2F, -1F, 0F));
                shape.nod = 26F + 1.2F * wave(time, 84F);
            }
            case STARFISH -> shape.both(new Arm(12.4F, 15F, 0F, 0F, -1F, 0F));
        }

        return shape;
    }

    private static float wave(float time, float period)
    {
        return (float) Math.sin(time * MathUtils.PI * 2F / period);
    }

    private static float pulse(float time, float in, float full, float fade, float out)
    {
        return HandHold.ease((time - in) / (full - in)) * (1F - HandHold.ease((time - fade) / (out - fade)));
    }

    private void both(Arm arm)
    {
        this.right = arm;
        this.left = arm;
    }

    private void cross()
    {
        this.right = new Arm(-0.8F, 7F, 5.4F, 0.7F, -1F, 0F);
        this.left = new Arm(-0.4F, 5F, 4.4F, 0.7F, -1F, 0F);
    }

    private void stretch(float time)
    {
        float up = pulse(time, 0F, 14F, 36F, 48F);
        float mouth = pulse(time, 38F, 48F, 62F, 74F);
        float shake = 0.25F * wave(time, 5F) * up;
        Arm high = new Arm(7F + shake, 20.5F, -0.6F, 1F, 0F, 0F, up);

        this.right = high.lerp(new Arm(0.6F, 13F, 6.4F, 0.5F, -1F, 0F, mouth), HandHold.ease((time - 38F) / 10F));
        this.left = high;
        this.bend = 9F * up;
        this.nod = -14F * up - 6F * mouth;
        this.sway = 5F * wave(time - 12F, 30F) * up;
    }

    private void talk(float time)
    {
        float a = wave(time, 37F);
        float b = wave(time, 23F);
        float c = wave(time - 6F, 53F);
        float d = wave(time - 9F, 29F);
        float beat = (float) Math.pow(0.5F + 0.5F * wave(time, 31F), 4D);

        this.right = new Arm(4.8F + 1.8F * a, 6.4F + 1.4F * b + 1.4F * beat, 7F + 0.9F * c, 0.9F, -0.9F, -0.2F);
        this.left = new Arm(4.4F + 1.5F * c, 5.4F + 1.2F * d, 6.4F + 0.8F * a, 0.9F, -0.9F, -0.2F);
        this.nod = 2F + 3F * beat + 1.6F * d;
        this.tilt = 3F * c;
        this.turn = 4F * wave(time, 97F);
        this.twist = 3F * a;
        this.bend = -1.5F - 1.5F * beat;
    }

    private void laugh(float time)
    {
        float fit = 0.65F + 0.35F * wave(time, 58F);
        float shake = wave(time, 5.5F) * fit;

        this.right = new Arm(-0.8F, 4.4F + 0.35F * shake, 5F, 0.8F, -0.8F, 0F);
        this.left = new Arm(0.4F, 3.2F + 0.35F * shake, 4.8F, 0.8F, -0.8F, 0F);
        this.bend = -5F - 7F * wave(time, 58F) + 1.2F * shake;
        this.nod = -10F * (1F - fit) + 4F + 1.5F * shake;
        this.tilt = 4F * wave(time, 71F);
        this.shoulders = 0.7F + 0.5F * shake;
        this.sink = 0.7F + 0.7F * wave(time, 58F);
    }

    private void dance(float time)
    {
        float side = wave(time, 24F);
        float beat = 0.5F - 0.5F * (float) Math.cos(time * MathUtils.PI * 2F / 12F);

        this.right = new Arm(6.6F + 1.2F * side, 8.8F + 3.6F * side, 5.6F, 1F, -0.6F, -0.2F);
        this.left = new Arm(6.6F - 1.2F * side, 8.8F - 3.6F * side, 5.6F, 1F, -0.6F, -0.2F);
        this.sway = 6F * wave(time - 1F, 24F);
        this.twist = 9F * wave(time - 2F, 24F);
        this.tilt = -5F * wave(time - 3F, 24F);
        this.nod = 2F + 6F * beat;
        this.sink = 0.3F + 1.7F * beat;
        this.shoulders = 0.4F * beat;
    }

    private void tapCard(float time)
    {
        float out = pulse(time, 0F, 9F, 20F, 32F);
        float touch = pulse(time, 9F, 12F, 16F, 20F);

        this.right = new Arm(4.6F + 1.4F * touch, 4.6F + 2.2F * out - 1.2F * touch, 8.6F + 0.8F * touch, 0.8F, -1F, 0F, out);
        this.nod = 6F * out;
        this.turn = 9F * out;
        this.bend = -4F * out;
    }

    private void shakeCoat(float time)
    {
        float hold = pulse(time, 0F, 10F, 52F, 64F);
        float strength = pulse(time, 10F, 14F, 34F, 40F);
        float shake = wave(time - 10F, 8F) * strength;
        float brush = pulse(time, 38F, 44F, 50F, 58F);
        Arm collar = new Arm(2.6F, 7.6F + 0.7F * shake, 4.4F + 1.7F * shake, 1F, -0.5F, 0F, hold);

        this.left = collar;
        this.right = collar.lerp(new Arm(-3.2F, 8.6F - 3.4F * HandHold.ease((time - 42F) / 9F), 5.2F, 0.5F, -1F, 0F, hold), brush);
        this.turn = 5F * wave(time - 8F, 16F) * strength;
        this.nod = 11F * hold;
        this.bend = -4F * hold - 1.5F * shake;
    }

    private void sip(float time)
    {
        float up = pulse(time, 0F, 16F, 52F, 72F);
        float drink = pulse(time, 16F, 24F, 42F, 52F);

        this.right = new Arm(2.6F, 9.4F, 8.4F, 0.8F, -1F, 0F).lerp(new Arm(0.9F, 12.7F + 0.6F * drink, 6F, 0.9F, -0.8F, 0F), up);
        this.nod = 4F * up - 15F * drink;
    }

    private void startle(float time)
    {
        float jolt = pulse(time, 0F, 4F, 12F, 34F);
        float tremble = 0.3F * wave(time, 3F) * jolt;

        this.both(new Arm(6.6F + tremble, 9.6F, 5.6F, 1F, -0.7F, -0.2F, jolt));
        this.bend = 11F * jolt;
        this.nod = -5F * jolt;
        this.shoulders = 1.4F * jolt;
    }

    private void dismiss(float time)
    {
        float swing = HandHold.ease((time - 6F) / 7F);

        this.right = new Arm(2.4F, 8.6F, 7F, 0.6F, -1F, 0F).lerp(new Arm(9.4F, 11.6F, 5.6F, 0.6F, -1F, 0F), swing);
        this.turn = 16F * pulse(time, 4F, 12F, 18F, 26F);
        this.nod = -5F * swing;
    }

    public record Arm(float out, float up, float front, float poleOut, float poleUp, float poleFront, float weight)
    {
        public Arm(float out, float up, float front, float poleOut, float poleUp, float poleFront)
        {
            this(out, up, front, poleOut, poleUp, poleFront, 1F);
        }

        public Arm lerp(Arm arm, float x)
        {
            return new Arm(Lerps.lerp(this.out, arm.out, x), Lerps.lerp(this.up, arm.up, x), Lerps.lerp(this.front, arm.front, x),
                Lerps.lerp(this.poleOut, arm.poleOut, x), Lerps.lerp(this.poleUp, arm.poleUp, x), Lerps.lerp(this.poleFront, arm.poleFront, x),
                Lerps.lerp(this.weight, arm.weight, x));
        }

        public Vector3f place(float side)
        {
            return new Vector3f(side * this.out, this.up, -this.front);
        }

        public Vector3f pole(float side)
        {
            return new Vector3f(side * this.poleOut, this.poleUp, -this.poleFront);
        }
    }
}
