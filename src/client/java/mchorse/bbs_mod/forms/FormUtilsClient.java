package mchorse.bbs_mod.forms;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import mchorse.bbs_mod.forms.forms.AnchorForm;
import mchorse.bbs_mod.forms.forms.PortalForm;
import mchorse.bbs_mod.forms.forms.BillboardForm;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.DecalForm;
import mchorse.bbs_mod.forms.forms.HeightFogForm;
import mchorse.bbs_mod.forms.forms.ExtrudedForm;
import mchorse.bbs_mod.cubic.IBoneHierarchy;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.FramebufferForm;
import mchorse.bbs_mod.forms.forms.ItemForm;
import mchorse.bbs_mod.forms.forms.LabelForm;
import mchorse.bbs_mod.forms.forms.AnchorForm;
import mchorse.bbs_mod.forms.forms.AudioForm;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.ParticleForm;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.forms.forms.TrailForm;
import mchorse.bbs_mod.forms.forms.VanillaParticleForm;
import mchorse.bbs_mod.forms.forms.VideoForm;
import mchorse.bbs_mod.forms.renderers.AnchorFormRenderer;
import mchorse.bbs_mod.forms.renderers.AudioFormRenderer;
import mchorse.bbs_mod.forms.renderers.PortalFormRenderer;
import mchorse.bbs_mod.forms.renderers.BillboardFormRenderer;
import mchorse.bbs_mod.forms.renderers.BlockFormRenderer;
import mchorse.bbs_mod.forms.renderers.DecalFormRenderer;
import mchorse.bbs_mod.forms.renderers.HeightFogFormRenderer;
import mchorse.bbs_mod.forms.renderers.ExtrudedFormRenderer;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.utils.profiler.BBSProfiler;
import mchorse.bbs_mod.api.client.events.FormRenderEvents;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.forms.renderers.FramebufferFormRenderer;
import mchorse.bbs_mod.forms.renderers.ItemFormRenderer;
import mchorse.bbs_mod.forms.renderers.LabelFormRenderer;
import mchorse.bbs_mod.forms.renderers.MobFormRenderer;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.renderers.ParticleFormRenderer;
import mchorse.bbs_mod.forms.renderers.StructureFormRenderer;
import mchorse.bbs_mod.forms.renderers.TrailFormRenderer;
import mchorse.bbs_mod.forms.renderers.VanillaParticleFormRenderer;
import mchorse.bbs_mod.forms.renderers.VideoFormRenderer;
import mchorse.bbs_mod.forms.structure.BakedStructure;
import mchorse.bbs_mod.ui.framework.UIContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.TexturedRenderLayers;
//? if >=1.21 {
import net.minecraft.client.render.chunk.BlockBufferAllocatorStorage;
import net.minecraft.client.util.BufferAllocator;
//?} else {
/*import net.minecraft.client.render.chunk.BlockBufferBuilderStorage;
*///?}
import net.minecraft.client.render.model.ModelLoader;
import net.minecraft.util.Util;
import org.slf4j.Logger;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.Stack;

public class FormUtilsClient
{
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final Set<String> reportedRenderFailures = new HashSet<>();

    private static Map<Class, IFormRendererFactory> map = new HashMap<>();
    private static CustomVertexConsumerProvider customVertexConsumerProvider;
    private static Stack<Form> currentForm = new Stack<>();

