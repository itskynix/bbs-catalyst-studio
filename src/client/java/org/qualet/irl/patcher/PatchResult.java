package org.qualet.irl.patcher;

import java.util.ArrayList;
import java.util.List;

public final class PatchResult
{
    public enum Outcome
    {
        PENDING,
        OK,
        CONTRACT_MISMATCH,
        BAD_SOURCE,
        ALREADY_PATCHED,
        TARGET_NOT_FOUND,
        READ_ERROR,
        ANCHOR_AMBIGUOUS,
        ANCHOR_NOT_FOUND,
        ADD_FILE_EXISTS,
        IO_ERROR,
        OTHER
    }

    public boolean ok = true;
    public String summary = "";
    public Outcome outcome = Outcome.PENDING;
    public final List<String> log = new ArrayList<>();

    public void info(String message)
    {
        this.log.add(message);
    }

    public void fail(String message)
    {
        this.ok = false;
        this.summary = message;
        this.log.add("ERROR: " + message);
    }

    public void fail(Outcome outcome, String message)
    {
        this.outcome = outcome;
        fail(message);
    }
}
