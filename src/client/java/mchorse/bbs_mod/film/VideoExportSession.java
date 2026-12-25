package mchorse.bbs_mod.film;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.MinecraftSoundCapture;
import mchorse.bbs_mod.audio.MinecraftSoundMixer;
import mchorse.bbs_mod.audio.Wave;
import mchorse.bbs_mod.audio.wav.WaveReader;
import mchorse.bbs_mod.camera.export.ExportFiles;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.VideoMuxer;
import mchorse.bbs_mod.utils.VideoRecorder;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

public abstract class VideoExportSession
{
    public enum State
    {
        IDLE,
        WARMUP,
        RECORDING
    }

    protected State state = State.IDLE;
    protected long warmupEndsAtMs;

    protected File audioFile;
    protected int textureId;
    protected int width;
    protected int height;

    private String movieName;
    private File deferredAudioFile;
    private File replaceTarget;
    private double recordingFrameRate;
    protected long recordingStartedAtMs;

    protected mchorse.bbs_mod.camera.export.VideoExportProfile profile;

    public mchorse.bbs_mod.camera.export.VideoExportProfile getProfile()
    {
        return this.profile;
    }

    protected boolean exportsAudio()
    {
        return this.profile != null ? this.profile.isExportAudio() : BBSSettings.videoExportAudio.get();
    }

    public void setProfile(mchorse.bbs_mod.camera.export.VideoExportProfile profile)
    {
        this.profile = profile;
    }

    protected mchorse.bbs_mod.camera.export.RenderJob job;

    public mchorse.bbs_mod.camera.export.RenderJob getJob()
    {
        return this.job;
    }

    public void setJob(mchorse.bbs_mod.camera.export.RenderJob job)
    {
        this.job = job;
        if (job != null)
        {
            job.setStatus(mchorse.bbs_mod.camera.export.RenderJob.Status.RENDERING);
            mchorse.bbs_mod.camera.export.RenderQueue.setActiveJob(job);
        }
    }

    protected int startTick = 0;
    protected int endTick = 0;

    public int getStartTick()
    {
        return this.startTick;
    }

    public int getEndTick()
    {
        return this.endTick;
    }

    private FinishedListener finishedListener;

    protected VideoRecorder getRecorder()
    {
        return BBSModClient.getVideoRecorder();
    }

    public boolean isExporting()
    {
        return this.state != State.IDLE;
    }

    public boolean isWarmingUp()
    {
        return this.state == State.WARMUP;
    }

    public boolean isRecording()
    {
        return this.getRecorder().isRecording();
    }

    public long getWarmupRemainingMs()
    {
        if (this.state != State.WARMUP)
        {
            return 0L;
        }

        return Math.max(0L, this.warmupEndsAtMs - System.currentTimeMillis());
    }

    public void setFinishedListener(FinishedListener listener)
    {
        this.finishedListener = listener;
    }

    protected final boolean begin(int textureId, int width, int height, long delayMs)
    {
        if (this.isExporting() || this.getRecorder().isRecording())
        {
            if (this.getRecorder() != null && !this.getRecorder().isRecording() && this.state != State.IDLE)
            {
                this.reset();
            }
            else
            {
                return false;
            }
        }

        this.textureId = textureId;
        this.width = width;
        this.height = height;
        this.audioFile = null;

        if (!this.prepare())
        {
            this.reset();

            return false;
        }

        this.applyExportTarget();

        if (delayMs > 0L)
        {
            this.state = State.WARMUP;
            this.warmupEndsAtMs = System.currentTimeMillis() + delayMs;
            this.onWarmupStarted();
        }
        else
        {
            this.beginRecording();
        }

        return this.isExporting();
    }

    public final void update()
    {
        if (this.state == State.WARMUP)
        {
            if (this.shouldAbortWarmup())
            {
                System.out.println("[VideoExportSession] shouldAbortWarmup returned true, cancelling warmup!");
                this.cancel();

                return;
            }

            if (!this.isWarmupReady() || System.currentTimeMillis() < this.warmupEndsAtMs)
            {
                return;
            }

            System.out.println("[VideoExportSession] Warmup timer completed! Triggering beginRecording()...");
            this.beginRecording();
        }
        else if (this.state == State.RECORDING)
        {
            if (this.isFinished())
            {
                System.out.println("[VideoExportSession] Recording completed, calling stop()!");
                this.stop();
            }
        }
    }

