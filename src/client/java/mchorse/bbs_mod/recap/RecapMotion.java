package mchorse.bbs_mod.recap;

import mchorse.bbs_mod.mixin.client.RecapEntityFlagInvoker;
import mchorse.bbs_mod.mixin.client.RecapLivingAccessor;
import mchorse.bbs_mod.utils.VersionCompat;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

/**
 * How the recorded player moved, one frame a game tick, stored compressed in version 4 while
 * keeping versions 1, 2 and 3 readable.
 *
 * <p>Version 3 adds riding state, item-use progress ({@code useLeft}, active hand), fishing cast
 * state, and Elytra glide ticks ({@code glideTicks}). Version 4 adds {@code hurtTime} and
 * {@code deathTime} so damage red flash and death tipping animations play back accurately.</p>
 */
public class RecapMotion
{
    private static final int MAGIC = 0x52434d31;
    private static final int VERSION = 4;
    private static final int MAX_SAMPLES = 20 * 60 * 60 * 6;

    public static final int SNEAKING = 1;
    public static final int SPRINTING = 2;
    public static final int SWIMMING = 4;
    public static final int GLIDING = 8;
    public static final int ON_GROUND = 16;
    public static final int SWINGING = 32;
    public static final int OFF_HAND_SWING = 64;
    public static final int RIDING = 128;
    public static final int USING_OFF_HAND = 256;
    public static final int FISHING = 512;

    /** Used by the flags read back: the gliding flag index of an entity. */
    public static final int GLIDE_FLAG = 7;

    private double[] x = new double[64];
    private double[] y = new double[64];
    private double[] z = new double[64];
    private float[] bodyYaw = new float[64];
    private float[] headYaw = new float[64];
    private float[] pitch = new float[64];
    private float[] limbPos = new float[64];
    private float[] limbSpeed = new float[64];
    private float[] swing = new float[64];
    private float[] lean = new float[64];
    private byte[] pose = new byte[64];
    private int[] flags = new int[64];
    private short[] useLeft = new short[64];
    private short[] glideTicks = new short[64];
    private byte[] hurtTime = new byte[64];
    private byte[] deathTime = new byte[64];
    private int size;

    /** One moment of the recorded player. */
    public static class Frame
    {
        public double x;
        public double y;
        public double z;
        public float bodyYaw;
        public float headYaw;
        public float pitch;
        public float limbPos;
        public float limbSpeed;
        public float swing;
        public float lean;
        public EntityPose pose = EntityPose.STANDING;
        public int flags;
        /** Remaining item-use ticks when using an item, or {@code -1} when not using any item. */
        public int useLeft = -1;
        /** Ticks spent gliding with an Elytra (drives vanilla horizontal pitch/roll transition). */
        public int glideTicks;
        /** Vanilla damage flash timer ({@code LivingEntity.hurtTime}). */
        public int hurtTime;
        /** Vanilla death tipping timer ({@code LivingEntity.deathTime}, 1..20). */
        public int deathTime;

        public boolean is(int flag)
        {
            return (this.flags & flag) != 0;
        }
    }

    public int size()
    {
        return this.size;
    }

    public boolean isEmpty()
    {
        return this.size == 0;
    }

    public void clear()
    {
        this.size = 0;
    }

    /** Keeps the player as it is this tick. */
    public void add(PlayerEntity player)
    {
        boolean using = player.isUsingItem();
        int f = (player.isSneaking() ? SNEAKING : 0)
            | (player.isSprinting() ? SPRINTING : 0)
            | (player.isSwimming() ? SWIMMING : 0)
            | (player.isFallFlying() ? GLIDING : 0)
            | (player.isOnGround() ? ON_GROUND : 0)
            | (player.handSwinging ? SWINGING : 0)
            | (player.preferredHand == Hand.OFF_HAND ? OFF_HAND_SWING : 0)
            | (player.hasVehicle() ? RIDING : 0)
            | (using && player.getActiveHand() == Hand.OFF_HAND ? USING_OFF_HAND : 0)
            | (player.fishHook != null && !player.fishHook.isRemoved() ? FISHING : 0);
        int left = using ? Math.max(0, Math.min(Short.MAX_VALUE, player.getItemUseTimeLeft())) : -1;
        int glide = Math.max(0, Math.min(Short.MAX_VALUE, VersionCompat.getGlideTicks(player)));
        int hurt = Math.max(0, Math.min(127, player.hurtTime));
        int death = Math.max(0, Math.min(127, player.deathTime));

        this.add(player.getX(), player.getY(), player.getZ(), player.bodyYaw, player.headYaw, player.getPitch(),
            player.limbAnimator.getPos(), player.limbAnimator.getSpeed(), player.handSwingProgress,
            ((RecapLivingAccessor) player).bbs$getLeaningPitch(), player.getPose().ordinal(), f, left, glide, hurt, death);
    }

