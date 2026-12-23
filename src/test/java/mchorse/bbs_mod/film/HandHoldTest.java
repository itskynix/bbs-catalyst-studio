package mchorse.bbs_mod.film;

import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.StubEntity;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;

public class HandHoldTest
{
    public static void main(String[] args)
    {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();

        ReplayKeyframes keyframes = new ReplayKeyframes("keyframes");
        StubEntity entity = new StubEntity(null);

        for (int tick = 0; tick < 60; tick++)
        {
            entity.getHold().recorded = tick >= 20 && tick < 40 ? "door" : "";
            keyframes.record(tick, entity, null);
        }

        keyframes.compressItemChannels();

        check(keyframes.holding.getKeyframes().size() == 2, "one key for the grip and one for the release, got " + keyframes.holding.getKeyframes().size());
        check(HandHold.sample(keyframes.holding, 10F).weight() == 0F, "the hand rests long before the grip");
        check(HandHold.sample(keyframes.holding, 20F).weight() == 1F, "the hand is on the handle at the grip");
        check(HandHold.sample(keyframes.holding, 39.9F).weight() == 1F, "the hand stays on the handle");
        check(HandHold.sample(keyframes.holding, 60F).weight() == 0F, "the hand rests after the release");

        float before = 0F;
        boolean released = false;

        for (float tick = 0F; tick < 60F; tick += 0.25F)
        {
            HandHold.Grip grip = HandHold.sample(keyframes.holding, tick);

            check(Math.abs(grip.weight() - before) < 0.1F, "no jump at " + tick);
            check(grip.weight() == 0F || grip.id().equals("door"), "the door stays the same at " + tick);
            check(!released || grip.weight() <= before, "the hand only lowers after the release at " + tick);

            before = grip.weight();
            released |= tick >= 40F;
        }

        ReplayKeyframes later = new ReplayKeyframes("keyframes");

        entity.getHold().recorded = "";

        for (int tick = 0; tick < 5; tick++)
        {
            later.record(tick, entity, null);
        }

        check(later.holding.isEmpty(), "no keys without a grip");

        keyframes.copyOver(later, 30);

        check(HandHold.sample(keyframes.holding, 29F).weight() == 1F, "the earlier part keeps the grip");
        check(HandHold.sample(keyframes.holding, 45F).weight() == 0F, "a new take without a grip lets go");

        System.out.println("HandHoldTest passed");
    }

    private static void check(boolean value, String message)
    {
        if (!value)
        {
            throw new AssertionError(message);
        }
    }
}
