package mchorse.bbs_mod.blocks.collision;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * A sparse voxel grid. Only 16³ sections holding at least one voxel exist, so memory grows with the
 * surface of a model instead of its volume.
 */
public class CollisionSections
{
    public static final int SIZE = 16;
    public static final int WORDS = SIZE * SIZE * SIZE / Long.SIZE;
    public static final int MAX_SECTIONS = 200_000;

    private static final int RECORD = Long.BYTES * (WORDS + 1);

    private final Map<Long, long[]> sections = new HashMap<>();

    private long lastKey;
    private long[] last;

    public static long key(int x, int y, int z)
    {
        return (x & 0x1FFFFFL) << 42 | (y & 0x1FFFFFL) << 21 | (z & 0x1FFFFFL);
    }

    public static int keyX(long key)
    {
        return (int) (key << 1 >> 43);
    }

    public static int keyY(long key)
    {
        return (int) (key << 22 >> 43);
    }

    public static int keyZ(long key)
    {
        return (int) (key << 43 >> 43);
    }

    private static int bit(int x, int y, int z)
    {
        return (y & 15) << 8 | (z & 15) << 4 | (x & 15);
    }

    public boolean isEmpty()
    {
        return this.sections.isEmpty();
    }

    public int size()
    {
        return this.sections.size();
    }

    public long[] section(long key)
    {
        return this.sections.get(key);
    }

    public Iterable<Long> keys()
    {
        return this.sections.keySet();
    }

    public void set(int x, int y, int z)
    {
        int bit = bit(x, y, z);

        this.create(key(x >> 4, y >> 4, z >> 4))[bit >> 6] |= 1L << bit;
    }

    public boolean get(int x, int y, int z)
    {
        long[] words = this.find(key(x >> 4, y >> 4, z >> 4));
        int bit = bit(x, y, z);

        return words != null && (words[bit >> 6] & 1L << bit) != 0L;
    }

    private long[] find(long key)
    {
        if (this.last != null && this.lastKey == key)
        {
            return this.last;
        }

        long[] words = this.sections.get(key);

        if (words != null)
        {
            this.lastKey = key;
            this.last = words;
        }

        return words;
    }

    private long[] create(long key)
    {
        long[] words = this.find(key);

        if (words == null)
        {
            words = new long[WORDS];

            this.sections.put(key, words);

            this.lastKey = key;
            this.last = words;
        }

        return words;
    }

    public byte[] compress()
    {
        long[] keys = new long[this.sections.size()];
        int count = 0;

        for (long key : this.sections.keySet())
        {
            keys[count++] = key;
        }

        Arrays.sort(keys);

        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION);
        ByteBuffer record = ByteBuffer.allocate(RECORD);
        byte[] out = new byte[8192];

        for (long key : keys)
        {
            record.clear();
            record.putLong(key);

            for (long word : this.sections.get(key))
            {
                record.putLong(word);
            }

            deflater.setInput(record.array(), 0, RECORD);

            while (!deflater.needsInput())
            {
                stream.write(out, 0, deflater.deflate(out));
            }
        }

        deflater.finish();

        while (!deflater.finished())
        {
            stream.write(out, 0, deflater.deflate(out));
        }

        deflater.end();

        return stream.toByteArray();
    }

    /**
     * @return the sections, or null when the bytes are damaged
     */
    public static CollisionSections decompress(byte[] bytes)
    {
        CollisionSections result = new CollisionSections();
        Inflater inflater = new Inflater();
        byte[] record = new byte[RECORD];
        int filled = 0;

        inflater.setInput(bytes);

        try
        {
            while (!inflater.finished())
            {
                int read = inflater.inflate(record, filled, RECORD - filled);

                if (read == 0 && !inflater.finished())
                {
                    return null;
                }

                filled += read;

                if (filled == RECORD)
                {
                    ByteBuffer buffer = ByteBuffer.wrap(record);
                    long key = buffer.getLong();
                    long[] words = new long[WORDS];

                    for (int i = 0; i < WORDS; i++)
                    {
                        words[i] = buffer.getLong();
                    }

                    result.sections.put(key, words);
                    filled = 0;

                    if (result.sections.size() > MAX_SECTIONS)
                    {
                        return null;
                    }
                }
            }
        }
        catch (DataFormatException e)
        {
            return null;
        }
        finally
        {
            inflater.end();
        }

        return filled == 0 ? result : null;
    }
}
