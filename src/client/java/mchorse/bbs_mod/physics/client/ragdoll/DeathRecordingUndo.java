package mchorse.bbs_mod.physics.client.ragdoll;

import mchorse.bbs_mod.film.replays.Replay;

public interface DeathRecordingUndo
{
    void bbs_physics$beginRecording(Replay replay);
    void bbs_physics$endRecording();
}