    private static CustomVertexConsumerProvider createProvider()
    {
        //? if >=1.21 {
        BlockBufferAllocatorStorage storage = new BlockBufferAllocatorStorage();
        //?} else {
        /*BlockBufferBuilderStorage storage = new BlockBufferBuilderStorage();
        *///?}
        SortedMap sortedMap = Util.make(new Object2ObjectLinkedOpenHashMap(), map -> {
            map.put(TexturedRenderLayers.getEntitySolid(), storage.get(RenderLayer.getSolid()));
            map.put(TexturedRenderLayers.getEntityCutout(), storage.get(RenderLayer.getCutout()));
            map.put(TexturedRenderLayers.getBannerPatterns(), storage.get(RenderLayer.getCutoutMipped()));
            assignBufferBuilder(map, RenderLayer.getSolid());
            assignBufferBuilder(map, RenderLayer.getCutout());
            assignBufferBuilder(map, RenderLayer.getCutoutMipped());
            map.put(TexturedRenderLayers.getEntityTranslucentCull(), storage.get(RenderLayer.getTranslucent()));
            assignBufferBuilder(map, BlockFormRenderer.OVERLAY_TRANSLUCENT_LAYER);
            assignBufferBuilder(map, TexturedRenderLayers.getShieldPatterns());
            assignBufferBuilder(map, TexturedRenderLayers.getBeds());
            assignBufferBuilder(map, TexturedRenderLayers.getShulkerBoxes());
            assignBufferBuilder(map, TexturedRenderLayers.getSign());
            assignBufferBuilder(map, TexturedRenderLayers.getHangingSign());
            //? if >=1.21 {
            map.put(TexturedRenderLayers.getChest(), new BufferAllocator(786432));
            //?} else {
            /*map.put(TexturedRenderLayers.getChest(), new BufferBuilder(786432));
            *///?}
            //? if <1.21
            /*assignBufferBuilder(map, RenderLayer.getArmorGlint());*/
            assignBufferBuilder(map, RenderLayer.getArmorEntityGlint());
            assignBufferBuilder(map, RenderLayer.getGlint());
            //? if <1.21
            /*assignBufferBuilder(map, RenderLayer.getDirectGlint());*/
            assignBufferBuilder(map, RenderLayer.getGlintTranslucent());
            assignBufferBuilder(map, RenderLayer.getEntityGlint());
            assignBufferBuilder(map, RenderLayer.getDirectEntityGlint());
            assignBufferBuilder(map, RenderLayer.getWaterMask());
            ModelLoader.BLOCK_DESTRUCTION_RENDER_LAYERS.forEach(renderLayer -> assignBufferBuilder(map, renderLayer));
            assignBufferBuilder(map, BakedStructure.OVERLAY_LAYER);
        });

        //? if >=1.21 {
        return new CustomVertexConsumerProvider(new BufferAllocator(1536), sortedMap);
        //?} else {
        /*return new CustomVertexConsumerProvider(new BufferBuilder(1536), sortedMap);
        *///?}
    }

