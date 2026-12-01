package qualet.irlite.client.forms;

import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Color;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector4f;
import qualet.irlite.client.light.IRLightPositionResolver;
import qualet.irlite.client.light.cookie.CookieArray;
import org.qualet.irl.light.LightMath;
import org.qualet.irl.light.LightRegistry;
import qualet.irlite.client.light.LightEffectsRegistration;
import qualet.irlite.forms.SpotlightForm;

public class SpotlightFormRenderer extends AbstractLightFormRenderer<SpotlightForm>
{
    public SpotlightFormRenderer(SpotlightForm form)
    {
        super(form);
    }

    @Override
    protected Color lightColor()
    {
        return this.form.color.get();
    }

    @Override
    protected Icon icon()
    {
        return Icons.SPOTLIGHT;
    }

    @Override
    protected void renderGuide(FormRenderingContext context, Color color, boolean world)
    {
        if (context.modelRenderer || context.type == FormRenderType.ENTITY)
        {
            SpotGuideDrag.captureGuideMatrix(this.form, context.stack);
        }

        float range = this.form.range.get();
        float outer = this.form.radius.get();
        float inner = this.form.innerRadius.get();

        if (world && WorldLightGuideOverlay.defer(context.stack, color, range, outer, inner, true))
        {
            return;
        }

        LightGuideRenderer.renderSpotlight(context.stack, color, range, outer, inner);
    }

    @Override
    protected void renderStencilHandles(FormRenderingContext context)
    {
        float range = this.form.range.get();
        float outer = this.form.radius.get();
        float inner = Math.min(this.form.innerRadius.get(), outer);

        LightGuideRenderer.renderSpotlightGrabRing(context.stack, range, outer, context.getPickingIndex());
        context.stencilMap.addPicking(this.form, SpotGuideDrag.HANDLE_RADIUS);

        LightGuideRenderer.renderSpotlightGrabRing(context.stack, range, inner, context.getPickingIndex());
        context.stencilMap.addPicking(this.form, SpotGuideDrag.HANDLE_INNER);

        LightGuideRenderer.renderSpotlightGrabCap(context.stack, range, context.getPickingIndex());
        context.stencilMap.addPicking(this.form, SpotGuideDrag.HANDLE_RANGE);
    }

    @Override
    protected void registerLight(FormRenderingContext context)
    {
        Matrix4f matrix = new Matrix4f();
        Vector3d p = IRLightPositionResolver.resolve(context, matrix);

        Vector4f forward = new Vector4f(0F, 0F, 1F, 0F);
        matrix.transform(forward);
        LightMath.normalizeDir(forward.x, forward.y, forward.z, 0F, 0F, 1F, forward);
        float dx = forward.x, dy = forward.y, dz = forward.z;

        LightMath.Cone cone = LightMath.cone(this.form.radius.get(), this.form.innerRadius.get());
        float cosOuter = cone.cosOuter();
        float cosInner = cone.cosInner();

        int cookieLayer = CookieArray.resolve(this.form.cookie.get());
        float cookieRot = (float) Math.toRadians(this.form.cookieRotation.get());
        float cookieFlags = this.form.cookieInvert.get() ? 1F : 0F;

        Color c = this.form.color.get();
        LightRegistry.registerSpot(
            p.x, p.y, p.z,
            dx, dy, dz,
            c.r, c.g, c.b,
            this.form.intensity.get(), this.form.range.get(),
            cosOuter, cosInner,
            this.form.entitiesOnly.get(), this.form.blocksOnly.get(),
            this.form.anisotropy.get(), this.form.vlDensity.get(), this.form.beamStrength.get(),
            this.form.bulbSize.get(), this.form.shadows.get(),
            (float) cookieLayer, cookieRot, this.form.cookieScale.get(), cookieFlags,
            System.identityHashCode(this.form)
        );
        LightEffectsRegistration.apply(this.form);
    }
}
