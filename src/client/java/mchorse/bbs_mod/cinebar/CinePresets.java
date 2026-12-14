package mchorse.bbs_mod.cinebar;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Map;

public final class CinePresets
{
    private static final Map<String, String> EASING = Map.of(
        "smooth", "sine_inout",
        "ease", "quad_inout",
        "ease_in", "quad_in",
        "ease_out", "quad_out",
        "ease_inout", "quad_inout",
        "step", "constant",
        "hold", "constant"
    );

    private CinePresets()
    {}

    public static String easing(String value)
    {
        return EASING.getOrDefault(value.toLowerCase(Locale.ROOT), value.toLowerCase(Locale.ROOT));
    }

    public static Map<String, String> commands()
    {
        Map<String, String> commands = new LinkedHashMap<>();

        commands.put("walk", "walk");
        commands.put("run", "run");
        commands.put("sit", "sit");
        commands.put("stand", "stand");
        commands.put("idle", "idle");
        commands.put("crouch", "crouch");
        commands.put("wave", "wave");
        commands.put("jump", "jump");
        commands.put("arm_swing", "#mode=relative\n@tick 0 smooth\nanimate(\"right_arm\", -25, 0, 0)\n@tick 8 smooth\nanimate(\"right_arm\", 35, 0, 0)");
        commands.put("head_turn", "#mode=absolute\n@tick 0 linear\nanimate(\"head\", 0, 0, 0)\n@tick 10 smooth\nanimate(\"head\", 0, 20, 0)");
        commands.put("skin", "@tick 0 Name-Steve\n@tick 40 Name-Alex:pop");
        commands.put("sword", "@tick 0 linear\nitem(\"diamond_sword\", \"main\")\n@tick 16 linear\nhideItem(\"main\")");
        commands.put("pickaxe", "@tick 0 linear\nitem(\"iron_pickaxe\", \"main\")\n@tick 20 linear\nhideItem(\"main\")");
        commands.put("fire", "@tick 0 linear\nparticle(\"fire\", \"right_arm_end\")\n@tick 40 linear\nparticleStop(\"right_arm_end\")");
        commands.put("sparks", "@tick 0 linear\nparticleBurst(\"sparks\", \"right_arm_end\", count=40)");
        commands.put("magic", "@tick 0 linear\nparticle(\"magic\", \"right_arm_end\", color=\"#55AAFF\", color2=\"#FFFFFF\", rate=60, duration=40)");
        commands.put("trail", "@tick 0 linear\nparticle(\"trail\", \"right_arm_end\", duration=30)");
        commands.put("landing", "@tick 0 linear\nparticleBurst(\"landing\", \"root\")");
        commands.put("cam_follow", "camShot(\"follow\", 40, \"chest\")");
        commands.put("cam_closeup", "camShot(\"closeup\", 40, \"head\")");
        commands.put("cam_medium", "camShot(\"medium\", 40, \"chest\")");
        commands.put("cam_wide", "camShot(\"wide\", 40, \"feet\")");
        commands.put("cam_orbit", "camShot(\"orbit\", 80, \"chest\")");
        commands.put("cam_dolly", "camera(\"dolly\", 40, 3, 0, 0)");
        commands.put("cam_fov", "camFov(20, 70)");

        return commands;
    }

