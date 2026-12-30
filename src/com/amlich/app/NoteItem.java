package com.amlich.app;

/**
 * Immutable data holder for a date-scoped note / to-do item.
 */
public final class NoteItem {
    public final long id;
    public final String dateKey;
    public final String title;
    public final boolean done;
    public final boolean remindEnabled;
    public final int remindHour;
    public final int remindMinute;

    public NoteItem(long id, String dateKey, String title, boolean done,
                    boolean remindEnabled, int remindHour, int remindMinute) {
        this.id = id;
        this.dateKey = dateKey;
        this.title = title;
        this.done = done;
        this.remindEnabled = remindEnabled;
        this.remindHour = remindHour;
        this.remindMinute = remindMinute;
    }
}
