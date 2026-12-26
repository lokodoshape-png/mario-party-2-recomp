#!/usr/bin/env python3
"""The Android start menu's music, written for the project and made here from plain waves: nothing in it is the game's.

    python3 tools/menu_music.py android/app/src/main/res/raw/menu_music.ogg

32 bars in F that loop: whatever rings past the end is added to the start. It needs numpy, and ffmpeg for the .ogg.
"""
import subprocess
import sys

import numpy as np

RATE = 44100
BPM = 116
BEAT = 60 / BPM
BARS = 32
LENGTH = int(round(BARS * 4 * BEAT * RATE))
SWING = 0.1  # how late an off eighth comes, in beats
random = np.random.default_rng(2)

NAMES = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}
CHORDS = {
    "F": "F A C", "Dm": "D F A", "Gm": "G Bb D", "C": "C E G", "C7": "C E G Bb", "A7": "A C# E G", "Bb": "Bb D F",
    "Am": "A C E", "F7": "F A C Eb", "Bbm": "Bb Db F", "D7": "D F# A C", "G7": "G B D F",
}


def pitch(name):
    """A MIDI number: Bb4 is 70."""
    number = NAMES[name[0]] + 12 * (int(name[-1]) + 1)
    return number + name.count("#") - name[1:].count("b")


def hertz(number):
    return 440 * 2 ** ((number - 69) / 12)


def when(beat):
    return beat + (SWING if abs(beat % 1 - 0.5) < 0.01 else 0)


class Mix:
    def __init__(self):
        self.dry = np.zeros((LENGTH, 2))
        self.wet = np.zeros((LENGTH, 2))

    def add(self, beat, sound, level, pan=0.0, room=0.2):
        at = (int(when(beat) * BEAT * RATE) + np.arange(len(sound))) % LENGTH
        angle = (pan + 1) * np.pi / 4
        both = sound[:, None] * np.array([np.cos(angle), np.sin(angle)]) * level
        np.add.at(self.dry, at, both)
        np.add.at(self.wet, at, both * room)


def clock(seconds):
    return np.arange(int(seconds * RATE)) / RATE


def soft_end(sound, seconds=0.01):
    count = min(len(sound), int(seconds * RATE))
    sound[-count:] *= np.linspace(1, 0, count)
    return sound


def marimba(number, seconds=0.9):
    t, f = clock(seconds), hertz(number)
    sound = np.sin(2 * np.pi * f * t) * np.exp(-t * 6)
    sound += 0.35 * np.sin(2 * np.pi * f * 3.93 * t) * np.exp(-t * 22)
    sound += 0.12 * np.sin(2 * np.pi * f * 9.2 * t) * np.exp(-t * 60)
    return soft_end(sound * np.minimum(1, t * 900))


def bell(number, seconds=1.6):
    t, f = clock(seconds), hertz(number)
    sound = np.sin(2 * np.pi * f * t) * np.exp(-t * 3.5) + 0.3 * np.sin(2 * np.pi * f * 2.76 * t) * np.exp(-t * 9)
    return soft_end(sound * np.minimum(1, t * 1200))


def pluck(number, seconds=0.7, damp=0.994, bright=0.55):
    """A string (Karplus and Strong's)."""
    period = int(RATE / hertz(number))
    line = random.uniform(-1, 1, period)
    line = bright * line + (1 - bright) * np.roll(line, 1)
    count = int(seconds * RATE)
    out = np.empty(count + period)
    at = 0
    while at < count:
        out[at:at + period] = line
        line = damp * 0.5 * (line + np.roll(line, 1))
        at += period
    t = clock(seconds)
    return soft_end(out[:count] * np.exp(-t * 2.5), 0.03)


def bass(number, seconds):
    t, f = clock(seconds), hertz(number)
    sound = np.sin(2 * np.pi * f * t) + 0.45 * np.sin(4 * np.pi * f * t) * np.exp(-t * 5)
    sound += 0.2 * np.sin(6 * np.pi * f * t) * np.exp(-t * 9)
    return soft_end(sound * np.exp(-t * 2.2) * np.minimum(1, t * 300), 0.04)


