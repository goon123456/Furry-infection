# Latex Outbreak

A Fabric mod for **Minecraft 1.21.1**. Latex creatures roam the world. If one bites you, the infection
spreads until you turn into a goo beast yourself, unless you find a cure first.

![Creatures, part 1](docs/creatures_1.png)
![Creatures, part 2](docs/creatures_2.png)

## Creatures

Every creature is an upright anthro animal made of goo, with its own 3D model: muzzle, ears, bent animal legs, and a
tail, wings or tentacles that animate as it moves.

| Creature | Where | What it does | Drops |
|---|---|---|---|
| **Dark Goo Wolf** | Forests, taigas (rarely anywhere) | Tough pack hunter, 28 HP. At war with white cats | Dark Goo |
| **White Goo Cat** | Mountains, snowy biomes (rarely anywhere) | Fast but fragile, 16 HP. At war with dark wolves | White Goo |
| **Goo Shark** | Oceans, rivers | Swims fast, strong bite | Goo Shark Tooth |
| **Goo Fox** | Taigas, forests | Turns invisible for a moment after every bite | Goo Fox Tail Tuft |
| **Goo Tiger** | Jungles, savannas | Huge (36 HP, 7 damage); pounces from up to 10 blocks away | Goo Tiger Claw |
| **Goo Dragon** | Badlands, mountains | Spits infectious goo from range, glides instead of falling | Goo Dragon Scale |
| **Goo Bat** | Caves (below y=50) | Small, flies and swoops down to bite | Goo Bat Wing Membrane |
| **Goo Snake** | Jungles, swamps, deserts | Hooded serpent with a poisonous bite | Goo Snake Fang |
| **Goo Squid** | Deep oceans | Bite blinds you, and it squirts blinding ink when hit | Goo Ink Sac |
| **Goo Deer** | Plains, meadows, forests | Runs away from you, but charges with its antlers if you get within 4 blocks | Goo Deer Antler |

None of the creatures burn in sunlight. If a creature kills a villager, the villager turns into one.

![Side view](docs/creatures_side.png)

## Infection

* Each beast hit adds 10–17% infection of that beast's strain. After that, it grows by 1% every 5 seconds.
* **25%**: hunger. **50%**: slowness. **60%+**: random nausea. **75%**: weakness.
* A meter in the top-left corner shows how far along you are.
* Dying before 100% clears the infection.
* **Goo puddles** slow you down and infect you while you stand in them. Beasts sometimes leave puddles
  behind, and puddles slowly spread (with a cap, so they won't cover the world).

## Transformation (100%)

You turn into the full 3D body of the creature that infected you. Your walking, swinging, sneaking and swimming
animate on the beast body, and you get a beast arm in first person. The transformation survives death.

![A player transformed into a goo dragon](docs/player_dragon.png)

| Form | Perks |
|---|---|
| Dark Goo Wolf | Night vision, Strength, Speed |
| White Goo Cat | Night vision, Speed II, Jump Boost II |
| Goo Shark | Night vision, Water Breathing, Dolphin's Grace in water |
| Goo Fox | Night vision, Speed, no fall damage |
| Goo Tiger | Night vision, Strength II, Resistance |
| Goo Dragon | Night vision, Fire Resistance, glide (hold sneak to drop) |
| Goo Bat | Night vision, Speed, glide (hold sneak to drop) |
| Goo Snake | Night vision, Speed, immune to poison |
| Goo Squid | Night vision, Water Breathing, Conduit Power in water |
| Goo Deer | Night vision, Speed II, Jump Boost |

Creatures of your own strain leave you alone. Other strains still
attack you. Your attacks infect other players, and villagers you kill turn into your kind of creature.

## Cures

* **Antiserum** (shapeless): Glass Bottle + Golden Carrot + Sugar + any creature drop (an infection sample). It cures any infection below 100% and gives **3 minutes of immunity**.
* **Purified Antiserum** (shaped): Antiserum in the middle, a Golden Apple on each side, a Diamond above and below.
  It turns a transformed player back into a human.

## Commands and game rules

```
/latex status [player]
/latex infect <players> <strain> <amount>    (op)
/latex transform <players> <strain>          (op)
/latex cure <players>                                  (op)

# strains: dark, white, shark, fox, tiger, dragon, bat, snake, squid, deer

/gamerule doLatexInfection false   # turn the infection off completely
/gamerule doGooSpread false        # stop beasts dripping goo and puddles spreading
```

## Building

You need Java 21.

```bash
./gradlew build
```

The mod jar ends up in `build/libs/latex-outbreak-<version>.jar`. Put it in your `mods` folder together
with [Fabric API](https://modrinth.com/mod/fabric-api) and Fabric Loader 0.16+.

To test in a development client: `./gradlew runClient`.

## Changing the models and textures

All creature shapes, colors and textures come from `tools/gen_assets.py`. It writes the Java model geometry
(`BeastModels.java`) and paints textures that line up with it. Change a palette or a creature's parts there, then run:

```bash
python3 tools/gen_assets.py
```

You can also replace the generated PNGs with hand-drawn art. As long as you don't change the model shapes afterwards,
the texture layout stays the same.
