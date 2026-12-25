package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.fx.DebrisClip;
import mchorse.bbs_mod.camera.clips.fx.ColorGradeClip;
import mchorse.bbs_mod.camera.clips.fx.EyeClip;
import mchorse.bbs_mod.camera.clips.fx.GrainClip;
import mchorse.bbs_mod.camera.clips.fx.LensDistortionClip;
import mchorse.bbs_mod.camera.clips.fx.LetterboxClip;
import mchorse.bbs_mod.camera.clips.fx.ScreenShakeClip;
import mchorse.bbs_mod.camera.clips.fx.WorldWobbleClip;
import mchorse.bbs_mod.camera.clips.fx.WorldBendClip;
import mchorse.bbs_mod.camera.clips.fx.RainClip;
import mchorse.bbs_mod.camera.clips.fx.MotionBlurClip;
import mchorse.bbs_mod.camera.clips.fx.TransformFxClip;
import mchorse.bbs_mod.camera.clips.fx.VignetteClip;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import org.joml.Vector3f;

public class UIFxClips
{
    private static IKey key(String name)
    {
        return L10n.lang("bbs.ui.camera.fx." + name);
    }

    public static class UIColorGradeClip extends UIFxClip<ColorGradeClip>
    {
        public UIColor overlayColor;

        public UIColorGradeClip(ColorGradeClip clip, IUIClipsDelegate editor)
        {
            super(clip, editor);
        }

        @Override
        protected void registerUI()
        {
            super.registerUI();

            this.overlayColor = this.color(this.clip.overlayColor);
        }

        @Override
        protected void addFxPanels()
        {
            this.panels.add(this.section(key("overlay_color"), this.overlayColor));
        }
    }

    public static class UIGrainClip extends UIFxClip<GrainClip>
    {
        public UIGrainClip(GrainClip clip, IUIClipsDelegate editor)
        {
            super(clip, editor);
        }
    }

    public static class UILensDistortionClip extends UIFxClip<LensDistortionClip>
    {
        public UILensDistortionClip(LensDistortionClip clip, IUIClipsDelegate editor)
        {
            super(clip, editor);
        }
    }

    public static class UIScreenShakeClip extends UIFxClip<ScreenShakeClip>
    {
        public UIScreenShakeClip(ScreenShakeClip clip, IUIClipsDelegate editor)
        {
            super(clip, editor);
        }
    }

    public static class UIWorldWobbleClip extends UIFxClip<WorldWobbleClip>
    {
        public UICirculate mode;
        public UITrackpad centerX;
        public UITrackpad centerY;

        public UIWorldWobbleClip(WorldWobbleClip clip, IUIClipsDelegate editor)
        {
            super(clip, editor);
        }

        @Override
        protected void registerUI()
        {
            super.registerUI();

            this.mode = new UICirculate((b) -> this.editor.editMultiple(this.clip.mode, (v) -> v.set(b.getValue())));
            this.mode.addLabel(key("wobble_wave"));
            this.mode.addLabel(key("wobble_twirl"));
            this.mode = this.bind(this.mode, () -> this.mode.setValue(this.clip.mode.get()));

            this.centerX = this.trackpad(this.clip.centerX);
            this.centerX.limit(0D, 1D);
            this.centerY = this.trackpad(this.clip.centerY);
            this.centerY.limit(0D, 1D);
        }

        @Override
        protected void addFxPanels()
        {
            this.panels.add(this.section(key("wobble_mode"), this.mode));
            this.panels.add(this.section(key("wobble_center"), this.centerX, this.centerY));
        }
    }

    public static class UIWorldBendClip extends UIFxClip<WorldBendClip>
    {
        public UIToggle anchored;
        public UITrackpad x;
        public UITrackpad y;
        public UITrackpad z;
        public UITrackpad direction;
        public UIButton fromCamera;
        public UIButton presets;

        public UIWorldBendClip(WorldBendClip clip, IUIClipsDelegate editor)
        {
            super(clip, editor);
        }

