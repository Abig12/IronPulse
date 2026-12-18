#!/usr/bin/env python3
"""Generate original sound effects for IronPulse.

No external samples or game audio are used. Everything is synthesized from sine,
saw-like harmonic stacks and shaped noise, then written as 16-bit mono WAV files
to app/src/main/res/raw/.
"""
import math
import random
import struct
import wave
from pathlib import Path

SR = 44100
OUT = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "res" / "raw"
OUT.mkdir(parents=True, exist_ok=True)
random.seed(19)


def env_ad(t, dur, attack, decay_power=1.8):
    if t < 0 or t > dur:
        return 0.0
    attack = max(attack, 1e-4)
    if t < attack:
        return t / attack
    tail = (t - attack) / max(1e-5, dur - attack)
    return max(0.0, (1.0 - tail)) ** decay_power


def add_tone(buf, start, dur, freq_start, freq_end=None, amp=0.2, attack=0.01,
             decay_power=1.8, harmonics=(1.0,), vibrato=0.0, vibrato_rate=5.5, noise=0.0):
    if freq_end is None:
        freq_end = freq_start
    n0 = max(0, int(start * SR))
    n = int(dur * SR)
    phase = 0.0
    for i in range(n):
        idx = n0 + i
        if idx >= len(buf):
            break
        t = i / SR
        progress = i / max(1, n - 1)
        freq = freq_start * (freq_end / freq_start) ** progress
        if vibrato:
            freq *= 1.0 + math.sin(2 * math.pi * vibrato_rate * t) * vibrato
        phase += 2 * math.pi * freq / SR
        sample = 0.0
        for h, weight in enumerate(harmonics, start=1):
            sample += weight * math.sin(phase * h)
        env = env_ad(t, dur, attack, decay_power)
        if noise:
            sample += noise * (random.random() * 2 - 1)
        buf[idx] += amp * env * sample


def add_thump(buf, start, amp=0.5, f0=95.0, f1=42.0, dur=0.36):
    n0 = max(0, int(start * SR))
    n = int(dur * SR)
    phase = 0.0
    for i in range(n):
        idx = n0 + i
        if idx >= len(buf):
            break
        t = i / SR
        progress = i / max(1, n - 1)
        freq = f0 * (f1 / f0) ** progress
        phase += 2 * math.pi * freq / SR
        env = env_ad(t, dur, 0.004, 2.2)
        buf[idx] += amp * env * math.sin(phase)


def add_noise_sweep(buf, start, dur, amp=0.1, low_at_end=True):
    n0 = max(0, int(start * SR))
    n = int(dur * SR)
    previous = 0.0
    for i in range(n):
        idx = n0 + i
        if idx >= len(buf):
            break
        t = i / SR
        progress = i / max(1, n - 1)
        white = random.random() * 2 - 1
        # Simple one-pole low-pass: darker at the end when low_at_end is true.
        cutoff = 0.55 if not low_at_end else 0.55 * (1 - progress) + 0.04
        previous += cutoff * (white - previous)
        env = math.sin(math.pi * min(1.0, progress * 1.1)) ** 1.4
        buf[idx] += amp * env * previous


def save(name, buf, peak=0.88):
    max_abs = max(1e-9, max(abs(v) for v in buf))
    scale = peak / max_abs
    with wave.open(str(OUT / name), "wb") as wav:
        wav.setnchannels(1)
        wav.setsampwidth(2)
        wav.setframerate(SR)
        frames = b"".join(struct.pack("<h", int(max(-1.0, min(1.0, v * scale)) * 32767)) for v in buf)
        wav.writeframes(frames)
    print(f"wrote {name}: {len(buf) / SR:.2f}s")


def make_tick():
    buf = [0.0] * int(0.10 * SR)
    add_tone(buf, 0.0, 0.085, 980, 720, amp=0.5, attack=0.002, decay_power=3.2, harmonics=(1.0, 0.18))
    add_tone(buf, 0.0, 0.03, 2400, 1800, amp=0.12, attack=0.001, decay_power=4.0)
    save("tick.wav", buf, peak=0.62)


