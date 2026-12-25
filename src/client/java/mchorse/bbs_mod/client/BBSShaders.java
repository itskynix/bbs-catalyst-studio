package mchorse.bbs_mod.client;

import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.BBSMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceFactory;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.util.Optional;

public class BBSShaders
{
    private static ShaderProgram model;
    private static ShaderProgram multiLink;
    private static ShaderProgram subtitles;
    private static ShaderProgram selection;
    private static ShaderProgram billboardFlat;
    private static ShaderProgram pixelArt;
    private static ShaderProgram pixelArtText;
    private static ShaderProgram pixelArtTextIntensity;
    private static ShaderProgram postFx;
    private static ShaderProgram postFxLibrary;
    private static ShaderProgram postFxVolume;
    private static ShaderProgram decay;
    private static ShaderProgram rain;
    private static ShaderProgram wetGround;
    private static ShaderProgram wetForm;
    private static ShaderProgram recapOutline;
    private static ShaderProgram formGlow;
    private static ShaderProgram formGlowAdd;

    private static ShaderProgram pickerPreview;
    private static ShaderProgram pickerOutline;
    private static ShaderProgram pickerBillboard;
    private static ShaderProgram pickerBillboardNoShading;
    private static ShaderProgram pickerParticles;
    private static ShaderProgram pickerModels;

    static
    {
        setup();
    }