        @Override
        protected void registerUI()
        {
            super.registerUI();

            this.anchored = this.toggle(key("bend_anchored"), this.clip.anchored);
            this.x = this.trackpad(this.clip.anchorX);
            this.y = this.trackpad(this.clip.anchorY);
            this.z = this.trackpad(this.clip.anchorZ);
            this.direction = this.trackpad(this.clip.direction);
            this.direction.limit(this.clip.direction);
            this.fromCamera = new UIButton(key("bend_from_camera"), (b) ->
            {
                Camera camera = this.editor.getCamera();
                Vector3f look = camera.getLookDirection();

                this.editor.editMultiple(this.clip.anchorX, (v) -> v.set((float) camera.position.x));
                this.editor.editMultiple(this.clip.anchorY, (v) -> v.set((float) camera.position.y));
                this.editor.editMultiple(this.clip.anchorZ, (v) -> v.set((float) camera.position.z));
                this.editor.editMultiple(this.clip.direction, (v) -> v.set((float) Math.toDegrees(Math.atan2(look.x, look.z))));
                this.editor.editMultiple(this.clip.anchored, (v) -> v.set(true));
                this.fillData();
            });
            this.presets = new UIButton(key("bend_presets"), (b) -> this.getContext().replaceContextMenu((menu) ->
            {
                for (int i = 0; i < WorldBendClip.PRESETS.length; i++)
                {
                    double[] values = WorldBendClip.PRESET_VALUES[i];
                    double[] end = WorldBendClip.PRESET_END[i];

                    menu.action(Icons.SPARKLES, key("bend_preset_" + WorldBendClip.PRESETS[i]), () -> this.applyPreset(values, end));
                }
            }));
        }

        private void applyPreset(double[] values, double[] end)
        {
            WorldBendClip.Channel[] channels = this.clip.presetChannels();
            int duration = this.clip.duration.get();

            for (int i = 0; i < channels.length; i++)
            {
                WorldBendClip.Channel channel = channels[i];
                double value = values[i];
                double last = end == null ? Double.NaN : end[i];

                this.editor.editMultiple(channel.channel, (c) ->
                {
                    c.removeAll();

                    if (value != channel.fallback || !Double.isNaN(last))
                    {
                        c.insert(0, value);
                    }

                    if (!Double.isNaN(last))
                    {
                        c.insert(duration, last);
                    }
                });
            }

            this.fillData();
        }

        @Override
        protected void addFxPanels()
        {
            this.panels.add(this.section(key("bend_presets"), this.presets));
            this.panels.add(this.section(key("bend_anchor"), this.anchored, this.fromCamera, this.x, this.y, this.z));
            this.panels.add(this.section(key("bend_direction"), this.direction));
        }
    }

    public static class UIRainClip extends UIFxClip<RainClip>
    {
        public UIButton presets;

        public UIRainClip(RainClip clip, IUIClipsDelegate editor)
        {
            super(clip, editor);
        }

        @Override
        protected void registerUI()
        {
            super.registerUI();

            this.presets = new UIButton(key("bend_presets"), (b) -> this.getContext().replaceContextMenu((menu) ->
            {
                for (int i = 0; i < RainClip.PRESETS.length; i++)
                {
                    double[] values = RainClip.PRESET_VALUES[i];

                    menu.action(Icons.DROP, key("rain_preset_" + RainClip.PRESETS[i]), () -> this.applyPreset(values));
                }
            }));
        }

        private void applyPreset(double[] values)
        {
            RainClip.Channel[] channels = this.clip.presetChannels();

            for (int i = 0; i < channels.length; i++)
            {
                RainClip.Channel channel = channels[i];
                double value = values[i];

                this.editor.editMultiple(channel.channel, (c) ->
                {
                    c.removeAll();

                    if (value != channel.fallback)
                    {
                        c.insert(0, value);
                    }
                });
            }

            this.fillData();
        }

        @Override
        protected void addFxPanels()
        {
            this.panels.add(this.section(key("bend_presets"), this.presets));
        }
    }

    public static class UIDebrisClip extends UIFxClip<DebrisClip>
    {
        public UITrackpad x;
        public UITrackpad y;
        public UITrackpad z;
        public UIButton fromCamera;
        public UITrackpad count;
        public UITrackpad speed;
        public UIToggle sparks;
        public UIToggle glass;
        public UIToggle metal;
        public UIToggle smoke;

