package qualet.irlite.client;

import org.qualet.irl.light.shadow.ShadowConfig;
import qualet.irlite.IrliteConfig;

public final class IrliteShadowConfig
{
    public static final ShadowConfig INSTANCE = ShadowConfig.builder()
            .shadowQuality(IrliteConfig::shadowQuality)
            .shadowCache(IrliteConfig::shadowCache)
            .shadowBakeBudget(IrliteConfig::shadowBakeBudget)
            .shadowBlocks(IrliteConfig::shadowBlocks)
            .shadowBlockRadius(IrliteConfig::shadowBlockRadius)
            .shadowPoseReach(IrliteConfig::shadowPoseReach)
            .shadowPartialTile(IrliteConfig::shadowPartialTile)
            .shadowsEnabled(() -> IrliteConfig.shadowsLive() || IrliteConfig.vlShadowsLive())
            .build();

    private IrliteShadowConfig()
    {}
}
