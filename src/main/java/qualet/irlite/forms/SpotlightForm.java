package qualet.irlite.forms;

import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;

import java.util.function.Supplier;

public class SpotlightForm extends LightForm
{
    public static final Link FORM_ID = new Link("irlite", "spotlight");
    public static Supplier<String> displayNameSupplier = () -> "Spotlight";

    public final ValueFloat range = new ValueFloat("range", 12F, 0.1F, 128F);
    public final ValueFloat radius = new ValueFloat("radius", 35F, 1F, 179F);
    public final ValueFloat innerRadius = new ValueFloat("inner_radius", 25F, 1F, 179F);

    public final ValueLink cookie = new ValueLink("cookie", null);
    public final ValueFloat cookieRotation = new ValueFloat("cookie_rotation", 0F, 0F, 360F);
    public final ValueFloat cookieScale = new ValueFloat("cookie_scale", 1F, 0.1F, 4F);
    public final ValueBoolean cookieInvert = new ValueBoolean("cookie_invert", false);

    public SpotlightForm()
    {
        this.addLightValue(this.range);
        this.addLightValue(this.radius);
        this.addLightValue(this.innerRadius);
        this.addCommonLightValues();
        this.addLightValue(this.cookie);
        this.addLightValue(this.cookieRotation);
        this.addLightValue(this.cookieScale);
        this.addLightValue(this.cookieInvert);
    }

    @Override
    protected String getDefaultDisplayName()
    {
        return displayNameSupplier.get();
    }
}
