package mchorse.bbs_mod.audio.edit;

import mchorse.bbs_mod.audio.ColorCode;
import mchorse.bbs_mod.audio.Wave;

import java.util.ArrayList;
import java.util.List;

public class AudioDocument
{
    private static final int BLOCK = 256;
    private static final long UNDO_LIMIT = 384L * 1024L * 1024L;

    private final int channels;
    private final int sampleRate;

    private float[][] data;
    private float[][] peakMin;
    private float[][] peakMax;

    private final List<Step> undo = new ArrayList<>();
    private final List<Step> redo = new ArrayList<>();
    private final List<ColorCode> codes = new ArrayList<>();

    private long counter;
    private long state;
    private long savedState;
    private boolean codesChanged;

    private static class Step
    {
        public String name;
        public int start;
        public float[][] samples;
        public int length;
        public List<ColorCode> codes;
        public long state;

        public long bytes()
        {
            return this.samples.length * (long) this.samples[0].length * 4L;
        }
    }

    public AudioDocument(float[][] data, int sampleRate)
    {
        this.data = data;
        this.channels = data.length;
        this.sampleRate = sampleRate;

        this.rebuildPeaks();
    }

    public static AudioDocument fromWave(Wave wave)
    {
        wave = wave.convertTo16();

        if (wave.numChannels > 2)
        {
            wave = wave.downmixToStereo();
        }

        int channels = wave.numChannels;
        int length = wave.data.length / (channels * 2);
        float[][] data = new float[channels][length];

        for (int channel = 0; channel < channels; channel++)
        {
            for (int i = 0; i < length; i++)
            {
                data[channel][i] = wave.getSample16(i, channel) / 32768F;
            }
        }

        return new AudioDocument(data, wave.sampleRate);
    }

    public int getChannels()
    {
        return this.channels;
    }

    public int getSampleRate()
    {
        return this.sampleRate;
    }

    public int getLength()
    {
        return this.data[0].length;
    }

    public float getDuration()
    {
        return this.getLength() / (float) this.sampleRate;
    }

    public float getSample(int channel, int index)
    {
        return index < 0 || index >= this.getLength() ? 0F : this.data[channel][index];
    }

    public int toSample(double seconds)
    {
        return this.clamp((int) Math.round(seconds * this.sampleRate));
    }

    public double toSeconds(int sample)
    {
        return sample / (double) this.sampleRate;
    }

    private int clamp(int sample)
    {
        return Math.max(0, Math.min(this.getLength(), sample));
    }

    public List<ColorCode> getCodes()
    {
        return this.codes;
    }

    public void setCodes(List<ColorCode> codes)
    {
        this.codes.clear();
        this.codes.addAll(codes);
        this.codesChanged = false;
    }

    public void markCodes()
    {
        this.codesChanged = true;
    }

    public long getState()
    {
        return this.state;
    }

    public boolean isAudioChanged()
    {
        return this.state != this.savedState;
    }

    public boolean isChanged()
    {
        return this.isAudioChanged() || this.codesChanged;
    }

    public void markSaved()
    {
        this.savedState = this.state;
        this.codesChanged = false;
    }

    public float[][] copy(int start, int end)
    {
        start = this.clamp(start);
        end = Math.max(start, this.clamp(end));

        float[][] out = new float[this.channels][end - start];

        for (int channel = 0; channel < this.channels; channel++)
        {
            System.arraycopy(this.data[channel], start, out[channel], 0, end - start);
        }

        return out;
    }

    private void splice(int start, int end, float[][] insert)
    {
        int added = insert[0].length;
        int length = this.getLength();
        int result = length - (end - start) + added;

        for (int channel = 0; channel < this.channels; channel++)
        {
            float[] target = result == length ? this.data[channel] : new float[result];

            if (result != length)
            {
                System.arraycopy(this.data[channel], 0, target, 0, start);
                System.arraycopy(this.data[channel], end, target, start + added, length - end);
            }

            System.arraycopy(insert[channel], 0, target, start, added);

            this.data[channel] = target;
        }
    }

