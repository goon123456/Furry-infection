#!/usr/bin/env python3
"""Synthesizes the big door sounds (no samples needed) and refreshes sounds.json.

    python3 tools/gen_door_sounds.py

Uses the DSP helpers in gen_sounds.py. Requires numpy and ffmpeg (with libvorbis).
"""
import os

import numpy as np

import gen_sounds as g
from gen_sounds import band, env_ar, fade, mix, noise, norm, sat, secs, tone, tremolo

rng = np.random.default_rng(77)


def hiss(dur, lo=1500, hi=9000):
    return band(noise(dur), lo, hi)


def clank(freq, dur=0.35, bright=1.0):
    """A struck metal part: inharmonic partials with fast decay."""
    parts = [(1.0, 1.0), (2.76, 0.6), (5.4, 0.35 * bright), (8.9, 0.2 * bright)]
    out = sum(a * tone(freq * r, dur, (1,)) * env_ar(secs(dur), 0.001, dur, 3 + r) for r, a in parts)
    hit = band(noise(0.02), 800, 8000) * env_ar(secs(0.02), 0.0005, 0.02)
    return mix((out, 1.0, 0), (hit, 0.8, 0))


def slide():
    """Pneumatic sliding panels: a hiss that swells, a motor whir, a soft stop."""
    d = 0.75
    air = hiss(d, 900, 7000) * env_ar(secs(d), 0.08, 0.45, 1.5)
    motor = tone((180, 240), d, (1, 0.5, 0.3, 0.2)) * env_ar(secs(d), 0.05, 0.3) * 0.25
    stop = clank(140, 0.25, 0.4)
    return fade(norm(mix((air, 0.7, 0), (motor, 1.0, 0), (stop, 0.5, d - 0.1))))


def wheel():
    """A heavy locking wheel turning: ratchet ticks over a low grind."""
    d = 1.0
    layers = [(band(noise(d), 100, 900) * env_ar(secs(d), 0.05, 0.2) * tremolo(np.ones(secs(d)), 9, 0.6), 0.5, 0)]
    for i in range(14):
        layers.append((clank(900 + rng.uniform(-80, 80), 0.06, 0.6), 0.35, 0.03 + i * 0.068))
    return fade(norm(mix(*layers)))


def bolts():
    """Four bolts shooting home one after another."""
    layers = []
    for i in range(4):
        layers.append((clank(260 + i * 25, 0.3), 1.0, i * 0.07))
        layers.append((band(noise(0.06), 300, 3000) * env_ar(secs(0.06), 0.002, 0.05), 0.5, i * 0.07))
    return fade(norm(mix(*layers)))


def steam():
    """Pressure release: a sharp burst that tails off into a long hiss."""
    d = 1.6
    burst = hiss(d, 2000, 12000) * env_ar(secs(d), 0.005, 1.4, 2.2)
    body = band(noise(d), 300, 2500) * env_ar(secs(d), 0.01, 0.9, 3)
    return fade(norm(mix((burst, 0.8, 0), (body, 0.5, 0))))


def thud():
    """Something very heavy seating into its frame."""
    d = 0.8
    boom = tone((90, 45), d, (1, 0.4, 0.15)) * env_ar(secs(d), 0.002, d, 3)
    return fade(norm(mix((sat(boom, 2.5), 1.0, 0), (clank(120, 0.5, 0.5), 0.6, 0),
                         (band(noise(0.1), 100, 2000) * env_ar(secs(0.1), 0.001, 0.1), 0.4, 0))))


def alarm():
    """Two whooping sweeps of a warning siren."""
    one = 0.55
    layers = []
    for i in range(2):
        sweep = tone((520, 980), one, (1, 0.45, 0.25, 0.12)) * env_ar(secs(one), 0.02, 0.12)
        layers.append((sat(sweep, 1.6), 1.0, i * (one + 0.05)))
    return fade(norm(mix(*layers)) * 0.9)


def grind():
    """Big motors dragging a slab of steel: low rumble with a scraping top."""
    d = 2.0
    rumble = band(noise(d), 30, 220) * 2.5
    motor = tone(55, d, (1, 0.7, 0.5, 0.35, 0.2), (3, 0.02)) * 0.5
    scrape = tremolo(band(noise(d), 1200, 4000), 13, 0.7) * 0.18
    x = mix((rumble, 1, 0), (motor, 1, 0), (scrape, 1, 0)) * env_ar(secs(d), 0.15, 0.4, 1)
    return fade(norm(sat(x, 1.5)))


def rattle():
    """A metal roller shutter clattering along its rails."""
    d = 1.0
    layers = [(band(noise(d), 200, 1500) * env_ar(secs(d), 0.04, 0.2) * 0.4, 1.0, 0)]
    t = 0.0
    while t < d - 0.05:
        layers.append((clank(rng.uniform(380, 620), 0.07, 0.8), rng.uniform(0.4, 0.8), t))
        t += rng.uniform(0.035, 0.06)
    return fade(norm(mix(*layers)))


def iris():
    """Blades spiralling: a rising servo whirr under a fast run of metallic sliding ticks, ending in a soft clack."""
    d = 1.1
    whirr = tone((260, 520), d, (1, 0.5, 0.3, 0.15), (30, 0.02)) * env_ar(secs(d), 0.05, 0.35) * 0.35
    shh = band(noise(d), 2500, 9000) * env_ar(secs(d), 0.1, 0.5, 1.5) * 0.45
    layers = [(whirr, 1, 0), (shh, 1, 0)]
    for i in range(8):
        layers.append((clank(1300 + i * 60, 0.05, 0.7), 0.25, 0.1 + i * 0.1))
    layers.append((clank(500, 0.2, 0.6), 0.7, d - 0.15))
    return fade(norm(mix(*layers)))


