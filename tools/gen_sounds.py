#!/usr/bin/env python3
"""Builds every Latex Outbreak sound effect.

Each sound is designed from scratch: pieces of licensed Splice samples are chopped, re-pitched, filtered and layered
with synthesized tones and noise, so no source sample ships in its original form.

The raw Splice samples are NOT in this repository (they are licensed to the account that downloaded them).
Put them in a folder and pass it in:

    python3 tools/gen_sounds.py /path/to/splice_raw

Expected files in that folder (Splice names in brackets):
  goo_step.wav       [ESM_DGF_fx_foley_footstep_slime_monster_walk_slow_rev_wet_goo_18]
  goo_squelch.wav    [ESM_Battle_Game_Foley_Consume_Mushroom_Use_1_Fruit_Health_Wet_Slime_Goo_One_Shot]
  voice_attack.wav   [ESM_Horror_Game_Vocal_Creature_Demon_Attack_Wet]
  voice_snarl.wav    [MonsterSnarl_S011HO.326]
  voice_growl.wav    [ESM_Ancient_Game_Monster_Voice_Growl_3_Creature_Fantasy_Voice_Monster]
  heartbeat.wav      [ELIXIR_fx_heartbeat]
  morph_whisper.wav  [ESM_EMWI_FX_whoosh_horror_void_whisper_entity_dark_morphed_04]
  morph_hit.wav      [ESM_MU_Cinematic_FX_scifi_whoosh_designed_hybrid_morph_evolve_hit_rise_movement_02_dm]

Writes mono .ogg files to src/main/resources/assets/latexoutbreak/sounds/ and the sounds.json that lists them.
Requires numpy and ffmpeg (with libvorbis).
"""
import json
import os
import subprocess
import sys

import numpy as np

SR = 44100
HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "latexoutbreak")
OUT = os.path.join(ASSETS, "sounds")
rng = np.random.default_rng(1234)

# ---------------------------------------------------------------------------------------------
# DSP helpers
# ---------------------------------------------------------------------------------------------


def load(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"],
                         check=True, capture_output=True).stdout
    x = np.frombuffer(raw, dtype=np.float32).astype(np.float64)
    return norm(trim(x))


def trim(x, thresh=0.01):
    idx = np.where(np.abs(x) > thresh * np.max(np.abs(x)))[0]
    return x[idx[0]:idx[-1] + 1] if len(idx) else x


def norm(x, peak=0.9):
    m = np.max(np.abs(x)) if len(x) else 0
    return x * (peak / m) if m > 0 else x


def secs(n):
    return int(n * SR)


def seg(x, start, dur):
    return x[secs(start):secs(start) + secs(dur)].copy()


def loudest(x, dur, skip=0.0):
    """The `dur`-second window with the most energy."""
    n = secs(dur)
    if len(x) <= n:
        return x.copy()
    e = np.convolve(x ** 2, np.ones(secs(0.02)), mode="same")
    c = np.cumsum(e)
    scores = c[n:] - c[:-n]
    start = int(np.argmax(scores[secs(skip):])) + secs(skip)
    return x[start:start + n].copy()


def onsets(x, min_gap=0.25, thresh=0.35):
    env = np.convolve(np.abs(x), np.ones(secs(0.01)) / secs(0.01), mode="same")
    env /= env.max()
    hits, last = [], -10 ** 9
    for i in range(1, len(env)):
        if env[i] > thresh and env[i - 1] <= thresh and i - last > secs(min_gap):
            hits.append(i)
            last = i
    return hits


def speed(x, factor):
    """Varispeed: factor > 1 is higher and shorter."""
    n = max(2, int(len(x) / factor))
    return np.interp(np.linspace(0, len(x) - 1, n), np.arange(len(x)), x)


def band(x, lo=20, hi=20000, tilt=0.0):
    """Smooth band-pass in the frequency domain. tilt > 0 boosts highs, < 0 boosts lows."""
    n = len(x)
    f = np.fft.rfftfreq(n, 1 / SR)
    X = np.fft.rfft(x)
    lo_m = 1 / (1 + (lo / np.maximum(f, 1)) ** 4)
    hi_m = 1 / (1 + (f / hi) ** 4)
    gain = lo_m * hi_m * (np.maximum(f, 20) / 1000) ** tilt
    return np.fft.irfft(X * gain, n)


def env_ar(n, attack=0.01, release=0.2, curve=2.0):
    a, r = min(n, secs(attack)), min(n, secs(release))
    e = np.ones(n)
    if a:
        e[:a] = np.linspace(0, 1, a)
    if r:
        e[-r:] *= np.linspace(1, 0, r) ** curve
    return e


