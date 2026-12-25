package mchorse.bbs_mod.camera.export;

import mchorse.bbs_mod.data.types.MapType;

import java.util.List;

public class VideoExportProfile
{
    private String id;
    private String name;
    private String description;

    private ExportFormat format = ExportFormat.MP4;
    private VideoCodec codec = VideoCodec.H264;
    private HardwareEncoder hardwareEncoder = HardwareEncoder.AUTO;

    private int width = 0;
    private int height = 0;
    private double frameRate = 0;

    private RateControl rateControl = RateControl.CRF;
    private int quality = 18;
    private int bitrate = 20000;
    private EncoderPreset preset = EncoderPreset.FAST;
    private String pixelFormat = "yuv420p";

    private AudioCodec audioCodec = AudioCodec.AAC;
    private int audioBitrate = 320;

    private boolean exportVideo = true;
    private boolean exportAudio = true;
    private boolean overwrite;

    private int gifFps = 24;
    private String gifDither = "sierra2_4a";
    private int gifMaxColors = 256;

    public enum RangeType
    {
        ENTIRE("Entire Film"),
        IN_OUT("In/Out Range"),
        CUSTOM("Custom Range");

        private final String label;

        RangeType(String label)
        {
            this.label = label;
        }

        public String getLabel()
        {
            return this.label;
        }

        public static RangeType fromId(String id)
        {
            if (id != null)
            {
                for (RangeType r : values())
                {
                    if (r.name().equalsIgnoreCase(id)) return r;
                }
            }
            return ENTIRE;
        }
    }

    private RangeType rangeType = RangeType.ENTIRE;
    private int customStartTick = 0;
    private int customEndTick = 0;

    private String customArguments = "";