    public static String fromNaturalLanguage(String input)
    {
        String text = input.toLowerCase(Locale.ROOT)
            .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g').replace('ü', 'u')
            .replace('ö', 'o').replace('ç', 'c');
        String item = null;

        if (text.contains("netherite") || text.contains("netherit")) item = "netherite_sword";
        else if (text.contains("diamond") || text.contains("elmas")) item = text.contains("kaz") || text.contains("pickaxe") ? "diamond_pickaxe" : "diamond_sword";
        else if (text.contains("kaz") || text.contains("pickaxe")) item = "iron_pickaxe";
        else if (text.contains("balta") || text.contains("axe")) item = "iron_axe";
        else if (text.contains("yay") || text.contains("bow")) item = "bow";
        else if (text.contains("kalkan") || text.contains("shield")) item = "shield";
        else if (text.contains("mesale") || text.contains("torch")) item = "torch";
        else if (text.contains("kilic") || text.contains("sword")) item = "iron_sword";

        if (item == null)
        {
            return particleFromText(text);
        }

        List<String> statements = new ArrayList<>();
        boolean hide = text.contains("gizle") || text.contains("sakla") || text.contains("sheath") || text.contains("hide");
        boolean show = text.contains("cikar") || text.contains("cek") || text.contains("equip") || text.contains("draw")
            || text.contains("kaldir") || text.contains("raise");
        boolean swing = text.contains("savur") || text.contains("salla") || text.contains("swing");
        boolean mine = text.contains("kaz") || text.contains("mine");

        if (show || swing || mine || !hide)
        {
            statements.add("@tick 0 linear");
            statements.add("item(\"" + item + "\", \"main\")");
        }
        if (swing)
        {
            statements.add("@tick 3 smooth");
            statements.add("animate(\"right_arm\", -35, 0, 0)");
            statements.add("@tick 7 smooth");
            statements.add("animate(\"right_arm\", 55, 0, 0)");
            statements.add("@tick 12 smooth");
            statements.add("animate(\"right_arm\", 0, 0, 0)");
        }
        if (mine)
        {
            statements.add("@tick 3 smooth");
            statements.add("animate(\"right_arm\", 35, 0, 0)");
            statements.add("@tick 7 smooth");
            statements.add("animate(\"right_arm\", -25, 0, 0)");
            statements.add("@tick 12 smooth");
            statements.add("animate(\"right_arm\", 0, 0, 0)");
        }
        if (hide)
        {
            statements.add("@tick 16 linear");
            statements.add("hideItem(\"main\")");
        }

        return String.join("\n", statements);
    }

    public static String format(String input)
    {
        StringBuilder output = new StringBuilder();

        for (String line : input.replace("\r", "").split("\n"))
        {
            String trimmed = line.trim();
            if (trimmed.startsWith("@tick "))
            {
                String[] parts = trimmed.split("\\s+");
                if (parts.length == 3) parts[2] = easing(parts[2]);
                trimmed = String.join(" ", parts);
            }
            if (!trimmed.isEmpty())
            {
                if (output.length() > 0) output.append('\n');
                output.append(trimmed);
            }
        }

        return output.toString();
    }

    private static final String[][] PARTICLE_WORDS = {
        {"fire", "ates", "alev", "fire"}, {"soul_fire", "ruh atesi", "mavi alev"}, {"smoke", "duman", "smoke"},
        {"sparks", "kivilcim", "spark"}, {"magic", "sihir", "buyu", "magic"}, {"sparkle", "parilti", "pirilti", "sparkle"},
        {"hearts", "kalp", "heart"}, {"explosion", "patlama", "explosion"}, {"electric", "elektrik", "simsek", "electric"},
        {"snow", "kar yag", "snow"}, {"rain", "yagmur", "rain"}, {"leaves", "yaprak", "leaves"}, {"confetti", "konfeti", "confetti"},
        {"firework", "havai fisek", "firework"}, {"bubbles", "kabarcik", "baloncuk", "bubble"}, {"dust_cloud", "toz", "dust"},
        {"music", "nota", "muzik", "music"}, {"tears", "gozyasi", "aglama", "tears"}, {"glow_aura", "aura"}, {"portal", "portal"},
        {"trail", "iz birak", "trail"}, {"shockwave", "sok dalgasi", "shockwave"}, {"heal", "iyiles", "heal"}
    };

    private static String particleFromText(String text)
    {
        if (text.contains("(") || text.contains("@") || text.contains("\n")) return null;

        String effect = null;

        for (String[] entry : PARTICLE_WORDS)
        {
            for (int i = 1; i < entry.length; i++)
            {
                if (text.contains(entry[i]))
                {
                    effect = entry[0];
                    break;
                }
            }

            if (effect != null) break;
        }

        if (effect == null) return null;

        String bone = text.contains("kafa") || text.contains("head") ? "head"
            : text.contains("sol el") || text.contains("left hand") ? "left_arm_end"
            : text.contains("ayak") || text.contains("yer") || text.contains("feet") || text.contains("ground") ? "" : "right_arm_end";
        boolean burst = text.contains("patla") || text.contains("burst") || text.contains("bir kere") || text.contains("once");

        return "@tick 0 linear\n" + (burst
            ? "particleBurst(\"" + effect + "\", \"" + bone + "\")"
            : "particle(\"" + effect + "\", \"" + bone + "\", duration=60)");
    }
}