        public UIDebrisClip(DebrisClip clip, IUIClipsDelegate editor)
        {
            super(clip, editor);
        }

        @Override
        protected void registerUI()
        {
            super.registerUI();

            this.x = this.trackpad(this.clip.x);
            this.y = this.trackpad(this.clip.y);
            this.z = this.trackpad(this.clip.z);
            this.fromCamera = new UIButton(key("debris_from_camera"), (b) ->
            {
                Camera camera = this.editor.getCamera();
                Vector3f look = camera.getLookDirection();

                this.editor.editMultiple(this.clip.x, (v) -> v.set((float) (camera.position.x + look.x * 4F)));
                this.editor.editMultiple(this.clip.y, (v) -> v.set((float) (camera.position.y + look.y * 4F)));
                this.editor.editMultiple(this.clip.z, (v) -> v.set((float) (camera.position.z + look.z * 4F)));
            });
            this.count = this.trackpad(this.clip.count);
            this.count.limit(1, 512);
            this.speed = this.trackpad(this.clip.speed);
            this.speed.limit(this.clip.speed);
            this.sparks = this.toggle(key("debris_sparks"), this.clip.sparks);
            this.glass = this.toggle(key("debris_glass"), this.clip.glass);
            this.metal = this.toggle(key("debris_metal"), this.clip.metal);
            this.smoke = this.toggle(key("debris_smoke"), this.clip.smoke);
        }

        @Override
        protected boolean hasKeyframesSection()
        {
            return false;
        }

        @Override
        protected void addFxPanels()
        {
            this.panels.add(this.section(key("debris_position"), this.x, this.y, this.z, this.fromCamera));
            this.panels.add(this.section(key("debris_burst"), this.count, this.speed, this.sparks, this.glass, this.metal, this.smoke));
        }
    }

    public static class UITransformFxClip extends UIFxClip<TransformFxClip>
    {
        public UITrackpad posX;
        public UITrackpad posY;
        public UITrackpad rotation;
        public UITrackpad scaleX;
        public UITrackpad scaleY;
        public UIIcon uniform;
        public UICirculate edgeMode;

        public UITransformFxClip(TransformFxClip clip, IUIClipsDelegate editor)
        {
            super(clip, editor);
        }

        @Override
        protected void registerUI()
        {
            super.registerUI();

            this.posX = this.trackpad(this.clip.basePosX);
            this.posX.limit(-10D, 10D).increment(0.01D).tooltip(key("position_x"));
            this.posY = this.trackpad(this.clip.basePosY);
            this.posY.limit(-10D, 10D).increment(0.01D).tooltip(key("position_y"));
            this.rotation = this.trackpad(this.clip.baseRotation);
            this.rotation.limit(-360D, 360D).tooltip(key("rotation"));

            this.scaleX = new UITrackpad((v) ->
            {
                this.editor.editMultiple(this.clip.baseScaleX, (f) -> f.set(v.floatValue()));

                if (this.clip.uniformScale.get())
                {
                    this.editor.editMultiple(this.clip.baseScaleY, (f) -> f.set(v.floatValue()));
                }
            });
            this.scaleX = this.bind(this.scaleX, () -> this.scaleX.setValue(this.clip.baseScaleX.get()));
            this.scaleX.limit(0D, 100D).increment(0.01D).tooltip(key("scale_x"));
            this.scaleY = new UITrackpad((v) ->
            {
                this.editor.editMultiple(this.clip.baseScaleY, (f) -> f.set(v.floatValue()));

                if (this.clip.uniformScale.get())
                {
                    this.editor.editMultiple(this.clip.baseScaleX, (f) -> f.set(v.floatValue()));
                }
            });
            this.scaleY = this.bind(this.scaleY, () -> this.scaleY.setValue(this.clip.baseScaleY.get()));
            this.scaleY.limit(0D, 100D).increment(0.01D).tooltip(key("scale_y"));

            this.uniform = new UIIcon(() -> this.clip.uniformScale.get() ? Icons.LOCKED : Icons.UNLOCKED, (b) ->
            {
                boolean locked = !this.clip.uniformScale.get();

                this.editor.editMultiple(this.clip.uniformScale, (v) -> v.set(locked));

                if (locked)
                {
                    float x = this.clip.baseScaleX.get();

                    this.editor.editMultiple(this.clip.baseScaleY, (v) -> v.set(x));
                }
            });
            this.uniform.tooltip(key("uniform_scale"));

            this.edgeMode = new UICirculate((b) -> this.editor.editMultiple(this.clip.edgeMode, (v) -> v.set(b.getValue())));
            this.edgeMode.addLabel(key("edge_black"));
            this.edgeMode.addLabel(key("edge_repeat"));
            this.edgeMode.addLabel(key("edge_mirror"));
            this.edgeMode.addLabel(key("edge_clamp"));
            this.edgeMode = this.bind(this.edgeMode, () -> this.edgeMode.setValue(this.clip.edgeMode.get()));
        }

