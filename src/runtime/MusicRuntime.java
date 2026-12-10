package runtime;

import java.util.ArrayList;
import java.util.List;

import javax.sound.midi.MidiChannel;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Synthesizer;

/**
 * Runtime library called by compiled .mus programs.
 * Pitches are MIDI note numbers (60 = middle C); durations are in beats.
 * If no MIDI synthesizer is available, notes are still printed and timed.
 *
 * A song records each track against its own beat cursor, then perform()
 * plays the merged events on one clock. Outside a song, notes play immediately.
 */
public class MusicRuntime
{
    public static final int MAX_INSTRUMENT = 127;
    private static final int NO_CHANNEL = -1;
    private static final int FALLBACK_CHANNEL = 0;
    private static Synthesizer synth;
    private static MidiChannel[] channels;
    private static int bpm = 120;
    private static boolean started = false;
    private static int fallbackVelocity = 90;
    private static int fallbackVolume = 100;

    private static boolean recording = false;
    private static Song currentSong;
    private static Track currentTrack;
    private static int songLength = 0;
    private static final List<Ev> events = new ArrayList<>();

    private static final int TEMPO = 0, INSTR = 1, PRINT = 2, OFF = 3, ON = 4;

    private static final class Ev implements Comparable<Ev>
    {
        final int beat, kind, pitch, extra, channel;
        final String text;
        Ev(int beat, int kind, int pitch, int extra, int channel, String text)
        {
            this.beat = beat; this.kind = kind; this.pitch = pitch;
            this.extra = extra; this.channel = channel; this.text = text;
        }
        public int compareTo(Ev o)
        {
            if (beat != o.beat) return Integer.compare(beat, o.beat);
            return Integer.compare(kind, o.kind);
        }
    }

    private static void init()
    {
        if (started) return;
        started = true;
        try {
            synth = MidiSystem.getSynthesizer();
            synth.open();
            channels = synth.getChannels();
            // Ready signal: the synth's clock only advances once its audio line is consuming samples.
            long start = synth.getMicrosecondPosition();
            long giveUp = System.nanoTime() + 5_000_000_000L;
            while (synth.getMicrosecondPosition() < start + 5_500_000 && System.nanoTime() < giveUp)
                Thread.sleep(10);
        } catch (Exception e) {
            System.err.println("[MusicRuntime] No MIDI synthesizer, running silent: " + e.getMessage());
        }
    }

    private static long deadline;   // nanoTime when the current note should end

    private static long beatNanos(int beats) { return Math.max(0, beats) * 60_000_000_000L / bpm; }

    // Sleep until an absolute deadline so println and sleep jitter don't accumulate as drift.
    private static void sleepBeats(int beats)
    {
        long now = System.nanoTime();
        if (deadline < now) deadline = now;
        deadline += beatNanos(beats);
        sleepUntil(deadline);
    }

    private static void sleepUntil(long nanos)
    {
        long ms = (nanos - System.nanoTime()) / 1_000_000;
        try { if (ms > 0) Thread.sleep(ms); }
        catch (InterruptedException ignored) {}
    }

    private static int clampPitch(int pitch) { return Math.max(0, Math.min(127, pitch)); }

    private static void advance(int beats)
    {
        if (currentTrack != null)
            currentTrack.advance(beats);
    }

    private static void recordNote(int start, int pitch, int beats, String line)
    {
        if (beats <= 0) return;
        if (currentTrack == null) return;
        currentTrack.add(new Note(start, pitch, beats, currentTrack.getVelocity(), line));
    }

    public static void beginSong()
    {
        if (recording) throw new IllegalStateException("cannot nest songs");
        recording = true;
        currentSong = new Song("anonymous");
        currentTrack = null;
        songLength = 0;
        events.clear();
    }

    public static void beginTrack(int channel)
    {
        if (!recording) return;
        if (channel < Track.MIN_CHANNEL || channel > Track.MAX_CHANNEL)
            throw new IllegalArgumentException("MIDI channel must be 0-15");
        currentTrack = new Track("track-" + (currentSong.tracks().size() + 1), channel);
        currentSong.addTrack(currentTrack);
    }

    private static int velocityModifiedByVolume(int velocity, int volume) {
        return (int)Math.round(velocity*volume/100.0);
    }

    /** Play every recorded track on one clock. A shared pitch stays on until
     *  the last track holding it ends. */
    public static void perform()
    {
        if (!recording) return;
        recording = false;
        init();
        songLength = currentSong == null ? 0 : currentSong.lengthBeats();
        if (currentSong != null) {
            for (Track track : currentSong.tracks()) {
                for (Note note : track.notes()) {
                    events.add(new Ev(note.startBeat(),                    ON, note.pitch(), velocityModifiedByVolume(note.velocity(), track.getVolume()), track.getChannel(), note.text()));
                    events.add(new Ev(note.startBeat() + note.duration(), OFF, note.pitch(), 0, track.getChannel(), null));
                }
            }
        }
        events.sort(null);
        int[][] held = new int[16][128];
        int now = 0, i = 0;
        while (i < events.size()) {
            int beat = events.get(i).beat;
            sleepBeats(beat - now);
            now = beat;
            while (i < events.size() && events.get(i).beat == beat) apply(events.get(i++), held);
        }
        sleepBeats(songLength - now);
        events.clear();
        currentTrack = null;
        currentSong = null;
    }

