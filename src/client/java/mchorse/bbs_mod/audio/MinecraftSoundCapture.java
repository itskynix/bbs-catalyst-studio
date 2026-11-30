package mchorse.bbs_mod.audio;

import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.MathUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.Sound;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundInstanceListener;
//? if >=1.20.4 {
import net.minecraft.client.sound.SoundListenerTransform;
//?}
import net.minecraft.client.sound.TickableSoundInstance;
import net.minecraft.client.sound.WeightedSoundSet;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class MinecraftSoundCapture implements SoundInstanceListener
{
    private final List<CapturedSound> sounds = new ArrayList<>();
    private final List<ListenerFrame> frames = new ArrayList<>();
    private final List<CapturedSound> playingLoops = new ArrayList<>();

    private final List<ExternalTrack> externalTracks = new ArrayList<>();
    private final Map<Object, ExternalTrack> externalByOwner = new IdentityHashMap<>();

    private boolean active;

    public boolean isActive()
    {
        return this.active;
    }

    public List<CapturedSound> getSounds()
    {
        return this.sounds;
    }

    public List<ListenerFrame> getFrames()
    {
        return this.frames;
    }

    public List<ExternalTrack> getExternalTracks()
    {
        return this.externalTracks;
    }

    public int getCurrentFrame()
    {
        return this.frames.size();
    }

    public void reportExternal(Object owner, Link link, double sourceSec, float gainL, float gainR, float pitch, float lowPass, boolean loop)
    {
        if (!this.active || owner == null || link == null)
        {
            return;
        }

        ExternalTrack track = this.externalByOwner.get(owner);

        if (track == null || !track.link.equals(link))
        {
            track = new ExternalTrack(link);

            this.externalByOwner.put(owner, track);
            this.externalTracks.add(track);
        }

        track.loop = loop;
        track.put(this.frames.size(), new ExternalFrame(sourceSec, gainL, gainR, pitch, lowPass));
    }

    public void begin()
    {
        this.end();

        this.sounds.clear();
        this.frames.clear();
        this.externalTracks.clear();
        this.externalByOwner.clear();
        this.active = true;

        MinecraftClient.getInstance().getSoundManager().registerListener(this);
    }

    public void end()
    {
        if (!this.active)
        {
            return;
        }

        this.active = false;
        this.externalByOwner.clear();

        MinecraftClient.getInstance().getSoundManager().unregisterListener(this);

        for (CapturedSound loop : this.playingLoops)
        {
            loop.instance = null;
        }

        this.playingLoops.clear();
    }

    public void captureFrame()
    {
        if (!this.active)
        {
            return;
        }

        net.minecraft.client.sound.SoundManager soundManager = MinecraftClient.getInstance().getSoundManager();
        Iterator<CapturedSound> it = this.playingLoops.iterator();

        while (it.hasNext())
        {
            CapturedSound loop = it.next();

            try
            {
                if (!this.hasLoopEnded(soundManager, loop))
                {
                    loop.track.add(new LoopFrame(
                        MathUtils.clamp(loop.instance.getVolume(), 0F, 1F),
                        MathUtils.clamp(loop.instance.getPitch(), 0.5F, 2F),
                        loop.instance.getX(), loop.instance.getY(), loop.instance.getZ()
                    ));

                    continue;
                }
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }

            loop.endFrame = this.frames.size();
            loop.instance = null;

            it.remove();
        }

        //? if >=1.20.4 {
        SoundListenerTransform transform = soundManager.getListenerTransform();
        Vec3d position = transform.position();
        Vec3d right = transform.right();
        //?} else {
        /*net.minecraft.client.render.Camera camera = MinecraftClient.getInstance().gameRenderer.getCamera();
        Vec3d position = camera.getPos();
        org.joml.Vector3f horizontal = camera.getHorizontalPlane();
        Vec3d right = new Vec3d(horizontal.x, horizontal.y, horizontal.z);
        *///?}

        this.frames.add(new ListenerFrame(position.x, position.y, position.z, right.x, right.y, right.z));
    }

    private boolean hasLoopEnded(net.minecraft.client.sound.SoundManager soundManager, CapturedSound loop)
    {
        if (loop.instance instanceof TickableSoundInstance tickable && tickable.isDone())
        {
            return true;
        }

        if (soundManager.isPlaying(loop.instance))
        {
            loop.seenPlaying = true;

            return false;
        }

        return loop.seenPlaying;
    }

    //? if >=1.20.4 {
    @Override
    public void onSoundPlayed(SoundInstance instance, WeightedSoundSet soundSet, float range)
    {
        if (!this.active)
        {
            return;
        }

        try
        {
            this.capture(instance, range);
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }
    //?} else {
    /*@Override
    public void onSoundPlayed(SoundInstance instance, WeightedSoundSet soundSet)
    {
        if (!this.active)
        {
            return;
        }

        try
        {
            float range = Math.max(instance.getVolume(), 1.0f) * 16.0f;
            this.capture(instance, range);
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }
    *///?}

    private void capture(SoundInstance instance, float range)
    {
        SoundCategory category = instance.getCategory();

        if (category == SoundCategory.MUSIC)
        {
            return;
        }

        boolean relative = instance.isRelative();
        SoundInstance.AttenuationType attenuationType = instance.getAttenuationType();

        if (category == SoundCategory.MASTER && relative && attenuationType == SoundInstance.AttenuationType.NONE)
        {
            return;
        }

        Sound sound = instance.getSound();

        if (sound == null)
        {
            return;
        }

        float volume = MathUtils.clamp(instance.getVolume(), 0F, 1F);
        float pitch = MathUtils.clamp(instance.getPitch(), 0.5F, 2F);
        boolean loop = instance.isRepeatable() && instance.getRepeatDelay() == 0;

        if (volume <= 0F && !loop)
        {
            return;
        }

        CapturedSound captured = new CapturedSound(
            sound.getLocation(),
            this.frames.size(),
            instance.getX(), instance.getY(), instance.getZ(),
            relative,
            attenuationType == SoundInstance.AttenuationType.LINEAR,
            volume, pitch, range, loop
        );

        this.sounds.add(captured);

        if (loop)
        {
            captured.instance = instance;

            this.playingLoops.add(captured);
        }
    }

    public static class CapturedSound
    {
        public final Identifier location;
        public final int frame;

        public final double x;
        public final double y;
        public final double z;

        public final boolean relative;
        public final boolean attenuate;
        public final float volume;
        public final float pitch;
        public final float range;
        public final boolean loop;

        public final List<LoopFrame> track;

        public int endFrame = -1;

        private SoundInstance instance;
        private boolean seenPlaying;

        public CapturedSound(Identifier location, int frame, double x, double y, double z, boolean relative, boolean attenuate, float volume, float pitch, float range, boolean loop)
        {
            this.location = location;
            this.frame = frame;
            this.x = x;
            this.y = y;
            this.z = z;
            this.relative = relative;
            this.attenuate = attenuate;
            this.volume = volume;
            this.pitch = pitch;
            this.range = range;
            this.loop = loop;
            this.track = loop ? new ArrayList<>() : null;
        }

        public LoopFrame getTrackFrame(int frameIndex)
        {
            if (this.track == null || this.track.isEmpty())
            {
                return null;
            }

            return this.track.get(MathUtils.clamp(frameIndex - this.frame, 0, this.track.size() - 1));
        }
    }

    public static class LoopFrame
    {
        public final float volume;
        public final float pitch;
        public final double x;
        public final double y;
        public final double z;

        public LoopFrame(float volume, float pitch, double x, double y, double z)
        {
            this.volume = volume;
            this.pitch = pitch;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    public static class ExternalTrack
    {
        public final Link link;
        public boolean loop;
        public final Map<Integer, ExternalFrame> frames = new HashMap<>();
        public int minFrame = Integer.MAX_VALUE;
        public int maxFrame = Integer.MIN_VALUE;

        public ExternalTrack(Link link)
        {
            this.link = link;
        }

        public void put(int frame, ExternalFrame state)
        {
            this.frames.put(frame, state);
            this.minFrame = Math.min(this.minFrame, frame);
            this.maxFrame = Math.max(this.maxFrame, frame);
        }
    }

    public static class ExternalFrame
    {
        public final double sourceSec;
        public final float gainL;
        public final float gainR;
        public final float pitch;
        public final float lowPass;

        public ExternalFrame(double sourceSec, float gainL, float gainR, float pitch, float lowPass)
        {
            this.sourceSec = sourceSec;
            this.gainL = gainL;
            this.gainR = gainR;
            this.pitch = pitch;
            this.lowPass = lowPass;
        }
    }

    public static class ListenerFrame
    {
        public final double x;
        public final double y;
        public final double z;
        public final double rightX;
        public final double rightY;
        public final double rightZ;

        public ListenerFrame(double x, double y, double z, double rightX, double rightY, double rightZ)
        {
            this.x = x;
            this.y = y;
            this.z = z;
            this.rightX = rightX;
            this.rightY = rightY;
            this.rightZ = rightZ;
        }
    }
}
