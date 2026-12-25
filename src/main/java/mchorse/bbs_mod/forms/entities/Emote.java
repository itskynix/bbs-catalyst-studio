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

    TAP_CARD("tap_card", Kind.GESTURE, 32F, Group.SCENE),
    SHAKE_COAT("shake_coat", Kind.GESTURE, 64F, Group.SCENE),
    PRESS_BUTTON("press_button", Kind.GESTURE, 0F, Group.SCENE),
    SIP("sip", Kind.GESTURE, 80F, Group.SCENE),
    RADIO("radio", Kind.GESTURE, 0F, Group.SCENE),
    WRITE("write", Kind.GESTURE, 0F, Group.SCENE),
    STARTLE("startle", Kind.GESTURE, 34F, Group.SCENE),
    RUB_HEAD("rub_head", Kind.GESTURE, 0F, Group.SCENE),

    NOD("nod", Kind.GESTURE, 34F, Group.TALK),
    SHAKE_HEAD("shake_head", Kind.GESTURE, 38F, Group.TALK),
    TALK("talk", Kind.GESTURE, 0F, Group.TALK),
    BECKON("beckon", Kind.GESTURE, 0F, Group.TALK),
    HALT("halt", Kind.GESTURE, 0F, Group.TALK),
    BOW("bow", Kind.GESTURE, 54F, Group.TALK),
    SALUTE("salute", Kind.GESTURE, 0F, Group.TALK),
    WHISPER("whisper", Kind.GESTURE, 0F, Group.TALK),
    SCOUT("scout", Kind.GESTURE, 0F, Group.TALK),
    CHECK_WATCH("check_watch", Kind.GESTURE, 56F, Group.TALK),
    PHONE("phone", Kind.GESTURE, 0F, Group.TALK),

    CHEER("cheer", Kind.GESTURE, 0F, Group.FEELING),
    LAUGH("laugh", Kind.GESTURE, 0F, Group.FEELING),
    CRY("cry", Kind.GESTURE, 0F, Group.FEELING),
    FACEPALM("facepalm", Kind.GESTURE, 0F, Group.FEELING),
    ANGER("anger", Kind.GESTURE, 0F, Group.FEELING),
    SHIVER("shiver", Kind.GESTURE, 0F, Group.FEELING),
    PLEAD("plead", Kind.GESTURE, 0F, Group.FEELING),
    DANCE("dance", Kind.GESTURE, 0F, Group.FEELING),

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
    public final Group group;

    private Emote(String id, Kind kind, float duration)
    {
        this(id, kind, duration, Group.POSE);
    }

    private Emote(String id, Kind kind, float duration, Group group)
    {
        this.group = group;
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

    public static List<Emote> menu(Group group)
    {
        List<Emote> emotes = list(true);

        emotes.removeIf((emote) -> emote.group != group);

        return emotes;
    }

    public boolean isOver(float time)
    {
        return this.duration > 0F && time >= this.duration;
    }

    public boolean usesRightArm()
    {
        return this != STRETCH && this != NOD && this != SHAKE_HEAD && this != CHECK_WATCH;
    }

    public boolean usesLeftArm()
    {
        return switch (this)
        {
            case STRETCH, WAVE, POINT, DISMISS, TAP_CARD, SIP, RADIO, NOD, SHAKE_HEAD, BECKON, HALT, WHISPER, SCOUT, PHONE, FACEPALM -> false;
            default -> true;
        };
    }

    public boolean usesLegs()
    {
        return this.kind != Kind.GESTURE && this != ARMS_SPREAD && this != HAND_ON_CHEST && this != HANDS_BEHIND_HEAD && this != FACE_DOWN;
    }

    public enum Group
    {
        POSE, TALK, FEELING, SCENE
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