    public void add(double x, double y, double z, float bodyYaw, float headYaw, float pitch, float limbPos, float limbSpeed, float swing, float lean, int pose, int flags)
    {
        this.add(x, y, z, bodyYaw, headYaw, pitch, limbPos, limbSpeed, swing, lean, pose, flags, -1, (flags & GLIDING) != 0 ? 12 : 0, 0, 0);
    }

    public void add(double x, double y, double z, float bodyYaw, float headYaw, float pitch, float limbPos, float limbSpeed, float swing, float lean, int pose, int flags, int useLeft, int glideTicks)
    {
        this.add(x, y, z, bodyYaw, headYaw, pitch, limbPos, limbSpeed, swing, lean, pose, flags, useLeft, glideTicks, 0, 0);
    }

    public void add(double x, double y, double z, float bodyYaw, float headYaw, float pitch, float limbPos, float limbSpeed, float swing, float lean, int pose, int flags, int useLeft, int glideTicks, int hurtTime, int deathTime)
    {
        if (this.size == this.x.length)
        {
            int capacity = this.size * 2;

            this.x = Arrays.copyOf(this.x, capacity);
            this.y = Arrays.copyOf(this.y, capacity);
            this.z = Arrays.copyOf(this.z, capacity);
            this.bodyYaw = Arrays.copyOf(this.bodyYaw, capacity);
            this.headYaw = Arrays.copyOf(this.headYaw, capacity);
            this.pitch = Arrays.copyOf(this.pitch, capacity);
            this.limbPos = Arrays.copyOf(this.limbPos, capacity);
            this.limbSpeed = Arrays.copyOf(this.limbSpeed, capacity);
            this.swing = Arrays.copyOf(this.swing, capacity);
            this.lean = Arrays.copyOf(this.lean, capacity);
            this.pose = Arrays.copyOf(this.pose, capacity);
            this.flags = Arrays.copyOf(this.flags, capacity);
            this.useLeft = Arrays.copyOf(this.useLeft, capacity);
            this.glideTicks = Arrays.copyOf(this.glideTicks, capacity);
            this.hurtTime = Arrays.copyOf(this.hurtTime, capacity);
            this.deathTime = Arrays.copyOf(this.deathTime, capacity);
        }

        int i = this.size++;

        this.x[i] = x;
        this.y[i] = y;
        this.z[i] = z;
        this.bodyYaw[i] = bodyYaw;
        this.headYaw[i] = headYaw;
        this.pitch[i] = pitch;
        this.limbPos[i] = limbPos;
        this.limbSpeed[i] = limbSpeed;
        this.swing[i] = swing;
        this.lean[i] = lean;
        this.pose[i] = (byte) pose;
        this.flags[i] = flags;
        this.useLeft[i] = (short) useLeft;
        this.glideTicks[i] = (short) glideTicks;
        this.hurtTime[i] = (byte) Math.max(0, Math.min(127, hurtTime));
        this.deathTime[i] = (byte) Math.max(0, Math.min(127, deathTime));
    }

    public void append(RecapMotion other)
    {
        if (other == null || other.isEmpty())
        {
            return;
        }

        for (int i = 0; i < other.size; i++)
        {
            this.add(other.x[i], other.y[i], other.z[i], other.bodyYaw[i], other.headYaw[i], other.pitch[i], other.limbPos[i],
                other.limbSpeed[i], other.swing[i], other.lean[i], other.pose[i], other.flags[i], other.useLeft[i], other.glideTicks[i],
                other.hurtTime[i] & 0xFF, other.deathTime[i] & 0xFF);
        }
    }

