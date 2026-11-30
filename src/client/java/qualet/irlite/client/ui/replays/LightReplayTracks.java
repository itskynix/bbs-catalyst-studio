package qualet.irlite.client.ui.replays;

import mchorse.bbs_mod.api.client.editor.TrackCategory;
import mchorse.bbs_mod.film.replays.tracks.TrackDescriptor;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.film.replays.tracks.TrackKind;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import qualet.irlite.forms.LightForm;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class LightReplayTracks
{
    public static final TrackCategory CATEGORY = new TrackCategory("irlights:light", Icons.LIGHT,
        L10n.lang("irlights.tracks.category.title", "Light"),
        L10n.lang("irlights.tracks.category.tooltip", "Light keyframes: colour, intensity, beam, shadows, the light's own outline and volumetric settings, and its replay lists"));

    private static final Set<TrackId> TRACKS = new HashSet<>();

    private LightReplayTracks()
    {}

    public static boolean owns(UIKeyframeSheet sheet)
    {
        return sheet != null && sheet.property != null
            && FormUtils.getForm(sheet.property) instanceof LightForm light
            && light.isLightTrack(sheet.property);
    }

    public static boolean owns(TrackDescriptor track)
    {
        return track.kind() == TrackKind.PROPERTY
            && track.owner() instanceof LightForm light
            && light.isLightTrack(track.property());
    }

    public static boolean owns(TrackId track, boolean owned)
    {
        return owned && track != null && TRACKS.contains(track);
    }

    static void remember(List<TrackId> tracks)
    {
        TRACKS.clear();
        TRACKS.addAll(tracks);
    }

    public static boolean hasLight(List<TrackDescriptor> catalog)
    {
        for (TrackDescriptor track : catalog)
        {
            if (owns(track))
            {
                return true;
            }
        }

        return false;
    }
}
