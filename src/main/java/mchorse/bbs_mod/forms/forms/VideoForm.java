package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;

public class VideoForm extends BillboardForm
{
    public static final Icon VIDEO_ICON = Icons.VIDEO_CAMERA;

    public final ValueLink video = new ValueLink("video", null);
    public final ValueBoolean loop = new ValueBoolean("loop", true);
    public final ValueFloat videoOffset = new ValueFloat("videoOffset", 0F);

    public final ValueBoolean extrude = new ValueBoolean("extrude", false);
    public final ValueFloat depth = new ValueFloat("depth", 0.1F, 0.01F, 5F);
    public final ValueFloat alphaThreshold = new ValueFloat("alphaThreshold", 0.1F, 0F, 1F);
    public final ValueBoolean sideShading = new ValueBoolean("sideShading", true);

    public VideoForm()
    {
        super();

        this.texture.invisible();

        this.loop.invisible();

        this.extrude.invisible();
        this.sideShading.invisible();

        this.add(this.video);
        this.add(this.loop);
        this.add(this.videoOffset);
        this.add(this.extrude);
        this.add(this.depth);
        this.add(this.alphaThreshold);
        this.add(this.sideShading);
    }

    @Override
    public String getDefaultDisplayName()
    {
        Link link = this.video.get();

        return link == null ? "video" : link.toString();
    }

    @Override
    public Icon getIcon()
    {
        return VIDEO_ICON;
    }
}