def whistle(number, seconds):
    t, f = clock(seconds + 0.08), hertz(number)
    wobble = 0.006 * np.minimum(1, t * 4) * np.sin(2 * np.pi * 5.6 * t)
    scoop = -0.03 * np.exp(-t * 40)
    phase = 2 * np.pi * np.cumsum(f * (1 + wobble + scoop)) / RATE
    breath = np.convolve(random.normal(0, 1, len(t)), np.ones(6) / 6, "same") * 0.03
    sound = np.sin(phase) + 0.12 * np.sin(2 * phase) + 0.05 * np.sin(3 * phase) + breath
    return soft_end(sound * np.minimum(1, t * 30), 0.09)


def kick():
    t = clock(0.28)
    return soft_end(np.sin(2 * np.pi * (52 * t + 3.2 * (1 - np.exp(-t * 32)))) * np.exp(-t * 14))


def noise(seconds, fade, low):
    t = clock(seconds)
    sound = random.normal(0, 1, len(t))
    sound -= np.convolve(sound, np.ones(low) / low, "same")
    return soft_end(sound * np.exp(-t * fade) * np.minimum(1, t * 500))


def clap():
    sound = np.zeros(int(0.25 * RATE))
    for start, level in ((0, 0.6), (0.011, 0.7), (0.023, 1)):
        burst = noise(0.2, 28, 24)
        at = int(start * RATE)
        sound[at:at + len(burst)] += burst * level
    return sound


def block(f):
    t = clock(0.1)
    return soft_end(np.sin(2 * np.pi * f * t) * np.exp(-t * 55))


# The tune: a note and its eighths, "-" a rest. Eight bars a line.
TUNE_A = """
C5 1 F5 1 A5 1 F5 1 G5 2 F5 1 D5 1 | F5 3 D5 1 A4 2 - 2 | Bb4 1 D5 1 G5 1 D5 1 F5 2 E5 1 D5 1 | E5 3 C5 1 G4 2 - 2 |
C5 1 F5 1 A5 1 C6 1 A5 2 F5 1 A5 1 | G5 1 E5 1 C#5 1 E5 1 A5 2 - 2 | Bb5 1 A5 1 G5 1 F5 1 D5 2 F5 1 G5 1 | """
END_1 = "E5 1 G5 1 C5 2 - 1 C5 1 D5 1 E5 1"
END_2 = "F5 1 C5 1 A4 1 C5 1 F5 2 - 2"
TUNE_B = """
D6 3 C6 1 Bb5 2 D5 1 F5 1 | E5 1 G5 1 C6 3 Bb5 1 G5 2 | A5 3 G5 1 E5 2 C5 1 E5 1 | F5 1 A5 1 D6 3 C6 1 A5 2 |
Bb5 2 G5 1 Bb5 1 A5 2 F5 1 A5 1 | G5 1 F5 1 E5 1 F5 1 G5 2 Bb5 2 | A5 1 F5 1 C5 1 F5 1 A5 1 C6 1 F6 2 | - 2 Eb6 1 D6 1 C6 1 A5 1 F5 2"""
HARMONY_A1 = ["F", "Dm", "Gm", "C7", "F", "A7", "Bb", "C7"]
HARMONY_A2 = ["F", "Dm", "Gm", "C7", "F", "A7", "Bb C7", "F"]
HARMONY_B = ["Bb", "C7", "Am", "Dm", "Gm F", "C7", "F", "F7"]


def tune(text):
    beat = 0
    words = text.replace("|", " ").split()
    for name, eighths in zip(words[::2], words[1::2]):
        length = int(eighths) / 2
        if name != "-":
            yield beat, pitch(name), length
        beat += length
    assert beat == 32, beat


