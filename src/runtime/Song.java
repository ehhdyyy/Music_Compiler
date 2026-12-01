package runtime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A collection of tracks that share one playback clock.
 */
public final class Song
{
    private final String name;
    private final List<Track> tracks = new ArrayList<>();

    public Song(String name)
    {
        this.name = name;
    }

    public String name() { return name; }

    public void addTrack(Track track)
    {
        tracks.add(track);
    }

    public List<Track> tracks()
    {
        return Collections.unmodifiableList(tracks);
    }

    public int lengthBeats()
    {
        int length = 0;

        for (Track track : tracks)
            length = Math.max(length, track.lengthBeats());

        return length;
    }
}
