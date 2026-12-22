package mchorse.bbs_mod.ui.film.controller;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.film.MicrophoneTake;
import mchorse.bbs_mod.film.replays.MultiTrackReplaySession;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.audio.UIMicrophoneOverlayPanel;
import mchorse.bbs_mod.ui.film.replays.UIRangeRecording;
import mchorse.bbs_mod.ui.film.replays.UIRecordOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.camera.controller.RunnerCameraController;
import net.minecraft.client.MinecraftClient;
import org.joml.Vector2i;

import java.util.Arrays;
import java.util.List;

public class FilmRecordingController
{
    private final UIFilmController controller;

    private int recordingTick;
    private boolean recording;
    private int recordingCountdown;
    private List<String> recordingGroups;
    private BaseType recordingOld;
    private boolean useMicrophone;
    private MicrophoneTake microphone;
    private final mchorse.bbs_mod.film.SaccadeRecorder saccades = new mchorse.bbs_mod.film.SaccadeRecorder();

    public FilmRecordingController(UIFilmController controller)
    {
        this.controller = controller;
    }

    public void recordSaccade(int tick, float yaw, float pitch)
    {
        this.saccades.record(tick, yaw, pitch, 0F);
    }

    public boolean isRecording()
    {
        return this.recording;
    }

    public int getRecordingCountdown()
    {
        return this.recordingCountdown;
    }

    public List<String> getRecordingGroups()
    {
        return this.recordingGroups;
    }

    public boolean isMicrophoneActive()
    {
        return this.microphone != null && this.microphone.isActive();
    }

    public void finishMicrophone()
    {
        if (this.microphone != null)
        {
            this.microphone.stop();
            this.microphone = null;
        }
    }

    private void askMicrophone(List<String> groups)
    {
        UIMicrophoneOverlayPanel.ask(this.controller.getContext(), (microphone) ->
        {
            this.useMicrophone = microphone;
            this.startRecording(groups);
        });
    }

    public void startRecording(List<String> groups)
    {
        if (this.controller.panel.getData() != null)
        {
            Replay picked = this.controller.panel.replayEditor.getReplay();
            int pickedIndex = this.controller.panel.getData().replays.getList().indexOf(picked);
            mchorse.bbs_mod.network.StudioLocks.Entry busy = pickedIndex < 0 ? null : mchorse.bbs_mod.network.StudioLocks.busy(this.controller.panel.getData().getId(), pickedIndex);

            if (busy != null)
            {
                mchorse.bbs_mod.network.StudioLocks.notifyBusy(busy);

                return;
            }
        }

        if (groups != null && groups.contains("outside"))
        {
            MinecraftClient.getInstance().setScreen(null);

            Replay replay = this.controller.panel.replayEditor.getReplay();
            int index = this.controller.panel.getData().replays.getList().indexOf(replay);

            if (index >= 0)
            {
                BBSModClient.getFilms().startRecording(this.controller.panel.getData(), index, this.controller.panel.getCursor(), true);
                BBSModClient.getFilms().attachMicrophone(this.useMicrophone);
            }

            return;
        }

        if (groups != null && groups.contains("outside_multi"))
        {
            MinecraftClient.getInstance().setScreen(null);
            MultiTrackReplaySession.start(this.controller.panel.getData(), this.controller.panel.getCursor());
            BBSModClient.getFilms().attachMicrophone(this.useMicrophone);
            return;
        }

        this.recordingTick = this.controller.getTick();
        this.recording = true;
        this.recordingCountdown = Math.max(0, TimeUtils.toTick(BBSSettings.recordingCountdown.get()));
        this.recordingGroups = groups;

        this.recordingOld = this.controller.getReplay().keyframes.toData();
        this.saccades.clear();

        if (groups != null)
        {
            if (groups.contains(ReplayKeyframes.GROUP_LEFT_STICK))
            {
                this.controller.setMouseMode(1);
            }
            else if (groups.contains(ReplayKeyframes.GROUP_RIGHT_STICK))
            {
                this.controller.setMouseMode(2);
            }
            else if (groups.contains(ReplayKeyframes.GROUP_TRIGGERS))
            {
                this.controller.setMouseMode(3);
            }
            else if (groups.contains(ReplayKeyframes.GROUP_EXTRA1))
            {
                this.controller.setMouseMode(4);
            }
            else if (groups.contains(ReplayKeyframes.GROUP_EXTRA2))
            {
                this.controller.setMouseMode(5);
            }
            else
            {
                this.controller.setMouseMode(0);
            }
        }

        if (this.controller.getControlled() == null)
        {
            this.controller.toggleControl();
        }

        this.controller.toggleMousePointer(this.controller.getControlled() != null);

        if (this.useMicrophone && this.recording)
        {
            this.microphone = MicrophoneTake.start(this.controller.panel.getData(), false);
        }

        this.startPlayback();
    }

