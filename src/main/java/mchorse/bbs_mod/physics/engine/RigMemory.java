package mchorse.bbs_mod.physics.engine;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;

public final class RigMemory
{
    private long[] values = new long[64];
    private Object[] references = new Object[0];
    private int size;
    private int referenceCount;
    private int cursor;
    private int referenceCursor;

    public RigMemory write(long value)
    {
        if (this.size == this.values.length)
        {
            this.values = Arrays.copyOf(this.values, this.values.length * 2);
        }

        this.values[this.size++] = value;

        return this;
    }

    public RigMemory write(int value)
    {
        return this.write((long) value);
    }

    public RigMemory write(boolean value)
    {
        return this.write(value ? 1L : 0L);
    }

    public RigMemory write(float value)
    {
        return this.write((long) Float.floatToRawIntBits(value));
    }

    public RigMemory write(double value)
    {
        return this.write(Double.doubleToRawLongBits(value));
    }

    public RigMemory write(Vector3f value)
    {
        return this.write(value.x).write(value.y).write(value.z);
    }

    public RigMemory write(Quaternionf value)
    {
        return this.write(value.x).write(value.y).write(value.z).write(value.w);
    }

    public RigMemory write(Matrix4f value)
    {
        this.write(value.m00()).write(value.m01()).write(value.m02()).write(value.m03());
        this.write(value.m10()).write(value.m11()).write(value.m12()).write(value.m13());
        this.write(value.m20()).write(value.m21()).write(value.m22()).write(value.m23());

        return this.write(value.m30()).write(value.m31()).write(value.m32()).write(value.m33());
    }

    public RigMemory keep(Object value)
    {
        if (this.referenceCount == this.references.length)
        {
            this.references = Arrays.copyOf(this.references, Math.max(4, this.references.length * 2));
        }

        this.references[this.referenceCount++] = value;

        return this;
    }

    public RigMemory mark(String part)
    {
        return this.write((long) part.hashCode() << 32 | 0x5EC7L);
    }

    public RigMemory rewind()
    {
        this.cursor = 0;
        this.referenceCursor = 0;

        return this;
    }

    public long readLong()
    {
        if (this.cursor >= this.size)
        {
            throw new IllegalStateException("A checkpoint was read past its end");
        }

        return this.values[this.cursor++];
    }

    public int readInt()
    {
        return (int) this.readLong();
    }

    public boolean readBoolean()
    {
        return this.readLong() != 0L;
    }

    public float readFloat()
    {
        return Float.intBitsToFloat((int) this.readLong());
    }

    public double readDouble()
    {
        return Double.longBitsToDouble(this.readLong());
    }

    public Vector3f read(Vector3f out)
    {
        return out.set(this.readFloat(), this.readFloat(), this.readFloat());
    }

    public Quaternionf read(Quaternionf out)
    {
        return out.set(this.readFloat(), this.readFloat(), this.readFloat(), this.readFloat());
    }

    public Matrix4f read(Matrix4f out)
    {
        float[] m = new float[16];

        for (int i = 0; i < 16; i++)
        {
            m[i] = this.readFloat();
        }

        return out.set(m);
    }

    @SuppressWarnings("unchecked")
    public <T> T kept()
    {
        if (this.referenceCursor >= this.referenceCount)
        {
            throw new IllegalStateException("A checkpoint was read past its end");
        }

        return (T) this.references[this.referenceCursor++];
    }

    public void expect(String part)
    {
        long mark = (long) part.hashCode() << 32 | 0x5EC7L;

        if (this.readLong() != mark)
        {
            throw new IllegalStateException("A checkpoint is out of step at '" + part + "': a rig read back more or less than it wrote");
        }
    }

    public boolean isDrained()
    {
        return this.cursor == this.size && this.referenceCursor == this.referenceCount;
    }

    public long bytes()
    {
        return this.size * 8L + this.referenceCount * 16L;
    }

    public long[] numbers()
    {
        return Arrays.copyOf(this.values, this.size);
    }

    public Object[] keptObjects()
    {
        return Arrays.copyOf(this.references, this.referenceCount);
    }

    public static RigMemory of(long[] numbers, Object[] kept)
    {
        RigMemory memory = new RigMemory();

        memory.values = Arrays.copyOf(numbers, numbers.length);
        memory.size = numbers.length;
        memory.references = Arrays.copyOf(kept, kept.length);
        memory.referenceCount = kept.length;

        return memory;
    }

    public RigMemory trim()
    {
        this.values = Arrays.copyOf(this.values, this.size);
        this.references = Arrays.copyOf(this.references, this.referenceCount);

        return this;
    }
}
