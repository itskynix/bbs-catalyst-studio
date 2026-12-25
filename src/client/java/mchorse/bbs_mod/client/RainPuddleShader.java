package mchorse.bbs_mod.client;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RainPuddleShader
{
    private static final String UNIFORM = "bbsOwnPuddles";
    private static final int SCAN_LIMIT = 16384;

    private static final Pattern VERSION = Pattern.compile("(?m)^\\s*#version[^\\n]*$");
    private static final Pattern EXTENSION = Pattern.compile("(?m)^\\s*#extension[^\\n]*$");
    private static final Pattern DAMP = Pattern.compile("\\bfloat\\s+damp\\s*=\\s*\\(*\\s*(rainStrength)\\b");

    private static final List<int[]> PROGRAMS = new ArrayList<>();

    private static boolean dirty;
    private static boolean hidden;

    public static String patch(String source)
    {
        Matcher damp = DAMP.matcher(source);

        if (!source.contains("rainPuddleMask") || !damp.find())
        {
            return source;
        }

        String patched = source.substring(0, damp.start(1)) + "(1.0 - " + UNIFORM + ") * " + source.substring(damp.start(1));
        int head = 0;

        for (Pattern pattern : new Pattern[] {VERSION, EXTENSION})
        {
            Matcher matcher = pattern.matcher(patched);

            while (matcher.find())
            {
                head = Math.max(head, matcher.end());
            }
        }

        dirty = true;

        return patched.substring(0, head) + "\nuniform float " + UNIFORM + ";\n" + patched.substring(head);
    }

    public static void hide(boolean hide)
    {
        if (!dirty && hidden == hide)
        {
            return;
        }

        if (dirty)
        {
            scan();
        }

        dirty = false;
        hidden = hide;

        int previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);

        for (int[] program : PROGRAMS)
        {
            if (GL20.glIsProgram(program[0]))
            {
                GL20.glUseProgram(program[0]);
                GL20.glUniform1f(program[1], hide ? 1F : 0F);
            }
        }

        GL20.glUseProgram(previous);
    }

    private static void scan()
    {
        PROGRAMS.clear();

        for (int id = 1; id < SCAN_LIMIT; id++)
        {
            if (!GL20.glIsProgram(id) || GL20.glGetProgrami(id, GL20.GL_LINK_STATUS) == GL11.GL_FALSE)
            {
                continue;
            }

            int location = GL20.glGetUniformLocation(id, UNIFORM);

            if (location >= 0)
            {
                PROGRAMS.add(new int[] {id, location});
            }
        }
    }
}
