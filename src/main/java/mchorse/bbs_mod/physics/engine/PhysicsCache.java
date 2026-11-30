package mchorse.bbs_mod.physics.engine;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;

public class PhysicsCache
{
    public static final int FLOATS = 8;

    public static final float SILENT = -1F;

    private static final int MAX_BYTES = 64 * 1024 * 1024;

    private int channels;
    private boolean sealed;
    private boolean readOnly;

    private int[] offsets = new int[8];
    private int[] widths = new int[8];

    private int stride;

    private float[] data = new float[0];

    private int capacity;
    private int computed;

    public int addChannel()
    {
        return this.addChannel(FLOATS);
    }

    public int addChannel(int floats)
    {
        if (this.sealed)
        {
            throw new IllegalStateException("Physics cache channels are fixed once the scene is built.");
        }

        if (this.channels >= this.offsets.length)
        {
            this.offsets = Arrays.copyOf(this.offsets, this.offsets.length * 2);
            this.widths = Arrays.copyOf(this.widths, this.widths.length * 2);
        }

        this.offsets[this.channels] = this.stride;
        this.widths[this.channels] = floats;
        this.stride += floats;

        return this.channels++;
    }

    public void seal()
    {
        this.sealed = true;
    }

    public int getChannelCount() { return this.channels; }

    public boolean sameLayout(PhysicsCache other)
    {
        if (other == null || other.channels != this.channels || other.stride != this.stride)
        {
            return false;
        }

        for (int i = 0; i < this.channels; i++)
        {
            if (other.widths[i] != this.widths[i] || other.offsets[i] != this.offsets[i])
            {
                return false;
            }
        }

        return true;
    }

    public void restore(PhysicsCache source, int[] sourceChannels)
    {
        if (this.readOnly || source == this || sourceChannels.length != this.channels)
            throw new IllegalArgumentException("Invalid recording mapping");
        this.clear();
        int ticks = Math.min(source.computed, this.getLimit());
        for (int tick = 0; tick < ticks; tick++)
        {
            this.beginFrame(tick);
            for (int channel = 0; channel < this.channels; channel++)
            {
                int from = sourceChannels[channel];
                if (from < 0 || from >= source.channels || source.widths[from] != this.widths[channel]) continue;
                System.arraycopy(source.data, tick * source.stride + source.offsets[from],
                    this.data, tick * this.stride + this.offsets[channel], this.widths[channel]);
            }
            this.commit(tick);
        }
    }

    public int getComputed()
    {
        return this.computed;
    }

    public boolean has(int tick)
    {
        return tick >= 0 && tick < this.computed;
    }

    public PhysicsCache copyFrame(int tick)
    {
        if (!this.has(tick)) return null;

        PhysicsCache frame = new PhysicsCache();
        frame.channels = this.channels;
        frame.offsets = Arrays.copyOf(this.offsets, this.channels);
        frame.widths = Arrays.copyOf(this.widths, this.channels);
        frame.stride = this.stride;
        frame.data = new float[this.stride];
        for (int channel = 0; channel < this.channels; channel++)
        {
            int at = this.at(tick, channel);
            if (at >= 0)
            {
                System.arraycopy(this.data, at, frame.data, frame.offsets[channel], frame.widths[channel]);
            }
            else
            {
                frame.data[frame.offsets[channel] + frame.widths[channel] - 1] = SILENT;
            }
        }
        frame.capacity = 1;
        frame.computed = 1;
        frame.sealed = true;
        frame.readOnly = true;
        return frame;
    }

    public int getLimit()
    {
        if (this.stride <= 0)
        {
            return Integer.MAX_VALUE;
        }

        return MAX_BYTES / (this.stride * 4);
    }

    public void clear()
    {
        this.computed = 0;
    }

    public void truncate(int ticks)
    {
        if (ticks < this.computed)
        {
            this.computed = Math.max(ticks, 0);
        }
    }

    public PhysicsCache copyPrefix(int ticks)
    {
        PhysicsCache copy = new PhysicsCache();

        copy.channels = this.channels;
        copy.offsets = Arrays.copyOf(this.offsets, this.offsets.length);
        copy.widths = Arrays.copyOf(this.widths, this.widths.length);
        copy.stride = this.stride;
        copy.sealed = true;
        copy.computed = Math.min(Math.max(ticks, 0), this.computed);
        copy.capacity = copy.computed;
        copy.data = Arrays.copyOf(this.data, copy.computed * this.stride);

        return copy;
    }

    public int getStride()
    {
        return this.stride;
    }

    public int getWidth(int channel)
    {
        return this.widths[channel];
    }

    public float[] recorded()
    {
        return Arrays.copyOf(this.data, this.computed * this.stride);
    }

