package mchorse.bbs_mod.ui.film.export;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.export.*;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.catalyst.CatalystComposition;
import mchorse.bbs_mod.ui.dashboard.panels.UICatalystPanel;
import mchorse.bbs_mod.ui.film.PanelVideoExportSession;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageFolderOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class UIDeliverOverlayPanel extends UIOverlayPanel
{
    private static final List<String> GIF_DITHERS = List.of("sierra2_4a", "bayer", "floyd_steinberg", "none");

    private final UIFilmPanel filmPanel;
    private final UICatalystPanel catalystPanel;
    private final IDeliverTarget target;
    private VideoExportProfile currentProfile;

    public UIButton presetButton;
    public UIIcon savePreset;

    public UIButton tabVideo;
    public UIButton tabAudio;
    public UIButton tabFile;
    private int currentTab = 0;

    public UIElement settingsContainer;
    public UIElement videoTabContent;
    public UIElement audioTabContent;
    public UIElement fileTabContent;

    public UIButton renderRangeButton;
    public UIElement rangeInputsRow;
    public UITextbox rangeStartTextbox;
    public UITextbox rangeEndTextbox;

    public UICirculate formatCirculate;
    public UICirculate codecCirculate;
    public UICirculate hwEncoderCirculate;
    public UILabel gpuDetectedLabel;
    public UITrackpad widthTrackpad;
    public UITrackpad heightTrackpad;
    public UITrackpad fpsTrackpad;
    public UICirculate rateControlCirculate;
    public UITrackpad qualityTrackpad;
    public UITrackpad bitrateTrackpad;
    public UICirculate presetCirculate;

    public UIElement gifControls;
    public UITrackpad gifFpsTrackpad;
    public UICirculate gifDitherCirculate;
    public UITrackpad gifColorsTrackpad;

    public UIToggle exportVideoToggle;
    public UIToggle exportAudioToggle;

    public final List<AudioCodec> availableAudioCodecs = new ArrayList<>();
    public UICirculate audioCodecCirculate;
    public UICirculate audioBitrateCirculate;
    public UIToggle captureMinecraftSoundsToggle;
    public UIToggle splitAudioTracksToggle;

    public UITextbox filenameTextbox;
    public UITextbox outputFolderTextbox;
    public UIButton browseFolderButton;

    public UIElement queueContainer;
    public UIElement topQueueRow;
    public UIRenderJobList jobList;
    public UIButton addToQueueButton;
    public UIIcon clearQueueButton;
    public UIButton renderAllButton;
    public UIButton renderNowButton;

    public UITrackpad motionBlurTrackpad;
    public UITrackpad heldFramesTrackpad;
    public UIToggle limitFrameRateToggle;
    public UIToggle muteWhileRenderToggle;

    public UIDeliverOverlayPanel(UIFilmPanel filmPanel)
    {
        this(filmPanel, null);
    }

    public UIDeliverOverlayPanel(UICatalystPanel catalystPanel)
    {
        this(null, catalystPanel);
    }

    public UIDeliverOverlayPanel(IDeliverTarget target)
    {
        this(null, null, target);
    }

    public UIDeliverOverlayPanel(UIFilmPanel filmPanel, UICatalystPanel catalystPanel)
    {
        this(filmPanel, catalystPanel, null);
    }

    private UIDeliverOverlayPanel(UIFilmPanel filmPanel, UICatalystPanel catalystPanel, IDeliverTarget target)
    {
        super(key("title"));

        this.filmPanel = filmPanel;
        this.catalystPanel = catalystPanel;
        this.target = target;
        this.currentProfile = ExportProfiles.getSelectedProfile().copy();

        if (this.target != null && this.currentProfile.getRangeType() == VideoExportProfile.RangeType.IN_OUT)
        {
            this.currentProfile.setRangeType(VideoExportProfile.RangeType.ENTIRE);
        }

        if (this.catalystPanel != null)
        {
            CatalystComposition comp = this.catalystPanel.getActiveComposition();
            if (comp != null)
            {
                this.currentProfile.setWidth(comp.width > 0 ? comp.width : 1920);
                this.currentProfile.setHeight(comp.height > 0 ? comp.height : 1080);
                this.currentProfile.setFrameRate(comp.fps > 0 ? comp.fps : 60);
            }
            this.currentProfile.setRangeType(VideoExportProfile.RangeType.ENTIRE);
        }

        this.setupTopPresetBar();
        this.setupTabs();
        this.setupVideoTab();
        this.setupAudioTab();
        this.setupFileTab();
        this.setupQueuePanel();

        this.content.add(
            this.presetButton, this.savePreset,
            this.tabVideo, this.tabAudio, this.tabFile,
            this.settingsContainer, this.queueContainer
        );

        this.applyProfileToUI();
        this.switchTab(0);

        RenderQueue.addListener(this::onQueueUpdated);
    }

    private static IKey key(String id)
    {
        return L10n.lang("bbs.ui.deliver." + id);
    }

    private static IKey rangeLabel(VideoExportProfile.RangeType type)
    {
        return L10n.lang("bbs.ui.deliver.range_type." + type.name().toLowerCase(java.util.Locale.ROOT), type.getLabel());
    }

    private void setupTopPresetBar()
    {
        this.presetButton = new UIButton(this.getPresetLabel(), (b) ->
        {
            UIExportPresetsOverlayPanel presets = new UIExportPresetsOverlayPanel(() -> this.currentProfile, this::applyPreset);

            presets.onClose((e) -> this.updatePresetLabel());
            UIOverlay.addOverlay(this.getContext(), presets, 660, 440);
        });

        this.savePreset = new UIIcon(Icons.SAVED, (b) ->
        {
            UIExportPresetsOverlayPanel.promptSave(this.getContext(), () -> this.currentProfile, (profile) -> this.updatePresetLabel());
        });
        this.savePreset.tooltip(key("save_preset_tooltip"));
    }

    private IKey getPresetLabel()
    {
        return key("preset").format(ExportPresets.getTitle(this.currentProfile));
    }

    private void updatePresetLabel()
    {
        this.presetButton.label = this.getPresetLabel();
    }

    private void applyPreset(VideoExportProfile preset)
    {
        VideoExportProfile profile = preset.copy();

        profile.setRangeType(this.currentProfile.getRangeType());
        profile.setCustomStartTick(this.currentProfile.getCustomStartTick());
        profile.setCustomEndTick(this.currentProfile.getCustomEndTick());

        this.currentProfile = profile;

        ExportProfiles.setSelectedProfile(preset);
        this.applyProfileToUI();
    }

    private void fillFilmSize()
    {
        CatalystComposition comp = this.catalystPanel != null ? this.catalystPanel.getActiveComposition() : null;

        if (this.currentProfile.getWidth() <= 0 || this.currentProfile.getHeight() <= 0)
        {
            this.currentProfile.setWidth(comp != null && comp.width > 0 ? comp.width : BBSSettings.videoWidth.get());
            this.currentProfile.setHeight(comp != null && comp.height > 0 ? comp.height : BBSSettings.videoHeight.get());
        }

        if (this.currentProfile.getFrameRate() <= 0D)
        {
            this.currentProfile.setFrameRate(comp != null && comp.fps > 0 ? comp.fps : BBSSettings.videoFrameRate.get());
        }
    }

    private void setupTabs()
    {
        this.tabVideo = new UIButton(key("tab_video"), (b) -> this.switchTab(0));
        this.tabAudio = new UIButton(key("tab_audio"), (b) -> this.switchTab(1));
        this.tabFile = new UIButton(key("tab_file"), (b) -> this.switchTab(2));

        this.settingsContainer = new UIElement();
        this.videoTabContent = UI.scrollView(4, 8);
        this.audioTabContent = UI.scrollView(4, 8);
        this.fileTabContent = UI.scrollView(4, 8);

        this.videoTabContent.relative(this.settingsContainer).w(1F).h(1F);
        this.audioTabContent.relative(this.settingsContainer).w(1F).h(1F);
        this.fileTabContent.relative(this.settingsContainer).w(1F).h(1F);

        this.settingsContainer.add(this.videoTabContent, this.audioTabContent, this.fileTabContent);
    }

    private void setupVideoTab()
    {
        boolean hasInOut = this.filmPanel != null ? this.filmPanel.cameraEditor.clips.hasInOut() : this.target != null && this.target.getDeliverRange() != null;
        if (hasInOut)
        {
            this.currentProfile.setRangeType(VideoExportProfile.RangeType.IN_OUT);
        }
        else if (this.currentProfile.getRangeType() == VideoExportProfile.RangeType.IN_OUT)
        {
            this.currentProfile.setRangeType(VideoExportProfile.RangeType.ENTIRE);
        }

        this.renderRangeButton = new UIButton(key("range").format(rangeLabel(this.currentProfile.getRangeType()).get()), (b) ->
        {
            this.getContext().replaceContextMenu((menu) ->
            {
                String entireLabel = (this.catalystPanel != null ? key("range_entire_composition") : key("range_entire")).get();
                menu.action(Icons.FILM, IKey.raw(entireLabel), () ->
                {
                    this.currentProfile.setRangeType(VideoExportProfile.RangeType.ENTIRE);
                    this.updateRangeUI();
                });

                if (this.filmPanel != null)
                {
                    boolean inOutAvailable = this.filmPanel.cameraEditor.clips.hasInOut();
                    String inOutLabel = key("range_in_out").get() + (inOutAvailable ? " (" + this.filmPanel.cameraEditor.clips.getInPoint() + " - " + this.filmPanel.cameraEditor.clips.getOutPoint() + ")" : " (" + key("range_not_set").get() + ")");
                    if (inOutAvailable)
                    {
                        menu.action(Icons.LEFT_HANDLE, IKey.raw(inOutLabel), () ->
                        {
                            this.currentProfile.setRangeType(VideoExportProfile.RangeType.IN_OUT);
                            this.updateRangeUI();
                        });
                    }
                }

                if (this.target != null && this.target.getDeliverRange() != null)
                {
                    int[] range = this.target.getDeliverRange();

                    menu.action(Icons.LEFT_HANDLE, IKey.raw(key("range_in_out").get() + " (" + range[0] + " - " + range[1] + ")"), () ->
                    {
                        this.currentProfile.setRangeType(VideoExportProfile.RangeType.IN_OUT);
                        this.updateRangeUI();
                    });
                }

                menu.action(Icons.EDIT, key("range_custom"), () ->
                {
                    this.currentProfile.setRangeType(VideoExportProfile.RangeType.CUSTOM);
                    this.updateRangeUI();
                });
            });
        });

        this.rangeStartTextbox = new UITextbox(10, (str) ->
        {
            int tick = this.parseTimeToTicks(str);
            this.currentProfile.setCustomStartTick(tick);
        });

        this.rangeEndTextbox = new UITextbox(10, (str) ->
        {
            int tick = this.parseTimeToTicks(str);
            this.currentProfile.setCustomEndTick(tick);
        });

        boolean useSeconds = BBSSettings.editorSeconds.get();
        String unitLabel = (useSeconds ? key("seconds") : key("ticks")).get();

        this.rangeInputsRow = UI.row(
            UI.column(UI.label(key("range_start").format(unitLabel)), this.rangeStartTextbox),
            UI.column(UI.label(key("range_end").format(unitLabel)), this.rangeEndTextbox)
        );

        this.formatCirculate = new UICirculate((c) ->
        {
            ExportFormat format = ExportFormat.values()[c.getValue()];
            this.currentProfile.setFormat(format);
            this.refreshCodecCirculate();
            this.updateVideoVisibility();
        });
        for (ExportFormat f : ExportFormat.values())
        {
            this.formatCirculate.addLabel(f.getLabel());
        }

        this.codecCirculate = new UICirculate((c) ->
        {
            List<VideoCodec> supported = this.currentProfile.getFormat().getSupportedCodecs();
            if (c.getValue() >= 0 && c.getValue() < supported.size())
            {
                this.currentProfile.setCodec(supported.get(c.getValue()));
            }
        });
        this.refreshCodecCirculate();

        this.hwEncoderCirculate = new UICirculate((c) ->
        {
            HardwareEncoder enc = HardwareEncoder.values()[c.getValue()];
            this.currentProfile.setHardwareEncoder(enc);
        });
        for (HardwareEncoder h : HardwareEncoder.values())
        {
            this.hwEncoderCirculate.addLabel(h.getLabel());
        }

        this.gpuDetectedLabel = UI.label(key("gpu").format(HardwareEncoder.getDetectedGpuName())).color(Colors.LIGHTER_GRAY);

        int curW = BBSRendering.getVideoWidth();
        int curH = BBSRendering.getVideoHeight();
        double curFps = BBSRendering.getVideoFrameRate();

        this.widthTrackpad = new UITrackpad((val) -> this.currentProfile.setWidth(val.intValue())).limit(2, 8192).integer();
        this.widthTrackpad.setValue(this.currentProfile.getWidth() > 0 ? this.currentProfile.getWidth() : curW);

        this.heightTrackpad = new UITrackpad((val) -> this.currentProfile.setHeight(val.intValue())).limit(2, 8192).integer();
        this.heightTrackpad.setValue(this.currentProfile.getHeight() > 0 ? this.currentProfile.getHeight() : curH);

        this.fpsTrackpad = new UITrackpad((val) -> this.currentProfile.setFrameRate(val)).limit(1, 1000).integer();
        this.fpsTrackpad.setValue(this.currentProfile.getFrameRate() > 0 ? this.currentProfile.getFrameRate() : curFps);

        this.rateControlCirculate = new UICirculate((c) ->
        {
            RateControl rc = RateControl.values()[c.getValue()];
            this.currentProfile.setRateControl(rc);
            this.updateVideoVisibility();
        });
        for (RateControl rc : RateControl.values())
        {
            this.rateControlCirculate.addLabel(rc.getLabel());
        }

        this.qualityTrackpad = new UITrackpad((val) -> this.currentProfile.setQuality(val.intValue())).limit(0, 51).integer();
        this.qualityTrackpad.setValue(this.currentProfile.getQuality());

        this.bitrateTrackpad = new UITrackpad((val) ->
        {
            if (this.currentProfile != null)
            {
                this.currentProfile.setBitrate(val.intValue());
            }
        }).limit(500, 200000).integer();
        this.bitrateTrackpad.setValue(this.currentProfile.getBitrate());

        this.presetCirculate = new UICirculate((c) ->
        {
            EncoderPreset p = EncoderPreset.values()[c.getValue()];
            this.currentProfile.setPreset(p);
        });
        for (EncoderPreset p : EncoderPreset.values())
        {
            this.presetCirculate.addLabel(p.getLabel());
        }

        this.gifControls = new UIElement();
        this.gifFpsTrackpad = new UITrackpad((val) -> this.currentProfile.setGifFps(val.intValue())).limit(1, 60).integer();
        this.gifFpsTrackpad.setValue(this.currentProfile.getGifFps());

        this.gifDitherCirculate = new UICirculate((c) ->
        {
            this.currentProfile.setGifDither(GIF_DITHERS.get(c.getValue()));
        });
        this.gifDitherCirculate.addLabel(key("dither_sierra"));
        this.gifDitherCirculate.addLabel(key("dither_bayer"));
        this.gifDitherCirculate.addLabel(key("dither_floyd"));
        this.gifDitherCirculate.addLabel(key("dither_none"));

        this.gifColorsTrackpad = new UITrackpad((val) -> this.currentProfile.setGifMaxColors(val.intValue())).limit(2, 256).integer();
        this.gifColorsTrackpad.setValue(this.currentProfile.getGifMaxColors());

        UIElement gifRow = UI.row(
            UI.column(UI.label(key("gif_fps")), this.gifFpsTrackpad),
            UI.column(UI.label(key("dithering")), this.gifDitherCirculate),
            UI.column(UI.label(key("max_colors")), this.gifColorsTrackpad)
        );
        this.gifControls.add(gifRow);
        gifRow.relative(this.gifControls).w(1F).h(40);

        this.motionBlurTrackpad = new UITrackpad((val) -> BBSSettings.videoMotionBlur.set(val.intValue())).limit(0, 6).integer();
        this.motionBlurTrackpad.setValue(BBSSettings.videoMotionBlur.get());
        this.motionBlurTrackpad.tooltip(key("motion_blur_tooltip"));
        this.heldFramesTrackpad = new UITrackpad((val) -> BBSSettings.videoHeldFrames.set(val.intValue())).limit(1, 1000).integer();
        this.heldFramesTrackpad.setValue(BBSSettings.videoHeldFrames.get());
        this.heldFramesTrackpad.tooltip(key("held_frames_tooltip"));
        this.limitFrameRateToggle = new UIToggle(key("limit_frame_rate"), BBSSettings.videoLimitFrameRate.get(), (t) -> BBSSettings.videoLimitFrameRate.set(t.getValue()));
        this.limitFrameRateToggle.tooltip(key("limit_frame_rate_tooltip"));

        UIElement resRow = UI.row(
            UI.column(UI.label(key("width")), this.widthTrackpad),
            UI.column(UI.label(key("height")), this.heightTrackpad),
            UI.column(UI.label(key("fps")), this.fpsTrackpad)
        );

        UIElement rateRow = UI.column(
            4, 0,
            UI.column(UI.label(key("rate_control")), this.rateControlCirculate),
            UI.row(8, UI.column(UI.label(key("quality")), this.qualityTrackpad), UI.column(UI.label(key("bitrate")), this.bitrateTrackpad))
        );

        this.exportVideoToggle = new UIToggle(key("export_video"), this.currentProfile.isExportVideo(), (t) ->
        {
            this.currentProfile.setExportVideo(t.getValue());
            this.validateRenderButtons();
        });
        this.exportVideoToggle.tooltip(key("export_video_tooltip"));

        UIElement videoCol = UI.column(
            4, 0,
            this.exportVideoToggle,
            UI.label(key("render_range")).color(Colors.LIGHTER_GRAY).marginTop(2), this.renderRangeButton,
            this.rangeInputsRow,
            UI.label(key("container")).color(Colors.LIGHTER_GRAY).marginTop(2), this.formatCirculate,
            UI.label(key("video_codec")).color(Colors.LIGHTER_GRAY).marginTop(2), this.codecCirculate,
            UI.label(key("hardware")).color(Colors.LIGHTER_GRAY).marginTop(2), this.hwEncoderCirculate,
            this.gpuDetectedLabel.marginTop(1),
            resRow.marginTop(4),
            rateRow.marginTop(4),
            UI.label(key("speed_preset")).color(Colors.LIGHTER_GRAY).marginTop(2), this.presetCirculate,
            this.gifControls.marginTop(4),
            UI.row(
                UI.column(UI.label(key("motion_blur")), this.motionBlurTrackpad),
                UI.column(UI.label(key("held_frames")), this.heldFramesTrackpad)
            ).marginTop(4),
            this.limitFrameRateToggle.marginTop(4)
        );

        videoCol.relative(this.videoTabContent).w(1F);
        this.videoTabContent.add(videoCol);
    }

    private void setupAudioTab()
    {
        this.exportAudioToggle = new UIToggle(key("export_audio"), this.currentProfile.isExportAudio(), (t) ->
        {
            this.currentProfile.setExportAudio(t.getValue());
            this.validateRenderButtons();
        });

        this.availableAudioCodecs.clear();
        for (AudioCodec ac : AudioCodec.values())
        {
            if (ac != AudioCodec.NONE)
            {
                this.availableAudioCodecs.add(ac);
            }
        }

        this.audioCodecCirculate = new UICirculate((c) ->
        {
            if (c.getValue() >= 0 && c.getValue() < this.availableAudioCodecs.size())
            {
                AudioCodec ac = this.availableAudioCodecs.get(c.getValue());
                this.currentProfile.setAudioCodec(ac);
            }
        });
        for (AudioCodec ac : this.availableAudioCodecs)
        {
            this.audioCodecCirculate.addLabel(ac.getLabel());
        }

        this.audioBitrateCirculate = new UICirculate((c) ->
        {
            int[] bitrates = new int[]{128, 192, 256, 320};
            this.currentProfile.setAudioBitrate(bitrates[c.getValue()]);
        });
        this.audioBitrateCirculate.addLabel(key("audio_bitrate_128"));
        this.audioBitrateCirculate.addLabel(key("audio_bitrate_192"));
        this.audioBitrateCirculate.addLabel(key("audio_bitrate_256"));
        this.audioBitrateCirculate.addLabel(key("audio_bitrate_320"));
        this.audioBitrateCirculate.setValue(3);

        this.muteWhileRenderToggle = new UIToggle(key("mute_while_render"), BBSSettings.videoMuteAudioWhileRender.get(), (t) -> BBSSettings.videoMuteAudioWhileRender.set(t.getValue()));
        this.muteWhileRenderToggle.tooltip(key("mute_while_render_tooltip"));

        this.captureMinecraftSoundsToggle = new UIToggle(key("minecraft_sounds"), BBSSettings.videoExportMinecraftSounds.get(), (t) ->
        {
            BBSSettings.videoExportMinecraftSounds.set(t.getValue());
            this.splitAudioTracksToggle.setEnabled(t.getValue());
        });

        this.splitAudioTracksToggle = new UIToggle(key("split_audio_tracks"), BBSSettings.videoExportSplitAudioTracks.get(), (t) -> BBSSettings.videoExportSplitAudioTracks.set(t.getValue()));
        this.splitAudioTracksToggle.tooltip(key("split_audio_tracks_tooltip"));
        this.splitAudioTracksToggle.setEnabled(BBSSettings.videoExportMinecraftSounds.get());

        UIElement audioCol;
        if (this.catalystPanel != null)
        {
            audioCol = UI.column(
                6, 0,
                this.exportAudioToggle,
                UI.label(key("audio_codec_label")).color(Colors.LIGHTER_GRAY).marginTop(4), this.audioCodecCirculate,
                UI.label(key("audio_bitrate")).color(Colors.LIGHTER_GRAY).marginTop(4), this.audioBitrateCirculate
            );
        }
        else
        {
            audioCol = UI.column(
                6, 0,
                this.exportAudioToggle,
                UI.label(key("audio_codec_label")).color(Colors.LIGHTER_GRAY).marginTop(4), this.audioCodecCirculate,
                UI.label(key("audio_bitrate")).color(Colors.LIGHTER_GRAY).marginTop(4), this.audioBitrateCirculate,
                this.captureMinecraftSoundsToggle.marginTop(8),
                this.splitAudioTracksToggle.marginTop(4),
                this.muteWhileRenderToggle.marginTop(4)
            );
        }

        audioCol.relative(this.audioTabContent).w(1F);
        this.audioTabContent.add(audioCol);
    }

    private void setupFileTab()
    {
        String defaultName = "export";
        if (this.filmPanel != null && this.filmPanel.getData() != null)
        {
            defaultName = this.filmPanel.getData().getId();
        }
        else if (this.catalystPanel != null && this.catalystPanel.getActiveComposition() != null)
        {
            defaultName = this.catalystPanel.getActiveComposition().name.replaceAll("[^a-zA-Z0-9._-]", "_");
        }
        else if (this.target != null)
        {
            defaultName = safeName(this.target.getDeliverName());
        }
        else
        {
            defaultName = StringUtils.createTimestampFilename();
        }

        this.filenameTextbox = new UITextbox((t) -> {});
        this.filenameTextbox.setText(defaultName);

        String defaultFolder = BBSRendering.getDefaultVideoFolder().getAbsolutePath();
        String customFolder = BBSSettings.videoExportPath.get();

        this.outputFolderTextbox = new UITextbox((t) ->
        {
            File folder = BBSRendering.resolveVideoFolder(t);

            BBSSettings.videoExportPath.set(folder == null || folder.getAbsolutePath().equals(defaultFolder) ? "" : t.trim());
        });
        this.outputFolderTextbox.setText(customFolder == null || customFolder.trim().isEmpty() ? defaultFolder : customFolder);

        this.browseFolderButton = new UIButton(key("open_folder"), (b) ->
        {
            if (this.checkOutputFolder())
            {
                UIUtils.openFolder(BBSRendering.getVideoFolder());
            }
        });

        UIElement fileCol = UI.column(
            6, 0,
            UI.label(key("filename")).color(Colors.LIGHTER_GRAY), this.filenameTextbox,
            UI.label(key("output_folder")).color(Colors.LIGHTER_GRAY).marginTop(4), this.outputFolderTextbox,
            this.browseFolderButton.marginTop(4)
        );

        fileCol.relative(this.fileTabContent).w(1F);
        this.fileTabContent.add(fileCol);
    }

    private void setupQueuePanel()
    {
        this.queueContainer = new UIElement();

        UILabel queueLabel = UI.label(key("queue")).color(Colors.WHITE);
        this.clearQueueButton = new UIIcon(Icons.CLOSE, (b) -> RenderQueue.clear());
        this.clearQueueButton.tooltip(key("queue_clear"));

        this.addToQueueButton = new UIButton(key("queue_add"), (b) -> this.addCurrentToQueue());

        this.jobList = new UIRenderJobList((list) -> {});
        this.jobList.background();
        this.jobList.updateList();

        this.renderNowButton = new UIButton(key("render_now"), (b) -> this.startImmediateRender());
        this.renderAllButton = new UIButton(key("render_all"), (b) -> this.startQueueRender());

        this.topQueueRow = UI.row(queueLabel, this.clearQueueButton);

        this.queueContainer.add(this.topQueueRow, this.addToQueueButton, this.jobList, this.renderNowButton, this.renderAllButton);
    }

    private void refreshCodecCirculate()
    {
        this.codecCirculate.getLabels().clear();
        for (VideoCodec c : this.currentProfile.getFormat().getSupportedCodecs())
        {
            this.codecCirculate.addLabel(c.getLabel());
        }
        int index = this.currentProfile.getFormat().getSupportedCodecs().indexOf(this.currentProfile.getCodec());
        this.codecCirculate.setValue(Math.max(0, index));
    }

    private void updateVideoVisibility()
    {
        boolean isGif = this.currentProfile.getFormat().isGif();
        this.gifControls.setVisible(isGif);
        this.hwEncoderCirculate.setEnabled(!isGif);
        this.rateControlCirculate.setEnabled(!isGif);
        this.qualityTrackpad.setEnabled(!isGif && this.currentProfile.getRateControl() == RateControl.CRF);
        this.bitrateTrackpad.setEnabled(!isGif && (this.currentProfile.getRateControl() == RateControl.CBR || this.currentProfile.getRateControl() == RateControl.VBR));
    }

    private void applyProfileToUI()
    {
        this.fillFilmSize();
        this.updatePresetLabel();
        this.formatCirculate.setValue(this.currentProfile.getFormat().ordinal());
        this.refreshCodecCirculate();
        this.hwEncoderCirculate.setValue(this.currentProfile.getHardwareEncoder().ordinal());

        this.widthTrackpad.setValue(this.currentProfile.getWidth());
        this.heightTrackpad.setValue(this.currentProfile.getHeight());
        this.fpsTrackpad.setValue(this.currentProfile.getFrameRate());

        this.rateControlCirculate.setValue(this.currentProfile.getRateControl().ordinal());
        this.qualityTrackpad.setValue(this.currentProfile.getQuality());
        this.bitrateTrackpad.setValue(this.currentProfile.getBitrate());
        this.presetCirculate.setValue(this.currentProfile.getPreset().ordinal());

        this.gifFpsTrackpad.setValue(this.currentProfile.getGifFps());
        this.gifColorsTrackpad.setValue(this.currentProfile.getGifMaxColors());
        this.gifDitherCirculate.setValue(Math.max(0, GIF_DITHERS.indexOf(this.currentProfile.getGifDither())));

        if (this.exportVideoToggle != null) this.exportVideoToggle.setValue(this.currentProfile.isExportVideo());
        if (this.exportAudioToggle != null) this.exportAudioToggle.setValue(this.currentProfile.isExportAudio());
        int acIdx = this.availableAudioCodecs.indexOf(this.currentProfile.getAudioCodec());
        this.audioCodecCirculate.setValue(Math.max(0, acIdx));

        if (this.audioBitrateCirculate != null)
        {
            int ab = this.currentProfile.getAudioBitrate();
            int bitIdx = 3;

            if (ab <= 128)
            {
                bitIdx = 0;
            }
            else if (ab <= 192)
            {
                bitIdx = 1;
            }
            else if (ab <= 256)
            {
                bitIdx = 2;
            }

            this.audioBitrateCirculate.setValue(bitIdx);
        }

        this.updateRangeUI();
        this.updateVideoVisibility();
        this.validateRenderButtons();
    }

    public void validateRenderButtons()
    {
        boolean valid = this.currentProfile != null && (this.currentProfile.isExportVideo() || this.currentProfile.isExportAudio());
        if (this.splitAudioTracksToggle != null)
        {
            boolean video = this.currentProfile != null && this.currentProfile.isExportVideo();

            this.captureMinecraftSoundsToggle.setEnabled(video);
            this.splitAudioTracksToggle.setEnabled(video && BBSSettings.videoExportMinecraftSounds.get());
            this.muteWhileRenderToggle.setEnabled(video);
        }

        if (this.renderNowButton != null)
        {
            this.renderNowButton.setEnabled(valid);
            if (!valid) this.renderNowButton.tooltip(key("need_stream"));
            else this.renderNowButton.removeTooltip();
        }
        if (this.addToQueueButton != null)
        {
            this.addToQueueButton.setEnabled(valid);
            if (!valid) this.addToQueueButton.tooltip(key("need_stream"));
            else this.addToQueueButton.removeTooltip();
        }
        if (this.renderAllButton != null)
        {
            this.renderAllButton.setEnabled(valid);
            if (!valid) this.renderAllButton.tooltip(key("need_stream"));
            else this.renderAllButton.removeTooltip();
        }
    }

    private void switchTab(int tab)
    {
        this.currentTab = tab;
        this.videoTabContent.setVisible(tab == 0);
        this.audioTabContent.setVisible(tab == 1);
        this.fileTabContent.setVisible(tab == 2);
    }

    private void syncUIToProfile()
    {
        if (this.currentProfile == null)
        {
            return;
        }

        try
        {
            String bTxt = this.bitrateTrackpad.textbox.getText().trim();
            if (!bTxt.isEmpty())
            {
                this.currentProfile.setBitrate((int) Math.max(500, Math.min(200000, Double.parseDouble(bTxt))));
            }
            else
            {
                this.currentProfile.setBitrate((int) this.bitrateTrackpad.getValue());
            }
        }
        catch (Exception ignored)
        {
            this.currentProfile.setBitrate((int) this.bitrateTrackpad.getValue());
        }

        try
        {
            String wTxt = this.widthTrackpad.textbox.getText().trim();
            if (!wTxt.isEmpty()) this.currentProfile.setWidth((int) Double.parseDouble(wTxt));
            else this.currentProfile.setWidth((int) this.widthTrackpad.getValue());
        }
        catch (Exception ignored)
        {
            this.currentProfile.setWidth((int) this.widthTrackpad.getValue());
        }

        try
        {
            String hTxt = this.heightTrackpad.textbox.getText().trim();
            if (!hTxt.isEmpty()) this.currentProfile.setHeight((int) Double.parseDouble(hTxt));
            else this.currentProfile.setHeight((int) this.heightTrackpad.getValue());
        }
        catch (Exception ignored)
        {
            this.currentProfile.setHeight((int) this.heightTrackpad.getValue());
        }

        try
        {
            String fpsTxt = this.fpsTrackpad.textbox.getText().trim();
            if (!fpsTxt.isEmpty()) this.currentProfile.setFrameRate(Double.parseDouble(fpsTxt));
            else this.currentProfile.setFrameRate(this.fpsTrackpad.getValue());
        }
        catch (Exception ignored)
        {
            this.currentProfile.setFrameRate(this.fpsTrackpad.getValue());
        }

        try
        {
            String qTxt = this.qualityTrackpad.textbox.getText().trim();
            if (!qTxt.isEmpty()) this.currentProfile.setQuality((int) Double.parseDouble(qTxt));
            else this.currentProfile.setQuality((int) this.qualityTrackpad.getValue());
        }
        catch (Exception ignored)
        {
            this.currentProfile.setQuality((int) this.qualityTrackpad.getValue());
        }

        if (this.currentProfile.getWidth() > 0) BBSSettings.videoWidth.set(this.currentProfile.getWidth());
        if (this.currentProfile.getHeight() > 0) BBSSettings.videoHeight.set(this.currentProfile.getHeight());
        if (this.currentProfile.getFrameRate() > 0) BBSSettings.videoFrameRate.set((int) Math.round(this.currentProfile.getFrameRate()));

        if (this.currentProfile.getFormat().isGif())
        {
            this.currentProfile.setGifFps((int) this.gifFpsTrackpad.getValue());
            this.currentProfile.setGifMaxColors((int) this.gifColorsTrackpad.getValue());
        }

        if (this.currentProfile.getRangeType() == VideoExportProfile.RangeType.CUSTOM && this.rangeStartTextbox != null && this.rangeEndTextbox != null)
        {
            this.currentProfile.setCustomStartTick(this.parseTimeToTicks(this.rangeStartTextbox.getText()));
            this.currentProfile.setCustomEndTick(this.parseTimeToTicks(this.rangeEndTextbox.getText()));
        }
    }

    private String formatTicksToDisplay(int ticks)
    {
        if (BBSSettings.editorSeconds.get())
        {
            return String.format(java.util.Locale.ROOT, "%.2fs", ticks / 20.0);
        }
        return String.valueOf(ticks);
    }

    private int parseTimeToTicks(String text)
    {
        if (text == null || text.trim().isEmpty())
        {
            return 0;
        }
        String clean = text.trim().toLowerCase().replace("s", "");
        try
        {
            if (BBSSettings.editorSeconds.get())
            {
                double seconds = Double.parseDouble(clean);
                return (int) Math.round(seconds * 20.0);
            }
            return Integer.parseInt(clean);
        }
        catch (Exception e)
        {
            return 0;
        }
    }

    private void updateRangeUI()
    {
        VideoExportProfile.RangeType type = this.currentProfile.getRangeType();
        String label = key("range").format(rangeLabel(type).get()).get();
        if (type == VideoExportProfile.RangeType.IN_OUT && this.filmPanel != null && this.filmPanel.cameraEditor.clips.hasInOut())
        {
            label += " (" + this.filmPanel.cameraEditor.clips.getInPoint() + " - " + this.filmPanel.cameraEditor.clips.getOutPoint() + ")";
        }
        if (this.renderRangeButton != null)
        {
            this.renderRangeButton.label = IKey.raw(label);
        }

        boolean isCustom = type == VideoExportProfile.RangeType.CUSTOM;
        if (this.rangeInputsRow != null)
        {
            this.rangeInputsRow.setVisible(isCustom);
        }

        if (isCustom && this.rangeStartTextbox != null && this.rangeEndTextbox != null)
        {
            int defaultDuration = 200;
            if (this.filmPanel != null && this.filmPanel.getData() != null)
            {
                defaultDuration = this.filmPanel.getData().camera.calculateDuration();
            }
            else if (this.catalystPanel != null && this.catalystPanel.getActiveComposition() != null)
            {
                defaultDuration = this.catalystPanel.getActiveComposition().duration;
            }
            else if (this.target != null)
            {
                defaultDuration = this.target.getDeliverDuration();
            }

            int start = this.currentProfile.getCustomStartTick();
            int end = this.currentProfile.getCustomEndTick() > 0 ? this.currentProfile.getCustomEndTick() : defaultDuration;
            this.rangeStartTextbox.setText(this.formatTicksToDisplay(start));
            this.rangeEndTextbox.setText(this.formatTicksToDisplay(end));
        }

        if (this.videoTabContent != null)
        {
            this.videoTabContent.resize();
        }
    }

    private boolean checkOutputFolder()
    {
        if (BBSRendering.isVideoFolderUsable(this.outputFolderTextbox.getText()))
        {
            return true;
        }

        this.getContext().notifyError(key("output_folder_invalid"));

        return false;
    }

    private void addCurrentToQueue()
    {
        this.addCurrentToQueue(null);
    }

    private void addCurrentToQueue(Runnable after)
    {
        if (!this.checkOutputFolder())
        {
            return;
        }

        this.syncUIToProfile();

        if (!this.currentProfile.isExportVideo() && !this.currentProfile.isExportAudio())
        {
            mchorse.bbs_mod.utils.VideoRecorder.sendChatMessage("§c[Deliver] En az bir akış (Video veya Ses) seçilmeli!");
            return;
        }

        String filmId = "Film";
        int duration = 100;

        if (this.filmPanel != null && this.filmPanel.getData() != null)
        {
            filmId = this.filmPanel.getData().getId();
            duration = this.filmPanel.getData().camera.calculateDuration();

            if (this.currentProfile.getRangeType() == VideoExportProfile.RangeType.IN_OUT && this.filmPanel.cameraEditor.clips.hasInOut())
            {
                duration = Math.max(1, this.filmPanel.cameraEditor.clips.getOutPoint() - this.filmPanel.cameraEditor.clips.getInPoint());
            }
            else if (this.currentProfile.getRangeType() == VideoExportProfile.RangeType.CUSTOM)
            {
                int start = this.currentProfile.getCustomStartTick();
                int end = this.currentProfile.getCustomEndTick() > 0 ? this.currentProfile.getCustomEndTick() : duration;
                duration = Math.max(1, end - start);
            }
        }
        else if (this.catalystPanel != null)
        {
            CatalystComposition comp = this.catalystPanel.getActiveComposition();
            filmId = comp != null ? "catalyst:" + comp.name : "Catalyst";
            duration = comp != null ? Math.max(1, comp.duration) : 100;

            if (this.currentProfile.getRangeType() == VideoExportProfile.RangeType.CUSTOM)
            {
                int start = this.currentProfile.getCustomStartTick();
                int end = this.currentProfile.getCustomEndTick() > 0 ? this.currentProfile.getCustomEndTick() : duration;
                duration = Math.max(1, end - start);
            }
        }
        else if (this.target != null)
        {
            filmId = "target:" + safeName(this.target.getDeliverName());
            duration = Math.max(1, this.target.getDeliverDuration());

            if (this.currentProfile.getRangeType() == VideoExportProfile.RangeType.CUSTOM)
            {
                int start = this.currentProfile.getCustomStartTick();
                int end = this.currentProfile.getCustomEndTick() > 0 ? this.currentProfile.getCustomEndTick() : duration;
                duration = Math.max(1, end - start);
            }
        }

        String filename = this.filenameTextbox.getText();
        if (filename.isEmpty())
        {
            String base = filmId.startsWith("catalyst:") ? filmId.substring(9) : (filmId.startsWith("target:") ? filmId.substring(7) : filmId);
            filename = base.replaceAll("[^a-zA-Z0-9._-]", "_") + "_" + StringUtils.createTimestampFilename();
        }

        File folder = BBSRendering.getVideoFolder();
        String jobFilm = filmId;
        int jobDuration = duration;

        this.confirmFile(filename.trim(), (name, overwrite) ->
        {
            RenderJob job = new RenderJob(jobFilm, name, this.currentProfile, folder, name, jobDuration);

            job.getProfile().setOverwrite(overwrite);
            RenderQueue.addJob(job);
            this.jobList.updateList();

            if (after != null)
            {
                after.run();
            }
        });
    }

    private void confirmFile(String name, FileChoice callback)
    {
        File folder = BBSRendering.getVideoFolder();
        File existing = ExportFiles.findExisting(folder, name, this.currentProfile);

        if (existing == null)
        {
            callback.choose(name, false);

            return;
        }

        String copy = ExportFiles.uniqueName(folder, name, this.currentProfile);
        String copyFile = ExportFiles.target(folder, copy, this.currentProfile).getName();

        UIOverlay.addOverlay(this.getContext(), new UIExportExistsOverlayPanel(existing, copyFile, (overwrite) ->
        {
            callback.choose(overwrite ? name : copy, overwrite);
        }));
    }

    private void exportAudioOnly(VideoExportProfile profile, String filename, RenderJob job, Consumer<Boolean> after)
    {
        UIContext context = this.filmPanel != null ? this.filmPanel.getContext() : this.getContext();
        List<AudioClip> clips;
        int[] range;
        int duration;

        if (this.filmPanel != null)
        {
            duration = this.filmPanel.getData().camera.calculateDuration();
            clips = this.filmPanel.getData().camera.getClips(AudioClip.class);
            range = PanelVideoExportSession.resolveRange(this.filmPanel, profile, duration);
        }
        else
        {
            int[] inOut = this.target.getDeliverRange();

            duration = this.target.getDeliverDuration();
            clips = this.target.getDeliverAudio();
            range = new int[] {0, duration};

            if (profile.getRangeType() == VideoExportProfile.RangeType.CUSTOM)
            {
                range[0] = Math.max(0, profile.getCustomStartTick());
                range[1] = Math.max(range[0] + 1, profile.getCustomEndTick() > 0 ? profile.getCustomEndTick() : duration);
            }
            else if (profile.getRangeType() == VideoExportProfile.RangeType.IN_OUT && inOut != null)
            {
                range = inOut;
            }
        }

        if (clips.isEmpty())
        {
            this.finishAudioOnly(context, job, false, after, () -> context.notifyError(key("audio_only_empty")));

            return;
        }

        File folder = BBSRendering.getVideoFolder();
        String name = profile.isOverwrite() ? filename : ExportFiles.uniqueName(folder, filename, profile);
        File file = ExportFiles.target(folder, name, profile);

        if (job != null)
        {
            RenderQueue.setActiveJob(job);
            job.setStatus(RenderJob.Status.RENDERING);
        }

        context.notifyInfo(key("audio_only_started"));

        AudioOnlyExport.start(clips, duration, range[0], range[1], profile, file, (success) ->
        {
            this.finishAudioOnly(context, job, success, after, () ->
            {
                if (!success)
                {
                    context.notifyError(key("audio_only_failed"));

                    return;
                }

                BBSModClient.getVideoRecorder().playFinishEffects();

                if (job != null)
                {
                    context.notifySuccess(key("audio_only_done").format(file.getName()));

                    return;
                }

                String message = key("audio_only_done").format(file.getName()).get();

                if (BBSSettings.videoExportMinecraftSounds.get())
                {
                    message += "\n\n" + key("audio_only_minecraft").get();
                }

                UIOverlay.addOverlay(context, new UIMessageFolderOverlayPanel(UIKeys.GENERAL_SUCCESS, IKey.constant(message), file.getParentFile()));
            });
        });
    }

    private void finishAudioOnly(UIContext context, RenderJob job, boolean success, Consumer<Boolean> after, Runnable notice)
    {
        if (job != null)
        {
            job.setStatus(success ? RenderJob.Status.COMPLETED : RenderJob.Status.FAILED);

            if (RenderQueue.getActiveJob() == job)
            {
                RenderQueue.setActiveJob(null);
            }

            this.jobList.updateList();
        }

        if (context != null)
        {
            notice.run();
        }

        if (after != null)
        {
            after.accept(success);
        }
    }

    private void onQueueUpdated()
    {
        this.jobList.updateList();
    }

    private void startQueueRender()
    {
        this.syncUIToProfile();

        if (!this.currentProfile.isExportVideo() && !this.currentProfile.isExportAudio())
        {
            mchorse.bbs_mod.utils.VideoRecorder.sendChatMessage("§c[Deliver] En az bir akış (Video veya Ses) seçilmeli!");
            return;
        }

        if (RenderQueue.getJobs().isEmpty())
        {
            this.addCurrentToQueue(this::processQueue);

            return;
        }

        this.processQueue();
    }

    private void processQueue()
    {
        RenderQueue.setProcessingQueue(true);
        this.close();

        this.processNextQueueJob();
    }

    public void processNextQueueJob()
    {
        RenderJob job = RenderQueue.getNextPendingJob();
        if (job == null)
        {
            RenderQueue.setProcessingQueue(false);
            return;
        }

        boolean isCatalystJob = (job.getFilmId() != null && job.getFilmId().startsWith("catalyst:")) || this.catalystPanel != null;

        if (isCatalystJob && this.catalystPanel != null)
        {
            RenderQueue.setActiveJob(job);
            job.setStatus(RenderJob.Status.RENDERING);
            if (this.jobList != null)
            {
                this.jobList.updateList();
            }

            VideoExportProfile prof = job.getProfile();
            File folder = job.getOutputFolder();
            if (folder != null && !folder.exists()) folder.mkdirs();
            String jobName = prof.isOverwrite() ? job.getFilename() : ExportFiles.uniqueName(folder, job.getFilename(), prof);
            File targetOut = ExportFiles.target(folder, jobName, prof);

            this.catalystPanel.startExportFromProfile(prof, targetOut, job.getDuration(), job, () ->
            {
                if (RenderQueue.isProcessingQueue())
                {
                    this.processNextQueueJob();
                }
            });
            return;
        }

        boolean hasSource = this.filmPanel != null ? this.filmPanel.getData() != null : this.target != null;

        if (ExportFiles.isAudioOnly(job.getProfile()) && hasSource)
        {
            this.exportAudioOnly(job.getProfile(), job.getFilename(), job, (success) ->
            {
                if (RenderQueue.isProcessingQueue())
                {
                    this.processNextQueueJob();
                }
            });

            return;
        }

        if (this.filmPanel == null && this.target != null)
        {
            RenderQueue.setActiveJob(job);
            job.setStatus(RenderJob.Status.RENDERING);

            if (this.jobList != null)
            {
                this.jobList.updateList();
            }

            this.deliverToTarget(job.getProfile(), job.getFilename(), job, (cancelled) ->
            {
                if (RenderQueue.isProcessingQueue() && !cancelled)
                {
                    this.processNextQueueJob();
                }
            });

            return;
        }

        if (this.filmPanel == null)
        {
            RenderQueue.setProcessingQueue(false);
            return;
        }

        RenderQueue.setActiveJob(job);
        this.filmPanel.recorder.setJob(job);

        VideoExportProfile prof = job.getProfile();
        int width = prof.getWidth() > 0 ? prof.getWidth() : BBSRendering.getVideoWidth();
        int height = prof.getHeight() > 0 ? prof.getHeight() : BBSRendering.getVideoHeight();

        if (width % 2 != 0) width++;
        if (height % 2 != 0) height++;

        UIFilmPanel.applyExportSizeToBBS(width, height);
        final int finalQueueW = width;
        final int finalQueueH = height;
        BBSRendering.scheduleAfterNextExportFrame(() ->
        {
            try
            {
                this.filmPanel.recorder.setJob(job);
                this.filmPanel.recorder.setFinishedListener((cancelled) ->
                {
                    job.setStatus(cancelled ? RenderJob.Status.CANCELLED : RenderJob.Status.COMPLETED);
                    RenderJob active = RenderQueue.getActiveJob();
                    if (active == job)
                    {
                        RenderQueue.setActiveJob(null);
                    }
                    if (this.jobList != null)
                    {
                        this.jobList.updateList();
                    }
                    if (RenderQueue.isProcessingQueue() && !cancelled)
                    {
                        this.processNextQueueJob();
                    }
                });

                this.filmPanel.recorder.startRecording(
                    job.getDuration(),
                    BBSRendering.getTexture().id,
                    finalQueueW,
                    finalQueueH,
                    prof,
                    job.getFilename()
                );

                if (!this.filmPanel.recorder.isExporting())
                {
                    mchorse.bbs_mod.utils.VideoRecorder.sendChatMessage("§c[BBS] Render başlatılamadı: Kuyruk oturumu başlatılamadı!");
                    job.setStatus(RenderJob.Status.CANCELLED);
                    if (RenderQueue.getActiveJob() == job)
                    {
                        RenderQueue.setActiveJob(null);
                    }
                    if (RenderQueue.isProcessingQueue())
                    {
                        this.processNextQueueJob();
                    }
                }
            }
            catch (Throwable t)
            {
                t.printStackTrace();
                mchorse.bbs_mod.utils.VideoRecorder.sendChatMessage("§c[BBS] Render başlatılamadı: " + (t.getMessage() != null ? t.getMessage() : t.toString()));
                job.setStatus(RenderJob.Status.CANCELLED);
                if (RenderQueue.getActiveJob() == job)
                {
                    RenderQueue.setActiveJob(null);
                }
                if (RenderQueue.isProcessingQueue())
                {
                    this.processNextQueueJob();
                }
            }
        });
    }

    private static String safeName(String name)
    {
        String safe = name == null ? "" : name.replaceAll("[^a-zA-Z0-9._-]", "_");

        return safe.isEmpty() ? "export" : safe;
    }

    private void deliverToTarget(VideoExportProfile profile, String filename, RenderJob job, mchorse.bbs_mod.film.VideoExportSession.FinishedListener after)
    {
        int width = profile.getWidth() > 0 ? profile.getWidth() : BBSRendering.getVideoWidth();
        int height = profile.getHeight() > 0 ? profile.getHeight() : BBSRendering.getVideoHeight();

        if (width % 2 != 0) width++;
        if (height % 2 != 0) height++;

        boolean started;

        try
        {
            started = this.target.startDeliver(profile, filename, width, height, job, (cancelled) ->
            {
                RenderJob finished = job != null ? job : RenderQueue.getActiveJob();

                if (finished != null)
                {
                    finished.setStatus(cancelled ? RenderJob.Status.CANCELLED : RenderJob.Status.COMPLETED);
                }

                if (RenderQueue.getActiveJob() == finished)
                {
                    RenderQueue.setActiveJob(null);
                }

                if (this.jobList != null)
                {
                    this.jobList.updateList();
                }

                if (after != null)
                {
                    after.onFinished(cancelled);
                }
            });
        }
        catch (Throwable t)
        {
            t.printStackTrace();
            started = false;
        }

        if (!started)
        {
            mchorse.bbs_mod.utils.VideoRecorder.sendChatMessage("§c[BBS] Render başlatılamadı!");

            if (job != null)
            {
                job.setStatus(RenderJob.Status.CANCELLED);

                if (RenderQueue.getActiveJob() == job)
                {
                    RenderQueue.setActiveJob(null);
                }
            }

            if (RenderQueue.isProcessingQueue() && after != null)
            {
                after.onFinished(false);
            }
        }
    }

    private void startImmediateRender()
    {
        if (!this.checkOutputFolder())
        {
            return;
        }

        this.syncUIToProfile();

        if (!this.currentProfile.isExportVideo() && !this.currentProfile.isExportAudio())
        {
            mchorse.bbs_mod.utils.VideoRecorder.sendChatMessage("§c[Deliver] En az bir akış (Video veya Ses) seçilmeli!");
            return;
        }

        this.confirmFile(this.getExportName(), (name, overwrite) ->
        {
            this.currentProfile.setOverwrite(overwrite);
            this.renderImmediately(name);
        });
    }

    private String getExportName()
    {
        String name = this.filenameTextbox.getText().trim();

        if (!name.isEmpty())
        {
            return name;
        }

        if (this.catalystPanel != null)
        {
            CatalystComposition comp = this.catalystPanel.getActiveComposition();

            name = comp != null ? comp.name.replaceAll("[^a-zA-Z0-9._-]", "_") : "catalyst";
        }
        else if (this.filmPanel != null && this.filmPanel.getData() != null)
        {
            name = this.filmPanel.getData().getId();
        }
        else
        {
            name = this.target != null ? safeName(this.target.getDeliverName()) : "export";
        }

        return name + "_" + StringUtils.createTimestampFilename();
    }

    private void renderImmediately(String finalFilename)
    {
        boolean hasSource = this.filmPanel != null ? this.filmPanel.getData() != null : this.target != null;

        if (this.catalystPanel == null && hasSource && ExportFiles.isAudioOnly(this.currentProfile))
        {
            this.exportAudioOnly(this.currentProfile, finalFilename, null, null);
            this.close();

            return;
        }

        this.close();

        if (this.catalystPanel != null)
        {
            CatalystComposition comp = this.catalystPanel.getActiveComposition();
            int duration = comp != null ? Math.max(1, comp.duration) : 100;
            if (this.currentProfile.getRangeType() == VideoExportProfile.RangeType.CUSTOM && this.currentProfile.getCustomEndTick() > 0)
            {
                int start = this.currentProfile.getCustomStartTick();
                int end = this.currentProfile.getCustomEndTick();
                duration = Math.max(1, end - start);
            }

            File folder = BBSRendering.getVideoFolder();
            File targetOut = ExportFiles.target(folder, finalFilename, this.currentProfile);

            String compFilmId = comp != null ? "catalyst:" + comp.name : "Catalyst";
            RenderJob matchingJob = null;
            for (RenderJob j : RenderQueue.getJobs())
            {
                if (j.getStatus() == RenderJob.Status.PENDING)
                {
                    if (j.getFilename().equalsIgnoreCase(finalFilename)
                        || j.getTitle().equalsIgnoreCase(finalFilename)
                        || (j.getFilmId() != null && j.getFilmId().equals(compFilmId)))
                    {
                        matchingJob = j;
                        break;
                    }
                }
            }
            if (matchingJob != null)
            {
                matchingJob.setStatus(RenderJob.Status.RENDERING);
                RenderQueue.setActiveJob(matchingJob);
            }

            this.catalystPanel.startExportFromProfile(this.currentProfile, targetOut, duration, matchingJob, null);
            return;
        }

        if (this.filmPanel == null && this.target != null)
        {
            this.deliverToTarget(this.currentProfile, finalFilename, null, null);

            return;
        }

        if (this.filmPanel == null || this.filmPanel.getData() == null) return;

        int duration = this.filmPanel.getData().camera.calculateDuration();
        if (this.currentProfile.getRangeType() == VideoExportProfile.RangeType.CUSTOM && this.currentProfile.getCustomEndTick() > duration)
        {
            duration = this.currentProfile.getCustomEndTick();
        }
        final int finalDuration = duration;
        int width = this.currentProfile.getWidth() > 0 ? this.currentProfile.getWidth() : BBSRendering.getVideoWidth();
        int height = this.currentProfile.getHeight() > 0 ? this.currentProfile.getHeight() : BBSRendering.getVideoHeight();
        if (width % 2 != 0) width++;
        if (height % 2 != 0) height++;

        String currentFilmId = this.filmPanel.getData().getId();

        RenderJob matchingJob = null;
        for (RenderJob j : RenderQueue.getJobs())
        {
            if (j.getStatus() == RenderJob.Status.PENDING)
            {
                if (j.getFilename().equalsIgnoreCase(finalFilename)
                    || j.getTitle().equalsIgnoreCase(finalFilename)
                    || (j.getFilmId() != null && j.getFilmId().equals(currentFilmId)))
                {
                    matchingJob = j;
                    break;
                }
            }
        }
        if (matchingJob != null)
        {
            matchingJob.setStatus(RenderJob.Status.RENDERING);
            RenderQueue.setActiveJob(matchingJob);
            this.filmPanel.recorder.setJob(matchingJob);
        }

        UIFilmPanel.applyExportSizeToBBS(width, height);
        final int finalW = width;
        final int finalH = height;
        final RenderJob immediateJob = matchingJob;
        BBSRendering.scheduleAfterNextExportFrame(() ->
        {
            try
            {
                if (immediateJob != null)
                {
                    this.filmPanel.recorder.setJob(immediateJob);
                }

                this.filmPanel.recorder.setFinishedListener((cancelled) ->
                {
                    if (immediateJob != null)
                    {
                        immediateJob.setStatus(cancelled ? RenderJob.Status.CANCELLED : RenderJob.Status.COMPLETED);
                    }
                    RenderJob active = RenderQueue.getActiveJob();
                    if (active != null)
                    {
                        active.setStatus(cancelled ? RenderJob.Status.CANCELLED : RenderJob.Status.COMPLETED);
                        RenderQueue.setActiveJob(null);
                    }
                    if (this.jobList != null)
                    {
                        this.jobList.updateList();
                    }
                });

                this.filmPanel.recorder.startRecording(
                    finalDuration,
                    BBSRendering.getTexture().id,
                    finalW,
                    finalH,
                    this.currentProfile,
                    finalFilename
                );

                if (!this.filmPanel.recorder.isExporting())
                {
                    mchorse.bbs_mod.utils.VideoRecorder.sendChatMessage("§c[BBS] Render başlatılamadı: Oturum başlatılamadı (isExporting == false)!");
                    if (immediateJob != null)
                    {
                        immediateJob.setStatus(RenderJob.Status.CANCELLED);
                    }
                    if (RenderQueue.getActiveJob() != null)
                    {
                        RenderQueue.getActiveJob().setStatus(RenderJob.Status.CANCELLED);
                        RenderQueue.setActiveJob(null);
                    }
                }
            }
            catch (Throwable t)
            {
                t.printStackTrace();
                mchorse.bbs_mod.utils.VideoRecorder.sendChatMessage("§c[BBS] Render başlatılamadı: " + (t.getMessage() != null ? t.getMessage() : t.toString()));
                if (immediateJob != null)
                {
                    immediateJob.setStatus(RenderJob.Status.CANCELLED);
                }
                if (RenderQueue.getActiveJob() != null)
                {
                    RenderQueue.getActiveJob().setStatus(RenderJob.Status.CANCELLED);
                    RenderQueue.setActiveJob(null);
                }
            }
        });
    }

    @Override
    public int getMinWidth()
    {
        return 440;
    }

    @Override
    public int getMinHeight()
    {
        return 400;
    }

    @Override
    public void resize()
    {
        int w = this.content.area.w;
        int h = this.content.area.h;

        int topH = 22;
        int presetW = Math.min(280, Math.max(160, w - 40));
        this.presetButton.relative(this.content).xy(6, 4).w(presetW).h(topH);
        this.savePreset.relative(this.content).xy(presetW + 10, 4).w(topH).h(topH);

        int leftW = Math.max(260, (int) (w * 0.55F));
        int rightW = w - leftW - 18;
        int mainY = topH + 12;
        int mainH = h - mainY - 6;

        int tabW = 75;
        this.tabVideo.relative(this.content).xy(6, mainY).w(tabW).h(20);
        this.tabAudio.relative(this.content).xy(6 + tabW + 2, mainY).w(tabW).h(20);
        this.tabFile.relative(this.content).xy(6 + (tabW + 2) * 2, mainY).w(tabW).h(20);

        this.settingsContainer.relative(this.content).xy(6, mainY + 24).w(leftW).h(mainH - 24);
        this.videoTabContent.relative(this.settingsContainer).w(1F).h(1F);
        this.audioTabContent.relative(this.settingsContainer).w(1F).h(1F);
        this.fileTabContent.relative(this.settingsContainer).w(1F).h(1F);

        this.queueContainer.relative(this.content).xy(leftW + 12, mainY).w(rightW).h(mainH);
        this.topQueueRow.relative(this.queueContainer).xy(0, 0).w(1F).h(20);
        this.addToQueueButton.relative(this.queueContainer).xy(0, 24).w(1F).h(22);
        this.jobList.relative(this.queueContainer).xy(0, 50).w(1F).h(1F, -104);
        this.renderNowButton.relative(this.queueContainer).x(0).y(1F, -48).w(1F).h(22);
        this.renderAllButton.relative(this.queueContainer).x(0).y(1F, -24).w(1F).h(22);

        super.resize();
    }

    @Override
    public void render(UIContext context)
    {
        int activeCol = BBSSettings.primaryColor.get();
        int normCol = Colors.LIGHTEST_GRAY;
        this.tabVideo.textColor = this.currentTab == 0 ? activeCol : normCol;
        this.tabAudio.textColor = this.currentTab == 1 ? activeCol : normCol;
        this.tabFile.textColor = this.currentTab == 2 ? activeCol : normCol;

        int divX = this.settingsContainer.area.ex() + 4;
        context.batcher.box(divX, this.settingsContainer.area.y, divX + 1, this.settingsContainer.area.ey(), Colors.A25 | Colors.GRAY);

        super.render(context);
    }

    private interface FileChoice
    {
        void choose(String name, boolean overwrite);
    }
}
