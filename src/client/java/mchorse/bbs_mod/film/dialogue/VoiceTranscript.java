package mchorse.bbs_mod.film.dialogue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.audio.AudioReader;
import mchorse.bbs_mod.audio.Wave;
import mchorse.bbs_mod.audio.wav.WaveWriter;
import mchorse.bbs_mod.resources.Link;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class VoiceTranscript
{
    private static final Pattern PROGRESS = Pattern.compile("progress\\s*=\\s*(\\d+)%");
    private static final int RATE = 16000;
    private static final double TAKE_MARGIN = 0.05D;
    private static final double GAP = 1.2D;
    private static final int CHUNK_WORDS = 14;
    private static final int CAPTION_WORDS = 10;
    private static final int COMMA_WORDS = 5;
    private static final int NOTE_WORDS = 8;
    private static final double CAPTION_GAP = 0.7D;
    private static final int UNPUNCTUATED = 40;
    private static final Pattern SENTENCE_END = Pattern.compile(".*[.!?…][\"'”’»]*");
    private static final Pattern CREDIT = Pattern.compile("altyazi(mk)?");

    public static final double LINGER = 0.3D;

    public final List<Word> words;

    VoiceTranscript(List<Word> words)
    {
        this.words = words;
    }

    public record Word(String text, String key, double from, double to)
    {}

    public record Caption(String text, double from, double to)
    {}

    public record Match(double from, double to, double score, int start, int end)
    {}

    public static String fold(String text)
    {
        String lower = text.strip().toLowerCase(Locale.ROOT).replace("ı", "i");

        return Normalizer.normalize(lower, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^\\p{L}\\p{Nd}]", "");
    }

    public static List<String> keys(String text)
    {
        List<String> out = new ArrayList<>();

        for (String part : text.replaceAll("\\([^)]*\\)", " ").split("[\\s\\-–—/]+"))
        {
            String key = fold(part);

            if (!key.isEmpty())
            {
                out.add(key);
            }
        }

        return out;
    }

    public static String language(List<String> lines)
    {
        for (String line : lines)
        {
            for (char c : line.toCharArray())
            {
                if ("çğışöüÇĞİŞÖÜ".indexOf(c) >= 0)
                {
                    return "tr";
                }
            }
        }

        return "auto";
    }

    private static File cacheFile(File audio) throws Exception
    {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        String id = audio.getCanonicalPath() + "|" + audio.length() + "|" + audio.lastModified() + "|" + VoiceFiles.MODEL;
        StringBuilder hex = new StringBuilder();

        for (byte b : digest.digest(id.getBytes(StandardCharsets.UTF_8)))
        {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16));
            hex.append(Character.forDigit(b & 0xF, 16));
        }

        return new File(VoiceFiles.getCache(), hex + ".json");
    }

    public static VoiceTranscript cached(File audio)
    {
        try
        {
            File json = cacheFile(audio);

            return json.isFile() ? parse(json) : null;
        }
        catch (Exception e)
        {
            return null;
        }
    }

    public static VoiceTranscript transcribe(File audio, Link link, String language, DoubleConsumer progress) throws Exception
    {
        File json = cacheFile(audio);

        if (json.isFile())
        {
            return parse(json);
        }

        Files.createDirectories(VoiceFiles.getCache().toPath());

        String base = json.getName().substring(0, json.getName().length() - 5);
        File wav = new File(VoiceFiles.getCache(), base + ".wav");
        File out = new File(VoiceFiles.getCache(), base + ".part");

        try
        {
            progress.accept(0D);
            writeMono(audio, link, wav);

            int threads = Math.max(2, Runtime.getRuntime().availableProcessors() / 2);
            ProcessBuilder builder = new ProcessBuilder(VoiceFiles.getCli().getAbsolutePath(),
                "-m", VoiceFiles.getModel().getAbsolutePath(), "-l", language, "-t", String.valueOf(threads),
                "-ojf", "-of", out.getAbsolutePath(), "-np", "-pp", "-f", wav.getAbsolutePath());

            builder.directory(VoiceFiles.getCli().getParentFile());
            builder.redirectErrorStream(true);

            Process process = builder.start();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8)))
            {
                String line;

                while ((line = reader.readLine()) != null)
                {
                    Matcher matcher = PROGRESS.matcher(line);

                    if (matcher.find())
                    {
                        progress.accept(Integer.parseInt(matcher.group(1)) / 100D);
                    }
                }
            }

            int code = process.waitFor();
            File result = new File(out.getAbsolutePath() + ".json");

            if (code != 0 || !result.isFile())
            {
                throw new IOException("Transcription failed with code " + code);
            }

            Files.move(result.toPath(), json.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            progress.accept(1D);

            return parse(json);
        }
        finally
        {
            wav.delete();
            new File(out.getAbsolutePath() + ".json").delete();
        }
    }

    private static void writeMono(File audio, Link link, File target) throws Exception
    {
        Wave wave = audio.getName().toLowerCase(Locale.ROOT).endsWith(".wav") ? AudioReader.readWave(audio) : null;

        if (wave == null)
        {
            wave = AudioReader.read(BBSMod.getProvider(), link);
        }

        if (wave == null || wave.data == null || wave.numChannels <= 0 || wave.sampleRate <= 0)
        {
            throw new IOException("Cannot read " + audio.getName());
        }

        wave = wave.convertTo16();

        if (wave.bitsPerSample != 16)
        {
            throw new IOException("Unsupported sample format");
        }

        java.nio.ShortBuffer samples = ByteBuffer.wrap(wave.data).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
        int channels = wave.numChannels;
        int frames = samples.limit() / channels;
        double step = wave.sampleRate / (double) RATE;
        int count = (int) Math.floor((frames - 1) / step) + 1;
        ByteBuffer out = ByteBuffer.allocate(Math.max(0, count) * 2).order(ByteOrder.LITTLE_ENDIAN);

        for (int i = 0; i < count; i++)
        {
            double position = i * step;
            int index = (int) position;
            double fraction = position - index;
            int next = Math.min(frames - 1, index + 1);
            double a = 0D;
            double b = 0D;

            for (int c = 0; c < channels; c++)
            {
                a += samples.get(index * channels + c);
                b += samples.get(next * channels + c);
            }

            double value = (a * (1D - fraction) + b * fraction) / channels;

            out.putShort((short) Math.max(-32768, Math.min(32767, Math.round(value))));
        }

        WaveWriter.write(target, new Wave(1, 1, RATE, 16, out.array()));
    }

    private static VoiceTranscript parse(File json) throws IOException
    {
        JsonObject root = JsonParser.parseString(Files.readString(json.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonArray segments = root.getAsJsonArray("transcription");
        List<Word> words = new ArrayList<>();

        if (segments == null)
        {
            return new VoiceTranscript(words);
        }

        for (JsonElement element : segments)
        {
            JsonObject segment = element.getAsJsonObject();
            JsonArray tokens = segment.getAsJsonArray("tokens");

            if (tokens == null)
            {
                continue;
            }

            StringBuilder text = new StringBuilder();
            double from = -1D;
            double to = -1D;

            for (JsonElement tokenElement : tokens)
            {
                JsonObject token = tokenElement.getAsJsonObject();
                String piece = token.has("text") ? token.get("text").getAsString() : "";

                if (piece.startsWith("[_") || piece.isEmpty())
                {
                    continue;
                }

                JsonObject offsets = token.getAsJsonObject("offsets");
                double start = offsets == null ? 0D : offsets.get("from").getAsDouble() / 1000D;
                double end = offsets == null ? 0D : offsets.get("to").getAsDouble() / 1000D;

                if (Character.isWhitespace(piece.charAt(0)) && text.length() > 0)
                {
                    add(words, text.toString(), from, to);
                    text.setLength(0);
                    from = -1D;
                }

                if (from < 0D)
                {
                    from = start;
                }

                to = Math.max(end, start);
                text.append(piece);
            }

            if (text.length() > 0)
            {
                add(words, text.toString(), from, to);
            }
        }

        return new VoiceTranscript(words);
    }

    private static void add(List<Word> words, String text, double from, double to)
    {
        String key = fold(text);

        if (!key.isEmpty())
        {
            words.add(new Word(text.strip(), key, from, Math.max(from, to)));
        }
    }

    private static boolean same(String a, String b)
    {
        if (a.equals(b))
        {
            return true;
        }

        int common = 0;
        int limit = Math.min(a.length(), b.length());

        while (common < limit && a.charAt(common) == b.charAt(common))
        {
            common++;
        }

        return common >= 5;
    }

    public Match find(String line)
    {
        List<String> target = keys(line);
        int n = target.size();
        int m = this.words.size();

        if (n == 0 || m == 0)
        {
            return null;
        }

        int longest = (int) Math.ceil(n * 1.5D) + 2;
        int[] previous = new int[n + 1];
        int[] current = new int[n + 1];
        List<double[]> candidates = new ArrayList<>();

        for (int start = 0; start < m; start++)
        {
            if (!this.startsNear(start, target))
            {
                continue;
            }

            java.util.Arrays.fill(previous, 0);
            double best = -1D;
            int end = -1;

            for (int k = 0; k < longest && start + k < m; k++)
            {
                String word = this.words.get(start + k).key();

                current[0] = 0;

                for (int j = 1; j <= n; j++)
                {
                    current[j] = same(word, target.get(j - 1)) ? previous[j - 1] + 1 : Math.max(previous[j], current[j - 1]);
                }

                int[] swap = previous;
                previous = current;
                current = swap;

                double score = 2D * previous[n] / (n + k + 1);

                if (score > best + 1.0E-9D)
                {
                    best = score;
                    end = start + k;
                }
            }

            if (end >= 0)
            {
                candidates.add(new double[] {best, start, end});
            }
        }

        if (candidates.isEmpty())
        {
            return null;
        }

        double[] chosen = candidates.get(0);

        for (double[] candidate : candidates)
        {
            if (candidate[0] > chosen[0] + 1.0E-9D)
            {
                chosen = candidate;
            }
        }

        boolean moved = true;

        while (moved)
        {
            moved = false;
            double[] later = null;

            for (double[] candidate : candidates)
            {
                if (candidate[1] > chosen[2] && candidate[0] >= chosen[0] - TAKE_MARGIN && (later == null || candidate[0] > later[0] + 1.0E-9D))
                {
                    later = candidate;
                }
            }

            if (later != null)
            {
                chosen = later;
                moved = true;
            }
        }

        int start = (int) chosen[1];
        int end = (int) chosen[2];
        int[] pairs = this.align(target, start, end);
        int first = -1;
        int last = -1;

        for (int i = 0; i < n; i++)
        {
            if (pairs[i] >= 0)
            {
                first = first < 0 ? i : first;
                last = i;
            }
        }

        for (int i = 0; first > 0 && i < first && start > 0 && this.words.get(start).from() - this.words.get(start - 1).to() < GAP; i++)
        {
            start--;
        }

        for (int i = 0; last >= 0 && i < n - 1 - last && end < m - 1 && this.words.get(end + 1).from() - this.words.get(end).to() < GAP; i++)
        {
            end++;
        }

        return new Match(this.words.get(start).from(), this.words.get(end).to(), chosen[0], start, end);
    }

    private int[] align(List<String> target, int start, int end)
    {
        int n = target.size();
        int length = end - start + 1;
        int[][] table = new int[n + 1][length + 1];

        for (int i = 1; i <= n; i++)
        {
            for (int k = 1; k <= length; k++)
            {
                table[i][k] = same(this.words.get(start + k - 1).key(), target.get(i - 1)) ? table[i - 1][k - 1] + 1 : Math.max(table[i - 1][k], table[i][k - 1]);
            }
        }

        int[] pairs = new int[n];
        java.util.Arrays.fill(pairs, -1);

        for (int i = n, k = length; i > 0 && k > 0;)
        {
            if (same(this.words.get(start + k - 1).key(), target.get(i - 1)) && table[i][k] == table[i - 1][k - 1] + 1)
            {
                pairs[i - 1] = start + k - 1;
                i--;
                k--;
            }
            else if (table[i - 1][k] >= table[i][k - 1])
            {
                i--;
            }
            else
            {
                k--;
            }
        }

        return pairs;
    }

    public static List<String> chunks(String line)
    {
        List<String> out = new ArrayList<>();
        String clean = line.replaceAll("\\([^)]*\\)", "").replaceAll("\\s+", " ").replaceAll(" ([,.!?…])", "$1").strip();

        for (String sentence : clean.split("(?<=[.!?…])\\s+"))
        {
            String text = sentence.strip();

            if (keys(text).size() <= CHUNK_WORDS)
            {
                if (!text.isEmpty())
                {
                    out.add(text);
                }

                continue;
            }

            StringBuilder part = new StringBuilder();

            for (String piece : text.split("(?<=[,;:])\\s+"))
            {
                if (part.length() > 0 && keys(part + " " + piece).size() > CHUNK_WORDS)
                {
                    out.add(part.toString());
                    part.setLength(0);
                }

                part.append(part.length() > 0 ? " " : "").append(piece);
            }

            if (part.length() > 0)
            {
                out.add(part.toString());
            }
        }

        return out;
    }

    public List<double[]> times(Match match, List<String> parts)
    {
        List<String> target = new ArrayList<>();
        List<int[]> groups = new ArrayList<>();

        for (String part : parts)
        {
            List<String> partKeys = keys(part);

            groups.add(new int[] {target.size(), target.size() + partKeys.size() - 1});
            target.addAll(partKeys);
        }

        int[] pairs = target.isEmpty() ? new int[0] : this.align(target, match.start(), match.end());
        List<double[]> out = new ArrayList<>();

        for (int[] group : groups)
        {
            int low = -1;
            int high = -1;

            for (int i = group[0]; i <= group[1]; i++)
            {
                if (pairs[i] >= 0)
                {
                    low = low < 0 ? pairs[i] : Math.min(low, pairs[i]);
                    high = Math.max(high, pairs[i]);
                }
            }

            out.add(low < 0 ? null : new double[] {this.words.get(low).from(), this.words.get(high).to()});
        }

        double total = Math.max(1, target.size());
        double span = match.to() - match.from();

        for (int g = 0; g < out.size(); g++)
        {
            if (out.get(g) == null)
            {
                int[] group = groups.get(g);

                out.set(g, new double[] {match.from() + span * group[0] / total, match.from() + span * (group[1] + 1) / total});
            }
        }

        for (int g = 0; g < out.size(); g++)
        {
            double from = g == 0 ? match.from() : out.get(g)[0];
            double to = g == out.size() - 1 ? match.to() : out.get(g + 1)[0];

            out.set(g, new double[] {Math.min(from, out.get(g)[0]), Math.max(out.get(g)[1], to)});
        }

        return out;
    }

    public List<Caption> captions(double from, double to)
    {
        List<Caption> out = new ArrayList<>();
        List<Word> line = new ArrayList<>();
        long ends = this.words.stream().filter((word) -> SENTENCE_END.matcher(word.text()).matches()).count();
        boolean capitals = ends * UNPUNCTUATED < this.words.size();

        for (int i = 0; i < this.words.size(); i++)
        {
            int note = this.noteEnd(i);

            if (note >= i)
            {
                i = note;

                continue;
            }

            Word word = this.words.get(i);
            double middle = (word.from() + word.to()) / 2D;

            if (middle < from || middle >= to)
            {
                continue;
            }

            if (!line.isEmpty() && word.from() - line.get(line.size() - 1).to() > CAPTION_GAP)
            {
                flush(line, out);
            }

            if (capitals && line.size() > 1 && Character.isUpperCase(word.text().charAt(0)))
            {
                flush(line, out);
            }

            line.add(word);

            if (SENTENCE_END.matcher(word.text()).matches() || line.size() >= COMMA_WORDS && word.text().matches(".*[,;:]"))
            {
                flush(line, out);
            }
        }

        flush(line, out);

        return out;
    }

    private int noteEnd(int start)
    {
        String text = this.words.get(start).text();
        String close = switch (text.charAt(0))
        {
            case '[' -> "]";
            case '(' -> ")";
            case '*' -> "*";
            case '♪' -> "♪";
            default -> null;
        };

        if (close == null)
        {
            return -1;
        }

        for (int i = start; i < Math.min(this.words.size(), start + NOTE_WORDS); i++)
        {
            String word = this.words.get(i).text();

            if (word.indexOf(close, i == start ? 1 : 0) >= 0)
            {
                return i;
            }
        }

        return -1;
    }

    private static void flush(List<Word> line, List<Caption> out)
    {
        int parts = (line.size() + CAPTION_WORDS - 1) / CAPTION_WORDS;

        for (int i = 0; i < parts; i++)
        {
            List<Word> part = line.subList(line.size() * i / parts, line.size() * (i + 1) / parts);
            String text = String.join(" ", part.stream().map(Word::text).toList());

            if (!CREDIT.matcher(fold(text)).matches())
            {
                out.add(new Caption(text, part.get(0).from(), part.get(part.size() - 1).to()));
            }
        }

        line.clear();
    }

    private boolean startsNear(int start, List<String> target)
    {
        String word = this.words.get(start).key();

        for (int i = 0; i < Math.min(4, target.size()); i++)
        {
            if (same(word, target.get(i)))
            {
                return true;
            }
        }

        return false;
    }
}
