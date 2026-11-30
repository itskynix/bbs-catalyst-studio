package org.qualet.irl.light.shadow;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;

public interface ShadowConfig
{
    int shadowQuality();

    boolean shadowCache();

    int shadowBakeBudget();

    boolean shadowBlocks();

    int shadowBlockRadius();

    default float shadowPoseReach()
    {
        return 1.0f;
    }

    default boolean shadowPartialTile()
    {
        return true;
    }

    default boolean shadowsEnabled()
    {
        return true;
    }

    ShadowConfig DEFAULTS = new ShadowConfig()
    {
        public int shadowQuality()     { return 1; }
        public boolean shadowCache()   { return true; }
        public int shadowBakeBudget()  { return 4; }
        public boolean shadowBlocks()  { return true; }
        public int shadowBlockRadius() { return 24; }
    };

    static Builder builder()
    {
        return new Builder();
    }

    final class Builder
    {
        private IntSupplier shadowQuality;
        private BooleanSupplier shadowCache;
        private IntSupplier shadowBakeBudget;
        private BooleanSupplier shadowBlocks;
        private IntSupplier shadowBlockRadius;
        private DoubleSupplier shadowPoseReach;
        private BooleanSupplier shadowPartialTile;
        private BooleanSupplier shadowsEnabled;

        private Builder()
        {}

        public Builder shadowQuality(IntSupplier shadowQuality)
        {
            this.shadowQuality = shadowQuality;
            return this;
        }

        public Builder shadowCache(BooleanSupplier shadowCache)
        {
            this.shadowCache = shadowCache;
            return this;
        }

        public Builder shadowBakeBudget(IntSupplier shadowBakeBudget)
        {
            this.shadowBakeBudget = shadowBakeBudget;
            return this;
        }

        public Builder shadowBlocks(BooleanSupplier shadowBlocks)
        {
            this.shadowBlocks = shadowBlocks;
            return this;
        }

        public Builder shadowBlockRadius(IntSupplier shadowBlockRadius)
        {
            this.shadowBlockRadius = shadowBlockRadius;
            return this;
        }

        public Builder shadowPoseReach(DoubleSupplier shadowPoseReach)
        {
            this.shadowPoseReach = shadowPoseReach;
            return this;
        }

        public Builder shadowPartialTile(BooleanSupplier shadowPartialTile)
        {
            this.shadowPartialTile = shadowPartialTile;
            return this;
        }

        public Builder shadowsEnabled(BooleanSupplier shadowsEnabled)
        {
            this.shadowsEnabled = shadowsEnabled;
            return this;
        }

        public ShadowConfig build()
        {
            IntSupplier quality = requireNonNull(shadowQuality, "shadowQuality");
            BooleanSupplier cache = requireNonNull(shadowCache, "shadowCache");
            IntSupplier bakeBudget = requireNonNull(shadowBakeBudget, "shadowBakeBudget");
            BooleanSupplier blocks = requireNonNull(shadowBlocks, "shadowBlocks");
            IntSupplier blockRadius = requireNonNull(shadowBlockRadius, "shadowBlockRadius");
            DoubleSupplier poseReach = shadowPoseReach;
            BooleanSupplier partial = shadowPartialTile;
            BooleanSupplier enabled = shadowsEnabled;
            return new ShadowConfig()
            {
                public int shadowQuality()     { return quality.getAsInt(); }
                public boolean shadowCache()   { return cache.getAsBoolean(); }
                public int shadowBakeBudget()  { return bakeBudget.getAsInt(); }
                public boolean shadowBlocks()  { return blocks.getAsBoolean(); }
                public int shadowBlockRadius() { return blockRadius.getAsInt(); }
                public float shadowPoseReach() { return poseReach == null ? 1.0f : (float) poseReach.getAsDouble(); }
                public boolean shadowPartialTile() { return partial == null || partial.getAsBoolean(); }
                public boolean shadowsEnabled() { return enabled == null || enabled.getAsBoolean(); }
            };
        }

        private static <T> T requireNonNull(T value, String name)
        {
            if (value == null)
            {
                throw new IllegalStateException("ShadowConfig.builder(): missing " + name + "(...)");
            }
            return value;
        }
    }
}
