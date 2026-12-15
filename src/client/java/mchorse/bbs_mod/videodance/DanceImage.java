package mchorse.bbs_mod.videodance;

public class DanceImage
{
    public final int width;
    public final int height;
    public final byte[] rgb;

    public DanceImage(int width, int height, byte[] rgb)
    {
        this.width = width;
        this.height = height;
        this.rgb = rgb;
    }

    public float sampleClamped(float x, float y, int channel)
    {
        float cx = Math.max(0F, Math.min(this.width - 1F, x));
        float cy = Math.max(0F, Math.min(this.height - 1F, y));
        int left = (int) cx;
        int top = (int) cy;
        int right = Math.min(left + 1, this.width - 1);
        int bottom = Math.min(top + 1, this.height - 1);
        float fx = cx - left;
        float fy = cy - top;
        float upper = this.get(left, top, channel) * (1F - fx) + this.get(right, top, channel) * fx;
        float lower = this.get(left, bottom, channel) * (1F - fx) + this.get(right, bottom, channel) * fx;

        return upper * (1F - fy) + lower * fy;
    }

    public float sampleBordered(float x, float y, int channel)
    {
        int left = (int) Math.floor(x);
        int top = (int) Math.floor(y);
        float fx = x - left;
        float fy = y - top;
        float upper = this.getBordered(left, top, channel) * (1F - fx) + this.getBordered(left + 1, top, channel) * fx;
        float lower = this.getBordered(left, top + 1, channel) * (1F - fx) + this.getBordered(left + 1, top + 1, channel) * fx;

        return upper * (1F - fy) + lower * fy;
    }

    public float[] thumbnail()
    {
        float[] small = new float[64 * 36];

        for (int ty = 0; ty < 36; ty++)
        {
            int fromY = ty * this.height / 36;
            int toY = Math.max(fromY + 1, (ty + 1) * this.height / 36);

            for (int tx = 0; tx < 64; tx++)
            {
                int fromX = tx * this.width / 64;
                int toX = Math.max(fromX + 1, (tx + 1) * this.width / 64);
                float sum = 0F;

                for (int y = fromY; y < toY; y++)
                {
                    for (int x = fromX; x < toX; x++)
                    {
                        sum += 0.299F * this.get(x, y, 0) + 0.587F * this.get(x, y, 1) + 0.114F * this.get(x, y, 2);
                    }
                }

                small[ty * 64 + tx] = sum / ((toY - fromY) * (toX - fromX));
            }
        }

        return small;
    }

    private int get(int x, int y, int channel)
    {
        return this.rgb[(y * this.width + x) * 3 + channel] & 0xFF;
    }

    private int getBordered(int x, int y, int channel)
    {
        if (x < 0 || y < 0 || x >= this.width || y >= this.height)
        {
            return 0;
        }

        return this.get(x, y, channel);
    }
}