def fade(x, fin=0.005, fout=0.05):
    return x * env_ar(len(x), fin, fout, 1.5)


def sat(x, drive=2.0):
    return np.tanh(x * drive) / np.tanh(drive)


def tremolo(x, rate, depth=0.5):
    t = np.arange(len(x)) / SR
    return x * (1 - depth + depth * (0.5 + 0.5 * np.sin(2 * np.pi * rate * t)))


def mix(*layers):
    """layers: (signal, gain, offset_seconds)"""
    n = max(secs(off) + len(s) for s, _, off in layers)
    out = np.zeros(n)
    for s, g, off in layers:
        o = secs(off)
        out[o:o + len(s)] += s * g
    return out


def add(*xs):
    """Sum signals of different lengths."""
    return mix(*((x, 1.0, 0) for x in xs))


def noise(dur):
    return rng.uniform(-1, 1, secs(dur))


def tone(freq, dur, harmonics=(1.0, 0.5, 0.25, 0.12), vibrato=(0.0, 0.0)):
    """freq: number or (start, end) glide or callable t->Hz."""
    t = np.arange(secs(dur)) / SR
    if callable(freq):
        f = freq(t)
    elif isinstance(freq, tuple):
        f = np.geomspace(freq[0], freq[1], len(t))
    else:
        f = np.full(len(t), float(freq))
    rate, depth = vibrato
    if depth:
        f = f * (1 + depth * np.sin(2 * np.pi * rate * t))
    phase = 2 * np.pi * np.cumsum(f) / SR
    return sum(a * np.sin(phase * (k + 1)) for k, a in enumerate(harmonics))


def chirps(count, dur_each, f0, f1, gap):
    out = []
    for i in range(count):
        c = tone((f0 * (1 + 0.05 * i), f1), dur_each, (1, 0.3)) * env_ar(secs(dur_each), 0.003, dur_each * 0.7)
        out.append((c, 1.0, i * (dur_each + gap)))
    return mix(*out)


def bubbles(dur, count):
    layers = []
    for _ in range(count):
        d = rng.uniform(0.03, 0.08)
        f = rng.uniform(300, 900)
        b = tone((f, f * 1.8), d, (1,)) * env_ar(secs(d), 0.002, d * 0.8)
        layers.append((b, rng.uniform(0.4, 1.0), rng.uniform(0, max(0.01, dur - d))))
    return mix(*layers)


# ---------------------------------------------------------------------------------------------
# Sound design
# ---------------------------------------------------------------------------------------------

