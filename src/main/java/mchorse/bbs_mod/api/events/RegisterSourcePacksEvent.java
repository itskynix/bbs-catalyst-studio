package mchorse.bbs_mod.api.events;

import mchorse.bbs_mod.resources.AssetProvider;
import mchorse.bbs_mod.resources.packs.InternalAssetsSourcePack;

public class RegisterSourcePacksEvent
{
    public final AssetProvider provider;

    public RegisterSourcePacksEvent(AssetProvider provider)
    {
        this.provider = provider;
    }

    public void registerAddon(String modId, Class<?> clazz)
    {
        this.provider.register(new InternalAssetsSourcePack(modId, "assets/" + modId + "/assets", clazz));
    }
}