    public PhysicsCache withRecorded(float[] floats, int ticks)
    {
        if (ticks < 0 || floats.length != ticks * this.stride)
        {
            throw new IllegalArgumentException("A recording of " + ticks + " ticks of " + this.stride + " floats cannot be " + floats.length + " floats long");
        }

        PhysicsCache copy = this.copyPrefix(0);

        copy.data = floats;
        copy.capacity = ticks;
        copy.computed = ticks;

        return copy;
    }

    public int firstDifference(PhysicsCache other, int tick)
    {
        for (int channel = 0; channel < this.channels; channel++)
        {
            int at = this.at(tick, channel);
            int there = other.at(tick, channel);

            if (at < 0 || there < 0)
            {
                return channel;
            }

            for (int i = 0; i < this.widths[channel]; i++)
            {
                if (Float.floatToRawIntBits(this.data[at + i]) != Float.floatToRawIntBits(other.data[there + i]))
                {
                    return channel;
                }
            }
        }

        return -1;
    }

    public boolean canWrite(int tick)
    {
        return !this.readOnly && tick == this.computed && tick < this.getLimit();
    }

    public void write(int tick, int channel, Vector3f position, Quaternionf rotation, float authority)
    {
        int at = this.writable(tick, channel, FLOATS);

        if (at < 0)
        {
            return;
        }

        this.data[at] = position.x;
        this.data[at + 1] = position.y;
        this.data[at + 2] = position.z;
        this.data[at + 3] = rotation.x;
        this.data[at + 4] = rotation.y;
        this.data[at + 5] = rotation.z;
        this.data[at + 6] = rotation.w;
        this.data[at + 7] = authority;
    }

    public void writeFloats(int tick, int channel, float[] values)
    {
        int at = this.writable(tick, channel, values.length);

        if (at < 0)
        {
            return;
        }

        System.arraycopy(values, 0, this.data, at, values.length);
    }

    public PhysicsCache beginFrame(int tick)
    {
        if (this.readOnly || !this.canWrite(tick))
        {
            throw new IllegalStateException("Cannot start physics frame " + tick);
        }

        this.ensureCapacity(tick + 1);

        for (int channel = 0; channel < this.channels; channel++)
        {
            this.data[tick * this.stride + this.offsets[channel] + this.widths[channel] - 1] = SILENT;
        }

        PhysicsCache view = new PhysicsCache();
        view.channels = this.channels;
        view.offsets = this.offsets;
        view.widths = this.widths;
        view.stride = this.stride;
        view.data = this.data;
        view.capacity = this.capacity;
        view.computed = tick + 1;
        view.sealed = true;
        view.readOnly = true;

        return view;
    }

    public void commit(int tick)
    {
        if (tick == this.computed)
        {
            this.computed = tick + 1;
        }
    }

    public boolean read(int tick, int channel, Vector3f position, Quaternionf rotation)
    {
        int at = this.at(tick, channel);

        if (at < 0 || this.data[at + 7] == SILENT)
        {
            return false;
        }

        position.set(this.data[at], this.data[at + 1], this.data[at + 2]);
        rotation.set(this.data[at + 3], this.data[at + 4], this.data[at + 5], this.data[at + 6]);

        return true;
    }

    public boolean readFloats(int tick, int channel, float[] out)
    {
        int at = this.at(tick, channel);

        if (at < 0 || out.length != this.widths[channel] || this.data[at + out.length - 1] == SILENT)
        {
            return false;
        }

        System.arraycopy(this.data, at, out, 0, out.length);

        return true;
    }

    public float readAuthority(int tick, int channel)
    {
        int at = this.at(tick, channel);

        if (at < 0)
        {
            return 1F;
        }

        float authority = this.data[at + this.widths[channel] - 1];

        return authority == SILENT ? 1F : authority;
    }

    private int writable(int tick, int channel, int floats)
    {
        if (channel < 0 || channel >= this.channels || this.widths[channel] != floats || !this.canWrite(tick))
        {
            return -1;
        }

        this.ensureCapacity(tick + 1);

        return tick * this.stride + this.offsets[channel];
    }

    private int at(int tick, int channel)
    {
        if (!this.has(tick) || channel < 0 || channel >= this.channels)
        {
            return -1;
        }

        int at = tick * this.stride + this.offsets[channel];

        return at + this.widths[channel] > this.data.length ? -1 : at;
    }

    private void ensureCapacity(int ticks)
    {
        if (ticks <= this.capacity)
        {
            return;
        }

        int wanted = Math.max(this.capacity * 2, Math.max(ticks, 256));
        int limit = this.getLimit();

        if (limit > 0)
        {
            wanted = Math.min(wanted, limit);
        }

        this.data = Arrays.copyOf(this.data, wanted * this.stride);
        this.capacity = wanted;
    }
}