    public void replace(String name, int start, int end, float[][] insert)
    {
        start = this.clamp(start);
        end = Math.max(start, this.clamp(end));

        if (end == start && insert[0].length == 0)
        {
            return;
        }

        Step step = new Step();

        step.name = name;
        step.start = start;
        step.samples = this.copy(start, end);
        step.length = insert[0].length;
        step.codes = copyCodes(this.codes);
        step.state = this.state;

        this.splice(start, end, insert);
        this.shiftCodes(start, end, insert[0].length);

        this.undo.add(step);
        this.redo.clear();
        this.state = ++this.counter;

        this.trimHistory();
        this.rebuildPeaks();
    }

    private void trimHistory()
    {
        long total = 0L;

        for (Step step : this.undo)
        {
            total += step.bytes();
        }

        while (total > UNDO_LIMIT && this.undo.size() > 1)
        {
            total -= this.undo.remove(0).bytes();
        }
    }

    private void shiftCodes(int start, int end, int added)
    {
        if (end - start == added)
        {
            return;
        }

        float from = start / (float) this.sampleRate;
        float to = end / (float) this.sampleRate;
        float newTo = (start + added) / (float) this.sampleRate;

        this.codes.removeIf((code) ->
        {
            code.start = shift(code.start, from, to, newTo);
            code.end = shift(code.end, from, to, newTo);

            return code.end - code.start < 0.001F;
        });
    }

    private static float shift(float time, float from, float to, float newTo)
    {
        if (time <= from)
        {
            return time;
        }

        return time >= to ? time + newTo - to : Math.min(time, newTo);
    }

    private static List<ColorCode> copyCodes(List<ColorCode> codes)
    {
        List<ColorCode> copy = new ArrayList<>(codes.size());

        for (ColorCode code : codes)
        {
            copy.add(new ColorCode(code.start, code.end, code.color));
        }

        return copy;
    }

    public boolean canUndo()
    {
        return !this.undo.isEmpty();
    }

    public boolean canRedo()
    {
        return !this.redo.isEmpty();
    }

    public void undo()
    {
        this.swap(this.undo, this.redo);
    }

    public void redo()
    {
        this.swap(this.redo, this.undo);
    }

    private void swap(List<Step> from, List<Step> to)
    {
        if (from.isEmpty())
        {
            return;
        }

        Step step = from.remove(from.size() - 1);
        Step reverse = new Step();
        int end = step.start + step.length;

        reverse.name = step.name;
        reverse.start = step.start;
        reverse.samples = this.copy(step.start, end);
        reverse.length = step.samples[0].length;
        reverse.codes = copyCodes(this.codes);
        reverse.state = this.state;

        this.splice(step.start, end, step.samples);
        this.codes.clear();
        this.codes.addAll(step.codes);
        this.state = step.state;

        to.add(reverse);
        this.rebuildPeaks();
    }

    public List<String> getHistory()
    {
        List<String> names = new ArrayList<>();

        for (Step step : this.undo)
        {
            names.add(step.name);
        }

        for (int i = this.redo.size() - 1; i >= 0; i--)
        {
            names.add(this.redo.get(i).name);
        }

        return names;
    }

    public int getHistoryPosition()
    {
        return this.undo.size();
    }

    public void goTo(int position)
    {
        while (this.undo.size() > position && this.canUndo())
        {
            this.undo();
        }

        while (this.undo.size() < position && this.canRedo())
        {
            this.redo();
        }
    }

    public void delete(String name, int start, int end)
    {
        this.replace(name, start, end, new float[this.channels][0]);
    }

    public void trim(String name, int start, int end)
    {
        start = this.clamp(start);
        end = this.clamp(end);

        if (end <= start || (start == 0 && end == this.getLength()))
        {
            return;
        }

        float[][] kept = this.copy(start, end);

        this.replace(name, 0, this.getLength(), kept);
        this.keepCodes(start, end);
    }

