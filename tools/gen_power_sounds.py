#!/usr/bin/env python3
"""Synthesizes the facility power sounds (no samples needed) and refreshes sounds.json.

    python3 tools/gen_power_sounds.py

Uses the DSP helpers in gen_sounds.py. Requires numpy and ffmpeg (with libvorbis).
"""
import os

import numpy as np

import gen_sounds as g
from gen_door_sounds import clank
from gen_sounds import band, env_ar, fade, mix, noise, norm, sat, secs, tone, tremolo

rng = np.random.default_rng(91)


def hum():
    """A diesel generator idling: low firing pulses over a mains buzz. Seamless-ish 2 s loop."""
    d = 2.0
    engine = tremolo(tone(48, d, (1, 0.8, 0.6, 0.45, 0.3, 0.2)), 12.5, 0.55)
    buzz = tone(100, d, (0.5, 0.3, 0.2, 0.15)) * 0.25
    rattle = band(noise(d), 300, 1400) * 0.12
    return fade(norm(sat(mix((engine, 1, 0), (buzz, 1, 0), (rattle, 1, 0)), 1.4)) * 0.8, 0.08, 0.08)


def start():
    """Pull-start: a few coughs, then the engine catches and settles."""
    layers = []
    for i, t0 in enumerate((0.0, 0.32, 0.55)):
        cough = band(noise(0.18), 80, 900) * env_ar(secs(0.18), 0.005, 0.15, 2)
        layers.append((sat(cough * 2.5, 2), 0.8, t0))
    run = 1.3
    rev = tremolo(tone((30, 50), run, (1, 0.8, 0.6, 0.4, 0.25)), 11, 0.6) * env_ar(secs(run), 0.15, 0.4, 1.2)
    layers.append((sat(rev, 1.6), 1.0, 0.75))
    return fade(norm(mix(*layers)))


def power_down():
    """Everything spinning down: a falling whine and a dying hum."""
    d = 1.6
    whine = tone((900, 120), d, (1, 0.3)) * env_ar(secs(d), 0.01, d, 1.8) * 0.4
    body = tone((100, 30), d, (1, 0.6, 0.4, 0.2)) * env_ar(secs(d), 0.01, d, 1.5)
    clunk = clank(110, 0.4, 0.4)
    return fade(norm(mix((clunk, 0.7, 0), (body, 1, 0.02), (whine, 1, 0.02))))


def power_up():
    """Relays clacking in, then a rising hum."""
    layers = [(clank(420, 0.12, 0.6), 0.6, 0.0), (clank(380, 0.12, 0.6), 0.5, 0.09), (clank(460, 0.12, 0.6), 0.4, 0.16)]
    d = 1.2
    rise = tone((40, 100), d, (1, 0.6, 0.4, 0.2)) * env_ar(secs(d), 0.4, 0.5, 1)
    whine = tone((150, 1100), d, (1, 0.2)) * env_ar(secs(d), 0.5, 0.4) * 0.25
    layers += [(rise, 1.0, 0.2), (whine, 1.0, 0.2)]
    return fade(norm(mix(*layers)))


def switch():
    """A heavy breaker lever thrown: a spring snap and a deep clunk."""
    snap = band(noise(0.03), 1500, 9000) * env_ar(secs(0.03), 0.001, 0.03)
    return fade(norm(mix((snap, 0.8, 0), (clank(180, 0.3, 0.7), 1.0, 0.01), (clank(90, 0.4, 0.3), 0.6, 0.02))))


def spark():
    """Electrical arcing: crackles and a buzzing zap."""
    d = 0.9
    layers = [(band(noise(d), 2000, 12000) * env_ar(secs(d), 0.005, 0.6, 2) * 0.3, 1.0, 0)]
    t = 0.0
    while t < d - 0.1:
        n = rng.uniform(0.01, 0.04)
        layers.append((band(noise(n), 1500, 14000) * env_ar(secs(n), 0.0005, n), rng.uniform(0.5, 1.0), t))
        t += rng.uniform(0.02, 0.09)
    zap = sat(tone(120, 0.35, (1, 1, 1, 1, 1, 1)) * env_ar(secs(0.35), 0.002, 0.3), 3) * 0.5
    layers.append((zap, 1.0, 0.05))
    return fade(norm(mix(*layers)))


def main():
    sounds = {"power/hum": hum(), "power/start": start(), "power/down": power_down(), "power/up": power_up(),
              "power/switch": switch(), "power/spark": spark()}
    for name, x in sounds.items():
        g.write_ogg(os.path.join(g.OUT, name + ".ogg"), x)
    g.sounds_json()
    print(f"wrote {len(sounds)} power sounds")


if __name__ == "__main__":
    main()
