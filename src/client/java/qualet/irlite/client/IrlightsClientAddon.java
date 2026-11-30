package qualet.irlite.client;

import mchorse.bbs_mod.api.BBSAddonMod;
import mchorse.bbs_mod.api.BBSApi;
import mchorse.bbs_mod.api.Subscribe;
import mchorse.bbs_mod.api.client.events.RegisterKeyframeEditorsEvent;
import mchorse.bbs_mod.api.client.events.RegisterTrackCategoriesEvent;
import qualet.irlite.client.ui.replays.LightReplayTracks;
import qualet.irlite.client.ui.replays.UIReplaySelectionKeyframeFactory;

public class IrlightsClientAddon implements BBSAddonMod
{
    @Subscribe
    public void registerKeyframeEditors(RegisterKeyframeEditorsEvent event)
    {
        event.registerProperty("outline_replays", UIReplaySelectionKeyframeFactory::new);
        event.registerProperty("light_replays", UIReplaySelectionKeyframeFactory::new);
    }

    @Subscribe
    public void registerTrackCategories(RegisterTrackCategoriesEvent event)
    {
        BBSApi.requireVersion("irlite", 2);

        event.register(LightReplayTracks.CATEGORY, LightReplayTracks::owns);
    }
}