        @Override
        protected void addFxPanels()
        {
            this.panels.add(this.section(key("position"), UI.row(this.posX, this.posY)));
            this.panels.add(this.section(key("rotation"), this.rotation));
            this.panels.add(this.section(key("scale"), UI.row(this.scaleX, this.uniform, this.scaleY)));
            this.panels.add(this.section(key("edge_mode"), this.edgeMode));
        }
    }

    public static class UIMotionBlurClip extends UIFxClip<MotionBlurClip>
    {
        public UITrackpad shutter;
        public UITrackpad rotationalMultiplier;
        public UITrackpad baseBlur;
        public UITrackpad whipPanMultiplier;
        public UITrackpad snapThreshold;

        public UIMotionBlurClip(MotionBlurClip clip, IUIClipsDelegate editor)
        {
            super(clip, editor);
        }

        @Override
        protected void registerUI()
        {
            super.registerUI();

            this.shutter = this.trackpad(this.clip.shutter);
            this.shutter.limit(this.clip.shutter).tooltip(key("shutter"));
            this.rotationalMultiplier = this.trackpad(this.clip.rotationalMultiplier);
            this.rotationalMultiplier.limit(this.clip.rotationalMultiplier).tooltip(key("rotational_multiplier"));
            this.baseBlur = this.trackpad(this.clip.baseBlur);
            this.baseBlur.limit(this.clip.baseBlur).tooltip(key("base_blur"));
            this.whipPanMultiplier = this.trackpad(this.clip.whipPanMultiplier);
            this.whipPanMultiplier.limit(this.clip.whipPanMultiplier).tooltip(key("whip_pan_multiplier"));
            this.snapThreshold = this.trackpad(this.clip.snapThreshold);
            this.snapThreshold.limit(this.clip.snapThreshold).tooltip(key("snap_threshold"));
        }

        @Override
        protected void addFxPanels()
        {
            this.panels.add(this.section(key("motion_blur"), this.shutter, this.rotationalMultiplier, this.baseBlur, this.whipPanMultiplier, this.snapThreshold));
        }
    }

    public static class UIVignetteClip extends UIFxClip<VignetteClip>
    {
        public UIColor color;

        public UIVignetteClip(VignetteClip clip, IUIClipsDelegate editor)
        {
            super(clip, editor);
        }

        @Override
        protected void registerUI()
        {
            super.registerUI();

            this.color = this.color(this.clip.color);
        }

        @Override
        protected void addFxPanels()
        {
            this.panels.add(this.section(key("vignette_color"), this.color));
        }
    }

    public static class UILetterboxClip extends UIFxClip<LetterboxClip>
    {
        public UIColor color;
        public UIToggle useKeyframes;
        public UITrackpad angle;
        public UITrackpad aspect;
        public UITrackpad thickness;
        public UITrackpad feather;
        public UITrackpad offsetX;
        public UITrackpad offsetY;

        public UILetterboxClip(LetterboxClip clip, IUIClipsDelegate editor)
        {
            super(clip, editor);
        }