    public VideoExportProfile(String id, String name, String description)
    {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    public VideoExportProfile copy()
    {
        VideoExportProfile copy = new VideoExportProfile(this.id, this.name, this.description);

        copy.format = this.format;
        copy.codec = this.codec;
        copy.hardwareEncoder = this.hardwareEncoder;
        copy.width = this.width;
        copy.height = this.height;
        copy.frameRate = this.frameRate;
        copy.rateControl = this.rateControl;
        copy.quality = this.quality;
        copy.bitrate = this.bitrate;
        copy.preset = this.preset;
        copy.pixelFormat = this.pixelFormat;
        copy.audioCodec = this.audioCodec;
        copy.audioBitrate = this.audioBitrate;
        copy.exportVideo = this.exportVideo;
        copy.exportAudio = this.exportAudio;
        copy.overwrite = this.overwrite;
        copy.gifFps = this.gifFps;
        copy.gifDither = this.gifDither;
        copy.gifMaxColors = this.gifMaxColors;
        copy.customArguments = this.customArguments;
        copy.rangeType = this.rangeType;
        copy.customStartTick = this.customStartTick;
        copy.customEndTick = this.customEndTick;

        return copy;
    }

    public String getId()
    {
        return this.id;
    }

    public void setId(String id)
    {
        this.id = id;
    }

    public String getName()
    {
        return this.name;
    }

    public void setName(String name)
    {
        this.name = name;
    }

    public String getDescription()
    {
        return this.description;
    }

    public void setDescription(String description)
    {
        this.description = description;
    }

    public ExportFormat getFormat()
    {
        return this.format;
    }

    public void setFormat(ExportFormat format)
    {
        this.format = format;

        if (!format.supportsCodec(this.codec))
        {
            this.codec = format.getDefaultCodec();
        }

        if (!format.isAudioSupported())
        {
            this.audioCodec = AudioCodec.NONE;
        }
        else if (this.audioCodec == AudioCodec.NONE)
        {
            this.audioCodec = AudioCodec.AAC;
        }
    }

    public VideoCodec getCodec()
    {
        return this.codec;
    }

    public void setCodec(VideoCodec codec)
    {
        this.codec = codec;
    }

    public HardwareEncoder getHardwareEncoder()
    {
        return this.hardwareEncoder;
    }

    public void setHardwareEncoder(HardwareEncoder hardwareEncoder)
    {
        this.hardwareEncoder = hardwareEncoder;
    }

    public int getWidth()
    {
        return this.width;
    }

    public void setWidth(int width)
    {
        this.width = width;
    }

    public int getHeight()
    {
        return this.height;
    }

    public void setHeight(int height)
    {
        this.height = height;
    }

    public double getFrameRate()
    {
        return this.frameRate;
    }

    public void setFrameRate(double frameRate)
    {
        this.frameRate = frameRate;
    }

    public RateControl getRateControl()
    {
        return this.rateControl;
    }

    public void setRateControl(RateControl rateControl)
    {
        this.rateControl = rateControl;
    }

    public int getQuality()
    {
        return this.quality;
    }

    public void setQuality(int quality)
    {
        this.quality = Math.max(0, Math.min(51, quality));
    }

    public int getBitrate()
    {
        return this.bitrate;
    }

    public void setBitrate(int bitrate)
    {
        this.bitrate = Math.max(100, bitrate);
    }

    public EncoderPreset getPreset()
    {
        return this.preset;
    }

    public void setPreset(EncoderPreset preset)
    {
        this.preset = preset;
    }

    public String getPixelFormat()
    {
        return this.pixelFormat;
    }

    public void setPixelFormat(String pixelFormat)
    {
        this.pixelFormat = pixelFormat;
    }

    public AudioCodec getAudioCodec()
    {
        return this.audioCodec;
    }

    public void setAudioCodec(AudioCodec audioCodec)
    {
        this.audioCodec = audioCodec;
    }

    public int getAudioBitrate()
    {
        return this.audioBitrate;
    }

    public void setAudioBitrate(int audioBitrate)
    {
        this.audioBitrate = audioBitrate;
    }

    public int getGifFps()
    {
        return this.gifFps;
    }

    public void setGifFps(int gifFps)
    {
        this.gifFps = Math.max(1, Math.min(60, gifFps));
    }

    public String getGifDither()
    {
        return this.gifDither;
    }

    public void setGifDither(String gifDither)
    {
        this.gifDither = gifDither;
    }

    public int getGifMaxColors()
    {
        return this.gifMaxColors;
    }

    public void setGifMaxColors(int gifMaxColors)
    {
        this.gifMaxColors = Math.max(2, Math.min(256, gifMaxColors));
    }

    public String getCustomArguments()
    {
        return this.customArguments;
    }

    public void setCustomArguments(String customArguments)
    {
        this.customArguments = customArguments == null ? "" : customArguments;
    }

    public boolean isOverwrite()
    {
        return this.overwrite;
    }

    public void setOverwrite(boolean overwrite)
    {
        this.overwrite = overwrite;
    }

    public boolean isExportVideo()
    {
        return this.exportVideo;
    }

    public void setExportVideo(boolean exportVideo)
    {
        this.exportVideo = exportVideo;
    }

    public boolean isExportAudio()
    {
        return this.exportAudio;
    }

    public void setExportAudio(boolean exportAudio)
    {
        this.exportAudio = exportAudio;
    }

    public MapType toData()
    {
        MapType data = new MapType();

        data.putString("id", this.id);
        data.putString("name", this.name);
        data.putString("description", this.description);
        data.putString("format", this.format.getId());
        data.putString("codec", this.codec.getId());
        data.putString("hardwareEncoder", this.hardwareEncoder.getId());
        data.putInt("width", this.width);
        data.putInt("height", this.height);
        data.putDouble("frameRate", this.frameRate);
        data.putString("rateControl", this.rateControl.getId());
        data.putInt("quality", this.quality);
        data.putInt("bitrate", this.bitrate);
        data.putString("preset", this.preset.getId());
        data.putString("pixelFormat", this.pixelFormat);
        data.putString("audioCodec", this.audioCodec.getFfmpegCodec());
        data.putInt("audioBitrate", this.audioBitrate);
        data.putBool("exportVideo", this.exportVideo);
        data.putBool("exportAudio", this.exportAudio);
        data.putInt("gifFps", this.gifFps);
        data.putString("gifDither", this.gifDither);
        data.putInt("gifMaxColors", this.gifMaxColors);
        data.putString("customArguments", this.customArguments);
        data.putString("rangeType", this.getRangeType().name());
        data.putInt("customStartTick", this.customStartTick);
        data.putInt("customEndTick", this.customEndTick);

        return data;
    }

    public void fromData(MapType data)
    {
        if (data == null)
        {
            return;
        }

        if (data.has("id")) this.id = data.getString("id");
        if (data.has("name")) this.name = data.getString("name");
        if (data.has("description")) this.description = data.getString("description");
        if (data.has("format")) this.format = ExportFormat.fromId(data.getString("format"));
        if (data.has("codec")) this.codec = VideoCodec.fromId(data.getString("codec"));
        if (data.has("hardwareEncoder")) this.hardwareEncoder = HardwareEncoder.fromId(data.getString("hardwareEncoder"));
        if (data.has("width")) this.width = data.getInt("width");
        if (data.has("height")) this.height = data.getInt("height");
        if (data.has("frameRate")) this.frameRate = data.getDouble("frameRate");
        if (data.has("rateControl")) this.rateControl = RateControl.fromId(data.getString("rateControl"));
        if (data.has("quality")) this.quality = data.getInt("quality");
        if (data.has("bitrate")) this.bitrate = data.getInt("bitrate");
        if (data.has("preset")) this.preset = EncoderPreset.fromId(data.getString("preset"));
        if (data.has("pixelFormat")) this.pixelFormat = data.getString("pixelFormat");
        if (data.has("audioCodec")) this.audioCodec = AudioCodec.fromId(data.getString("audioCodec"));
        if (data.has("audioBitrate")) this.audioBitrate = data.getInt("audioBitrate");
        if (data.has("exportVideo")) this.exportVideo = data.getBool("exportVideo");
        if (data.has("exportAudio")) this.exportAudio = data.getBool("exportAudio");
        if (data.has("gifFps")) this.gifFps = data.getInt("gifFps");
        if (data.has("gifDither")) this.gifDither = data.getString("gifDither");
        if (data.has("gifMaxColors")) this.gifMaxColors = data.getInt("gifMaxColors");
        if (data.has("customArguments")) this.customArguments = data.getString("customArguments");
        if (data.has("rangeType")) this.rangeType = RangeType.fromId(data.getString("rangeType"));
        if (data.has("customStartTick")) this.customStartTick = data.getInt("customStartTick");
        if (data.has("customEndTick")) this.customEndTick = data.getInt("customEndTick");
    }

    public RangeType getRangeType()
    {
        return this.rangeType != null ? this.rangeType : RangeType.ENTIRE;
    }

    public void setRangeType(RangeType rangeType)
    {
        this.rangeType = rangeType != null ? rangeType : RangeType.ENTIRE;
    }

    public int getCustomStartTick()
    {
        return this.customStartTick;
    }

    public void setCustomStartTick(int customStartTick)
    {
        this.customStartTick = customStartTick;
    }

    public int getCustomEndTick()
    {
        return this.customEndTick;
    }

    public void setCustomEndTick(int customEndTick)
    {
        this.customEndTick = customEndTick;
    }

    public static List<VideoExportProfile> getBuiltInPresets()
    {
        return ExportPresets.getAll();
    }
}