    public static void setup()
    {
        register(BillboardForm.class, BillboardFormRenderer::new);
        register(VideoForm.class, VideoFormRenderer::new);
        register(ExtrudedForm.class, ExtrudedFormRenderer::new);
        register(LabelForm.class, LabelFormRenderer::new);
        register(ModelForm.class, ModelFormRenderer::new);
        register(ParticleForm.class, ParticleFormRenderer::new);
        register(BlockForm.class, BlockFormRenderer::new);
        register(ItemForm.class, ItemFormRenderer::new);
        register(AnchorForm.class, AnchorFormRenderer::new);
        register(PortalForm.class, PortalFormRenderer::new);
        register(MobForm.class, MobFormRenderer::new);
        register(VanillaParticleForm.class, VanillaParticleFormRenderer::new);
        register(TrailForm.class, TrailFormRenderer::new);
        register(FramebufferForm.class, FramebufferFormRenderer::new);
        register(StructureForm.class, StructureFormRenderer::new);
        register(AudioForm.class, AudioFormRenderer::new);
        register(qualet.irlite.forms.PointLightForm.class, qualet.irlite.client.forms.PointLightFormRenderer::new);
        register(qualet.irlite.forms.SpotlightForm.class, qualet.irlite.client.forms.SpotlightFormRenderer::new);
        register(DecalForm.class, DecalFormRenderer::new);
        register(mchorse.bbs_mod.forms.forms.DecayForm.class, mchorse.bbs_mod.forms.renderers.DecayFormRenderer::new);
        register(HeightFogForm.class, HeightFogFormRenderer::new);
        register(mchorse.bbs_mod.forms.forms.PostProcessForm.class, mchorse.bbs_mod.forms.renderers.PostProcessFormRenderer::new);
        register(mchorse.bbs_mod.forms.forms.PhysicsFieldForm.class, mchorse.bbs_mod.forms.renderers.PhysicsFieldFormRenderer::new);
        register(mchorse.bbs_mod.forms.forms.FakeSpaceForm.class, mchorse.bbs_mod.forms.renderers.FakeSpaceFormRenderer::new);
        register(mchorse.bbs_mod.forms.forms.NavigationVolumeForm.class, mchorse.bbs_mod.forms.renderers.NavigationVolumeFormRenderer::new);

        HeightFogForm.displayNameSupplier = () -> mchorse.bbs_mod.l10n.L10n.lang("bbs.ui.forms.height_fog", "Volumetric Fog").get();
        mchorse.bbs_mod.forms.forms.PostProcessForm.displayNameSupplier = () -> mchorse.bbs_mod.l10n.L10n.lang("bbs.ui.forms.post_process_volume", "Post-Process Volume").get();
        mchorse.bbs_mod.forms.forms.PhysicsFieldForm.displayNameSupplier = () -> mchorse.bbs_mod.l10n.L10n.lang("bbs.ui.forms.physics_field", "Physics Field").get();
        mchorse.bbs_mod.forms.forms.FakeSpaceForm.displayNameSupplier = () -> mchorse.bbs_mod.l10n.L10n.lang("bbs.ui.forms.fake_space", "Artificial Space Scene").get();
        mchorse.bbs_mod.forms.forms.NavigationVolumeForm.displayNameSupplier = () -> mchorse.bbs_mod.l10n.L10n.lang("bbs.ui.forms.navigation_volume", "Navigation Volume").get();
        mchorse.bbs_mod.forms.forms.DecayForm.displayNameSupplier = () -> mchorse.bbs_mod.l10n.L10n.lang("bbs.ui.forms.decay", "Decay").get();

        mchorse.bbs_mod.forms.forms.PostProcessForm.trackNameSupplier = (id, param) ->
        {
            mchorse.bbs_mod.camera.clips.fx.PostEffect effect = mchorse.bbs_mod.camera.clips.fx.PostEffect.get(id);

            if (effect == null)
            {
                return id.equals(mchorse.bbs_mod.camera.clips.fx.PostEffectStack.GRAPH)
                    ? mchorse.bbs_mod.forms.forms.PostProcessForm.graphTrackNameSupplier.apply(mchorse.bbs_mod.ui.UIKeys.POST_FX_INTENSITY.get())
                    : id;
            }

            String name = mchorse.bbs_mod.ui.film.clips.UIPostEffectPicker.effectName(effect).get();
            String value = param < 0 || param >= effect.params.length
                ? mchorse.bbs_mod.ui.UIKeys.POST_FX_INTENSITY.get()
                : mchorse.bbs_mod.ui.film.clips.UIPostEffectPicker.paramName(effect.params[param].name()).get();

            return name + " - " + value;
        };
        mchorse.bbs_mod.forms.forms.PostProcessForm.graphTrackNameSupplier = (name) -> mchorse.bbs_mod.ui.UIKeys.FORMS_POST_VOLUME_GRAPH.get() + " - " + name;
    }

    //? if >=1.21 {
    private static void assignBufferBuilder(Object2ObjectLinkedOpenHashMap<RenderLayer, BufferAllocator> builderStorage, RenderLayer layer)
    {
        builderStorage.put(layer, new BufferAllocator(layer.getExpectedBufferSize()));
    }
    //?} else {
    /*private static void assignBufferBuilder(Object2ObjectLinkedOpenHashMap<RenderLayer, BufferBuilder> builderStorage, RenderLayer layer)
    {
        builderStorage.put(layer, new BufferBuilder(layer.getExpectedBufferSize()));
    }
    *///?}

    public static CustomVertexConsumerProvider getProvider()
    {
        if (customVertexConsumerProvider == null)
        {
            customVertexConsumerProvider = createProvider();
        }

        return customVertexConsumerProvider;
    }