def jaw():
    """Four panels unlocking and parting: a deep clunk, a rising two-tone servo, and a grinding slide."""
    d = 1.4
    servo = mix((tone((140, 260), d, (1, 0.6, 0.3)), 0.6, 0), (tone((210, 390), d, (1, 0.4)), 0.4, 0)) * env_ar(secs(d), 0.1, 0.4)
    slide_ = band(noise(d), 300, 2500) * env_ar(secs(d), 0.2, 0.5, 1.2) * tremolo(np.ones(secs(d)), 7, 0.3) * 0.5
    return fade(norm(mix((clank(160, 0.4, 0.5), 1.0, 0), (servo, 0.35, 0.08), (slide_, 0.8, 0.1), (clank(220, 0.3, 0.4), 0.5, d - 0.1))))


def hydraulic():
    """A hydraulic ram: a pump's whine rising and the hiss of oil moving under pressure."""
    d = 1.6
    pump = tone((90, 150), d, (1, 0.7, 0.5, 0.3, 0.2), (18, 0.03)) * env_ar(secs(d), 0.1, 0.4) * 0.6
    whine = tone((600, 900), d, (1, 0.3)) * env_ar(secs(d), 0.3, 0.5) * 0.12
    fluid = band(noise(d), 800, 4000) * env_ar(secs(d), 0.2, 0.6, 1.2) * 0.35
    return fade(norm(sat(mix((pump, 1, 0), (whine, 1, 0), (fluid, 1, 0)), 1.4)))


def creak():
    """A very heavy hinge turning: a slow, wavering groan with a gritty scrape."""
    d = 2.2
    groan = tone(lambda tt: 70 + 25 * np.sin(2 * np.pi * 0.7 * tt) + 10 * np.sin(2 * np.pi * 3.1 * tt), d, (1, 0.8, 0.6, 0.4, 0.3, 0.2))
    grit = band(noise(d), 600, 3000) * tremolo(np.ones(secs(d)), 23, 0.8) * 0.25
    x = mix((groan, 0.7, 0), (grit, 1, 0)) * env_ar(secs(d), 0.25, 0.7, 1.2)
    return fade(norm(sat(x, 1.8)))


def chime():
    """A two-note arrival chime."""
    layers = []
    for i, f in enumerate((880, 698)):
        d = 1.0
        bell = tone(f, d, (1, 0.25, 0.1, 0.05)) * env_ar(secs(d), 0.003, d, 3)
        layers.append((bell, 1.0, i * 0.35))
    return fade(norm(mix(*layers)) * 0.8)


def spray():
    """Decon spray filling a chamber: nozzles opening with a pop, then a wide sustained mist."""
    d = 2.4
    mist = band(noise(d), 1800, 11000) * env_ar(secs(d), 0.15, 0.8, 1.4)
    rumble = band(noise(d), 80, 400) * env_ar(secs(d), 0.2, 0.8) * 0.4
    pops = [(clank(700 + i * 90, 0.06, 0.5), 0.4, i * 0.05) for i in range(4)]
    return fade(norm(mix((mist, 0.8, 0.05), (rumble, 1, 0.05), *pops)))


def servo():
    """A small, smooth door motor."""
    d = 0.8
    motor = tone((300, 420), d, (1, 0.4, 0.2), (40, 0.01)) * env_ar(secs(d), 0.05, 0.3) * 0.5
    belt = band(noise(d), 500, 3000) * env_ar(secs(d), 0.05, 0.3) * 0.25
    return fade(norm(mix((motor, 1, 0), (belt, 1, 0))))


def pry():
    """Claws forcing a door: a shrieking metal scrape over strained creaks."""
    d = 1.3
    shriek = tone(lambda tt: 1400 + 500 * np.sin(2 * np.pi * 2.3 * tt) + 200 * np.sin(2 * np.pi * 9 * tt), d, (1, 0.5, 0.3, 0.2))
    scrape = band(noise(d), 1500, 6000) * tremolo(np.ones(secs(d)), 31, 0.7)
    x = mix((shriek, 0.3, 0), (scrape, 0.5, 0), (clank(240, 0.3, 0.6), 0.6, 0.0), (clank(200, 0.3, 0.6), 0.5, 0.8))
    return fade(norm(sat(x * env_ar(len(x), 0.05, 0.4), 2.0)))


def latch():
    """A latch snapping across: two close clicks."""
    return fade(norm(mix((clank(900, 0.12, 0.8), 1, 0), (clank(600, 0.18, 0.5), 0.8, 0.04),
                         (band(noise(0.03), 1500, 9000) * env_ar(secs(0.03), 0.0005, 0.03), 0.5, 0))))


def revolve():
    """A revolving door's wing sweeping past its seal: a soft rubbery swish."""
    d = 0.9
    swish = band(noise(d), 300, 2500) * env_ar(secs(d), 0.3, 0.5, 1.5)
    return fade(norm(swish) * 0.7)


def main():
    sounds = {"door/slide": slide(), "door/wheel": wheel(), "door/bolts": bolts(), "door/hiss": steam(),
              "door/thud": thud(), "door/alarm": alarm(), "door/grind": grind(), "door/rattle": rattle(),
              "door/iris": iris(), "door/jaw": jaw(), "door/hydraulic": hydraulic(), "door/creak": creak(),
              "door/chime": chime(), "door/spray": spray(), "door/servo": servo(), "door/pry": pry(),
              "door/latch": latch(), "door/revolve": revolve()}
    for name, x in sounds.items():
        g.write_ogg(os.path.join(g.OUT, name + ".ogg"), x)
    g.sounds_json()
    print(f"wrote {len(sounds)} door sounds")


if __name__ == "__main__":
    main()
