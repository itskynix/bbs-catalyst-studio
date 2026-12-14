package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.markers.FilmMarker;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.List;
import java.util.Set;

public final class CineClearAll
{
    private static final Set<String> KEEP_ONE = Set.of("x", "y", "z", "yaw", "pitch", "headYaw", "bodyYaw");

    public static final String RISKS = String.join("\n",
        "Bu islem secili karakterin animasyonunu SIFIRDAN baslatmak icin her seyi siler:",
        "",
        "SILINECEKLER:",
        " - Tum poz keyframe'leri (pose, pose_overlay / yurume salinimi) ve diger tum ozellik keyframe'leri",
        " - Hareket keyframe'leri: yurume yolu, donusler, egilme/kosma durumlari",
        "   (karakter 0. tick'teki yerinde ve yonunde birakilir)",
        " - Elindeki esya / zirh keyframe'leri (ELLE koydugun esyalar da dahil)",
        " - Tum aksiyon klipleri (blok kirma/koyma, ses, komut, saat/hava - ELLE eklediklerin de dahil)",
        " - Komut cubugunun ekledigi partikel parcalari (\"ai:\" ile baslayanlar)",
        " - Komut cubugunun ekledigi bloklar (giyilen bloklar ve \"ai:block:\" blok aktorleri)",
        " - Komut cubugunun ekledigi kamera/FX/ses/altyazi klipleri ve \"ai:\" marker'lari",
        "",
        "KORUNANLAR: karakterin kendisi ve formu, elle ekledigin govde parcalari,",
        "elle yaptigin kamera klipleri, diger karakterler.",
        "",
        "RISKLER:",
        " - Elle yaptigin keyframe ve aksiyonlar da gider.",
        " - Geri almak icin hemen Ctrl+Z dene; kesin olmasi icin once filmi kaydet/yedekle.",
        " - Dunyada daha once kirilan/konan bloklar ve degisen saat/hava geri gelmez.");

    private CineClearAll()
    {}

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static String clear(Replay replay, Film film)
    {
        if (replay == null)
        {
            throw new IllegalArgumentException("Select a character first.");
        }

        int[] counts = new int[6];

        BaseValue.edit(replay, (v) ->
        {
            for (KeyframeChannel channel : replay.keyframes.getChannels())
            {
                int size = channel.getKeyframes().size();

                if (size == 0) continue;

                if (KEEP_ONE.contains(channel.getId()))
                {
                    Object value = channel.interpolate(0F);

                    channel.removeAll();

                    if (value != null) channel.insert(0F, value);

                    counts[0] += Math.max(0, size - 1);
                }
                else
                {
                    channel.removeAll();
                    counts[0] += size;
                }
            }

            for (TrackId id : List.copyOf(replay.properties.tracks.keySet()))
            {
                replay.properties.remove(id);
                counts[1]++;
            }

            for (Clip clip : List.copyOf(replay.actions.get()))
            {
                replay.actions.remove(clip);
                counts[2]++;
            }

            Form root = replay.form.get();

            if (root != null)
            {
                for (BodyPart part : List.copyOf(root.parts.getAllTyped()))
                {
                    Form form = part.getForm();

                    if (form != null && (form.name.get().startsWith(CineItemCatalog.AI_PART_PREFIX) || form.name.get().startsWith(CineBlockEngine.PREFIX)))
                    {
                        root.parts.removeBodyPart(part);
                        counts[3]++;
                    }
                }
            }
        });

        if (film != null)
        {
            BaseValue.edit(film, (v) ->
            {
                for (Clip clip : List.copyOf(film.camera.get()))
                {
                    if (CineCameraEngine.isGenerated(clip))
                    {
                        film.camera.remove(clip);
                        counts[4]++;
                    }
                }

                for (Replay block : List.copyOf(film.replays.getList()))
                {
                    if (block != replay && block.label.get().startsWith(CineBlockEngine.PREFIX))
                    {
                        film.replays.remove(block);
                        counts[3]++;
                    }
                }

                for (FilmMarker marker : List.copyOf(film.markers.getList()))
                {
                    if (marker.title.get().startsWith("ai:"))
                    {
                        film.markers.remove(marker);
                        counts[5]++;
                    }
                }
            });
        }

        return "Temizlendi: " + counts[0] + " hareket/esya keyframe, " + counts[1] + " ozellik izi (poz vb.), "
            + counts[2] + " aksiyon klibi, " + counts[3] + " AI partikel/blok, " + counts[4] + " AI kamera/FX/altyazi klibi, "
            + counts[5] + " AI marker. "
            + "Karakter 0. tick'teki yerinde birakildi.";
    }
}
