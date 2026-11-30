package mchorse.bbs_mod.recap;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.CreditsScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The moments of play worth marking, watched a game tick at a time: a long fall got away from, a
 * brush with death survived, a death, an advancement, the dragon's death and the end of the game.
 * A survival counts only once its window has passed alive, so it is told of after the fact, with how
 * many ticks ago the moment was. Each kind keeps a pause before it counts again.
 *
 * <p>Nothing here records: it only says what happened, in game ticks.</p>
 */
public class RecapMoments
{
    public enum Kind
    {
        FALL("fall", 2), LOW_HEALTH("low_health", 1), DEATH("death", 3), ADVANCEMENT("advancement", 0), DRAGON("dragon", 4), VICTORY("victory", 5);

        private final String id;
        /** Which of the moments sharing one recap gives it its name: the highest. */
        public final int rank;

        Kind(String id, int rank)
        {
            this.id = id;
            this.rank = rank;
        }
    }

    /** What happened, how to name its marker and a recap made of it, and how many ticks ago. */
    public record Moment(Kind kind, String label, String title, int age)
    {}

    private static final double CLUTCH_FALL = 8D;
    private static final int FALL_WINDOW = 35;
    private static final float LOW_HEALTH = 4F;
    private static final int LOW_WINDOW = 50;
    private static final int COOLDOWN = 80;

    private final Map<Kind, Integer> last = new EnumMap<>(Kind.class);
    private final Set<UUID> dragons = new HashSet<>();
    private int clock;
    private int fallAt = -1;
    private int lowAt = -1;
    private double peak = Double.NaN;
    private double previousY = Double.NaN;
    private float previousHealth = Float.NaN;
    private boolean dead;
    private boolean credits;
    private Object world;

    public void reset()
    {
        this.last.clear();
        this.dragons.clear();
        this.fallAt = this.lowAt = -1;
        this.peak = this.previousY = Double.NaN;
        this.previousHealth = Float.NaN;
        this.dead = this.credits = false;
        this.world = null;
    }

    /**
     * Whether moments count in a game mode: never while spectating, in creative only when the user
     * asks for it, and always otherwise.
     */
    public static boolean allows(GameMode mode, boolean creativeToo)
    {
        if (mode == GameMode.SPECTATOR)
        {
            return false;
        }

        return mode != GameMode.CREATIVE || creativeToo;
    }

    private static boolean allowedNow()
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        GameMode mode = mc.interactionManager == null ? null : mc.interactionManager.getCurrentGameMode();

        return allows(mode, BBSSettings.recapCreativeMoments != null && BBSSettings.recapCreativeMoments.get());
    }

    private void add(List<Moment> moments, Kind kind, String label, String title, int age)
    {
        /* The one door every automatic moment passes: nothing is marked or saved by itself in a mode
         * that is not played, and a moment turned away starts no pause */
        if (!allowedNow())
        {
            return;
        }

        Integer before = this.last.get(kind);

        if (before == null || this.clock - before >= COOLDOWN)
        {
            this.last.put(kind, this.clock);
            moments.add(new Moment(kind, label, title, age));
        }
    }

    private static String name(Kind kind)
    {
        return L10n.lang("bbs.recap.moment." + kind.id).get();
    }

    private static String title(Kind kind)
    {
        return L10n.lang("bbs.recap.moment_name." + kind.id).get();
    }

    /** The marker of an advancement just earned, unless one was marked a moment ago. */
    public List<Moment> advancement(String title)
    {
        List<Moment> moments = new ArrayList<>();

        this.add(moments, Kind.ADVANCEMENT, L10n.lang("bbs.recap.moment.advancement").format(title).get(),
            L10n.lang("bbs.recap.moment_name.advancement").format(title).get(), 0);

        return moments;
    }

    /** The end of the game, seen by its screen, which may hold the world still: asked even while paused. */
    public List<Moment> screen(MinecraftClient mc)
    {
        List<Moment> moments = new ArrayList<>();
        boolean showing = mc.currentScreen instanceof CreditsScreen;

        if (showing && !this.credits)
        {
            this.add(moments, Kind.VICTORY, name(Kind.VICTORY), title(Kind.VICTORY), 0);
        }

        this.credits = showing;

        return moments;
    }

    /** One game tick of the world going on. */
    public List<Moment> tick(MinecraftClient mc)
    {
        List<Moment> moments = new ArrayList<>();
        ClientPlayerEntity player = mc.player;

        this.clock += 1;

        if (player == null || mc.world == null)
        {
            return moments;
        }

        double y = player.getY();
        float health = player.getHealth();

        /* A new world, a portal or a teleport is no fall */
        if (this.world != mc.world || (!Double.isNaN(this.previousY) && Math.abs(y - this.previousY) > 12D))
        {
            this.peak = y;
            this.world = mc.world;
        }

        this.previousY = y;

        boolean died = player.isDead() || health <= 0F;

        if (died)
        {
            if (!this.dead)
            {
                this.add(moments, Kind.DEATH, name(Kind.DEATH), title(Kind.DEATH), 0);
            }

            /* Ending in death, nothing was got away from */
            this.fallAt = this.lowAt = -1;
            this.peak = y;
        }
        else if (player.isCreative() || player.isSpectator() || player.getAbilities().flying)
        {
            this.fallAt = this.lowAt = -1;
            this.peak = y;
        }
        else
        {
            boolean safe = player.isOnGround() || player.isTouchingWater() || player.isClimbing() || player.hasVehicle() || player.isFallFlying();

            if (!safe)
            {
                this.peak = Double.isNaN(this.peak) ? y : Math.max(this.peak, y);
            }
            else
            {
                if (this.peak - y >= CLUTCH_FALL && this.fallAt < 0)
                {
                    this.fallAt = this.clock;
                }

                this.peak = y;
            }

            if (health <= LOW_HEALTH && this.previousHealth > LOW_HEALTH && this.lowAt < 0)
            {
                this.lowAt = this.clock;
            }

            if (this.fallAt >= 0 && this.clock - this.fallAt >= FALL_WINDOW)
            {
                this.add(moments, Kind.FALL, name(Kind.FALL), title(Kind.FALL), this.clock - this.fallAt);
                this.fallAt = -1;
            }

            if (this.lowAt >= 0 && this.clock - this.lowAt >= LOW_WINDOW)
            {
                this.add(moments, Kind.LOW_HEALTH, name(Kind.LOW_HEALTH), title(Kind.LOW_HEALTH), this.clock - this.lowAt);
                this.lowAt = -1;
            }
        }

        this.dead = died;
        this.previousHealth = health;

        if ("minecraft:the_end".equals(RecapWorldOverlay.dimensionOf(mc.world)))
        {
            for (Entity entity : mc.world.getEntities())
            {
                if (entity instanceof EnderDragonEntity dragon && dragon.getHealth() <= 0F && this.dragons.add(dragon.getUuid()))
                {
                    this.add(moments, Kind.DRAGON, name(Kind.DRAGON), title(Kind.DRAGON), 0);
                }
            }
        }

        return moments;
    }
}