    private static float turn(float a, float b, float t)
    {
        float delta = b - a;

        delta -= 360F * Math.round(delta / 360F);

        return a + delta * t;
    }

    /** The player at {@code time}, in ticks, between the frames around it; false when empty. */
    public boolean sample(float time, Frame out)
    {
        if (this.size == 0)
        {
            return false;
        }

        float clamped = Math.max(0F, Math.min(this.size - 1, time));
        int a = (int) Math.floor(clamped);
        int b = Math.min(this.size - 1, a + 1);
        float t = clamped - a;

        out.x = this.x[a] + (this.x[b] - this.x[a]) * t;
        out.y = this.y[a] + (this.y[b] - this.y[a]) * t;
        out.z = this.z[a] + (this.z[b] - this.z[a]) * t;
        out.bodyYaw = turn(this.bodyYaw[a], this.bodyYaw[b], t);
        out.headYaw = turn(this.headYaw[a], this.headYaw[b], t);
        out.pitch = this.pitch[a] + (this.pitch[b] - this.pitch[a]) * t;
        out.limbPos = this.limbPos[a] + (this.limbPos[b] - this.limbPos[a]) * t;
        out.limbSpeed = this.limbSpeed[a] + (this.limbSpeed[b] - this.limbSpeed[a]) * t;

        /* Interpolate cleanly to 1.0 when a swing completes, and avoid blending across a new restart */
        if (this.swing[b] >= this.swing[a])
        {
            out.swing = this.swing[a] + (this.swing[b] - this.swing[a]) * t;
        }
        else if (this.swing[a] > 0.5F && this.swing[b] < 0.01F)
        {
            float wrapped = this.swing[a] + (1F - this.swing[a]) * t;

            out.swing = wrapped >= 0.999F ? 0F : wrapped;
        }
        else
        {
            out.swing = this.swing[a];
        }

        out.lean = this.lean[a] + (this.lean[b] - this.lean[a]) * t;

        int pick = t < 0.5F ? a : b;
        int pose = this.pose[pick];
        EntityPose[] poses = EntityPose.values();

        out.pose = pose >= 0 && pose < poses.length ? poses[pose] : EntityPose.STANDING;
        out.flags = this.flags[pick];

        /* Keep whole-tick useLeft so vanilla renderers can add sub-tick smoothly without double-stepping */
        out.useLeft = this.useLeft[a] >= 0 ? this.useLeft[a] : -1;
        out.glideTicks = Math.max(0, this.glideTicks[a]);
        out.hurtTime = this.hurtTime[a] & 0xFF;
        out.deathTime = this.deathTime[a] & 0xFF;

        return true;
    }

    /** The last {@code count} frames of another motion. */
    public static RecapMotion tail(RecapMotion from, int count)
    {
        RecapMotion motion = new RecapMotion();

        for (int i = Math.max(0, from.size - count); i < from.size; i++)
        {
            motion.add(from.x[i], from.y[i], from.z[i], from.bodyYaw[i], from.headYaw[i], from.pitch[i], from.limbPos[i],
                from.limbSpeed[i], from.swing[i], from.lean[i], from.pose[i], from.flags[i], from.useLeft[i], from.glideTicks[i],
                from.hurtTime[i] & 0xFF, from.deathTime[i] & 0xFF);
        }

        return motion;
    }

    /** Drops the oldest frames so no more than about {@code limit} are kept, in chunks. */
    public void trim(int limit)
    {
        if (this.size < limit + Math.max(20, limit / 8))
        {
            return;
        }

        RecapMotion kept = tail(this, limit);

        this.x = kept.x;
        this.y = kept.y;
        this.z = kept.z;
        this.bodyYaw = kept.bodyYaw;
        this.headYaw = kept.headYaw;
        this.pitch = kept.pitch;
        this.limbPos = kept.limbPos;
        this.limbSpeed = kept.limbSpeed;
        this.swing = kept.swing;
        this.lean = kept.lean;
        this.pose = kept.pose;
        this.flags = kept.flags;
        this.useLeft = kept.useLeft;
        this.glideTicks = kept.glideTicks;
        this.hurtTime = kept.hurtTime;
        this.deathTime = kept.deathTime;
        this.size = kept.size;
    }