    private void beginRecording()
    {
        VideoRecorder recorder = this.getRecorder();

        this.state = State.RECORDING;

        String movieName = this.getMovieName();

        if (movieName == null || movieName.isEmpty())
        {
            movieName = StringUtils.createTimestampFilename();
        }

        File muxAudioFile = this.audioFile;
        boolean captureSounds = BBSSettings.videoExportMinecraftSounds.get();

        if (captureSounds)
        {
            this.deferredAudioFile = this.audioFile;
            muxAudioFile = null;
        }

        try
        {
            System.out.println("[VideoExportSession] Invoking recorder.startRecording(movieName=" + movieName + ", profile=" + (this.profile != null ? this.profile.getName() : "default") + ")");
            recorder.startRecording(movieName, muxAudioFile, this.textureId, this.width, this.height, this.profile);
        }
        catch (Throwable e)
        {
            System.err.println("[VideoExportSession] Exception thrown in recorder.startRecording: ");
            e.printStackTrace();
            String msg = e.getMessage() != null ? e.getMessage() : e.toString();
            VideoRecorder.sendChatMessage("§c[BBS] Render başlatılamadı: " + msg);
            this.cancel();

            return;
        }

        if (!recorder.isRecording())
        {
            String lastErr = recorder.getLastErrorMessage();
            String reason = lastErr != null && !lastErr.isEmpty() ? lastErr : "FFmpeg başlatılamadı veya kapandı!";
            System.err.println("[VideoExportSession] recorder.isRecording() is false after startRecording! Cancelling session. Reason: " + reason);
            VideoRecorder.sendChatMessage("§c[BBS] Render başlatılamadı: " + reason);
            this.cancel();

            return;
        }

        this.movieName = movieName;
        this.recordingStartedAtMs = System.currentTimeMillis();

        if (captureSounds)
        {
            this.recordingFrameRate = BBSRendering.getVideoFrameRate();

            BBSModClient.getMinecraftSoundCapture().begin();
        }

        this.onRecordingStarted();
    }

    public final void stop()
    {
        this.finish(false);
    }

    public final void cancel()
    {
        this.finish(true);
    }

    private void finish(boolean cancelled)
    {
        if (this.state == State.IDLE)
        {
            return;
        }

        VideoRecorder recorder = this.getRecorder();
        int recordedFrames = recorder.getCounter();
        MinecraftSoundCapture capture = BBSModClient.getMinecraftSoundCapture();
        boolean postPass = capture.isActive();

        if (recorder.isRecording())
        {
            try
            {
                recorder.stopRecording(!postPass);
            }
            catch (Exception e)
            {}
        }

        if (postPass)
        {
            this.finishCapturedSounds(capture, recordedFrames);
        }
        else if (this.deferredAudioFile != null)
        {
            this.deferredAudioFile.delete();
        }

        if (this.replaceTarget != null && !cancelled && recordedFrames > 0)
        {
            this.replaceExisting();
        }

        if (postPass)
        {
            recorder.playFinishEffects();
        }

        this.state = State.IDLE;
        this.teardown(cancelled);
        this.reset();

        mchorse.bbs_mod.camera.export.RenderJob targetJob = this.job != null ? this.job : mchorse.bbs_mod.camera.export.RenderQueue.getActiveJob();
        if (targetJob != null)
        {
            targetJob.setStatus(cancelled ? mchorse.bbs_mod.camera.export.RenderJob.Status.CANCELLED : mchorse.bbs_mod.camera.export.RenderJob.Status.COMPLETED);
            if (mchorse.bbs_mod.camera.export.RenderQueue.getActiveJob() == targetJob)
            {
                mchorse.bbs_mod.camera.export.RenderQueue.setActiveJob(null);
            }
            this.job = null;
        }

        FinishedListener listener = this.finishedListener;
        this.finishedListener = null;

        if (listener != null)
        {
            listener.onFinished(cancelled);
        }
    }

    protected String resolveMovieName(File folder, String name)
    {
        if (ExportFiles.findExisting(folder, name, this.profile) == null)
        {
            return name;
        }

        if (this.profile != null && this.profile.isOverwrite())
        {
            if (this.profile.getFormat().isImageSequence())
            {
                return name;
            }

            this.replaceTarget = ExportFiles.target(folder, name, this.profile);
        }

        return ExportFiles.uniqueName(folder, name, this.profile);
    }

    private void replaceExisting()
    {
        File video = this.findRecordedVideo(BBSRendering.getVideoFolder());

        if (video != null && !ExportFiles.replace(video, this.replaceTarget))
        {
            VideoRecorder.sendChatMessage("§e" + L10n.lang("bbs.ui.deliver.exists_locked").format(this.replaceTarget.getName(), video.getName()).get());
        }
    }