        @Override
        protected void registerUI()
        {
            super.registerUI();

            this.color = this.color(this.clip.color);
            this.useKeyframes = this.toggle(key("use_keyframes"), this.clip.useKeyframes);
            this.angle = this.trackpad(this.clip.tiltAngle);
            this.angle.tooltip(key("tilt_angle"));
            this.aspect = this.trackpad(this.clip.tiltAspect);
            this.aspect.tooltip(key("tilt_aspect"));
            this.thickness = this.trackpad(this.clip.tiltThickness);
            this.thickness.tooltip(key("tilt_thickness"));
            this.feather = this.trackpad(this.clip.tiltFeather);
            this.feather.tooltip(key("tilt_feather"));
            this.offsetX = this.trackpad(this.clip.offsetX);
            this.offsetX.tooltip(key("offset_x"));
            this.offsetY = this.trackpad(this.clip.offsetY);
            this.offsetY.tooltip(key("offset_y"));
        }

        @Override
        protected void addFxPanels()
        {
            this.panels.add(this.section(key("letterbox_color"), this.color));
            this.panels.add(this.section(key("tilt"), UI.row(this.angle, this.aspect), UI.row(this.thickness, this.feather)));
            this.panels.add(this.section(key("offset"), UI.row(this.offsetX, this.offsetY)));
            this.panels.add(this.useKeyframes);
        }
    }

    public static class UIEyeClip extends UIFxClip<EyeClip>
    {
        public UIColor color;
        public UITrackpad opacity;
        public UITrackpad angle;
        public UITrackpad aspect;
        public UITrackpad thickness;
        public UITrackpad feather;
        public UITrackpad offsetX;
        public UITrackpad offsetY;
        public UITrackpad saccadeIntensity;
        public UITrackpad saccadeDuration;

        public UIEyeClip(EyeClip clip, IUIClipsDelegate editor)
        {
            super(clip, editor);
        }

        @Override
        protected void registerUI()
        {
            super.registerUI();

            this.color = this.color(this.clip.color);
            this.opacity = this.trackpad(this.clip.opacity);
            this.opacity.limit(0, 100).tooltip(key("opacity"));
            this.angle = this.trackpad(this.clip.tiltAngle);
            this.angle.tooltip(key("tilt_angle"));
            this.aspect = this.trackpad(this.clip.tiltAspect);
            this.aspect.tooltip(key("tilt_aspect"));
            this.thickness = this.trackpad(this.clip.tiltThickness);
            this.thickness.tooltip(key("tilt_thickness"));
            this.feather = this.trackpad(this.clip.tiltFeather);
            this.feather.tooltip(key("tilt_feather"));
            this.offsetX = this.trackpad(this.clip.offsetX);
            this.offsetX.tooltip(key("offset_x"));
            this.offsetY = this.trackpad(this.clip.offsetY);
            this.offsetY.tooltip(key("offset_y"));
            this.saccadeIntensity = this.trackpad(this.clip.saccadeIntensity);
            this.saccadeIntensity.tooltip(key("saccade_intensity"));
            this.saccadeDuration = this.trackpad(this.clip.saccadeDuration);
            this.saccadeDuration.tooltip(key("saccade_duration"));
        }

        @Override
        protected void addFxPanels()
        {
            this.panels.add(this.section(key("eye_color"), this.color, this.opacity));
            this.panels.add(this.section(key("tilt"), UI.row(this.angle, this.aspect), UI.row(this.thickness, this.feather)));
            this.panels.add(this.section(key("offset"), UI.row(this.offsetX, this.offsetY)));
            this.panels.add(this.section(key("saccade"), UI.row(this.saccadeIntensity, this.saccadeDuration)));
        }
private static final mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet.Section COLOR_SECTION = new mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet.Section("eye_color", key("eye_section_color"), Icons.COLOR, 0xe0709a);        private static final mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet.Section LID_SECTION = new mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet.Section("eye_lid", key("eye_section_lid"), Icons.VISIBLE, 0x2fa8a0); @Override        protected void fillChannels(java.util.List<mchorse.bbs_mod.utils.keyframes.KeyframeChannel<?>> channels)        {            this.keyframes.setChannels(channels, (channel) -> mchorse.bbs_mod.l10n.L10n.lang("bbs.ui.camera.fx.channel." + channel.getId()), (channel) ->            {                String id = channel.getId();                return id.equals("eyeR") || id.equals("eyeG") || id.equals("eyeB") || id.equals("colorOpacity") ? COLOR_SECTION : LID_SECTION;            });        }
    }
}