    public boolean write(File file)
    {
        try (DataOutputStream raw = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file))))
        {
            raw.writeInt(MAGIC);
            raw.writeInt(VERSION);

            Deflater deflater = new Deflater(Deflater.BEST_SPEED);

            try
            {
                DeflaterOutputStream packed = new DeflaterOutputStream(raw, deflater, 1 << 15);
                DataOutputStream out = new DataOutputStream(new BufferedOutputStream(packed, 1 << 15));

                this.writeToStream(out);
                out.flush();
                packed.finish();
            }
            finally
            {
                deflater.end();
            }

            return true;
        }
        catch (IOException e)
        {
            return false;
        }
    }

    public void writeToStream(DataOutputStream out) throws IOException
    {
        out.writeInt(this.size);

        for (int i = 0; i < this.size; i++)
        {
            out.writeDouble(this.x[i]);
            out.writeDouble(this.y[i]);
            out.writeDouble(this.z[i]);
            out.writeFloat(this.bodyYaw[i]);
            out.writeFloat(this.headYaw[i]);
            out.writeFloat(this.pitch[i]);
            out.writeFloat(this.limbPos[i]);
            out.writeFloat(this.limbSpeed[i]);
            out.writeFloat(this.swing[i]);
            out.writeFloat(this.lean[i]);
            out.writeByte(this.pose[i]);
            out.writeInt(this.flags[i]);
            out.writeShort(this.useLeft[i]);
            out.writeShort(this.glideTicks[i]);
            out.writeByte(this.hurtTime[i]);
            out.writeByte(this.deathTime[i]);
        }
    }

    public static RecapMotion read(File file)
    {
        if (!file.isFile())
        {
            return null;
        }

        try (DataInputStream raw = new DataInputStream(new BufferedInputStream(new FileInputStream(file))))
        {
            int version;

            if (raw.readInt() != MAGIC || (version = raw.readInt()) < 1 || version > VERSION)
            {
                return null;
            }

            if (version == 1)
            {
                return readLegacyStream(raw);
            }

            Inflater inflater = new Inflater();

            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(raw, inflater, 1 << 15), 1 << 15)))
            {
                if (version == 2)
                {
                    return readLegacyStream(in);
                }

                return version == 3 ? readV3Stream(in) : readFromStream(in);
            }
            finally
            {
                inflater.end();
            }
        }
        catch (IOException | RuntimeException e)
        {
            return null;
        }
    }

    private static RecapMotion readLegacyStream(DataInputStream in) throws IOException
    {
        int size = in.readInt();

        if (size < 0 || size > MAX_SAMPLES)
        {
            throw new IOException("Bad motion size");
        }

        RecapMotion motion = new RecapMotion();

        for (int i = 0; i < size; i++)
        {
            motion.add(in.readDouble(), in.readDouble(), in.readDouble(), in.readFloat(), in.readFloat(), in.readFloat(),
                in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readByte(), in.readByte() & 0xFF);
        }

        return motion;
    }

    private static RecapMotion readV3Stream(DataInputStream in) throws IOException
    {
        int size = in.readInt();

        if (size < 0 || size > MAX_SAMPLES)
        {
            throw new IOException("Bad motion size");
        }

        RecapMotion motion = new RecapMotion();

        for (int i = 0; i < size; i++)
        {
            motion.add(in.readDouble(), in.readDouble(), in.readDouble(), in.readFloat(), in.readFloat(), in.readFloat(),
                in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readByte(), in.readInt(), in.readShort(), in.readShort());
        }

        return motion;
    }

    public static RecapMotion readFromStream(DataInputStream in) throws IOException
    {
        int size = in.readInt();

        if (size < 0 || size > MAX_SAMPLES)
        {
            throw new IOException("Bad motion size");
        }

        RecapMotion motion = new RecapMotion();

        for (int i = 0; i < size; i++)
        {
            motion.add(in.readDouble(), in.readDouble(), in.readDouble(), in.readFloat(), in.readFloat(), in.readFloat(),
                in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readByte(), in.readInt(), in.readShort(), in.readShort(),
                in.readByte() & 0xFF, in.readByte() & 0xFF);
        }

        return motion;
    }

    static boolean isGliding(PlayerEntity player)
    {
        return ((RecapEntityFlagInvoker) player).bbs$getFlag(GLIDE_FLAG);
    }
}
