package mchorse.bbs_mod.ui.recap;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.AudioRenderer;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.film.VideoExportSession;
import mchorse.bbs_mod.recap.RecapRecord;
import mchorse.bbs_mod.recap.RecapScene;
import mchorse.bbs_mod.recap.RecapWorldOverlay;
import mchorse.bbs_mod.utils.StringUtils;

import java.io.File;
import java.util.List;

/**
 * A video of a recap, from the start of its timeline to its end, through the shared video
 * recorder, the same one the film studio delivers with.
 *
 * <p><b>Time.</b> While a video is recorded the game runs a fixed share of a tick a frame, the
 * video's frame rate, whatever the machine can draw; the recap plays on those ticks, so every frame
 * is the timeline at {@code ticks + transition} exactly and two exports of one recap are the same
 * video.</p>
 *
 * <p><b>Whole frames.</b> The recap's blocks are all put in with their light before a frame is
 * drawn, and a frame whose blocks or light are not done is held, the clock not moving on, until
 * they are ({@link RecapWorldOverlay#isSettled}). The warm up only ends once the first moment is
 * settled.</p>
 *
 * <p>Everything the viewport shows is in the video: the clips, the effects, the time of day, the
 * weather and the view settings; the sound clips are rendered into the video's sound track, and
 * the game's own sounds with it when the video settings ask for them.</p>
 */
public class RecapVideoExport extends VideoExportSession
{
    private final UIRecapEditor editor;
    private UIRecapRenderOverlay overlay;
    private int warmupTicks;
    private int settledTicks;
    private int exportTicks;
    private net.minecraft.world.GameMode savedGameMode;
    private boolean savedFlying;
    private boolean savedAllowFlying;
    private java.util.UUID savedPlayerId;

    public RecapVideoExport(UIRecapEditor editor)
    {
        this.editor = editor;
    }

    private String movieName;

    /**
     * Starts the export as the delivery panel set it up: its profile (format, codec, frame rate,
     * range), the file's name and the size; false when it could not be started.
     */
    public boolean start(mchorse.bbs_mod.camera.export.VideoExportProfile profile, String name, int width, int height)
    {
        this.profile = profile;
        this.movieName = name;

        width = Math.max(2, width);
        height = Math.max(2, height);
        width += width % 2;
        height += height % 2;

        /* At least a short warm up: the frame is resized and the first moment settles in it */
        long delay = Math.max(250L, (long) (Math.max(0F, BBSSettings.videoDelay.get()) * 1000F));

        return this.begin(BBSRendering.getTexture().id, width, height, delay);
    }

    @Override
    protected boolean prepare()
    {
        RecapRecord record = this.editor.getRecord();

        if (record == null || !this.editor.isSceneShown())
        {
            return false;
        }

        int length = Math.max(1, this.editor.getLength());

        this.startTick = 0;
        this.endTick = length;

        /* The delivery panel's own range, kept inside the timeline */
        if (this.profile != null && this.profile.getRangeType() == mchorse.bbs_mod.camera.export.VideoExportProfile.RangeType.CUSTOM)
        {
            this.startTick = Math.max(0, Math.min(length - 1, this.profile.getCustomStartTick()));
            this.endTick = this.profile.getCustomEndTick() > 0 ? Math.min(length, this.profile.getCustomEndTick()) : length;
            this.endTick = Math.max(this.startTick + 1, this.endTick);
        }

        if (BBSSettings.videoExportAudio.get())
        {
            List<AudioClip> audio = record.clips.getClips(AudioClip.class);

            if (!audio.isEmpty())
            {
                File file = new File(BBSRendering.getVideoFolder(), StringUtils.createTimestampFilename() + ".wav");

                try
                {
                    if (AudioRenderer.renderAudio(file, audio, length, 48000, TimeUtils.toSeconds(this.startTick), TimeUtils.toSeconds(this.endTick)))
                    {
                        this.audioFile = file;
                    }
                }
                catch (Exception e)
                {
                    mchorse.bbs_mod.BBSMod.LOGGER.warn("Recap export could not render its sound track", e);
                }
            }
        }

        this.editor.stopPlayback();
        this.editor.setFlight(false);
        this.enterExportSpectator();
        this.editor.seekForExport(this.startTick);
        this.warmupTicks = 0;
        this.settledTicks = 0;
        this.exportTicks = 0;

        return true;
    }

