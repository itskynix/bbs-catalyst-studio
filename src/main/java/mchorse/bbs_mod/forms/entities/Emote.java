package mchorse.bbs_mod.forms.entities;

import java.util.ArrayList;
import java.util.List;

public enum Emote
{
    ARMS_CROSSED("arms_crossed", Kind.GESTURE, 0F),
    HANDS_ON_HIPS("hands_on_hips", Kind.GESTURE, 0F),
    WALL_LEAN("wall_lean", Kind.GESTURE, 0F),
    THINKING("thinking", Kind.GESTURE, 0F),
    WAVE("wave", Kind.GESTURE, 0F),
    SHRUG("shrug", Kind.GESTURE, 34F),
    CLAP("clap", Kind.GESTURE, 0F),
    POINT("point", Kind.GESTURE, 0F),
    COVER_FACE("cover_face", Kind.GESTURE, 0F),
    STRETCH("stretch", Kind.GESTURE, 76F),
    DISMISS("dismiss", Kind.GESTURE, 26F),

    TAP_CARD("tap_card", Kind.GESTURE, 32F, true),
    SHAKE_COAT("shake_coat", Kind.GESTURE, 64F, true),
    PRESS_BUTTON("press_button", Kind.GESTURE, 0F, true),
    SIP("sip", Kind.GESTURE, 80F, true),
    RADIO("radio", Kind.GESTURE, 0F, true),
    WRITE("write", Kind.GESTURE, 0F, true),
    STARTLE("startle", Kind.GESTURE, 34F, true),
    RUB_HEAD("rub_head", Kind.GESTURE, 0F, true),

    LEG_OVER("leg_over", Kind.SITTING, 0F),
    KNEES_HUGGED("knees_hugged", Kind.SITTING, 0F),
    ELBOWS_ON_KNEES("elbows_on_knees", Kind.SITTING, 0F),
    ONE_KNEE("one_knee", Kind.SITTING, 0F),
    ARMS_SPREAD("arms_spread", Kind.SITTING, 0F),

    HAND_ON_CHEST("hand_on_chest", Kind.LYING, 0F),
    HANDS_BEHIND_HEAD("hands_behind_head", Kind.LYING, 0F),
    FACE_DOWN("face_down", Kind.LYING, 0F),
    FETAL("fetal", Kind.LYING, 0F),
    STARFISH("starfish", Kind.LYING, 0F);

    public final String id;
    public final Kind kind;
    public final float duration;
    public final boolean scene;

    private Emote(String id, Kind kind, float duration)
    {
        this(id, kind, duration, false);
    }

    private Emote(String id, Kind kind, float duration, boolean scene)
    {
        this.scene = scene;
        this.id = id;
        this.kind = kind;
        this.duration = duration;
    }

    public static Emote get(String id)
    {
        for (Emote emote : values())
        {
            if (emote.id.equals(id))
            {
                return emote;
            }
        }

        return null;
    }

    public static List<Emote> list(boolean gestures)
    {
        List<Emote> emotes = new ArrayList<>();

        for (Emote emote : values())
        {
            if ((emote.kind == Kind.GESTURE) == gestures)
            {
                emotes.add(emote);
            }
        }

        return emotes;
    }

    public static List<Emote> menu()
    {
        List<Emote> emotes = list(true);

        emotes.removeIf((emote) -> emote.scene);

        return emotes;
    }

    public boolean isOver(float time)
    {
        return this.duration > 0F && time >= this.duration;
    }

    public boolean usesRightArm()
    {
        return this != STRETCH;
    }

    public boolean usesLeftArm()
    {
        return this != STRETCH && this != WAVE && this != POINT && this != DISMISS && this != TAP_CARD && this != SIP && this != RADIO;
    }

    public boolean usesLegs()
    {
        return this.kind != Kind.GESTURE && this != ARMS_SPREAD && this != HAND_ON_CHEST && this != HANDS_BEHIND_HEAD && this != FACE_DOWN;
    }

    public enum Kind
    {
        GESTURE(7F), SITTING(14F), LYING(14F);

        public final float blend;

        private Kind(float blend)
        {
            this.blend = blend;
        }
    }
}
