package mchorse.bbs_mod.camera.export;

import mchorse.bbs_mod.l10n.L10n;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class ExportPresets
{
    private static final Map<ExportPresetGroup, List<VideoExportProfile>> GROUPS = new EnumMap<>(ExportPresetGroup.class);
    private static final List<VideoExportProfile> ALL = new ArrayList<>();

    static
    {
        for (ExportPresetGroup group : ExportPresetGroup.values())
        {
            GROUPS.put(group, new ArrayList<>());
        }

        setupYouTube();
        setupSocial();
        setupCinema();
        setupEditing();
        setupSmall();
        setupPreview();
        setupAudio();
        setupFrames();
    }

    private static void setupYouTube()
    {
        add(ExportPresetGroup.YOUTUBE, video("youtube_1080p", "YouTube 1080p", ExportFormat.MP4, VideoCodec.H264, 1920, 1080, 60, 18, EncoderPreset.MEDIUM));
        add(ExportPresetGroup.YOUTUBE, video("youtube_1440p", "YouTube 2K", ExportFormat.MP4, VideoCodec.H265, 2560, 1440, 60, 17, EncoderPreset.SLOW));
        add(ExportPresetGroup.YOUTUBE, video("youtube_4k", "YouTube 4K", ExportFormat.MP4, VideoCodec.H265, 3840, 2160, 60, 18, EncoderPreset.MEDIUM));
        add(ExportPresetGroup.YOUTUBE, video("youtube_4k_30", "YouTube 4K, 30 FPS", ExportFormat.MP4, VideoCodec.H265, 3840, 2160, 30, 18, EncoderPreset.MEDIUM));
    }

    private static void setupSocial()
    {
        add(ExportPresetGroup.SOCIAL, video("vertical_1080p", "Shorts, Reels and TikTok", ExportFormat.MP4, VideoCodec.H264, 1080, 1920, 60, 18, EncoderPreset.MEDIUM));
        add(ExportPresetGroup.SOCIAL, video("vertical_1440p", "Vertical 2K", ExportFormat.MP4, VideoCodec.H265, 1440, 2560, 60, 17, EncoderPreset.SLOW));
        add(ExportPresetGroup.SOCIAL, video("instagram_portrait", "Instagram post 4:5", ExportFormat.MP4, VideoCodec.H264, 1080, 1350, 30, 18, EncoderPreset.MEDIUM));
        add(ExportPresetGroup.SOCIAL, video("instagram_square", "Instagram square", ExportFormat.MP4, VideoCodec.H264, 1080, 1080, 30, 18, EncoderPreset.MEDIUM));

        VideoExportProfile x = video("x_1080p", "X post", ExportFormat.MP4, VideoCodec.H264, 1920, 1080, 30, 18, EncoderPreset.MEDIUM);

        x.setRateControl(RateControl.VBR);
        x.setBitrate(12000);
        x.setAudioBitrate(192);
        add(ExportPresetGroup.SOCIAL, x);
    }

    private static void setupCinema()
    {
        add(ExportPresetGroup.CINEMA, video("cinema_1080p", "Cinema 1080p", ExportFormat.MP4, VideoCodec.H265, 1920, 1080, 24, 16, EncoderPreset.SLOW));
        add(ExportPresetGroup.CINEMA, video("cinema_4k", "Cinema 4K", ExportFormat.MP4, VideoCodec.H265, 3840, 2160, 24, 16, EncoderPreset.SLOW));
        add(ExportPresetGroup.CINEMA, video("cinema_scope_2k", "Widescreen 2.39:1 2K", ExportFormat.MP4, VideoCodec.H265, 2560, 1072, 24, 16, EncoderPreset.SLOW));
        add(ExportPresetGroup.CINEMA, video("cinema_scope_4k", "Widescreen 2.39:1 4K", ExportFormat.MP4, VideoCodec.H265, 3840, 1608, 24, 16, EncoderPreset.SLOW));

        VideoExportProfile av1 = video("av1_cinematic", "AV1 cinema", ExportFormat.MKV, VideoCodec.AV1, 0, 0, 0, 22, EncoderPreset.MEDIUM);

        av1.setHardwareEncoder(HardwareEncoder.CPU);
        av1.setAudioCodec(AudioCodec.OPUS);
        av1.setAudioBitrate(192);
        add(ExportPresetGroup.CINEMA, av1);
    }

    private static void setupEditing()
    {
        VideoExportProfile prores = video("prores_master", "ProRes 422 HQ", ExportFormat.MOV, VideoCodec.PRORES, 0, 0, 0, 18, EncoderPreset.MEDIUM);

        prores.setRateControl(RateControl.LOSSLESS);
        prores.setPixelFormat("yuv422p10le");
        prores.setAudioCodec(AudioCodec.PCM_16);
        add(ExportPresetGroup.EDITING, prores);

        VideoExportProfile edit = video("edit_h264", "H.264 for editing", ExportFormat.MOV, VideoCodec.H264, 0, 0, 0, 12, EncoderPreset.SLOW);

        edit.setAudioCodec(AudioCodec.PCM_16);
        add(ExportPresetGroup.EDITING, edit);

        VideoExportProfile deep = video("hevc_10bit", "10 bit H.265", ExportFormat.MP4, VideoCodec.H265, 0, 0, 0, 14, EncoderPreset.SLOW);

        deep.setPixelFormat("yuv420p10le");
        add(ExportPresetGroup.EDITING, deep);

        VideoExportProfile lossless = video("lossless_archive", "Lossless archive", ExportFormat.MKV, VideoCodec.H264, 0, 0, 0, 0, EncoderPreset.ULTRAFAST);

        lossless.setHardwareEncoder(HardwareEncoder.CPU);
        lossless.setRateControl(RateControl.LOSSLESS);
        lossless.setPixelFormat("yuv444p");
        lossless.setAudioCodec(AudioCodec.PCM_16);
        add(ExportPresetGroup.EDITING, lossless);

        add(ExportPresetGroup.EDITING, video("slow_motion", "Slow motion source", ExportFormat.MP4, VideoCodec.H265, 1920, 1080, 120, 16, EncoderPreset.MEDIUM));

        VideoExportProfile silent = video("silent_video", "Video without sound", ExportFormat.MP4, VideoCodec.H265, 0, 0, 0, 17, EncoderPreset.SLOW);

        silent.setExportAudio(false);
        add(ExportPresetGroup.EDITING, silent);
    }

    private static void setupSmall()
    {
        add(ExportPresetGroup.SMALL, sized("discord_web", "Discord 720p", 1280, 720, 3000));
        add(ExportPresetGroup.SMALL, sized("discord_long", "Discord 480p", 854, 480, 1200));
        add(ExportPresetGroup.SMALL, video("compact_1080p", "Compact 1080p", ExportFormat.MP4, VideoCodec.H265, 1920, 1080, 30, 28, EncoderPreset.SLOW));

        VideoExportProfile webm = video("webm_web", "WebM for websites", ExportFormat.WEBM, VideoCodec.VP9, 1280, 720, 30, 32, EncoderPreset.MEDIUM);

        webm.setHardwareEncoder(HardwareEncoder.CPU);
        webm.setAudioCodec(AudioCodec.OPUS);
        webm.setAudioBitrate(128);
        add(ExportPresetGroup.SMALL, webm);
    }

    private static void setupPreview()
    {
        add(ExportPresetGroup.PREVIEW, video("preview_720p", "Quick preview", ExportFormat.MP4, VideoCodec.H264, 1280, 720, 30, 26, EncoderPreset.ULTRAFAST));
        add(ExportPresetGroup.PREVIEW, video("preview_540p", "Rough draft", ExportFormat.MP4, VideoCodec.H264, 960, 540, 20, 30, EncoderPreset.ULTRAFAST));
    }

    private static void setupAudio()
    {
        add(ExportPresetGroup.AUDIO, audio("audio_wav", "WAV", AudioCodec.PCM_16, 320));
        add(ExportPresetGroup.AUDIO, audio("audio_mp3", "MP3", AudioCodec.MP3, 320));
        add(ExportPresetGroup.AUDIO, audio("audio_aac", "AAC", AudioCodec.AAC, 256));
        add(ExportPresetGroup.AUDIO, audio("audio_opus", "Opus", AudioCodec.OPUS, 128));
    }

    private static void setupFrames()
    {
        add(ExportPresetGroup.FRAMES, gif("hq_gif", "High quality GIF", 640, 360, 24, 256, "sierra2_4a"));
        add(ExportPresetGroup.FRAMES, gif("small_gif", "Small GIF", 480, 270, 15, 128, "bayer"));

        VideoExportProfile png = new VideoExportProfile("png_sequence", "PNG sequence", "");

        png.setFormat(ExportFormat.PNG_SEQUENCE);
        png.setAudioCodec(AudioCodec.NONE);
        add(ExportPresetGroup.FRAMES, png);
    }

    private static VideoExportProfile video(String id, String name, ExportFormat format, VideoCodec codec, int width, int height, int fps, int quality, EncoderPreset preset)
    {
        VideoExportProfile profile = new VideoExportProfile(id, name, "");

        profile.setFormat(format);
        profile.setCodec(codec);
        profile.setWidth(width);
        profile.setHeight(height);
        profile.setFrameRate(fps);
        profile.setQuality(quality);
        profile.setPreset(preset);

        return profile;
    }

    private static VideoExportProfile sized(String id, String name, int width, int height, int bitrate)
    {
        VideoExportProfile profile = video(id, name, ExportFormat.MP4, VideoCodec.H264, width, height, 30, 24, EncoderPreset.MEDIUM);

        profile.setHardwareEncoder(HardwareEncoder.CPU);
        profile.setRateControl(RateControl.CBR);
        profile.setBitrate(bitrate);
        profile.setAudioBitrate(192);

        return profile;
    }

    private static VideoExportProfile audio(String id, String name, AudioCodec codec, int bitrate)
    {
        VideoExportProfile profile = new VideoExportProfile(id, name, "");

        profile.setExportVideo(false);
        profile.setAudioCodec(codec);
        profile.setAudioBitrate(bitrate);

        return profile;
    }

    private static VideoExportProfile gif(String id, String name, int width, int height, int fps, int colors, String dither)
    {
        VideoExportProfile profile = video(id, name, ExportFormat.GIF, VideoCodec.GIF, width, height, fps, 18, EncoderPreset.FAST);

        profile.setGifFps(fps);
        profile.setGifMaxColors(colors);
        profile.setGifDither(dither);

        return profile;
    }

    private static void add(ExportPresetGroup group, VideoExportProfile profile)
    {
        GROUPS.get(group).add(profile);
        ALL.add(profile);
    }

    public static List<VideoExportProfile> getAll()
    {
        return Collections.unmodifiableList(ALL);
    }

    public static List<VideoExportProfile> get(ExportPresetGroup group)
    {
        return Collections.unmodifiableList(GROUPS.get(group));
    }

    public static boolean isBuiltIn(String id)
    {
        for (VideoExportProfile profile : ALL)
        {
            if (profile.getId().equals(id))
            {
                return true;
            }
        }

        return false;
    }

    public static String getTitle(VideoExportProfile profile)
    {
        return isBuiltIn(profile.getId()) ? L10n.lang("bbs.ui.deliver.presets." + profile.getId(), profile.getName()).get() : profile.getName();
    }

    public static String getInfo(VideoExportProfile profile)
    {
        return isBuiltIn(profile.getId()) ? L10n.lang("bbs.ui.deliver.presets." + profile.getId() + "_info", "").get() : "";
    }
}