    /** Switches the singleplayer host player to Spectator during export so dimension jumps never drop them into the void. */
    private void enterExportSpectator()
    {
        net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
        net.minecraft.server.integrated.IntegratedServer server = mc == null ? null : mc.getServer();

        if (server == null || mc.player == null)
        {
            return;
        }

        java.util.UUID uuid = mc.player.getUuid();

        this.savedPlayerId = uuid;
        this.savedGameMode = null;

        server.execute(() ->
        {
            net.minecraft.server.network.ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);

            if (player == null)
            {
                return;
            }

            this.savedGameMode = player.interactionManager.getGameMode();
            this.savedFlying = player.getAbilities().flying;
            this.savedAllowFlying = player.getAbilities().allowFlying;

            if (this.savedGameMode != net.minecraft.world.GameMode.SPECTATOR)
            {
                player.changeGameMode(net.minecraft.world.GameMode.SPECTATOR);
            }

            player.fallDistance = 0F;
            player.setVelocity(net.minecraft.util.math.Vec3d.ZERO);
        });
    }

    /** Restores the live player's original game mode once export finishes or is cancelled. */
    private void restoreExportGameMode()
    {
        net.minecraft.world.GameMode mode = this.savedGameMode;
        java.util.UUID uuid = this.savedPlayerId;
        boolean flying = this.savedFlying;
        boolean allowFlying = this.savedAllowFlying;

        this.savedGameMode = null;
        this.savedPlayerId = null;

        if (mode == null || uuid == null)
        {
            return;
        }

        net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
        net.minecraft.server.integrated.IntegratedServer server = mc == null ? null : mc.getServer();

        if (server == null)
        {
            return;
        }

        server.execute(() ->
        {
            net.minecraft.server.network.ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);

            if (player == null)
            {
                return;
            }

            player.fallDistance = 0F;
            player.setVelocity(net.minecraft.util.math.Vec3d.ZERO);

            if (player.interactionManager.getGameMode() != mode)
            {
                player.changeGameMode(mode);
            }

            if (mode == net.minecraft.world.GameMode.CREATIVE || mode == net.minecraft.world.GameMode.SPECTATOR)
            {
                player.getAbilities().allowFlying = allowFlying || mode == net.minecraft.world.GameMode.CREATIVE || mode == net.minecraft.world.GameMode.SPECTATOR;
                player.getAbilities().flying = flying;
                player.sendAbilitiesUpdate();
            }
        });
    }

    @Override
    protected String getMovieName()
    {
        if (this.movieName != null && !this.movieName.trim().isEmpty())
        {
            return uniqueName(BBSRendering.getVideoFolder(), this.movieName.trim());
        }

        RecapRecord record = this.editor.getRecord();
        String name = record == null ? "recap" : record.name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();

        return (name.isEmpty() ? "recap" : name) + " " + StringUtils.createTimestampFilename();
    }

    /** A name no earlier video of the folder has, so the encoder never stops to ask about one. */
    private static String uniqueName(File folder, String base)
    {
        String candidate = base;

        for (int i = 1; taken(folder, candidate); i++)
        {
            candidate = base + " " + i;
        }

        return candidate;
    }

    private static boolean taken(File folder, String base)
    {
        File[] files = folder.listFiles();

        if (files == null)
        {
            return false;
        }

        String prefix = (base + ".").toLowerCase();

        for (File file : files)
        {
            String name = file.getName().toLowerCase();

            if (name.startsWith(prefix) && !isExportArtifact(name.substring(prefix.length())))
            {
                return true;
            }
        }

        return false;
    }

    @Override
    protected void applyExportTarget()
    {
        BBSRendering.setCustomSize(true, this.width, this.height);

        mchorse.bbs_mod.ui.framework.UIContext context = this.editor.getContext();

        if (context != null && this.overlay == null)
        {
            RecapRecord record = this.editor.getRecord();
            String shown = this.movieName != null && !this.movieName.trim().isEmpty() ? this.movieName.trim() : record == null ? "recap" : record.name;

            this.overlay = new UIRecapRenderOverlay(this.editor, this);
            this.overlay.attach(context, shown);
        }
    }

    @Override
    protected void onWarmupStarted()
    {
        this.editor.stopPlayback();

        RecapRecord record = this.editor.getRecord();
        int srcStart = record == null ? 0 : (int) Math.floor(mchorse.bbs_mod.recap.RecapClips.sourceTime(record.clips, this.startTick));

        mchorse.bbs_mod.recap.RecapSettler.settleForExportStart(net.minecraft.client.MinecraftClient.getInstance().world, record, RecapScene.getData(), RecapScene.effectiveDimension(), srcStart);
    }

    @Override
    protected boolean shouldAbortWarmup()
    {
        return this.editor.getRecord() == null || !this.editor.isSceneShown();
    }

    /** The warm up ends deterministically once the first moment's blocks, light and pre-roll are settled. */
    @Override
    protected boolean isWarmupReady()
    {
        this.warmupTicks += 1;

        /* Light that never settles must not keep the video from ever starting */
        if (this.warmupTicks > 200)
        {
            return true;
        }

        if (!RecapScene.isActive() || RecapScene.isTraveling() || !RecapWorldOverlay.isSettled())
        {
            this.settledTicks = 0;

            return false;
        }

        this.settledTicks += 1;

        return this.settledTicks >= 3;
    }

    @Override
    protected void onRecordingStarted()
    {
        this.exportTicks = 0;
        this.editor.seekForExport(this.startTick);
        this.editor.startPlayback();
    }

    @Override
    protected boolean isFinished()
    {
        this.exportTicks += 1;

        if (this.exportTicks < 2)
        {
            return false;
        }

        return this.editor.getRecord() == null || !this.editor.isSceneShown()
            || !this.editor.isPlaying() || this.editor.getCursor() >= this.endTick;
    }

    @Override
    protected void teardown(boolean cancelled)
    {
        if (this.overlay != null)
        {
            this.overlay.detach();
            this.overlay = null;
        }

        this.restoreExportGameMode();
        this.editor.stopPlayback();
        this.editor.restoreSceneSize();
        this.editor.onExportFinished(cancelled);
    }
}
