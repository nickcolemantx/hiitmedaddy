"""Synthesizes the app's cue sounds (royalty-free, self-made) into app/src/main/res/raw.

Usage: python tools/generate_sounds.py

Bells are additive synthesis of inharmonic partials with exponential decay plus a short strike
transient. Output is 22.05 kHz 16-bit mono WAV, which SoundPool plays with low latency.
"""
import math
import os
import random
import struct
import wave

RATE = 22050
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "raw")

# (frequency ratio, amplitude, decay seconds) for a church/handbell-like spectrum
BELL_PARTIALS = [
    (0.50, 0.35, 1.40),
    (1.00, 1.00, 1.10),
    (1.19, 0.45, 0.80),
    (1.50, 0.35, 0.60),
    (2.00, 0.50, 0.55),
    (2.52, 0.25, 0.40),
    (2.66, 0.20, 0.35),
    (3.01, 0.15, 0.30),
    (4.10, 0.08, 0.20),
]


def silence(seconds):
    return [0.0] * int(RATE * seconds)


def bell(f0, seconds, brightness=1.0, partials=BELL_PARTIALS):
    n = int(RATE * seconds)
    rnd = random.Random(int(f0))
    out = [0.0] * n
    for ratio, amp, decay in partials:
        f = f0 * ratio
        if f > RATE / 2.2:
            continue
        a = amp * (brightness if ratio > 1.5 else 1.0)
        phase = rnd.random() * 2 * math.pi
        for i in range(n):
            t = i / RATE
            out[i] += a * math.exp(-t / decay) * math.sin(2 * math.pi * f * t + phase)
    # strike transient: a few ms of decaying noise
    for i in range(int(RATE * 0.006)):
        out[i] += (rnd.random() * 2 - 1) * 0.4 * (1 - i / (RATE * 0.006))
    # soft attack to avoid clicks
    for i in range(int(RATE * 0.002)):
        out[i] *= i / (RATE * 0.002)
    return out


def tone(freq, seconds, decay=None, fade=0.005):
    n = int(RATE * seconds)
    out = []
    for i in range(n):
        t = i / RATE
        env = 1.0
        if decay:
            env = math.exp(-t / decay)
        if t < fade:
            env *= t / fade
        if seconds - t < fade:
            env *= (seconds - t) / fade
        out.append(env * (math.sin(2 * math.pi * freq * t) + 0.25 * math.sin(4 * math.pi * freq * t)))
    return out


def mix(*tracks):
    """Each track is (start_seconds, samples)."""
    length = max(int(RATE * s) + len(x) for s, x in tracks)
    out = [0.0] * length
    for s, x in tracks:
        o = int(RATE * s)
        for i, v in enumerate(x):
            out[o + i] += v
    return out


def write(name, samples, peak=0.89):
    m = max(abs(v) for v in samples) or 1.0
    scale = peak / m
    os.makedirs(OUT, exist_ok=True)
    path = os.path.join(OUT, name + ".wav")
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, v * scale)) * 32767)) for v in samples))
    print("wrote", os.path.normpath(path), f"{len(samples) / RATE:.2f}s")


def main():
    # Classic set (spec names)
    write("bell_start", bell(880, 1.6, brightness=1.2))
    write("bell_rest", bell(587.33, 1.6, brightness=0.7), peak=0.75)
    write("bell_finish", mix((0.0, bell(783.99, 1.4)), (0.35, bell(783.99, 1.4)), (0.70, bell(1046.5, 1.9))))
    write("beep_short", tone(1000, 0.12), peak=0.6)

    # Boxing bell: fast, bright double strike to start, single strike to rest
    box = [(r, a, d * 0.8) for r, a, d in BELL_PARTIALS]
    write("boxing_start", mix((0.0, bell(1250, 1.2, 1.5, box)), (0.16, bell(1250, 1.4, 1.5, box))))
    write("boxing_rest", bell(1250, 1.3, 1.2, box), peak=0.75)

    # Soft chime: two sine tones, rising for work, falling for rest
    write("chime_start", mix((0.0, tone(659.25, 0.9, decay=0.45)), (0.16, tone(987.77, 1.1, decay=0.55))))
    write("chime_rest", mix((0.0, tone(987.77, 0.9, decay=0.45)), (0.16, tone(659.25, 1.1, decay=0.55))), peak=0.75)


if __name__ == "__main__":
    main()
