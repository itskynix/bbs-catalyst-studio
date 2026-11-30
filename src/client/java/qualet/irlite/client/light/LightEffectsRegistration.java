package qualet.irlite.client.light;

import org.qualet.irl.light.LightProfile;
import org.qualet.irl.light.LightRegistry;
import qualet.irlite.IrliteConfig;
import qualet.irlite.forms.LightEffects;
import qualet.irlite.forms.LightForm;
import qualet.irlite.forms.ValueReplaySelection;

import java.util.Objects;

public final class LightEffectsRegistration
{
    private LightEffectsRegistration()
    {}

    private static final class Cache
    {
        final LightProfile profile = new LightProfile();
        final Targets outline = new Targets();
        final Targets light = new Targets();
    }

    private static final class Targets
    {
        private String value;
        private String original;
        private boolean automatic;
        private String film = "";
        private String[] replays = new String[0];
        private int[] resolved = new int[0];

        void read(ValueReplaySelection property)
        {
            String now = property.get();
            String base = property.getOriginalValue();

            if (!Objects.equals(now, this.value) || !Objects.equals(base, this.original))
            {
                ReplaySelection.Selection selection = ReplaySelection.decode(now);

                if (selection.mode() == ReplaySelection.Mode.INHERIT)
                {
                    selection = ReplaySelection.decode(base);
                }

                this.value = now;
                this.original = base;
                this.automatic = selection.mode() == ReplaySelection.Mode.SELECTED;
                this.film = selection.film();
                this.replays = selection.replays().toArray(new String[0]);
                this.resolved = new int[this.replays.length];
            }
        }

        int[] resolve()
        {
            for (int i = 0; i < this.replays.length; i++)
            {
                this.resolved[i] = ReplayOutlineContext.resolve(this.film, this.replays[i]);
            }

            return this.resolved;
        }
    }

    public static void apply(LightForm form)
    {
        LightEffects e = form.effects;
        long id = System.identityHashCode(form);

        boolean animatedNoise = e.vlNoiseAmount.getRuntimeValue() != null
            || e.vlNoiseScale.getRuntimeValue() != null
            || e.vlNoiseSpeed.getRuntimeValue() != null
            || e.vlNoiseMorph.getRuntimeValue() != null;
        boolean animatedVl = animatedNoise || e.vlIntensity.getRuntimeValue() != null
            || e.vlMaxDist.getRuntimeValue() != null
            || e.vlTipBoost.getRuntimeValue() != null
            || e.vlTipRadius.getRuntimeValue() != null;
        boolean animatedFront = e.outlineFrontStrength.getRuntimeValue() != null;
        boolean animatedGlow = e.outlineGlowStrength.getRuntimeValue() != null;
        boolean animatedOutline = animatedFront || animatedGlow
            || e.outlineStrength.getRuntimeValue() != null
            || e.outlinePixelSize.getRuntimeValue() != null
            || e.outlineFresnel.getRuntimeValue() != null
            || e.outlineBack.getRuntimeValue() != null;
        boolean inherit = e.isDefault() && !animatedVl && !animatedOutline;

        if (inherit && e.outlineReplays.get().isEmpty() && e.lightReplays.get().isEmpty())
        {
            LightRegistry.setProfile(id, null);

            return;
        }

        Cache cache = form.renderCache() instanceof Cache c ? c : new Cache();

        form.setRenderCache(cache);
        cache.outline.read(e.outlineReplays);
        cache.light.read(e.lightReplays);

        if (inherit && !cache.outline.automatic && !cache.light.automatic)
        {
            LightRegistry.setProfile(id, null);

            return;
        }

        LightProfile p = cache.profile;

        p.customVl = animatedVl || e.customVl.get();
        p.customOutline = animatedOutline || cache.outline.automatic || e.customOutline.get();
        p.selectedReplays = cache.outline.automatic || e.selectedReplays.get();
        p.selectedLightReplays = cache.light.automatic || e.selectedLightReplays.get();

        p.intensity = animatedVl || e.vlEnabled.get() ? e.vlIntensity.get() : 0F;
        p.maxDist = e.vlMaxDist.get();
        p.tipBoost = e.vlTipBoost.get();
        p.tipRadius = e.vlTipRadius.get();
        p.noiseAmount = e.vlNoiseAmount.get();
        p.noiseScale = e.vlNoiseScale.get();
        p.noiseSpeed = e.vlNoiseSpeed.get();
        p.noiseMorph = e.vlNoiseMorph.get();
        p.steps = IrliteConfig.vlSteps();
        p.shadowStride = IrliteConfig.vlShadowStride();
        p.noiseStride = IrliteConfig.vlNoiseStride();

        p.flags = (e.vlShadows.get() ? 1 : 0)
            | (animatedNoise || e.vlNoise.get() ? 2 : 0)
            | (animatedOutline || cache.outline.automatic || e.outline.get() ? 256 : 0)
            | (animatedFront || e.outlineFront.get() ? 512 : 0)
            | (animatedGlow || e.outlineGlow.get() ? 1024 : 0)
            | ((cache.outline.automatic ? 0 : e.outlineTarget.get()) << 11);

        p.strength = e.outlineStrength.get();
        p.fresnel = e.outlineFresnel.get();
        p.back = e.outlineBack.get();
        p.front = e.outlineFrontStrength.get();
        p.glow = e.outlineGlowStrength.get();
        float thickness = e.outlinePixelSize.get();
        p.pixelSize = thickness == 0F ? IrliteConfig.outlinePixelSize() : Math.max(1, Math.round(thickness));

        p.replayIds = cache.outline.resolve();
        p.lightReplayIds = cache.light.resolve();

        LightRegistry.setProfile(id, p);
    }

    public static void copyGlobals(LightEffects e, boolean vl)
    {
        if (vl)
        {
            e.vlIntensity.set(IrliteConfig.vlIntensity());
            e.vlMaxDist.set(IrliteConfig.vlMaxDist());
            e.vlShadows.set(IrliteConfig.vlShadowsLive());
            e.vlTipBoost.set(IrliteConfig.vlTipBoost());
            e.vlTipRadius.set(IrliteConfig.vlTipRadius());
            e.vlNoise.set(IrliteConfig.vlNoiseLive());
            e.vlNoiseAmount.set(IrliteConfig.vlNoiseAmount());
            e.vlNoiseScale.set(IrliteConfig.vlNoiseScale());
            e.vlNoiseSpeed.set(IrliteConfig.vlNoiseSpeed());
            e.vlNoiseMorph.set(IrliteConfig.vlNoiseMorph());
            e.vlEnabled.set(true);
            e.customVl.set(true);
        }
        else
        {
            e.outline.set(IrliteConfig.outline());
            e.outlineTarget.set(IrliteConfig.outlineTarget());
            e.outlineStrength.set(IrliteConfig.outlineStrength());
            e.outlinePixelSize.set((float) IrliteConfig.outlinePixelSize());
            e.outlineFresnel.set(IrliteConfig.outlineFresnelPower());
            e.outlineBack.set(IrliteConfig.outlineBack());
            e.outlineFront.set(IrliteConfig.outlineFront());
            e.outlineFrontStrength.set(IrliteConfig.outlineFrontStrength());
            e.outlineGlow.set(IrliteConfig.outlineGlow());
            e.outlineGlowStrength.set(IrliteConfig.outlineGlowStrength());
            e.customOutline.set(true);
        }
    }
}