    private void finishCapturedSounds(MinecraftSoundCapture capture, int recordedFrames)
    {
        capture.end();

        File deferred = this.deferredAudioFile;

        this.deferredAudioFile = null;

        try
        {
            if (recordedFrames <= 0)
            {
                if (deferred != null)
                {
                    deferred.delete();
                }

                return;
            }

            File folder = BBSRendering.getVideoFolder();
            File audio = new File(folder, this.movieName + ".tmp.mix.wav");
            Wave filmAudio = readWave(deferred);

            boolean hasFilmAudio = filmAudio != null || !capture.getExternalTracks().isEmpty();
            boolean hasMinecraftAudio = !capture.getSounds().isEmpty();

            if (BBSSettings.videoExportSplitAudioTracks.get() && hasFilmAudio && hasMinecraftAudio && this.muxSplitTracks(folder, capture, filmAudio, recordedFrames))
            {
                if (deferred != null)
                {
                    deferred.delete();
                }

                return;
            }

            if (!MinecraftSoundMixer.mixToFile(audio, capture.getSounds(), capture.getFrames(), capture.getExternalTracks(), filmAudio, 48000, this.recordingFrameRate, recordedFrames))
            {
                return;
            }

            File video = this.findRecordedVideo(folder);

            if (video == null)
            {
                return;
            }

            File muxed = VideoMuxer.muxTracks(video, java.util.Collections.singletonList(audio), java.util.Collections.emptyList(), this.movieName, this.profile);

            if (muxed == null)
            {
                muxed = VideoMuxer.mux(video, audio, this.movieName);
            }

            if (muxed != null)
            {
                audio.delete();

                if (deferred != null)
                {
                    deferred.delete();
                }
            }
        }
        catch (Throwable e)
        {
            e.printStackTrace();
        }
    }

    private boolean muxSplitTracks(File folder, MinecraftSoundCapture capture, Wave filmAudio, int recordedFrames)
    {
        File filmTrack = new File(folder, this.movieName + ".tmp.film.wav");
        File minecraftTrack = new File(folder, this.movieName + ".tmp.minecraft.wav");

        try
        {
            if (!MinecraftSoundMixer.mixToFile(filmTrack, java.util.Collections.emptyList(), capture.getFrames(), capture.getExternalTracks(), filmAudio, 48000, this.recordingFrameRate, recordedFrames, true))
            {
                return false;
            }

            if (!MinecraftSoundMixer.mixToFile(minecraftTrack, capture.getSounds(), capture.getFrames(), null, null, 48000, this.recordingFrameRate, recordedFrames, true))
            {
                return false;
            }

            File video = this.findRecordedVideo(folder);

            if (video == null)
            {
                return false;
            }

            return VideoMuxer.muxTracks(video, java.util.Arrays.asList(filmTrack, minecraftTrack), java.util.Arrays.asList("Film", "Minecraft"), this.movieName, this.profile) != null;
        }
        catch (Throwable e)
        {
            e.printStackTrace();

            return false;
        }
        finally
        {
            filmTrack.delete();
            minecraftTrack.delete();
        }
    }

    private static Wave readWave(File file)
    {
        if (file == null || !file.isFile())
        {
            return null;
        }

        try (InputStream stream = new FileInputStream(file))
        {
            return new WaveReader().read(stream);
        }
        catch (Exception e)
        {
            e.printStackTrace();

            return null;
        }
    }

    public File getOutputFile()
    {
        return this.state == State.RECORDING && this.movieName != null ? this.findRecordedVideo(BBSRendering.getVideoFolder()) : null;
    }

    private File findRecordedVideo(File folder)
    {
        File base = new File(folder, this.movieName);
        File parent = base.getParentFile();
        File[] files = parent == null ? null : parent.listFiles();

        if (files == null)
        {
            return null;
        }

        String prefix = base.getName() + ".";
        long notBefore = this.recordingStartedAtMs - 10_000L;
        File found = null;

        for (File file : files)
        {
            if (!file.isFile() || !file.getName().startsWith(prefix))
            {
                continue;
            }

            if (ExportFiles.isArtifact(file.getName().substring(prefix.length())))
            {
                continue;
            }

            if (file.lastModified() < notBefore)
            {
                continue;
            }

            if (found == null || file.lastModified() > found.lastModified())
            {
                found = file;
            }
        }

        return found;
    }

    private void reset()
    {
        this.state = State.IDLE;
        this.warmupEndsAtMs = 0L;
        this.audioFile = null;
        this.textureId = 0;
        this.width = 0;
        this.height = 0;
        this.movieName = null;
        this.deferredAudioFile = null;
        this.replaceTarget = null;
        this.recordingFrameRate = 0D;
        this.recordingStartedAtMs = 0L;
    }

    protected String getMovieName()
    {
        return StringUtils.createTimestampFilename();
    }

    protected abstract boolean prepare();

    protected void applyExportTarget()
    {}

    protected void onWarmupStarted()
    {}

    protected boolean shouldAbortWarmup()
    {
        return false;
    }

    protected boolean isWarmupReady()
    {
        return true;
    }

    protected abstract void onRecordingStarted();

    protected abstract boolean isFinished();

    protected abstract void teardown(boolean cancelled);

    @FunctionalInterface
    public interface FinishedListener
    {
        void onFinished(boolean cancelled);
    }
}