def creature_voices(S):
    """Per-strain voice profile: sample pitch, filter band, and a synthesized signature layer."""
    growl, snarl, attack, squelch = S["voice_growl"], S["voice_snarl"], S["voice_attack"], S["goo_squelch"]

    def goo(level=0.35, pitch=1.0):
        return speed(squelch, pitch * rng.uniform(0.85, 1.15)) * level

    profiles = {
        "dark":   dict(p=0.85, lo=60, hi=5000, sig=lambda d: tremolo(sat(tone(72, d, (1, .7, .5, .35, .2)), 3), 24, .6) * 0.5),
        "white":  dict(p=1.35, lo=300, hi=9000, sig=lambda d: band(noise(d), 2500, 8000) * env_ar(secs(d), .05, d * .6) * 0.6),
        "shark":  dict(p=0.70, lo=40, hi=2500, sig=lambda d: add(tremolo(tone(88, d, (1, .5, .3)), 9, .8) * 0.5, bubbles(d, 8) * 0.3)),
        "fox":    dict(p=1.55, lo=400, hi=9000, sig=lambda d: chirps(3, 0.07, 900, 1400, 0.06) * 0.7),
        "tiger":  dict(p=0.72, lo=50, hi=4000, sig=lambda d: add(sat(band(noise(d), 80, 700) * 3, 2) * env_ar(secs(d), .08, d * .5) * 0.5,
                       tone(58, d, (1, .6, .4)) * 0.3)),
        "dragon": dict(p=0.62, lo=40, hi=6000, sig=lambda d: add(band(noise(d), 40, 300) * 0.8,
                       band(noise(d) * (rng.random(secs(d)) > 0.97), 1500, 8000) * 1.5)),
        "bat":    dict(p=1.95, lo=1000, hi=12000, sig=lambda d: chirps(5, 0.025, 3200, 4800, 0.035) * 0.6),
        "snake":  dict(p=1.10, lo=800, hi=10000, sig=lambda d: band(noise(d), 3000, 9500) * env_ar(secs(d), .1, d * .4) * 0.9),
        "squid":  dict(p=1.15, lo=200, hi=4000, sig=lambda d: add(bubbles(d, 14) * 0.7, tremolo(tone(220, d, (1, .3)), 6, .7) * 0.15)),
        "deer":   dict(p=1.20, lo=200, hi=6000, sig=lambda d: tone(420, d, (1, .6, .35, .2), vibrato=(7, .03))
                       * env_ar(secs(d), .03, d * .5) * 0.35),
    }

    sounds = {}
    for strain, pr in profiles.items():
        p, lo, hi, sig = pr["p"], pr["lo"], pr["hi"], pr["sig"]

        def voice(src, dur, pitch_mul, sig_gain, goo_gain, sig_dur=None):
            v = band(speed(loudest(src, dur * p * pitch_mul), p * pitch_mul), lo, hi)
            v = fade(v, 0.005, min(0.15, len(v) / SR / 3))
            s = sig(sig_dur or len(v) / SR)
            return fade(norm(sat(mix((norm(v), 1.0, 0), (s, sig_gain, 0), (goo(1.0), goo_gain, 0.02)), 1.3)), 0.003, 0.08)

        sounds[f"{strain}/ambient1"] = voice(growl, 1.0, 1.00, 0.6, 0.25)
        sounds[f"{strain}/ambient2"] = voice(snarl, 0.7, 0.94, 0.7, 0.20)
        sounds[f"{strain}/ambient3"] = voice(growl, 0.8, 1.08, 0.5, 0.30)
        sounds[f"{strain}/hurt1"] = voice(snarl, 0.45, 1.18, 0.4, 0.45)
        sounds[f"{strain}/hurt2"] = voice(attack, 0.40, 1.25, 0.4, 0.45)
        death = voice(attack, 1.3, 0.88, 0.5, 0.3)
        slump = band(speed(loudest(S["goo_step"], 0.6), 0.7), 60, 3000)
        sounds[f"{strain}/death"] = fade(norm(mix((death, 1.0, 0), (slump, 0.6, len(death) / SR * 0.6))), 0.003, 0.2)
        sounds[f"{strain}/call1"] = calls(strain, S, sig, p, lo, hi, 0)
        sounds[f"{strain}/call2"] = calls(strain, S, sig, p, lo, hi, 1)
    return sounds


def calls(strain, S, sig, p, lo, hi, variant):
    """The loud signature call a transformed player makes with the call key."""
    v = 1.0 + 0.06 * variant
    texture = band(speed(loudest(S["voice_growl"], 1.6 * p), p * v), lo, hi)
    if strain == "dark":     # rising-falling howl
        main = tone(lambda t: 260 + 240 * np.sin(np.pi * np.minimum(t / 1.8, 1)) * v, 1.8, (1, .5, .25, .1), (5, .01))
    elif strain == "white":  # yowl
        main = tone(lambda t: (520 + 260 * np.sin(np.pi * t / 1.2)) * v, 1.2, (1, .7, .4), (6, .02))
    elif strain == "shark":  # deep gurgling roar
        main = add(tremolo(sat(tone((90 * v, 60 * v), 1.5, (1, .8, .6, .4)), 3), 14, .7), bubbles(1.5, 20) * 0.5)
    elif strain == "fox":    # yipping
        main = chirps(5, 0.09, 950 * v, 1500 * v, 0.07)
    elif strain == "tiger":  # roar
        main = add(sat(band(noise(1.6), 70, 900) * 4, 2.5) * env_ar(secs(1.6), .1, .9), tone((70 * v, 50 * v), 1.6, (1, .7, .5)) * 0.5)
    elif strain == "dragon":  # roar with a crackling breath
        main = add(sat(tone((110 * v, 55 * v), 1.8, (1, .8, .6, .4, .3)), 2.5) * env_ar(secs(1.8), .1, 1.0),
                   band(noise(1.8) * (rng.random(secs(1.8)) > 0.95), 1500, 9000) * 1.2)
    elif strain == "bat":    # screech
        main = add(chirps(9, 0.03, 3500 * v, 6000 * v, 0.03), band(noise(0.6), 4000, 11000) * env_ar(secs(0.6), .01, .4) * 0.3)
    elif strain == "snake":  # long hiss with a rattle
        main = band(noise(1.6), 3000, 10000) * env_ar(secs(1.6), .1, .6) * (1 - 0.6 * (np.sin(np.arange(secs(1.6)) / SR * 2 * np.pi * 38 * v) > 0.6))
    elif strain == "squid":  # bubbly warble
        main = add(tremolo(tone(lambda t: (300 + 120 * np.sin(2 * np.pi * 3 * t)) * v, 1.4, (1, .4)), 11, .8), bubbles(1.4, 30))
    else:                    # deer bugle
        main = tone(lambda t: (380 + 700 * np.clip(t / 0.5, 0, 1) - 300 * np.clip((t - 0.9) / 0.6, 0, 1)) * v, 1.5,
                    (1, .5, .3, .15), (8, .015))
    main = norm(main) * env_ar(len(main), 0.03, len(main) / SR * 0.4)
    return fade(norm(sat(mix((main, 1.0, 0), (norm(texture), 0.35, 0.05)), 1.4)), 0.005, 0.15)