    public static void setup()
    {
        if (model != null) model.close();
        if (subtitles != null) subtitles.close();
        if (selection != null) selection.close();
        if (billboardFlat != null) billboardFlat.close();
        if (pixelArt != null) pixelArt.close();
        if (pixelArtText != null) pixelArtText.close();
        if (pixelArtTextIntensity != null) pixelArtTextIntensity.close();
        if (postFx != null) postFx.close();
        if (postFxLibrary != null) postFxLibrary.close();
        if (postFxVolume != null) postFxVolume.close();
        if (rain != null) rain.close();
        if (wetGround != null) wetGround.close();
        if (wetForm != null) wetForm.close();

        postFx = null;
        postFxLibrary = null;
        postFxVolume = null;
        rain = null;
        wetGround = null;
        wetForm = null;

        if (pickerPreview != null) pickerPreview.close();
        if (pickerOutline != null) pickerOutline.close();
        if (pickerBillboard != null) pickerBillboard.close();
        if (pickerBillboardNoShading != null) pickerBillboardNoShading.close();
        if (pickerParticles != null) pickerParticles.close();
        if (pickerModels != null) pickerModels.close();

        try
        {
            ResourceFactory factory = new ProxyResourceFactory(MinecraftClient.getInstance().getResourceManager());

            model = new ShaderProgram(factory, "model", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
            multiLink = new ShaderProgram(factory, "multilink", VertexFormats.POSITION_TEXTURE_COLOR);
            billboardFlat = new ShaderProgram(factory, "billboard_flat", VertexFormats.POSITION_TEXTURE_LIGHT_COLOR);
            subtitles = new ShaderProgram(factory, "subtitles", VertexFormats.POSITION_TEXTURE_COLOR);
            selection = new ShaderProgram(factory, "selection", VertexFormats.POSITION_TEXTURE_COLOR);

            pickerPreview = new ShaderProgram(factory, "picker_preview", VertexFormats.POSITION_TEXTURE_COLOR);
            pickerOutline = new ShaderProgram(factory, "picker_outline", VertexFormats.POSITION_TEXTURE_COLOR);
            pickerBillboard = new ShaderProgram(factory, "picker_billboard", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
            pickerBillboardNoShading = new ShaderProgram(factory, "picker_billboard_no_shading", VertexFormats.POSITION_TEXTURE_LIGHT_COLOR);
            pickerParticles = new ShaderProgram(factory, "picker_particles", VertexFormats.POSITION_COLOR_TEXTURE_LIGHT);
            pickerModels = new ShaderProgram(factory, "picker_models", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
        }
        catch (IOException e)
        {
            e.printStackTrace();
        }

        try
        {
            ResourceFactory factory = new ProxyResourceFactory(MinecraftClient.getInstance().getResourceManager());

            pixelArt = new ShaderProgram(factory, "pixelart", VertexFormats.POSITION_TEXTURE_COLOR);
            pixelArtText = new ShaderProgram(factory, "pixelart_text", VertexFormats.POSITION_COLOR_TEXTURE_LIGHT);
            pixelArtTextIntensity = new ShaderProgram(factory, "pixelart_text_intensity", VertexFormats.POSITION_COLOR_TEXTURE_LIGHT);
        }
        catch (IOException e)
        {
            if (pixelArt != null) pixelArt.close();
            if (pixelArtText != null) pixelArtText.close();
            if (pixelArtTextIntensity != null) pixelArtTextIntensity.close();

            pixelArt = pixelArtText = pixelArtTextIntensity = null;

            e.printStackTrace();
        }

        try
        {
            postFx = new ShaderProgram(new ProxyResourceFactory(MinecraftClient.getInstance().getResourceManager()), "postfx", VertexFormats.POSITION_TEXTURE_COLOR);
        }
        catch (Throwable e)
        {
            if (postFx != null) postFx.close();

            postFx = null;

            e.printStackTrace();
        }

        try
        {
            postFxLibrary = new ShaderProgram(new ProxyResourceFactory(MinecraftClient.getInstance().getResourceManager()), "postfx_lib", VertexFormats.POSITION_TEXTURE_COLOR);

            for (String uniform : new String[] {"Mode", "Size", "Time", "Intensity", "P", "Tint", "DepthInfo"})
            {
                if (postFxLibrary.getUniform(uniform) == null)
                {
                    System.err.println("[BBS] Shader 'postfx_lib' has no uniform '" + uniform + "': postfx_lib.json and postfx_lib.fsh disagree.");
                }
            }
        }
        catch (Throwable e)
        {
            if (postFxLibrary != null) postFxLibrary.close();

            postFxLibrary = null;

            System.err.println("[BBS] Shader 'postfx_lib' (assets/bbs/shaders/core/postfx_lib.fsh) failed to compile or link; the post-process effect library draws nothing until it is fixed. Reason: " + e.getMessage());
            e.printStackTrace();
        }

        try
        {
            postFxVolume = new ShaderProgram(new ProxyResourceFactory(MinecraftClient.getInstance().getResourceManager()), "postfx_volume", VertexFormats.POSITION_TEXTURE_COLOR);
        }
        catch (Throwable e)
        {
            System.err.println("[BBS] Shader 'postfx_volume' failed to compile or link; post-process volumes that change only their inside draw nothing. Reason: " + e.getMessage());
            e.printStackTrace();
        }

        try
        {
            rain = new ShaderProgram(new ProxyResourceFactory(MinecraftClient.getInstance().getResourceManager()), "rain", VertexFormats.POSITION_TEXTURE_COLOR);
        }
        catch (Throwable e)
        {
            System.err.println("[BBS] Shader 'rain' failed to compile or link; the rain clip draws nothing. Reason: " + e.getMessage());
            e.printStackTrace();
        }

        try
        {
            wetGround = new ShaderProgram(new ProxyResourceFactory(MinecraftClient.getInstance().getResourceManager()), "wet_ground", VertexFormats.POSITION_TEXTURE_COLOR);
            wetForm = new ShaderProgram(new ProxyResourceFactory(MinecraftClient.getInstance().getResourceManager()), "wet_form", VertexFormats.POSITION_TEXTURE_COLOR);
        }
        catch (Throwable e)
        {
            System.err.println("[BBS] Shader 'wet_ground' or 'wet_form' failed to compile or link; rain does not wet surfaces. Reason: " + e.getMessage());
            e.printStackTrace();
        }

        if (recapOutline != null) recapOutline.close();

        recapOutline = null;

        try
        {
            recapOutline = new ShaderProgram(new ProxyResourceFactory(MinecraftClient.getInstance().getResourceManager()), "recap_outline", VertexFormats.POSITION_TEXTURE_COLOR);
        }
        catch (Throwable e)
        {
            System.err.println("[BBS] Shader 'recap_outline' failed to compile or link; Recap Studio draws no outlines: " + e.getMessage());
        }

        if (formGlow != null) formGlow.close();
        if (formGlowAdd != null) formGlowAdd.close();

        formGlow = null;
        formGlowAdd = null;

        try
        {
            ResourceFactory glowFactory = new ProxyResourceFactory(MinecraftClient.getInstance().getResourceManager());

            formGlow = new ShaderProgram(glowFactory, "form_glow", VertexFormats.POSITION_TEXTURE_COLOR);
            formGlowAdd = new ShaderProgram(glowFactory, "form_glow_add", VertexFormats.POSITION_TEXTURE_COLOR);
        }
        catch (Throwable e)
        {
            if (formGlow != null) formGlow.close();
            if (formGlowAdd != null) formGlowAdd.close();

            formGlow = null;
            formGlowAdd = null;

            System.err.println("[BBS] Shader 'form_glow' failed to compile or link; glow effects fall back to layered shells. Reason: " + e.getMessage());
        }

        if (decay != null) decay.close();

        decay = null;

        try
        {
            decay = new ShaderProgram(new ProxyResourceFactory(MinecraftClient.getInstance().getResourceManager()), "decay", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
        }
        catch (Throwable e)
        {
            if (decay != null) decay.close();

            decay = null;

            System.err.println("[BBS] Shader 'decay' (assets/bbs/shaders/core/decay.fsh) failed to compile or link; decay forms fall back to their CPU atlas. Reason: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public static ShaderProgram getRecapOutlineProgram()
    {
        return recapOutline;
    }

    public static ShaderProgram getFormGlowProgram()
    {
        return formGlow;
    }

    public static ShaderProgram getFormGlowAddProgram()
    {
        return formGlowAdd;
    }

    public static ShaderProgram getDecayProgram()
    {
        return decay;
    }

    public static ShaderProgram getPostFxLibraryProgram()
    {
        return postFxLibrary;
    }

    public static ShaderProgram getWetGroundProgram()
    {
        return wetGround;
    }

    public static ShaderProgram getWetFormProgram()
    {
        return wetForm;
    }

    public static ShaderProgram getRainProgram()
    {
        return rain;
    }

    public static ShaderProgram getPostFxVolumeProgram()
    {
        return postFxVolume;
    }

    public static ShaderProgram getPostFxProgram()
    {
        return postFx;
    }

    public static ShaderProgram getModel()
    {
        return model;
    }

    public static ShaderProgram getMultilinkProgram()
    {
        return multiLink;
    }

    public static ShaderProgram getSubtitlesProgram()
    {
        return subtitles;
    }

    public static ShaderProgram getSelectionProgram()
    {
        return selection;
    }

    public static ShaderProgram getPixelArtProgram()
    {
        return pixelArt;
    }

    public static ShaderProgram getPixelArtTextProgram()
    {
        return pixelArtText;
    }

    public static ShaderProgram getPixelArtTextIntensityProgram()
    {
        return pixelArtTextIntensity;
    }

    public static ShaderProgram getPickerOutlineProgram()
    {
        return pickerOutline;
    }

    public static ShaderProgram getBillboardFlat()
    {
        return billboardFlat;
    }

    public static ShaderProgram getPickerPreviewProgram()
    {
        return pickerPreview;
    }

    public static ShaderProgram getPickerBillboardProgram()
    {
        return pickerBillboard;
    }

    public static ShaderProgram getPickerBillboardNoShadingProgram()
    {
        return pickerBillboardNoShading;
    }

    public static ShaderProgram getPickerParticlesProgram()
    {
        return pickerParticles;
    }

    public static ShaderProgram getPickerModelsProgram()
    {
        return pickerModels;
    }

    static class ProxyResourceFactory implements ResourceFactory
    {
        private ResourceManager manager;

        public ProxyResourceFactory(ResourceManager manager)
        {
            this.manager = manager;
        }

        @Override
        public Optional<Resource> getResource(Identifier id)
        {
            if (id.getPath().contains("/core/"))
            {
                return this.manager.getResource(Ids.of(BBSMod.MOD_ID, id.getPath()));
            }

            if (id.getPath().contains("/include/"))
            {
                Optional<Resource> resource = this.manager.getResource(Ids.of(BBSMod.MOD_ID, id.getPath()));

                if (resource.isPresent())
                {
                    return resource;
                }
            }

            return this.manager.getResource(id);
        }
    }
}
