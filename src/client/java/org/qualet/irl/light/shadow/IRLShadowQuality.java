package org.qualet.irl.light.shadow;

public enum IRLShadowQuality
{
    LOW(512, 512),
    MEDIUM(1024, 1024),
    HIGH(2048, 2048),
    ULTRA(4096, 4096);

    public final int pointFaceSize;
    public final int spotTileSize;

    private static IRLShadowQuality current = null;

    IRLShadowQuality(int pointFaceSize, int spotTileSize)
    {
        this.pointFaceSize = pointFaceSize;
        this.spotTileSize = spotTileSize;
    }

    public void apply()
    {
        current = this;
        SpotlightDepthAtlas.setEvsmShift(this == ULTRA ? 2 : 1);
        PointDepthAtlas.setTileSize(this.pointFaceSize);
        SpotlightDepthAtlas.setTileSize(this.spotTileSize);
        System.out.println("[irl-core] quality: " + this.name()
            + " (point F=" + this.pointFaceSize + " -> effective " + PointDepthAtlas.getTileSize()
            + ", spot tile=" + this.spotTileSize + " -> effective " + SpotlightDepthAtlas.getTileSize() + ")");
    }

    public static void applyFromSetting(int value)
    {
        int ord = Math.max(0, Math.min(values().length - 1, value));
        IRLShadowQuality q = values()[ord];
        if (q != current)
        {
            q.apply();
        }
    }
}