def footsteps(S):
    step, squelch = S["goo_step"], S["goo_squelch"]
    hits = onsets(step) or [0]
    out = {}
    for i in range(4):
        start = hits[i % len(hits)]
        s = step[start:start + secs(0.35)]
        s = band(speed(s, [1.0, 1.12, 0.92, 1.25][i]), 80, 7000)
        sq = band(speed(squelch, [1.3, 1.5, 1.2, 1.6][i]), 300, 9000)
        thump = tone((110, 60), 0.08, (1,)) * env_ar(secs(0.08), 0.001, 0.07)
        out[f"goo/step{i + 1}"] = fade(norm(mix((norm(s), 1.0, 0), (norm(sq), 0.35, 0.01), (thump, 0.4, 0))), 0.002, 0.08)
    return out


def ambience(S):
    hb = band(S["heartbeat"], 30, 600)
    lub = tone((70, 45), 0.18, (1, .3)) * env_ar(secs(0.18), 0.003, 0.16)
    dub = tone((62, 40), 0.15, (1, .3)) * env_ar(secs(0.15), 0.003, 0.13)
    goo_under = band(speed(S["goo_squelch"], 0.6), 100, 1500)
    heartbeat = mix((norm(loudest(hb, 0.6)), 0.6, 0), (lub, 0.8, 0), (dub, 0.6, 0.24), (norm(goo_under), 0.08, 0.05))
    out = {"heartbeat": fade(norm(heartbeat, 0.8), 0.002, 0.1)}

    for i in range(2):
        creep = band(speed(loudest(S["goo_step"], 1.4, skip=0.5 * i), 0.62 + 0.08 * i), 50, 2500)
        rumble = band(noise(len(creep) / SR), 30, 160) * 0.6
        out[f"creep{i + 1}"] = fade(norm(mix((norm(creep), 1.0, 0), (rumble, 0.5, 0))), 0.2, 0.5)

    whisper = band(speed(loudest(S["morph_whisper"], 3.0), 0.85), 60, 9000)
    hit = band(loudest(S["morph_hit"], 2.0), 40, 12000)
    sweep = tone((80, 640), 2.4, (1, .5, .3)) * np.linspace(0, 1, secs(2.4)) ** 2 * 0.25
    squelch = band(speed(S["goo_squelch"], 0.55), 80, 6000)
    slosh = band(speed(loudest(S["goo_step"], 1.5), 0.8), 60, 4000)
    transform = mix((norm(whisper), 0.7, 0), (sweep, 1.0, 0.3), (norm(slosh), 0.5, 0.8), (norm(hit), 0.9, 2.2),
                    (norm(squelch), 0.8, 2.25))
    out["transform"] = fade(norm(sat(transform, 1.2)), 0.05, 0.8)

    bell = sum(tone(f, 1.6, (1,)) * env_ar(secs(1.6), 0.002, 1.55, 3) * a for f, a in ((880, 1), (1320, .6), (1760, .3)))
    unwhisper = band(speed(loudest(S["morph_whisper"], 1.6), 1.1)[::-1], 300, 10000)
    drain = band(speed(S["goo_squelch"], 0.8), 200, 6000)
    out["cure"] = fade(norm(mix((norm(unwhisper), 0.5, 0), (norm(drain), 0.4, 0.1), (bell, 0.6, 0.9))), 0.05, 0.4)

    for i in range(2):
        spit = band(speed(S["goo_squelch"], 1.4 + 0.2 * i), 300, 9000)
        burst = band(noise(0.12), 1500, 8000) * env_ar(secs(0.12), 0.002, 0.1)
        out[f"spit{i + 1}"] = fade(norm(mix((norm(spit), 1.0, 0.02), (burst, 0.6, 0))), 0.002, 0.05)
    return out