    private static void apply(Ev e, int[][] held)
    {
        if (e.kind == TEMPO) {
            bpm = e.extra;
            System.out.println(e.text);
        } else if (e.kind == INSTR) {
            if (channels[e.channel] != null) channels[e.channel].programChange(e.extra);
        } else if (e.kind == PRINT) {
            System.out.println(e.text);
        } else if (e.kind == OFF) {
            if (held[e.channel][e.pitch] == 0) return;
            if (--held[e.channel][e.pitch] == 0 && channels[e.channel] != null) channels[e.channel].noteOff(e.pitch);
        } else {
            if (e.text != null) System.out.println(e.text);
            if (channels[e.channel] != null) {
                if (held[e.channel][e.pitch] > 0) channels[e.channel].noteOff(e.pitch); // retrigger over a held pitch
                channels[e.channel].noteOn(e.pitch, e.extra);
            }
            held[e.channel][e.pitch]++;
        }
    }

    public static void tempo(int newBpm)
    {
        int b = Math.max(1, newBpm);
        if (recording) {
            events.add(new Ev(currentBeat(), TEMPO, 0, b, NO_CHANNEL, "tempo " + b));
            return;
        }
        bpm = b;
        System.out.println("tempo " + bpm);
    }

    private static long t0;

    // Debug: ms since the first note/rest, to check that notes are sent on time. Remove when done.
    private static String ts()
    {
        if (t0 == 0) t0 = System.nanoTime();
        return "  t=" + (System.nanoTime() - t0) / 1_000_000 + "ms";
    }

    public static void play(int pitch, int beats)
    {
        init();
        pitch = clampPitch(pitch);
        String line = "play " + noteName(pitch) + " (" + pitch + ") for " + beats + " beat(s)";
        if (recording) {
            recordNote(currentBeat(), pitch, beats, line);
            advance(beats);
            return;
        }
        System.out.println(line);
        playSound(new int[] {pitch}, beats);
    }

    /** Chord qualities: semitone offsets from the root, indexed by the quality code. */
    private static final int[][] CHORDS = {
        {0, 4, 7},      // 0 major
        {0, 3, 7},      // 1 minor
        {0, 3, 6},      // 2 diminished
        {0, 4, 8},      // 3 augmented
        {0, 4, 7, 10},  // 4 dominant 7th
        {0, 4, 7, 11},  // 5 major 7th
        {0, 3, 7, 10},  // 6 minor 7th
    };
    private static final String[] CHORD_NAMES = {"maj", "min", "dim", "aug", "dom7", "maj7", "min7"};

    /** Play all notes of a chord together. Unknown quality codes fall back to major. */
    public static void chord(int root, int quality, int beats)
    {
        init();
        if (quality < 0 || quality >= CHORDS.length) quality = 0;
        int[] offsets = CHORDS[quality];
        int[] notes = new int[offsets.length];
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < offsets.length; i++) {
            notes[i] = clampPitch(root + offsets[i]);
            sb.append(i == 0 ? "" : " ").append(noteName(notes[i]));
        }
        root = clampPitch(root);
        String line = "chord " + noteName(root) + CHORD_NAMES[quality]
                      + " [" + sb + "] for " + beats + " beat(s)";
        if (recording) {
            int start = currentBeat();
            events.add(new Ev(start, PRINT, 0, 0, NO_CHANNEL, line));
            for (int n : notes) recordNote(start, n, beats, null);
            advance(beats);
            return;
        }
        System.out.println(line);
        playSound(notes, beats);
    }

    private static void playSound(int[] notes, int beats) {
        if (currentTrack != null)
            for (int pitch: notes) channels[activeChannelNumber()].noteOn(pitch, velocityModifiedByVolume(currentTrack.getVelocity(), currentTrack.getVolume()));
        else 
            for (int pitch: notes) channels[activeChannelNumber()].noteOn(pitch, velocityModifiedByVolume(fallbackVelocity, fallbackVolume));
        sleepBeats(beats);
        for (int pitch: notes) channels[activeChannelNumber()].noteOff(pitch);
    }

    public static void rest(int beats)
    {
        init();
        String line = "rest " + beats + " beat(s)";
        if (recording) {
            events.add(new Ev(currentBeat(), PRINT, 0, 0, NO_CHANNEL, line));
            advance(beats);
            return;
        }
        System.out.println(line);
        sleepBeats(beats);
    }

    public static void instrument(int program)
    {
        init();
        int p = Math.max(0, Math.min(MAX_INSTRUMENT, program));
        if (recording) {
            events.add(new Ev(currentBeat(), INSTR, 0, p, activeChannelNumber(), null));
            return;
        }
        channels[activeChannelNumber()].programChange(p);
    }

    private static int activeChannelNumber() {
        return currentTrack != null
            ? currentTrack.getChannel()
            : FALLBACK_CHANNEL;
    }

    //0-100%
    public static void volume(int v) { 
        int boundedV = Math.max(0, Math.min(100, v));
        if (currentTrack != null)
            currentTrack.volume(boundedV); 
        else
            fallbackVolume = boundedV;
    }

    public static void velocity(int v) { 
        int boundedV = Math.max(0, Math.min(127, v));
        if (currentTrack != null)
            currentTrack.velocity(boundedV); 
        else
            fallbackVelocity = boundedV;
    }

    public static void print(int value) { System.out.println(value); }

    private static int currentBeat()
    {
        return currentTrack == null ? 0 : currentTrack.cursor();
    }

    /** Called at the end of main: let the last note ring out, then close. */
    public static void finish()
    {
        if (synth != null) {
            try { Thread.sleep(300); } catch (InterruptedException ignored) {}
            synth.close();
        }
    }

    private static final String[] NAMES = {"C","C#","D","D#","E","F","F#","G","G#","A","A#","B"};

    private static String noteName(int pitch) { return NAMES[pitch % 12] + (pitch / 12 - 1); }
}
