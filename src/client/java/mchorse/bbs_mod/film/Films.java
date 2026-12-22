package mchorse.bbs_mod.film;

import java.util.IdentityHashMap;
import java.util.Locale;
import org.slf4j.LoggerFactory;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.forms.FormPortals;
import mchorse.bbs_mod.audio.AudioRenderer;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.controller.ICameraController;
import mchorse.bbs_mod.camera.controller.PlayCameraController;
import mchorse.bbs_mod.camera.controller.RunnerCameraController;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.film.replays.MultiTakeSession;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.network.FilmSyncClient;
import mchorse.bbs_mod.ui.ContentType;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.DialogueGuide;
import mchorse.bbs_mod.ui.film.replays.UIRangeRecording;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.PlayerUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.film.replays.MultiTrackRecorder;
import mchorse.bbs_mod.film.replays.MultiTrackReplaySession;
import mchorse.bbs_mod.ui.film.replays.UIMultiTrackHud;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Films
{
    private static final int TELEPORT_GRACE = 6;

    private List<BaseFilmController> controllers = new ArrayList<BaseFilmController>();
    private Recorder recorder;

    public Map<String, Map<String, Integer>> actors = new HashMap<>();

    private Set<Integer> drawnActors = new HashSet<>();
    private Set<Integer> drawingActors = new HashSet<>();

    public static void playFilm(String filmId, boolean withCamera)
    {
        if (ClientNetwork.isIsBBSModOnServer())
        {
            ClientNetwork.sendToggleFilm(filmId, withCamera);
        }
        else
        {
            if (BBSModClient.getFilms().isPlaying(filmId))
            {
                stopFilm(filmId);
            }
            else
            {
                BBSModClient.getFilms().unfreeze(filmId);
                ContentType.FILMS.getRepository().load(filmId, (data) ->
                {
                    MinecraftClient.getInstance().execute(() -> playFilm((Film) data, withCamera));
                });
            }
        }
    }

    public static void playFilm(Film film, boolean withCamera)
    {
        if (BBSModClient.getFilms().isPlaying(film.getId()))
        {
            stopFilm(film.getId());
            return;
        }

        BBSModClient.getFilms().unfreeze(film.getId());

        FirstPersonFilmController filmController = new FirstPersonFilmController(film);

        if (withCamera && !film.hasFirstPerson())
        {
            PlayCameraController controller = new PlayCameraController(film.camera);

            controller.getContext().entities.putAll(filmController.getEntities());
            BBSModClient.getCameraController().add(controller);
        }

        BBSModClient.getFilms().add(filmController);
    }

    public static void pauseFilm(String filmId)
    {
        if (ClientNetwork.isIsBBSModOnServer())
        {
            ClientNetwork.sendPauseFilm(filmId);
        }
        else
        {
            if (BBSModClient.getFilms().has(filmId))
            {
                togglePauseFilm(filmId);
            }
        }
    }

    public static void togglePauseFilm(String filmId)
    {
        BaseFilmController controller = BBSModClient.getFilms().getController(filmId);

        if (controller != null)
        {
            controller.togglePause();
        }
    }

    public static void stopFilm(String filmId)
    {
        Film film = BBSModClient.getFilms().remove(filmId);
        ICameraController current = BBSModClient.getCameraController().getCurrent();

        if (film != null && current instanceof PlayCameraController play)
        {
            if (play.getContext().clips == film.camera)
            {
                if (BBSModClient.getCameraController().remove(play) instanceof RunnerCameraController controller)
                {
                    controller.getContext().shutdown();
                }
            }
        }
    }

    public boolean isPlaying(String filmId)
    {
        for (BaseFilmController controller : this.controllers)
        {
            if (!(controller instanceof FrozenFilmController) && controller.film.getId().equals(filmId))
            {
                return true;
            }
        }

        return false;
    }

    public BaseFilmController getController(String filmId)
    {
        for (BaseFilmController controller : this.controllers)
        {
            if (!(controller instanceof FrozenFilmController) && controller.film.getId().equals(filmId))
            {
                return controller;
            }
        }

        for (BaseFilmController controller : this.controllers)
        {
            if (controller.film.getId().equals(filmId))
            {
                return controller;
            }
        }

        return null;
    }

    public List<BaseFilmController> getControllers()
    {
        return Collections.unmodifiableList(this.controllers);
    }

    public Recorder getRecorder()
    {
        return this.recorder;
    }

    public void startRecording(Film film, int replayId, int tick)
    {
        this.startRecording(film, replayId, tick, false);
    }

    private static String seconds(int ticks)
    {
        return String.format(Locale.ROOT, "%.1f", Math.max(0, ticks) / 20F);
    }

    private String getRecordingLabel(Recorder recorder)
    {
        if (recorder.hasNotStarted())
        {
            return String.valueOf(TimeUtils.toSeconds(recorder.countdown));
        }

        if (recorder.isPreRolling())
        {
            return UIRangeRecording.key("hud_preroll").format(seconds(recorder.getRangeStart() - recorder.getTick())).get();
        }

        if (recorder.rangeRecording != null)
        {
            int start = recorder.getRangeStart();

            return UIRangeRecording.key("hud_recording").format(seconds(recorder.getTick() - start), seconds(recorder.rangeRecording.end() - start)).get();
        }

        return UIKeys.FILM_RECORDING.format(recorder.getTick()).get();
    }

    public void startRecording(Film film, int replayId, int tick, boolean onMark)
    {
        this.startRecording(film, replayId, tick, onMark, null);
    }

    public void startRecording(Film film, int replayId, int tick, boolean onMark, UIRangeRecording range)
    {
        mchorse.bbs_mod.network.StudioLocks.Entry busy = mchorse.bbs_mod.network.StudioLocks.busy(film.getId(), mchorse.bbs_mod.network.FilmSyncClient.toServer(film, replayId));

        if (busy != null)
        {
            mchorse.bbs_mod.network.StudioLocks.notifyBusy(busy);

            return;
        }

        Morph morph = Morph.getMorph(MinecraftClient.getInstance().player);
        Replay replay = CollectionUtils.getSafe(film.replays.getList(), replayId);

        this.recorder = new Recorder(film, morph == null ? null : morph.getForm(), replayId, tick);

        if (range != null)
        {
            this.recorder.prepareRange(range, MinecraftClient.getInstance().player, range.start());
        }

        Vector3d mark = onMark && replay != null && (range != null || BBSSettings.recordingTeleport.get())
            ? PlayerUtils.teleportToReplay(replay, tick)
            : null;

        if (mark != null)
        {
            this.recorder.countdown = Math.max(this.recorder.countdown, TELEPORT_GRACE);
            this.recorder.awaitMark(mark);
        }

        if (ClientNetwork.isIsBBSModOnServer())
        {
            int serverReplay = FilmSyncClient.toServer(film, replayId);

            if (range == null)
            {
                ClientNetwork.sendActionRecording(film.getId(), serverReplay, tick, this.recorder.countdown, true);
            }
            else
            {
                ClientNetwork.sendRangeRecording(film.getId(), serverReplay, tick, this.recorder.countdown, true, range.token(), range.end() - tick);
            }
        }

        if (replay != null && !VehicleRide.isRidden(film, replay))
        {
            ClientNetwork.sendPlayerForm(replay.form.get());
        }
    }

    public void attachMicrophone(boolean microphone)
    {
        if (microphone && this.recorder != null && this.recorder.microphone == null)
        {
            this.recorder.microphone = MicrophoneTake.start(this.recorder.film, true);
        }
    }

    public MultiTrackRecorder startMultiTrackRecording(Film film, int tick)
    {
        Morph morph = Morph.getMorph(MinecraftClient.getInstance().player);
        MultiTrackRecorder multiRecorder = new MultiTrackRecorder(film, morph == null ? null : morph.getForm(), 0, tick);

        this.recorder = multiRecorder;

        if (ClientNetwork.isIsBBSModOnServer())
        {
            ClientNetwork.sendActionRecording(film.getId(), 0, multiRecorder.getTick(), multiRecorder.countdown, true);
        }

        Replay replay = CollectionUtils.getSafe(film.replays.getList(), 0);
        if (replay != null)
        {
            ClientNetwork.sendPlayerForm(replay.form.get());
        }

        return multiRecorder;
    }

    public void cancelRecording(String filmId)
    {
        Recorder recorder = this.recorder;

        if (recorder == null || recorder.film == null || !recorder.film.getId().equals(filmId))
        {
            return;
        }

        this.recorder = null;
        MultiTrackReplaySession.reset();
        recorder.shutdown();

        if (recorder.rangeRecording != null)
        {
            recorder.rangeRecording.finished(null);
        }
    }

    public Recorder stopRecording()
    {
        Recorder recorder = this.recorder;

        this.recorder = null;
        MultiTrackReplaySession.reset();

        if (recorder != null)
        {
            if (recorder.rangeRecording != null)
            {
                UIRangeRecording range = recorder.rangeRecording;
                ClientNetwork.sendRangeRecording(recorder.film.getId(), recorder.exception, recorder.initialTick, 0, false, range.token(), range.end() - recorder.initialTick);
                recorder.finishPov();
                recorder.shutdown();
                range.finished(recorder);
                return null;
            }

            if (recorder.microphone != null)
            {
                recorder.microphone.stop();
            }

            for (KeyframeChannel<?> channel : recorder.keyframes.getChannels())
            {
                channel.simplify();
            }

            recorder.finishPov();

            for (Recorder.RecordedMob mob : recorder.mobs)
            {
                for (KeyframeChannel<?> channel : mob.keyframes.getChannels())
                {
                    channel.simplify();
                }
            }

            if (ClientNetwork.isIsBBSModOnServer())
            {
                ClientNetwork.sendActionRecording(recorder.film.getId(), mchorse.bbs_mod.network.FilmSyncClient.toServer(recorder.film, recorder.exception), recorder.initialTick, 0, false);
            }

            recorder.shutdown();
        }

        return recorder;
    }

    public void add(BaseFilmController controller)
    {
        this.controllers.add(controller);
    }

    public void freeze(Film film, int tick, boolean animated)
    {
        this.freeze(film, tick, 0.0F, animated);
    }

    public void freeze(Film film, int tick, float partialTick, boolean animated)
    {
        this.unfreeze(film.getId());
        this.controllers.add(new FrozenFilmController(film, tick, partialTick, animated));
    }

    public void unfreeze(String filmId)
    {
        this.controllers.removeIf((controller) ->
        {
            boolean frozen = controller instanceof FrozenFilmController && controller.film.getId().equals(filmId);

            if (frozen)
            {
                controller.shutdown();
            }

            return frozen;
        });
    }

    public boolean has(String filmId)
    {
        for (BaseFilmController controller : this.controllers)
        {
            if (controller.film.getId().equals(filmId))
            {
                return true;
            }
        }

        return false;
    }

    public Film remove(String id)
    {
        Iterator<BaseFilmController> it = this.controllers.iterator();

        this.actors.remove(id);

        while (it.hasNext())
        {
            BaseFilmController next = it.next();

            if (next.film.getId().equals(id))
            {
                next.shutdown();
                it.remove();

                return next.film;
            }
        }

        return null;
    }

    public void updateActors(String filmId, Map<String, Integer> actors, boolean merge)
    {
        if (merge)
        {
            this.actors.computeIfAbsent(filmId, (key) -> new HashMap<>()).putAll(actors);
        }
        else
        {
            this.actors.put(filmId, new HashMap<>(actors));
        }
    }

    public Map<String, Integer> getActors(String filmId)
    {
        return this.actors.get(filmId);
    }

    public void markActorDrawn(int entityId)
    {
        this.drawingActors.add(entityId);
    }

    public boolean isActorDrawn(int entityId)
    {
        return this.drawnActors.contains(entityId);
    }

    public void startRenderFrame(float transition)
    {
        Set<Integer> drawn = this.drawnActors;

        this.drawnActors = this.drawingActors;
        this.drawingActors = drawn;
        this.drawingActors.clear();

        if (this.recorder != null)
        {
            this.recorder.startRenderFrame(transition);
        }

        for (BaseFilmController controller : this.controllers)
        {
            controller.startRenderFrame(transition);
        }
    }

    public void update()
    {
        this.controllers.removeIf((film) ->
        {
            film.update();

            if (film.hasFinished())
            {
                film.shutdown();
            }

            return film.hasFinished();
        });

        if (this.recorder != null)
        {
            this.recorder.update();

            if (this.recorder.missedRangeStart() || this.recorder.rangeRecording != null && this.recorder.getTick() >= this.recorder.rangeRecording.end())
            {
                this.stopRecording();
            }
        }
    }

    public void updateEndWorld()
    {
        for (BaseFilmController controller : this.controllers)
        {
            controller.updateEndWorld();
        }
    }

    public void render(WorldRenderContext context)
    {
        FormPortals.setContext(context);

        RenderSystem.enableDepthTest();

        for (BaseFilmController controller : this.controllers)
        {
            controller.render(context);
        }

        if (this.recorder != null)
        {
            this.recorder.render(context);
            SceneMarkerRenderer.recording(context, this.recorder.film);
        }

        RenderSystem.disableDepthTest();
    }

    public void renderHud(Batcher2D batcher2D, float tickDelta)
    {
        MultiTakeSession.renderHud(batcher2D);

        if (MultiTrackReplaySession.isActive())
        {
            UIMultiTrackHud.render(batcher2D, MultiTrackReplaySession.getRecorder(), tickDelta);
        }

        Recorder recorder = BBSModClient.getFilms().getRecorder();

        if (recorder != null && BBSSettings.recordingOverlays.get())
        {
            int width = MinecraftClient.getInstance().getWindow().getScaledWidth();
            int height = MinecraftClient.getInstance().getWindow().getScaledHeight();

            Replay recorded = CollectionUtils.getSafe(recorder.film.replays.getList(), recorder.exception);

            DialogueGuide.render(batcher2D, new Area(0, 0, width, height), recorder.film, recorder.getTick(), true, recorded == null ? null : recorded.getName());
        }

        if (recorder != null && !MultiTrackReplaySession.isActive() && BBSSettings.recordingOverlays.get())
        {
            String label = this.getRecordingLabel(recorder);
            int x = 5;
            int y = 5;
            int w = batcher2D.getFont().getWidth(label);
            int dot = recorder.hasNotStarted() || recorder.isPreRolling() ? Colors.YELLOW : Colors.RED;

            batcher2D.box(x, y, x + 18 + w + 3, y + 16, Colors.A50);
            batcher2D.icon(Icons.SPHERE, dot | Colors.A100, x, y);

            if (recorder.rangeRecording != null && !recorder.hasNotStarted())
            {
                int length = Math.max(1, recorder.rangeRecording.end() - recorder.getRangeStart());
                float progress = Math.max(0F, Math.min(1F, (recorder.getTick() - recorder.getRangeStart()) / (float) length));
                int barW = 18 + w + 3;

                batcher2D.box(x, y + 17, x + barW, y + 19, Colors.A50);
                batcher2D.box(x, y + 17, x + Math.round(barW * progress), y + 19, Colors.RED | Colors.A100);
            }
            batcher2D.textShadow(label, x + 18, y + 4);

            if (recorder.microphone != null && recorder.microphone.isActive())
            {
                int micX = x + 18 + w + 5;

                batcher2D.box(micX, y, micX + 16, y + 16, Colors.A50);
                batcher2D.icon(Icons.MICROPHONE, dot | Colors.A100, micX, y);
            }

            if (BBSSettings.audioWaveformVisibleInPreview.get())
            {
                List<AudioClip> audioClips = new ArrayList<>();

                for (Clip clip : recorder.film.camera.get())
                {
                    if (clip instanceof AudioClip)
                    {
                        audioClips.add((AudioClip) clip);
                    }
                }

                int sw = MinecraftClient.getInstance().getWindow().getScaledWidth();
                int sh = MinecraftClient.getInstance().getWindow().getScaledHeight();
                w = (int) (sw * BBSSettings.audioWaveformWidth.get());
                x = sw / 2 - w / 2;
                y = sh / 2 + 100;

                int barH = BBSSettings.audioWaveformHeight.get();
                float playTick = recorder.getTick() + tickDelta;

                if (BBSSettings.audioWaveformPreviewCombined.get())
                {
                    AudioRenderer.renderPreviewCombined(batcher2D, audioClips, playTick, x, y, w, barH, sw, sh);
                }
                else
                {
                    AudioRenderer.renderAll(batcher2D, audioClips, playTick, x, y, w, barH, sw, sh);
                }
            }
        }
    }

    public void reset()
    {
        Set<BaseFilmController> closing = Collections.newSetFromMap(new IdentityHashMap<>());
        closing.addAll(this.controllers);
        if (this.recorder != null) closing.add(this.recorder);
        this.controllers.clear();
        this.actors.clear();
        this.recorder = null;

        for (BaseFilmController controller : closing)
        {
            try
            {
                controller.shutdown();
            }
            catch (RuntimeException exception)
            {
                LoggerFactory.getLogger(Films.class).error("Failed to close film controller", exception);
            }
        }
    }
}