# ---------------------------------------------------------------------------------------------
# Output
# ---------------------------------------------------------------------------------------------

def write_ogg(path, x):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    data = np.clip(x, -1, 1).astype(np.float32).tobytes()
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(SR), "-ac", "1", "-i", "-",
                    "-c:a", "libvorbis", "-q:a", "4", path], input=data, check=True)


STRAINS = ["dark", "white", "shark", "fox", "tiger", "dragon", "bat", "snake", "squid", "deer"]


def sounds_json():
    ns = "latexoutbreak:"
    events = {}
    for s in STRAINS:
        events[f"{s}.ambient"] = dict(sounds=[ns + f"{s}/ambient{i}" for i in (1, 2, 3)], subtitle=f"subtitles.latexoutbreak.{s}.ambient")
        events[f"{s}.hurt"] = dict(sounds=[ns + f"{s}/hurt{i}" for i in (1, 2)], subtitle=f"subtitles.latexoutbreak.{s}.hurt")
        events[f"{s}.death"] = dict(sounds=[ns + f"{s}/death"], subtitle=f"subtitles.latexoutbreak.{s}.death")
        events[f"{s}.call"] = dict(sounds=[{"name": ns + f"{s}/call{i}", "attenuation_distance": 48} for i in (1, 2)],
                                   subtitle=f"subtitles.latexoutbreak.{s}.call")
    events["goo.step"] = dict(sounds=[ns + f"goo/step{i}" for i in (1, 2, 3, 4)], subtitle="subtitles.latexoutbreak.goo.step")
    events["infection.heartbeat"] = dict(sounds=[ns + "heartbeat"], subtitle="subtitles.latexoutbreak.infection.heartbeat")
    events["infection.creep"] = dict(sounds=[ns + "creep1", ns + "creep2"], subtitle="subtitles.latexoutbreak.infection.creep")
    events["infection.transform"] = dict(sounds=[ns + "transform"], subtitle="subtitles.latexoutbreak.infection.transform")
    events["infection.cure"] = dict(sounds=[ns + "cure"], subtitle="subtitles.latexoutbreak.infection.cure")
    events["dragon.spit"] = dict(sounds=[ns + "spit1", ns + "spit2"], subtitle="subtitles.latexoutbreak.dragon.spit")
    # big doors (tools/gen_door_sounds.py)
    for d in ("slide", "wheel", "bolts", "hiss", "thud", "alarm", "grind", "rattle",
              "iris", "jaw", "hydraulic", "creak", "chime", "spray", "servo", "pry", "latch", "revolve"):
        far = d in ("alarm", "grind", "thud", "creak", "hydraulic")
        events[f"door.{d}"] = dict(sounds=[{"name": ns + f"door/{d}", "attenuation_distance": 32} if far else ns + f"door/{d}"],
                                   subtitle=f"subtitles.latexoutbreak.door.{d}")
    # facility power (tools/gen_power_sounds.py)
    for d in ("hum", "start", "down", "up", "switch", "spark"):
        far = d in ("hum", "start", "down", "up")
        events[f"power.{d}"] = dict(sounds=[{"name": ns + f"power/{d}", "attenuation_distance": 24} if far else ns + f"power/{d}"],
                                    subtitle=f"subtitles.latexoutbreak.power.{d}")
    with open(os.path.join(ASSETS, "sounds.json"), "w") as fh:
        json.dump(events, fh, indent=2)


def main():
    raw = sys.argv[1] if len(sys.argv) > 1 else os.environ.get("LATEX_SPLICE_RAW")
    if not raw:
        raise SystemExit(__doc__)
    names = ["goo_step", "goo_squelch", "voice_attack", "voice_snarl", "voice_growl", "heartbeat", "morph_whisper", "morph_hit"]
    S = {n: load(os.path.join(raw, n + ".wav")) for n in names}
    sounds = {}
    sounds.update(creature_voices(S))
    sounds.update(footsteps(S))
    sounds.update(ambience(S))
    for name, x in sounds.items():
        write_ogg(os.path.join(OUT, name + ".ogg"), x)
    sounds_json()
    total = sum(len(x) for x in sounds.values()) / SR
    print(f"wrote {len(sounds)} sounds ({total:.1f}s of audio)")


if __name__ == "__main__":
    main()
