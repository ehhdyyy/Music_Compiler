package runtime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class Track
{
    private final String name;
    private final List<Note> notes = new ArrayList<>();
    public static final int MAX_VOLUME = 100;
    public static final int MAX_VELOCITY = 127;
    public static final int MIN_CHANNEL = 0;
    public static final int PERCUSSION_CHANNEL = 9;
    public static final int MAX_CHANNEL = 15;

    private int volume_percentage = MAX_VOLUME;
    private int velocity = 90;
    private int channel = MIN_CHANNEL;

    // This track's current musical position
    private int cursor = 0;

    public Track(String name, int channel)
    {
        this.name = name;
        setChannel(channel);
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
        if (volume_percentage >= 0 && volume_percentage <= MAX_VOLUME)
            this.volume_percentage = volume_percentage;
    }

    public void velocity(int velocity) {
        if (velocity >= 0 && velocity <= MAX_VELOCITY)
            this.velocity = velocity;
    }

    public int getVolume() {
        return volume_percentage;
    }

    public int getVelocity() {
        return velocity;
    }

    public int getChannel() {
        return channel;
    }

    public void setChannel(int channel) {
        if (channel >= MIN_CHANNEL && channel <= MAX_CHANNEL)
            this.channel = channel;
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
