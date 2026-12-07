package runtime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class Track
{
    private final String name;
    private final List<Note> notes = new ArrayList<>();

    // This track's current musical position
    private int cursor = 0;

    public Track(String name)
    {
        this.name = name;
    }

    public String name()
    {
        return name;
    }

    public int cursor()
    {
        return cursor;
    }

    public void add(Note note)
    {
        notes.add(note);
    }

    public void advance(int beats)
    {
        cursor += Math.max(0, beats);
    }

    public int lengthBeats()
    {
        return cursor;
    }

    public List<Note> notes()
    {
        return Collections.unmodifiableList(notes);
    }
}
