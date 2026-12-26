package mchorse.bbs_mod.film.dialogue;

import mchorse.bbs_mod.camera.clips.misc.SubtitleClip;
import mchorse.bbs_mod.utils.clips.Clips;

import java.util.ArrayList;
import java.util.List;

public class CaptionTest
{
    public static void main(String[] args)
    {
        testSentences();
        testGapAndRange();
        testLongLine();
        testNotes();
        testEmptyLayer();
        System.out.println("CaptionTest passed");
    }

    private static VoiceTranscript speech(double step, String text)
    {
        List<VoiceTranscript.Word> words = new ArrayList<>();
        double time = 0D;

        for (String word : text.split(" "))
        {
            if (word.equals("|"))
            {
                time += 2D;

                continue;
            }

            words.add(new VoiceTranscript.Word(word, VoiceTranscript.fold(word), time, time + step));
            time += step;
        }

        return new VoiceTranscript(words);
    }

    private static List<String> texts(VoiceTranscript transcript, double from, double to)
    {
        return transcript.captions(from, to).stream().map(VoiceTranscript.Caption::text).toList();
    }

    private static void testSentences()
    {
        check(texts(speech(0.3D, "Merhaba canım. Nasılsın? İyiyim"), 0D, 100D), List.of("Merhaba canım.", "Nasılsın?", "İyiyim"));
        check(texts(speech(0.3D, "Bu iyiymiş Şimdi geç kalmayayım Hadi uyu"), 0D, 100D), List.of("Bu iyiymiş", "Şimdi geç kalmayayım", "Hadi uyu"));
        check(texts(speech(0.3D, "Bugün Umut-4 yola çıkıyor."), 0D, 100D), List.of("Bugün Umut-4 yola çıkıyor."));
    }

    private static void testGapAndRange()
    {
        VoiceTranscript transcript = speech(0.5D, "bir iki | üç dört | beş");

        check(texts(transcript, 0D, 100D), List.of("bir iki", "üç dört", "beş"));
        check(texts(transcript, 2.9D, 4.2D), List.of("üç dört"));
        check(texts(transcript, 50D, 60D), List.of());
    }

    private static void testLongLine()
    {
        List<VoiceTranscript.Caption> captions = speech(0.2D, "a b c d e f g h i j k l m n o p q r s t u v w").captions(0D, 100D);
        int words = 0;

        for (VoiceTranscript.Caption caption : captions)
        {
            int count = caption.text().split(" ").length;

            check(count >= 7 && count <= 10, true);
            words += count;
        }

        check(words, 23);
        check(texts(speech(0.2D, "bir iki üç dört beş, altı yedi"), 0D, 9D), List.of("bir iki üç dört beş,", "altı yedi"));
    }

    private static void testNotes()
    {
        check(texts(speech(0.3D, "[Müzik çalıyor] Selam. (gülüyor) Evet."), 0D, 100D), List.of("Selam.", "Evet."));
        check(texts(speech(0.3D, "Tamam. | Altyazı M.K."), 0D, 100D), List.of("Tamam."));
    }

    private static void testEmptyLayer()
    {
        Clips clips = new Clips("camera", null);

        clip(clips, 3, 0, 100);
        clip(clips, 5, 0, 20);
        clip(clips, 4, 90, 50);
        check(clips.findEmptyLayer(4, 0, 90), 4);
        check(clips.findEmptyLayer(4, 0, 100), 6);
        check(clips.findEmptyLayer(4, 20, 100), 5);
    }

    private static void clip(Clips clips, int layer, int tick, int duration)
    {
        SubtitleClip clip = new SubtitleClip();

        clip.layer.set(layer);
        clip.tick.set(tick);
        clip.duration.set(duration);
        clips.addClip(clip);
    }

    private static void check(Object actual, Object expected)
    {
        if (!actual.equals(expected))
        {
            throw new AssertionError("Expected " + expected + " but got " + actual);
        }
    }
}