    private void startPlayback()
    {
        if (this.recordingCountdown <= 0 && !this.controller.panel.getRunner().isRunning())
        {
            this.controller.panel.togglePlayback();
        }

        if (this.recordingCountdown <= 0 && this.microphone != null)
        {
            this.microphone.begin(this.controller.panel.getCursor());
        }
    }

    public void stopRecording()
    {
        if (!this.recording)
        {
            return;
        }

        this.recording = false;
        this.recordingGroups = null;
        this.finishMicrophone();

        if (this.controller.getControlled() != null)
        {
            this.controller.toggleControl();
        }

        this.controller.panel.setCursor(this.recordingTick);

        if (this.controller.panel.getRunner().isRunning())
        {
            this.controller.panel.togglePlayback();
        }

        if (this.recordingCountdown > 0)
        {
            return;
        }

        Replay replay = this.controller.getReplay();

        if (!this.saccades.isEmpty() && this.controller.panel.getData() != null)
        {
            mchorse.bbs_mod.film.Film film = this.controller.panel.getData();

            mchorse.bbs_mod.settings.values.base.BaseValue.edit(film, (f) -> this.saccades.commitTo(f));
        }

        if (replay != null && this.recordingOld != null)
        {
            for (KeyframeChannel<?> channel : replay.keyframes.getChannels())
            {
                channel.simplify();
            }

            BaseType newData = replay.keyframes.toData();

            replay.keyframes.fromData(this.recordingOld);
            replay.keyframes.preNotify();
            replay.keyframes.fromData(newData);
            replay.keyframes.postNotify();

            this.recordingOld = null;
        }

        this.controller.setMouseMode(ClientNetwork.isIsBBSModOnServer() ? 0 : 1);
    }

    public void pickRecording()
    {
        if (this.controller.panel.replayEditor.getReplay() == null)
        {
            return;
        }

        if (this.recording)
        {
            this.stopRecording();

            return;
        }

        this.controller.toggleMousePointer(false);

        UIRecordOverlayPanel overlay = new UIRecordOverlayPanel(
            UIKeys.FILM_CONTROLLER_RECORD_TITLE,
            UIKeys.FILM_CONTROLLER_RECORD_DESCRIPTION,
            this::askMicrophone
        );
        UIIcon icon = new UIIcon(Icons.UPLOAD, (b) -> overlay.submit(Arrays.asList("outside")));

        icon.tooltip(UIKeys.FILM_GROUPS_OUTSIDE);
        overlay.bar.add(icon);
        overlay.keys().register(Keys.RECORDING_GROUP_OUTSIDE, icon::clickItself);

        UIIcon multiIcon = new UIIcon(Icons.MORE, (b) -> overlay.submit(Arrays.asList("outside_multi")));
        multiIcon.tooltip(IKey.raw("Live Multi-Track Recording (Switch actors with Left and Right arrows)"));
        overlay.bar.add(multiIcon);

        UIIcon range = new UIIcon(Icons.CUT, b ->
        {
            overlay.close();
            UIRangeRecording.open(this.controller.panel);
        });
        range.tooltip(UIRangeRecording.key("title"));
        overlay.bar.add(range);

        UIOverlay.addOverlay(this.controller.getContext(), overlay);
    }

    public void update(RunnerCameraController runner)
    {
        if (this.recording)
        {
            if (this.recordingCountdown > 0)
            {
                this.recordingCountdown -= 1;

                this.startPlayback();
            }

            if (this.recordingCountdown <= 0)
            {
                boolean stopped = !runner.isRunning();

                if (BBSSettings.editorLoop.get())
                {
                    Vector2i loop = this.controller.panel.getLoopingRange();
                    int min = loop.x;
                    int max = loop.y;
                    int ticks = this.controller.panel.getCursor();

                    if (min >= 0 && max >= 0 && min < max && (ticks >= max - 1 || ticks < min) || stopped)
                    {
                        this.stopRecording();
                    }
                }
                else if (stopped)
                {
                    this.stopRecording();
                }
            }
        }
    }
}