    public static <T extends Form> void register(Class<T> clazz, IFormRendererFactory<T> function)
    {
        map.put(clazz, function);
    }

    private static IFormRendererFactory findFactory(Class clazz)
    {
        while (clazz != null && clazz != Object.class)
        {
            IFormRendererFactory factory = map.get(clazz);

            if (factory != null)
            {
                return factory;
            }

            clazz = clazz.getSuperclass();
        }

        return null;
    }

    public static Form getCurrentForm()
    {
        return currentForm.isEmpty() ? null : currentForm.peek();
    }

    public static FormRenderer getRenderer(Form form)
    {
        if (form == null)
        {
            return null;
        }

        if (form.getRenderer() instanceof FormRenderer renderer)
        {
            return renderer;
        }

        IFormRendererFactory factory = findFactory(form.getClass());

        if (factory != null)
        {
            FormRenderer formRenderer = factory.create(form);

            form.setRenderer(formRenderer);

            return formRenderer;
        }

        return null;
    }

    public static void renderUI(Form form, UIContext context, int x1, int y1, int x2, int y2)
    {
        BBSProfiler.count(BBSProfiler.Section.UI_PREVIEW_RENDERS);
        BBSProfiler.begin(BBSProfiler.Timer.UI_PREVIEWS);

        FormRenderer renderer = getRenderer(form);

        if (renderer != null)
        {
            renderer.renderUI(context, x1, y1, x2, y2);
        }

        BBSProfiler.end(BBSProfiler.Timer.UI_PREVIEWS);
    }

    public static void renderPreview(Form form, UIContext context, int x1, int y1, int x2, int y2)
    {
        BBSProfiler.count(BBSProfiler.Section.UI_PREVIEW_RENDERS);
        BBSProfiler.begin(BBSProfiler.Timer.UI_PREVIEWS);

        FormRenderer renderer = getRenderer(form);

        if (renderer != null)
        {
            renderer.renderPreview(context, x1, y1, x2, y2);
        }

        BBSProfiler.end(BBSProfiler.Timer.UI_PREVIEWS);
    }

    public static void render(Form form, FormRenderingContext context)
    {
        if (FormRenderLast.postpone(form, context))
        {
            return;
        }

        FormRenderer renderer = getRenderer(form);

        if (renderer != null)
        {
            currentForm.push(form);

            FormRenderEvents.BEFORE.invoker().onFormRender(form, context);

            net.minecraft.client.util.math.MatrixStack stack = context.stack;
            net.minecraft.client.util.math.MatrixStack.Entry top = stack == null ? null : stack.peek();

            try
            {
                qualet.irlite.client.light.ReplayOutlineContext.render(renderer, context);
            }
            catch (Exception e)
            {
                reportRenderFailure(form, e);

                net.minecraft.client.gl.VertexBuffer.unbind();

                if (top != null)
                {
                    while (stack.peek() != top && !stack.isEmpty())
                    {
                        stack.pop();
                    }
                }
            }

            FormRenderEvents.AFTER.invoker().onFormRender(form, context);

            currentForm.pop();
        }
    }

    private static void reportRenderFailure(Form form, Exception e)
    {
        StackTraceElement[] trace = e.getStackTrace();
        String key = form.getClass().getName() + "|" + e.getClass().getName() + "|" + (trace.length == 0 ? "" : trace[0].toString());

        if (reportedRenderFailures.add(key))
        {
            LOGGER.error("[BBS form] {} failed to render - further repeats of this failure are silenced.", form.getClass().getSimpleName(), e);
        }
    }

    public static IBoneHierarchy getBoneHierarchy(Form form)
    {
        FormRenderer renderer = getRenderer(form);

        return renderer == null ? null : renderer.getBoneHierarchy();
    }

    public static List<String> getBones(Form form)
    {
        FormRenderer renderer = getRenderer(form);

        if (renderer != null)
        {
            return renderer.getBones();
        }

        return Collections.emptyList();
    }

    public static interface IFormRendererFactory <T extends Form>
    {
        public FormRenderer<T> create(T form);
    }
}
