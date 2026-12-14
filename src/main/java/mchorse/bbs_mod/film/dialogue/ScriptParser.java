package mchorse.bbs_mod.film.dialogue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ScriptParser
{
    private static final Pattern SRT = Pattern.compile("(?m)^(?:\\d+\\h*\\n)?(\\d{1,2}:\\d\\d:\\d\\d[,.]\\d{3})\\h*-->\\h*(\\d{1,2}:\\d\\d:\\d\\d[,.]\\d{3})[^\\n]*\\n");
    private static final Pattern INLINE = Pattern.compile("^([\\p{L}][\\p{L}\\p{M}\\d ._’'()-]{0,55}?)(?:\\s*:\\s*|\\s+[-–—]\\s+)(.+)$");
    private static final Pattern HEADER = Pattern.compile("^([\\p{Lu}][\\p{Lu}\\d .'’_-]{0,40}?)(?:\\s*\\(([^()]{1,40})\\))?(?:\\s+[—–-]\\s+([\\p{Lu} .'-]+))?:?$");
    private static final Pattern NOTE = Pattern.compile("^\\((.+)\\)$|^\\[(.+)]$");
    private static final Pattern STAGE = Pattern.compile("(?iu)^(?:sahne\\s+\\d|bölüm\\s+\\d|karakterler:|kamera:|iç\\.|dış\\.|int\\.|ext\\.|scene\\s+\\d|.+?\\s+—\\s+bölüm\\s+\\d).*");
    private static final Pattern FOOTER = Pattern.compile("(?iu)^.*\\b(?:page|sayfa)\\s+\\d+\\s*(?:of|/)\\s*\\d+\\s*$");

    public static final class Entry
    {
        public String speaker = "";
        public String actor = "";
        public String line = "";
        public String note = "";
        public boolean review;
        public boolean skipped;
        public int start = -1;
        public int duration;

        public int length(int speed)
        {
            if (this.start >= 0)
            {
                return this.duration;
            }

            int words = this.line.strip().split("\\s+").length;
            long pauses = this.line.chars().filter(c -> ",.!?;…".indexOf(c) >= 0).count();
            return Math.max(24, Math.round(words * 1200F / Math.max(1, speed)) + (int) pauses * 3);
        }

        public void appendNote(String text)
        {
            this.note = this.note.isBlank() ? text : this.note + " · " + text;
        }
    }

    public static String normalize(String name)
    {
        return name.strip().toLowerCase(Locale.ROOT).replace("ı", "i").replace("\u0307", "");
    }

    private static int tick(String timestamp)
    {
        String[] parts = timestamp.split("[:,.]");
        return Integer.parseInt(parts[0]) * 72000 + Integer.parseInt(parts[1]) * 1200 + Integer.parseInt(parts[2]) * 20 + Math.round(Integer.parseInt(parts[3]) / 50F);
    }

    public static List<Entry> parse(String source)
    {
        return parse(source, "");
    }

    public static List<Entry> parse(String source, String separator)
    {
        if (source.length() > ScriptReader.MAX_TEXT)
        {
            throw new IllegalArgumentException();
        }

        String text = source.replace("\r", "").replace('\u00a0', ' ').replace("\ufeff", "");
        List<Entry> result = new ArrayList<>();
        Matcher times = SRT.matcher(text);
        if (times.find())
        {
            boolean more = true;
            while (more)
            {
                int start = tick(times.group(1));
                int end = tick(times.group(2));
                int offset = times.end();
                more = times.find();
                String block = text.substring(offset, more ? times.start() : text.length()).strip().replaceAll("(?i)</?[ibu]>", "");
                Entry entry = new Entry();
                String value = block.replace('\n', ' ');
                Matcher inline = INLINE.matcher(value);
                if (inline.matches())
                {
                    entry.speaker = inline.group(1);
                    value = inline.group(2);
                }

                splitNote(entry, value);
                entry.start = start;
                entry.duration = Math.max(1, end - start);
                entry.review = end <= start || entry.line.isBlank();
                result.add(entry);
            }

            return result;
        }

        List<String> rows = new ArrayList<>();
        for (String raw : text.split("\n"))
        {
            String row = raw.strip().replace("**", "").replace("__", "").replaceFirst("^[-*•>]\\s+", "").strip();
            int split = separator.isBlank() ? -1 : row.indexOf(separator);
            if (split > 0 && split <= 55 && row.substring(0, split).strip().matches("[\\p{L}\\d ._’'-]+"))
            {
                row = row.substring(0, split).strip() + ": " + row.substring(split + separator.length()).strip();
            }

            if (!FOOTER.matcher(row).matches())
            {
                rows.add(row);
            }
        }

        boolean screenplay = rows.stream().filter(row -> HEADER.matcher(row).matches() && row.contains("(")).limit(2).count() == 2;
        Entry pending = null;
        for (int i = 0; i < rows.size(); i++)
        {
            String row = rows.get(i);
            if (row.isBlank())
            {
                continue;
            }

            Matcher header = HEADER.matcher(row);
            Matcher inline = INLINE.matcher(row);
            boolean stage = STAGE.matcher(row).matches() || row.startsWith("#");
            if (!stage && header.matches() && (header.group(2) != null || pending == null && i + 1 < rows.size() && !rows.get(i + 1).isBlank()))
            {
                if (pending != null)
                {
                    pending.review = true;
                    result.add(pending);
                }

                pending = new Entry();
                pending.speaker = header.group(1).strip();
                pending.actor = header.group(2) == null ? "" : header.group(2);
                pending.note = header.group(3) == null ? "" : header.group(3);
                continue;
            }

            if (pending != null && (row.startsWith("(") || row.startsWith("[")))
            {
                char open = row.charAt(0);
                char close = open == '(' ? ')' : ']';
                while (i + 1 < rows.size() && !rows.get(i + 1).isBlank() && row.length() < 1500
                    && row.chars().filter(c -> c == open).count() > row.chars().filter(c -> c == close).count())
                {
                    row += " " + rows.get(++i);
                }

                if (NOTE.matcher(row).matches())
                {
                    pending.appendNote(row.substring(1, row.length() - 1));
                    continue;
                }
            }

            Entry entry = pending == null ? new Entry() : pending;
            boolean dialogueBlock = pending != null;
            if (pending == null && !stage && inline.matches() && (!screenplay || inline.group(1).matches("[\\p{L}\\d_-]+")))
            {
                entry.speaker = inline.group(1).strip();
                row = inline.group(2).strip();
            }
            else if (pending == null)
            {
                entry.review = true;
            }

            pending = null;
            StringBuilder paragraph = new StringBuilder(row);
            while (i + 1 < rows.size())
            {
                String next = rows.get(i + 1);
                if (next.isBlank() || HEADER.matcher(next).matches() || !screenplay && INLINE.matcher(next).matches() || next.startsWith("#"))
                {
                    break;
                }

                paragraph.append(' ').append(next);
                i++;
            }

            if (entry.review || dialogueBlock && !row.startsWith("(") && !row.startsWith("["))
            {
                entry.line = paragraph.toString();
            }
            else
            {
                splitNote(entry, paragraph.toString());
                entry.review = entry.line.isBlank();
            }

            result.add(entry);
        }

        if (pending != null)
        {
            pending.review = true;
            result.add(pending);
        }

        return result;
    }

    private static void splitNote(Entry entry, String text)
    {
        int depth = 0;
        int start = -1;
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < text.length(); i++)
        {
            char c = text.charAt(i);
            if (c == '(' || c == '[')
            {
                if (depth++ == 0)
                {
                    start = i;
                }
            }
            else if ((c == ')' || c == ']') && depth > 0)
            {
                if (--depth == 0)
                {
                    entry.appendNote(text.substring(start + 1, i));
                    line.append(' ');
                }
            }
            else if (depth == 0)
            {
                line.append(c);
            }
        }

        if (depth > 0)
        {
            line.append(text.substring(start));
        }

        entry.line = line.toString().strip().replaceAll("\\s{2,}", " ");
    }
}