def make_cheer():
    dur = 1.45
    buf = [0.0] * int(dur * SR)
    # Low impact + shimmering pad.
    add_thump(buf, 0.0, amp=0.60)
    add_noise_sweep(buf, 0.0, 0.70, amp=0.24)
    add_tone(buf, 0.0, 1.35, 73.42, amp=0.22, attack=0.03, decay_power=1.3, harmonics=(1.0, 0.5, 0.3))
    add_tone(buf, 0.02, 1.30, 146.83, amp=0.18, attack=0.04, decay_power=1.4, harmonics=(1.0, 0.45, 0.22, 0.12))
    # Rising D-minor hero arpeggio.
    arpeggio = [293.66, 440.0, 587.33, 698.46, 880.0, 1174.66]
    for i, freq in enumerate(arpeggio):
        start = 0.03 + i * 0.075
        add_tone(buf, start, 0.95, freq, amp=0.22, attack=0.008, decay_power=1.9,
                 harmonics=(1.0, 0.5, 0.28, 0.16, 0.08), vibrato=0.003)
        add_tone(buf, start, 0.55, freq * 2, amp=0.055, attack=0.004, decay_power=2.6,
                 harmonics=(1.0, 0.25))
    # Final wide power chord with shimmer.
    for freq, amp in ((293.66, 0.16), (440.0, 0.13), (587.33, 0.12), (880.0, 0.08)):
        add_tone(buf, 0.50, 0.92, freq, amp=amp, attack=0.03, decay_power=2.1,
                 harmonics=(1.0, 0.42, 0.2, 0.1), vibrato=0.004)
    for freq, amp in ((2349.32, 0.05), (3520.0, 0.035), (4698.64, 0.025)):
        add_tone(buf, 0.55, 0.75, freq, amp=amp, attack=0.02, decay_power=2.8)
    save("cheer.wav", buf)


def make_finish():
    dur = 2.05
    buf = [0.0] * int(dur * SR)
    add_thump(buf, 0.0, amp=0.55, f0=88.0, f1=40.0, dur=0.42)
    add_thump(buf, 0.30, amp=0.38, f0=82.0, f1=38.0, dur=0.36)
    add_noise_sweep(buf, 0.0, 0.65, amp=0.2)
    # Bright D-major fanfare (different mood from the milestone cheer).
    fanfare = [(0.00, 293.66), (0.14, 369.99), (0.28, 440.0), (0.42, 587.33)]
    for start, freq in fanfare:
        add_tone(buf, start, 0.95, freq, amp=0.25, attack=0.008, decay_power=1.6,
                 harmonics=(1.0, 0.55, 0.3, 0.18, 0.09), vibrato=0.004)
        add_tone(buf, start, 0.60, freq * 2, amp=0.065, attack=0.005, decay_power=2.4,
                 harmonics=(1.0, 0.3))
    # Sustained closing chord.
    for freq, amp in ((146.83, 0.15), (293.66, 0.16), (369.99, 0.12), (440.0, 0.12),
                      (587.33, 0.11), (739.99, 0.07)):
        add_tone(buf, 0.55, 1.35, freq, amp=amp, attack=0.035, decay_power=1.9,
                 harmonics=(1.0, 0.45, 0.24, 0.12), vibrato=0.005)
    for freq, amp in ((1174.66, 0.06), (2349.32, 0.045), (3520.0, 0.03), (4698.64, 0.022)):
        add_tone(buf, 0.62, 1.05, freq, amp=amp, attack=0.025, decay_power=2.7, vibrato=0.005)
    add_noise_sweep(buf, 0.55, 1.1, amp=0.085, low_at_end=True)
    save("finish.wav", buf)


if __name__ == "__main__":
    make_tick()
    make_cheer()
    make_finish()
