package qualet.irlite;

import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

public final class IrliteConfig
{
    public static ValueBoolean showGuides;
    public static ValueInt shadowQuality;
    public static ValueBoolean shadowBlocks;
    public static ValueInt maxShaderLights;
    public static ValueFloat vlIntensity;
    public static ValueInt vlSteps;
    public static ValueFloat vlMaxDist;
    public static ValueBoolean vlShadowsLive;
    public static ValueInt vlShadowStride;
    public static ValueFloat vlTipBoost;
    public static ValueFloat vlTipRadius;
    public static ValueBoolean vlNoiseLive;
    public static ValueFloat vlNoiseAmount;
    public static ValueFloat vlNoiseScale;
    public static ValueFloat vlNoiseSpeed;
    public static ValueFloat vlNoiseMorph;
    public static ValueInt vlNoiseStride;
    public static ValueBoolean vlBlueNoise;
    public static ValueBoolean vlDitherTemporal;
    public static ValueBoolean vlClusterCull;
    public static ValueBoolean vlShadowHiz;
    public static ValueBoolean outline;
    public static ValueInt outlineTarget;
    public static ValueFloat outlineStrength;
    public static ValueInt outlinePixelSize;
    public static ValueFloat outlineFresnelPower;
    public static ValueFloat outlineBack;
    public static ValueBoolean outlineFront;
    public static ValueFloat outlineFrontStrength;
    public static ValueBoolean outlineGlow;
    public static ValueFloat outlineGlowStrength;
    public static ValueBoolean shadowsLive;
    public static ValueFloat shadowSoftness;
    public static ValueBoolean shadowPartialTile;
    public static ValueBoolean diffuse;
    public static ValueFloat intensity;
    public static ValueBoolean specular;
    public static ValueFloat specularIntensity;
    public static ValueBoolean toon;
    public static ValueInt toonBands;
    public static ValueFloat toonSmooth;

    private IrliteConfig()
    {}

    public static boolean showGuides()
    {
        return showGuides != null && showGuides.get();
    }

    public static boolean shadowCache()
    {
        return true;
    }

    public static boolean shadowBlocks()
    {
        return shadowBlocks == null || shadowBlocks.get();
    }

    public static int shadowQuality()
    {
        return shadowQuality != null ? shadowQuality.get() : 1;
    }

    public static int shadowBlockRadius()
    {
        return 24;
    }

    public static int shadowBakeBudget()
    {
        return 4;
    }

    public static float shadowPoseReach()
    {
        return 1.0F;
    }

    public static boolean shadowPartialTile()
    {
        return shadowPartialTile == null || shadowPartialTile.get();
    }

    public static int maxShaderLights()
    {
        return maxShaderLights != null ? maxShaderLights.get() : 0;
    }

    public static float vlIntensity()
    {
        return vlIntensity != null ? vlIntensity.get() : 1F;
    }

    public static boolean vlShadowsLive()
    {
        return vlShadowsLive == null || vlShadowsLive.get();
    }

    public static boolean vlNoiseLive()
    {
        return vlNoiseLive == null || vlNoiseLive.get();
    }

    public static int vlSteps()
    {
        return vlSteps != null ? vlSteps.get() : 48;
    }

    public static float vlMaxDist()
    {
        return vlMaxDist != null ? vlMaxDist.get() : 96F;
    }

    public static int vlShadowStride()
    {
        return vlShadowStride != null ? vlShadowStride.get() : 2;
    }

    public static float vlTipBoost()
    {
        return vlTipBoost != null ? vlTipBoost.get() : 1.5F;
    }

    public static float vlTipRadius()
    {
        return vlTipRadius != null ? vlTipRadius.get() : 1.5F;
    }

    public static float vlNoiseAmount()
    {
        return vlNoiseAmount != null ? vlNoiseAmount.get() : 0.6F;
    }

    public static float vlNoiseScale()
    {
        return vlNoiseScale != null ? vlNoiseScale.get() : 2F;
    }

    public static float vlNoiseSpeed()
    {
        return vlNoiseSpeed != null ? vlNoiseSpeed.get() : 0.25F;
    }

    public static float vlNoiseMorph()
    {
        return vlNoiseMorph != null ? vlNoiseMorph.get() : 0F;
    }

    public static int vlNoiseStride()
    {
        return vlNoiseStride != null ? vlNoiseStride.get() : 2;
    }

    public static boolean vlBlueNoise()
    {
        return vlBlueNoise == null || vlBlueNoise.get();
    }

    public static boolean vlDitherTemporal()
    {
        return vlDitherTemporal == null || vlDitherTemporal.get();
    }

    public static boolean vlClusterCull()
    {
        return vlClusterCull == null || vlClusterCull.get();
    }

    public static boolean vlShadowHiz()
    {
        return vlShadowHiz == null || vlShadowHiz.get();
    }

    public static boolean outline()
    {
        return outline == null || outline.get();
    }

    public static int outlineTarget()
    {
        return outlineTarget != null ? outlineTarget.get() : 1;
    }

    public static float outlineStrength()
    {
        return outlineStrength != null ? outlineStrength.get() : 0.65F;
    }

    public static int outlinePixelSize()
    {
        return outlinePixelSize != null ? outlinePixelSize.get() : 6;
    }

    public static float outlineFresnelPower()
    {
        return outlineFresnelPower != null ? outlineFresnelPower.get() : 2.2F;
    }

    public static float outlineBack()
    {
        return outlineBack != null ? outlineBack.get() : 1F;
    }

    public static boolean outlineFront()
    {
        return outlineFront != null && outlineFront.get();
    }

    public static float outlineFrontStrength()
    {
        return outlineFrontStrength != null ? outlineFrontStrength.get() : 0.3F;
    }

    public static boolean outlineGlow()
    {
        return outlineGlow != null && outlineGlow.get();
    }

    public static float outlineGlowStrength()
    {
        return outlineGlowStrength != null ? outlineGlowStrength.get() : 0.12F;
    }

    public static boolean shadowsLive()
    {
        return shadowsLive == null || shadowsLive.get();
    }

    public static float shadowSoftness()
    {
        return shadowSoftness != null ? shadowSoftness.get() : 0.10F;
    }

    public static boolean diffuse()
    {
        return diffuse == null || diffuse.get();
    }

    public static float intensity()
    {
        return intensity != null ? intensity.get() : 1F;
    }

    public static boolean specular()
    {
        return specular == null || specular.get();
    }

    public static float specularIntensity()
    {
        return specularIntensity != null ? specularIntensity.get() : 1F;
    }

    public static boolean toon()
    {
        return toon != null && toon.get();
    }

    public static int toonBands()
    {
        return toonBands != null ? toonBands.get() : 3;
    }

    public static float toonSmooth()
    {
        return toonSmooth != null ? toonSmooth.get() : 0.10F;
    }
}
