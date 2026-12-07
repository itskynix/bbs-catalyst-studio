package mchorse.bbs_mod.audio;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.wav.WaveWriter;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AudioRenderer
{
    private static final float WAVEFORM_PAST_BRIGHTNESS = 0.45F;
    private static final int WAVEFORM_PLAYHEAD_COLOR = 0xff57f52a;

    public static void renderPreviewCombined(Batcher2D batcher, List<AudioClip> clips, float tick, int x, int y, int w, int h, int sw, int sh)
    {
        int dimColor = waveformDimColor();

        drawWaveformPanelChrome(batcher, x, y, w, h);

        int innerX = x + 2;
        int innerY = y + 2;
        int innerW = w - 4;
        int half = w / 2;
        int centerX = x + half;

        int pps = resolveWaveformPixelsPerSecond(clips);

        float duration = w / (float) pps;
        float windowTicks = duration * 20F;
        float visibleStart = tick - windowTicks / 2F;
        float visibleEnd = tick + windowTicks / 2F;

        batcher.clip(innerX, innerY, innerW, h - 4, sw, sh);

        for (AudioClip clip : clips)
        {
            SoundBuffer audio = BBSModClient.getSounds().get(clip.audio.get(), true);

            if (audio == null || audio.getWaveform() == null)
            {
                continue;
            }

            Waveform wave = audio.getWaveform();
            int clipDurTicks = Math.min((int) (wave.getDuration() * 20), clip.duration.get());
            float clipStart = clip.tick.get();
            float clipEnd = clipStart + clipDurTicks;

            float s1 = Math.max(visibleStart, clipStart);
            float s2 = Math.min(visibleEnd, clipEnd);

            if (s1 >= s2)
            {
                continue;
            }

            float rel1 = half + (s1 - tick) * w / (duration * 20F);
            float rel2 = half + (s2 - tick) * w / (duration * 20F);

            int drawX1 = x + (int) rel1;
            int drawX2 = x + (int) Math.ceil(rel2);

            drawX1 = Math.max(innerX, drawX1);
            drawX2 = Math.min(innerX + innerW, Math.max(drawX1 + 1, drawX2));

            float a1 = TimeUtils.toSeconds(s1 - clip.tick.get() + clip.offset.get());
            float a2 = TimeUtils.toSeconds(s2 - clip.tick.get() + clip.offset.get());
            float aCenter = TimeUtils.toSeconds(tick - clip.tick.get() + clip.offset.get());

            float maxA = wave.getDuration();
            a1 = Math.max(0F, Math.min(maxA, a1));
            a2 = Math.max(0F, Math.min(maxA, a2));
            aCenter = Math.max(0F, Math.min(maxA, aCenter));

            if (a2 <= a1)
            {
                continue;
            }

            if (drawX2 <= centerX)
            {
                wave.render(batcher, dimColor, drawX1, y, drawX2 - drawX1, h, a1, a2);
            }
            else if (drawX1 >= centerX)
            {
                wave.render(batcher, Colors.WHITE, drawX1, y, drawX2 - drawX1, h, a1, a2);
            }
            else
            {
                wave.render(batcher, dimColor, drawX1, y, centerX - drawX1, h, a1, aCenter);
                wave.render(batcher, Colors.WHITE, centerX, y, drawX2 - centerX, h, aCenter, a2);
            }
        }

        batcher.unclip(sw, sh);

        drawWaveformPlayhead(batcher, x, y, w, h);

        ActiveAudioAtTick active = findActiveAudioAtTick(clips, tick);

        if (BBSSettings.audioWaveformFilename.get() && active != null && active.buffer != null)
        {
            batcher.textCard(active.buffer.getId().toString(), x + 8, y + h / 2 - 4, 0xffffff, 0x99000000);
        }

        if (BBSSettings.audioWaveformTime.get())
        {
            float playback = active != null
                ? TimeUtils.toSeconds(tick - active.clip.tick.get() + active.clip.offset.get())
                : TimeUtils.toSeconds(tick);

            drawWaveformTimeLabel(batcher, tick, playback, x, y, w, h);
        }
    }

    private static int waveformDimColor()
    {
        return Colors.COLOR.set(WAVEFORM_PAST_BRIGHTNESS, WAVEFORM_PAST_BRIGHTNESS, WAVEFORM_PAST_BRIGHTNESS, 1F).getARGBColor();
    }

    private static int resolveWaveformPixelsPerSecond(List<AudioClip> clips)
    {
        for (AudioClip clip : clips)
        {
            SoundBuffer audio = BBSModClient.getSounds().get(clip.audio.get(), true);

            if (audio != null && audio.getWaveform() != null)
            {
                int pps = audio.getWaveform().getPixelsPerSecond();

                if (pps > 0)
                {
                    return pps;
                }
            }
        }

        return BBSSettings.audioWaveformDensity.get();
    }

    private static void drawWaveformPlayhead(Batcher2D batcher, int x, int y, int w, int h)
    {
        int half = w / 2;

        batcher.box(x + half, y + 1, x + half + 1, y + h - 1, WAVEFORM_PLAYHEAD_COLOR);
    }

    private static String formatWaveformTickLabel(float tick, float playbackSeconds)
    {
        int milliseconds = (int) (tick % 20 == 0 ? 0 : tick % 20 * 5D);

        return tick + "t (" + (int) playbackSeconds + "." + StringUtils.leftPad(String.valueOf(milliseconds), 2, "0") + "s)";
    }

    private static void drawWaveformTimeLabel(Batcher2D batcher, float tick, float playbackSeconds, int x, int y, int w, int h)
    {
        FontRenderer fontRenderer = batcher.getFont();
        String tickLabel = formatWaveformTickLabel(tick, playbackSeconds);

        batcher.textCard(tickLabel, x + w - 8 - fontRenderer.getWidth(tickLabel), y + h / 2 - 4, 0xffffff, 0x99000000);
    }

    private static ActiveAudioAtTick findActiveAudioAtTick(List<AudioClip> clips, float tick)
    {
        int t = (int) tick;

        for (AudioClip clip : clips)
        {
            if (clip.isInside(t))
            {
                SoundBuffer buffer = BBSModClient.getSounds().get(clip.audio.get(), true);

                return new ActiveAudioAtTick(clip, buffer);
            }
        }

        return null;
    }

    private record ActiveAudioAtTick(AudioClip clip, SoundBuffer buffer)
    {}

    private static void drawWaveformPanelChrome(Batcher2D batcher, int x, int y, int w, int h)
    {
        batcher.gradientVBox(x + 2, y + 2, x + w - 2, y + h, 0, Colors.A50);
        batcher.box(x + 1, y, x + 2, y + h, 0xaaffffff);
        batcher.box(x + w - 2, y, x + w - 1, y + h, 0xaaffffff);
        batcher.box(x, y + h - 1, x + w, y + h, 0xffffffff);
    }

    public static void renderAll(Batcher2D batcher, List<AudioClip> clips, float tick, int x, int y, int w, int h, int sw, int sh)
    {
        for (AudioClip clip : clips)
        {
            SoundBuffer audio = BBSModClient.getSounds().get(clip.audio.get(), true);

            if (audio != null && audio.getWaveform() != null && clip.isInside((int) tick))
            {
                renderWaveform(batcher, audio, clip, tick, x, y, w, h, sw, sh);

                y += h + 8;
            }
        }
    }

    public static void renderWaveform(Batcher2D batcher, SoundBuffer audio, AudioClip clip, float tick, int x, int y, int w, int h, int sw, int sh)
    {
        int half = w / 2;

        drawWaveformPanelChrome(batcher, x, y, w, h);

        batcher.clip(x + 2, y + 2, w - 4, h - 4, sw, sh);

        Waveform wave = audio.getWaveform();

        float duration = w / (float) wave.getPixelsPerSecond();
        float playback = TimeUtils.toSeconds(tick - clip.tick.get() + clip.offset.get());
        int offset = (int) (playback * wave.getPixelsPerSecond());
        int waveW = wave.getWidth();

        int runningOffset = waveW - offset;

        if (runningOffset > 0)
        {
            wave.render(batcher, Colors.WHITE, x + half, y, half, h, playback, playback + duration / 2);
        }

        if (offset > 0)
        {
            wave.render(batcher, waveformDimColor(), x, y, half, h, playback - duration / 2, playback);
        }

        batcher.unclip(sw, sh);

        drawWaveformPlayhead(batcher, x, y, w, h);

        if (BBSSettings.audioWaveformFilename.get())
        {
            batcher.textCard(audio.getId().toString(), x + 8, y + h / 2 - 4, 0xffffff, 0x99000000);
        }

        if (BBSSettings.audioWaveformTime.get())
        {
            drawWaveformTimeLabel(batcher, tick, playback, x, y, w, h);
        }
    }

    public static float softClip(float x)
    {
        if (Float.isNaN(x))
        {
            return 0.0F;
        }

        float threshold = 0.85F;

        if (x > threshold)
        {
            return threshold + (1.0F - threshold) * (float) Math.tanh((x - threshold) / (1.0F - threshold));
        }
        else if (x < -threshold)
        {
            return -threshold - (1.0F - threshold) * (float) Math.tanh((-x - threshold) / (1.0F - threshold));
        }

        return x;
    }

    public static boolean renderAudio(File file, List<AudioClip> clips, int totalDuration, int sampleRate, float from, float to)
    {
        float total = totalDuration / 20F;
        int totalFrames = (int) Math.ceil(total * (double) sampleRate);

        if (totalFrames <= 0 || sampleRate <= 0)
        {
            return false;
        }

        Map<mchorse.bbs_mod.resources.Link, Wave> cache = new HashMap<>();
        Map<AudioClip, Wave> map = new HashMap<>();

        for (AudioClip clip : clips)
        {
            if (!clip.enabled.get() || clip.audio.get() == null)
            {
                continue;
            }

            mchorse.bbs_mod.resources.Link link = clip.audio.get();

            try
            {
                Wave wave;

                if (cache.containsKey(link))
                {
                    wave = cache.get(link);
                }
                else
                {
                    wave = prepareWave(AudioReader.read(BBSMod.getProvider(), link));

                    cache.put(link, wave);
                }

                if (wave != null)
                {
                    map.put(clip, wave);
                }
            }
            catch (Exception e)
            {
                e.printStackTrace();
                cache.put(link, null);
            }
        }

        if (map.isEmpty())
        {
            return false;
        }

        int outStart = 0;
        int outEnd = totalFrames;

        if (from != to && from >= 0F && to >= 0F)
        {
            float a = Math.min(from, to);
            float b = Math.max(from, to);

            outStart = (int) Math.max(0L, Math.min(totalFrames, Math.round(a * (double) sampleRate)));
            outEnd = (int) Math.max(outStart, Math.min(totalFrames, Math.round(b * (double) sampleRate)));
        }

        int length = outEnd - outStart;
        float[] mixLeft = new float[length];
        float[] mixRight = new float[length];

        for (AudioClip clip : clips)
        {
            Wave wave = map.get(clip);

            if (wave == null)
            {
                continue;
            }

            try
            {
                mixClip(clip, clips, wave, mixLeft, mixRight, outStart, outEnd, sampleRate);
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }
        }

        float maxPeak = 0.0F;

        for (int i = 0; i < length; i++)
        {
            maxPeak = Math.max(maxPeak, Math.max(Math.abs(mixLeft[i]), Math.abs(mixRight[i])));
        }

        float globalScale = maxPeak > 1.25F ? 1.25F / maxPeak : 1.0F;
        byte[] bytes = new byte[length * 4];

        for (int i = 0; i < length; i++)
        {
            float l = softClip(mixLeft[i] * globalScale);
            float r = softClip(mixRight[i] * globalScale);

            short sL = (short) Math.max(-32768, Math.min(32767, Math.round(l * 32767.0F)));
            short sR = (short) Math.max(-32768, Math.min(32767, Math.round(r * 32767.0F)));

            int idx = i * 4;

            bytes[idx] = (byte) (sL & 0xFF);
            bytes[idx + 1] = (byte) ((sL >> 8) & 0xFF);
            bytes[idx + 2] = (byte) (sR & 0xFF);
            bytes[idx + 3] = (byte) ((sR >> 8) & 0xFF);
        }

        try
        {
            WaveWriter.write(file, new Wave(1, 2, sampleRate, sampleRate * 4, 4, 16, bytes));

            return true;
        }
        catch (IOException e)
        {
            e.printStackTrace();
        }

        return false;
    }

    private static Wave prepareWave(Wave wave)
    {
        if (wave == null || wave.data == null || wave.data.length == 0 || wave.sampleRate <= 0)
        {
            return null;
        }

        if (wave.bitsPerSample != 16 || wave.audioFormat != 1)
        {
            wave = wave.convertTo16();
        }

        if (wave.numChannels > 2)
        {
            wave = wave.downmixToStereo();
        }

        return wave.numChannels < 1 || wave.data.length == 0 ? null : wave;
    }

    private static void mixClip(AudioClip clip, List<AudioClip> clips, Wave wave, float[] mixLeft, float[] mixRight, int outStart, int outEnd, int sampleRate)
    {
        float offsetSeconds = TimeUtils.toSeconds(clip.tick.get());
        float shiftSeconds = TimeUtils.toSeconds(clip.offset.get());
        float durationSeconds = TimeUtils.toSeconds(clip.duration.get());

        int destStart = (int) Math.round(offsetSeconds * (double) sampleRate);
        int destEnd = (int) Math.round((offsetSeconds + durationSeconds) * (double) sampleRate);
        int first = Math.max(Math.max(0, destStart), outStart);
        int last = Math.min(destEnd, outEnd);

        if (first >= last)
        {
            return;
        }

        int channels = wave.numChannels;
        int srcFrames = wave.data.length / (channels * 2);
        double step = wave.sampleRate / (double) sampleRate;
        double srcStart = shiftSeconds * (double) wave.sampleRate;

        float vol = Math.max(0.0F, clip.volume.get());
        float pan = Math.max(-1.0F, Math.min(1.0F, clip.pan.get()));
        float gainL = vol * (pan <= 0.0F ? 1.0F : 1.0F - pan);
        float gainR = vol * (pan >= 0.0F ? 1.0F : 1.0F + pan);
        byte[] data = wave.data;

        float fade = 1F;

        for (int frame = first; frame < last; frame++)
        {
            double srcPos = srcStart + (frame - destStart) * step;

            if (srcPos < 0D)
            {
                continue;
            }

            int s0 = (int) srcPos;

            if (s0 >= srcFrames)
            {
                break;
            }

            int s1 = Math.min(s0 + 1, srcFrames - 1);
            float frac = (float) (srcPos - s0);
            float left = sample(data, (s0 * channels) * 2, (s1 * channels) * 2, frac);
            float right = channels >= 2 ? sample(data, (s0 * channels + 1) * 2, (s1 * channels + 1) * 2, frac) : left;
            int index = frame - outStart;

            if (((frame - first) & 63) == 0)
            {
                fade = clip.getGain(clips, clip.tick.get() + (frame - destStart) * 20F / sampleRate);
            }

            mixLeft[index] += left * gainL * fade;
            mixRight[index] += right * gainR * fade;
        }
    }

    private static float sample(byte[] data, int offset0, int offset1, float frac)
    {
        float a = (short) ((data[offset0] & 0xFF) | (data[offset0 + 1] << 8));
        float b = (short) ((data[offset1] & 0xFF) | (data[offset1 + 1] << 8));

        return (a + (b - a) * frac) / 32768F;
    }
}
