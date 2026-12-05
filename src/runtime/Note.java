package runtime;

/**
 * One scheduled MIDI note.
 */
public final class Note
{
    private final int startBeat;
    private final int pitch;
    private final int duration;
    private final int velocity;
    private final String text;

    public Note(int startBeat, int pitch, int duration, int velocity, String text)
    {
        if (startBeat < 0)
            throw new IllegalArgumentException("start beat cannot be negative");

        if (pitch < 0 || pitch > 127)
            throw new IllegalArgumentException("MIDI pitch must be 0..127");

        if (duration <= 0)
            throw new IllegalArgumentException("note duration must be positive");

        if (velocity < 0 || velocity > 127)
            throw new IllegalArgumentException("MIDI velocity must be 0..127");

        this.startBeat = startBeat;
        this.pitch = pitch;
        this.duration = duration;
        this.velocity = velocity;
        this.text = text;
    }

    public int startBeat() { return startBeat; }
    public int pitch() { return pitch; }
    public int duration() { return duration; }
    public int velocity() { return velocity; }
    public String text() { return text; }
}