    private void keepCodes(int start, int end)
    {
        float from = start / (float) this.sampleRate;
        float to = end / (float) this.sampleRate;

        this.codes.clear();

        for (ColorCode code : this.undo.get(this.undo.size() - 1).codes)
        {
            float a = Math.max(code.start, from) - from;
            float b = Math.min(code.end, to) - from;

            if (b - a >= 0.001F)
            {
                this.codes.add(new ColorCode(a, b, code.color));
            }
        }
    }

    public void insert(String name, int start, int end, float[][] clip, int rate)
    {
        this.replace(name, start, end, adapt(clip, rate, this.channels, this.sampleRate));
    }

    public static float[][] adapt(float[][] clip, int rate, int channels, int sampleRate)
    {
        int source = clip[0].length;
        int length = (int) Math.round(source * (double) sampleRate / rate);
        float[][] out = new float[channels][length];

        for (int channel = 0; channel < channels; channel++)
        {
            for (int i = 0; i < length; i++)
            {
                double at = i * (double) rate / sampleRate;
                int a = Math.min(source - 1, (int) at);
                int b = Math.min(source - 1, a + 1);
                float x = (float) (at - a);
                float value;

                if (clip.length > channels)
                {
                    value = (clip[0][a] + clip[1][a]) * 0.5F * (1F - x) + (clip[0][b] + clip[1][b]) * 0.5F * x;
                }
                else
                {
                    float[] from = clip[Math.min(channel, clip.length - 1)];

                    value = from[a] * (1F - x) + from[b] * x;
                }

                out[channel][i] = value;
            }
        }

        return out;
    }

    private interface Shaper
    {
        public float shape(float value, int index, int length);
    }

    private void process(String name, int start, int end, Shaper shaper)
    {
        start = this.clamp(start);
        end = this.clamp(end);

        if (end <= start)
        {
            return;
        }

        float[][] part = this.copy(start, end);

        for (float[] channel : part)
        {
            for (int i = 0; i < channel.length; i++)
            {
                channel[i] = shaper.shape(channel[i], i, channel.length);
            }
        }

        this.replace(name, start, end, part);
    }

    public void silence(String name, int start, int end)
    {
        this.process(name, start, end, (v, i, n) -> 0F);
    }

    public void fadeIn(String name, int start, int end)
    {
        this.process(name, start, end, (v, i, n) -> v * (n == 1 ? 0F : i / (float) (n - 1)));
    }

    public void fadeOut(String name, int start, int end)
    {
        this.process(name, start, end, (v, i, n) -> v * (n == 1 ? 0F : (n - 1 - i) / (float) (n - 1)));
    }

    public void gain(String name, int start, int end, float decibels)
    {
        float factor = fromDecibels(decibels);

        this.process(name, start, end, (v, i, n) -> v * factor);
    }

    public boolean normalize(String name, int start, int end, float decibels)
    {
        float peak = this.getPeak(start, end);

        if (peak <= 0.00001F)
        {
            return false;
        }

        float factor = fromDecibels(decibels) / peak;

        this.process(name, start, end, (v, i, n) -> v * factor);

        return true;
    }

    public void reverse(String name, int start, int end)
    {
        start = this.clamp(start);
        end = this.clamp(end);

        if (end <= start)
        {
            return;
        }

        float[][] part = this.copy(start, end);

        for (float[] channel : part)
        {
            for (int i = 0, j = channel.length - 1; i < j; i++, j--)
            {
                float value = channel[i];

                channel[i] = channel[j];
                channel[j] = value;
            }
        }

        this.replace(name, start, end, part);
    }

    public static float fromDecibels(float decibels)
    {
        return (float) Math.pow(10D, decibels / 20D);
    }

    public static float toDecibels(float amplitude)
    {
        return amplitude <= 0.00001F ? -100F : (float) (20D * Math.log10(amplitude));
    }