def main(path):
    mix = Mix()
    harmony = HARMONY_A1 + HARMONY_A2 + HARMONY_B + HARMONY_A2
    lines = [TUNE_A + END_1, TUNE_A + END_2, TUNE_B, TUNE_A + END_2]
    # The second time and the last one end in the tonic, their seventh bar's second half in the dominant.
    for part, line in enumerate(lines):
        for beat, number, length in tune(line):
            at = part * 32 + beat
            accent = 1 if beat % 1 == 0 else 0.82
            if part == 2:
                mix.add(at, whistle(number, length * BEAT * 0.9), 0.15 * accent, 0.1, 0.45)
                mix.add(at, marimba(number - 12), 0.13 * accent, -0.25)
            else:
                mix.add(at, marimba(number), 0.3 * accent, -0.12, 0.25)
                if part == 1:
                    mix.add(at, pluck(number - 12, 0.5), 0.13 * accent, 0.3)
                if part == 3:
                    mix.add(at, whistle(number, length * BEAT * 0.8), 0.085 * accent, 0.2, 0.45)
                    if beat % 2 == 0:
                        mix.add(at, bell(number + 12), 0.05, 0.4, 0.5)
    for bar, chords in enumerate(harmony):
        chords = chords.split() * (2 if " " not in chords else 1)
        part, start = bar // 8, bar * 4
        for half, chord in enumerate(chords):
            notes = [NAMES[n[0]] + n.count("#") - n[1:].count("b") for n in CHORDS[chord].split()]
            root, fifth = 36 + notes[0], 36 + notes[2]
            root += 12 if root < 38 else 0
            fifth -= 12 if fifth > root + 5 else 0
            at = start + half * 2
            same = half == 1 and chords[0] == chords[1]
            mix.add(at, bass(fifth if same else root, 0.75 * BEAT), 0.34, 0, 0.05)
            mix.add(at + 1.5, bass(root if same else fifth, 0.4 * BEAT), 0.2, 0, 0.05)
            voicing = [60 + (n - 60) % 12 + (0 if (n - 60) % 12 >= 4 else 12) for n in notes]
            for off, level in ((0.5, 0.8), (1, 0.45), (1.5, 1)):
                for i, n in enumerate(sorted(voicing)):
                    mix.add(at + off, np.concatenate((np.zeros(i * 260), pluck(n, 0.32, 0.988))), 0.085 * level, 0.45, 0.2)
            if part == 2:
                for step in range(4):
                    mix.add(at + step / 2, bell(72 + sorted(notes)[step % 3] % 12, 0.8), 0.03, -0.5, 0.6)
    beats = BARS * 4
    for beat in range(beats):
        if beat % 2 == 0:
            mix.add(beat, kick(), 0.42, 0, 0.03)
        else:
            mix.add(beat, clap(), 0.085, 0.08, 0.35)
        if beat % 8 == 7:
            mix.add(beat - 0.5, kick(), 0.3, 0, 0.03)
        for half, level in ((0, 0.6), (0.5, 1)):
            mix.add(beat + half, noise(0.07, 60, 5), 0.028 * level, -0.35, 0.1)
        if beat % 4 in (1, 3):
            mix.add(beat + 0.5, block(1180 if beat % 4 == 1 else 880), 0.07, -0.5, 0.35)
        if beat % 32 >= 30:  # a fill into the next eight bars
            for step in range(2):
                mix.add(beat + step / 2, block(700 + 130 * ((beat % 2) * 2 + step)), 0.12, -0.3, 0.35)
    # The room: a fading noise, wrapped round the loop as the notes are.
    t = clock(0.9)
    out = mix.dry
    for side in range(2):
        room = np.zeros(LENGTH)
        room[:len(t)] = np.convolve(random.normal(0, 1, len(t)), np.ones(5) / 5, "same") * np.exp(-t * 7)
        room /= np.sqrt((room ** 2).sum())
        out[:, side] += np.fft.irfft(np.fft.rfft(mix.wet[:, side]) * np.fft.rfft(room), LENGTH)
    out = np.tanh(out / np.abs(out).max() * 1.5)
    pcm = (out / np.abs(out).max() * 0.85 * 32767).astype("<i2").tobytes()
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(RATE), "-ac", "2", "-i", "-",
                    "-c:a", "libvorbis", "-q:a", "4", "-metadata", "ANDROID_LOOP=true", path], input=pcm, check=True)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
