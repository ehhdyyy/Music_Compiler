package runtime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class Track
{
    private final String name;
    private final List<Note> notes = new ArrayList<>();
    private int volume_percentage = 100;
    private int velocity = 90;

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

    public void volume(int volume_percentage) {
        if (volume_percentage >= 0 && volume_percentage <= 100)
            this.volume_percentage = volume_percentage;
    }

    public void velocity(int velocity) {
        if (volume_percentage >= 0 && volume_percentage <= 127)
            this.velocity = velocity;
    }

    public int getVolume() {
        return volume_percentage;
    }

    public int getVelocity() {
        return velocity;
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