    public float getPeak(int start, int end)
    {
        float peak = 0F;

        for (int channel = 0; channel < this.channels; channel++)
        {
            for (int i = this.clamp(start), c = this.clamp(end); i < c; i++)
            {
                peak = Math.max(peak, Math.abs(this.data[channel][i]));
            }
        }

        return peak;
    }

    public float getRms(int start, int end)
    {
        start = this.clamp(start);
        end = this.clamp(end);

        if (end <= start)
        {
            return 0F;
        }

        double sum = 0D;

        for (int channel = 0; channel < this.channels; channel++)
        {
            for (int i = start; i < end; i++)
            {
                sum += this.data[channel][i] * this.data[channel][i];
            }
        }

        return (float) Math.sqrt(sum / ((end - start) * (double) this.channels));
    }

    private void rebuildPeaks()
    {
        int blocks = (this.getLength() + BLOCK - 1) / BLOCK;

        this.peakMin = new float[this.channels][blocks];
        this.peakMax = new float[this.channels][blocks];

        for (int channel = 0; channel < this.channels; channel++)
        {
            float[] samples = this.data[channel];

            for (int block = 0; block < blocks; block++)
            {
                float min = 1F;
                float max = -1F;

                for (int i = block * BLOCK, c = Math.min(samples.length, i + BLOCK); i < c; i++)
                {
                    min = Math.min(min, samples[i]);
                    max = Math.max(max, samples[i]);
                }

                this.peakMin[channel][block] = min;
                this.peakMax[channel][block] = max;
            }
        }
    }

    public void range(int channel, int start, int end, float[] out)
    {
        start = this.clamp(start);
        end = this.clamp(Math.max(end, start + 1));

        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        int i = start;

        while (i < end)
        {
            if (i % BLOCK == 0 && i + BLOCK <= end)
            {
                min = Math.min(min, this.peakMin[channel][i / BLOCK]);
                max = Math.max(max, this.peakMax[channel][i / BLOCK]);
                i += BLOCK;
            }
            else
            {
                min = Math.min(min, this.data[channel][i]);
                max = Math.max(max, this.data[channel][i]);
                i++;
            }
        }

        out[0] = start >= end ? 0F : min;
        out[1] = start >= end ? 0F : max;
    }

    public Wave toWave(int channel)
    {
        int length = this.getLength();
        byte[] bytes = new byte[length * 2];

        for (int i = 0; i < length; i++)
        {
            int value = Math.max(-32768, Math.min(32767, Math.round(this.data[channel][i] * 32768F)));

            bytes[i * 2] = (byte) value;
            bytes[i * 2 + 1] = (byte) (value >> 8);
        }

        return new Wave(1, 1, this.sampleRate, 16, bytes);
    }

    public int[] findSound(float decibels)
    {
        float threshold = fromDecibels(decibels);
        int start = 0;
        int end = this.getLength();

        while (start < end && this.isQuiet(start, threshold))
        {
            start++;
        }

        while (end > start && this.isQuiet(end - 1, threshold))
        {
            end--;
        }

        return new int[] {start, end};
    }

    private boolean isQuiet(int index, float threshold)
    {
        for (float[] channel : this.data)
        {
            if (Math.abs(channel[index]) > threshold)
            {
                return false;
            }
        }

        return true;
    }

    public Wave toWave()
    {
        int length = this.getLength();
        byte[] bytes = new byte[length * this.channels * 2];
        int at = 0;

        for (int i = 0; i < length; i++)
        {
            for (int channel = 0; channel < this.channels; channel++)
            {
                int value = Math.max(-32768, Math.min(32767, Math.round(this.data[channel][i] * 32768F)));

                bytes[at++] = (byte) value;
                bytes[at++] = (byte) (value >> 8);
            }
        }

        return new Wave(1, this.channels, this.sampleRate, 16, bytes);
    }
}
