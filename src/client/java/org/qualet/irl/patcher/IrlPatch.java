package org.qualet.irl.patcher;

import java.util.ArrayList;
import java.util.List;

public final class IrlPatch
{
    public static final int CONTRACT_VERSION = 1;

    public enum Kind
    {
        ADD_FILE,
        AFTER,
        BEFORE,
        REPLACE
    }

    public static final class Op
    {
        public final Kind kind;
        public final String file;
        public final List<String> anchors;
        public final String body;
        public final boolean optional;

        public Op(Kind kind, String file, List<String> anchors, String body, boolean optional)
        {
            this.kind = kind;
            this.file = file;
            this.anchors = anchors;
            this.body = body;
            this.optional = optional;
        }
    }

    public String name = "";
    public String target = "";
    public String packVersion = "";
    public String marker = "IRLITE";
    public int irliteVersion = 0;
    public boolean dof = false;
    public final List<Op> ops = new ArrayList<>();
}
