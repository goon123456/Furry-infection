# Latex Outbreak

A NeoForge mod for **Minecraft 1.21.1**. Latex creatures roam the world. If one bites you, the infection
spreads until you turn into a goo beast yourself, unless you find a cure first.

![Creatures, part 1](docs/creatures_1.png)
![Creatures, part 2](docs/creatures_2.png)

## Creatures

Every creature is an upright goo animal built in Minecraft's own blocky style, on the same skeleton as a player, but
each has its own silhouette. They have a slightly oversized head with a muzzle and a hinged lower jaw that opens when
they bite, howl and pant; ears that are two pixels thick and step up to a point; cheek fur, gill plates or jaw frills;
a chest that narrows to a waist and widens again at the hips; slim upper arms that end in big forearms and clawed paws;
and a tail, wings, fins, horns, antlers or tentacles that animate as they move. Wolves, cats, foxes, tigers, dragons
and bats stand on bent animal legs with haunches and big three-toed paws, deer stand on bent legs with cloven hooves,
and sharks and otters are flat-footed with long toes. Wolves have a mane and a heavy brush, foxes a deep chest ruff and
an enormous tail, tigers and dragons a broad chest and heavy shoulders, sharks a tall dorsal fin, fins on their forearms
and calves and a crescent tail, and dragons and bats wings with finger bones and a stepped membrane.

Shapes are only used where the outline changes. Everything else is flat pixel art on a 64×64 or 128×64 texture, one
texel to a model pixel like a player skin: pale bellies that run in one piece from chest to hips, stripes and spots that
line up from one box to the next, scales, paw pads, the roof of the mouth and teeth, and faces with their own eyes
(slit, round or glowing). Their faces change: they blink, glare with their brows down while hunting and squeeze their
eyes shut when hurt. Eyes and markings that glow keep glowing in the dark. No two creatures are quite the same size:
each one is a little taller or shorter and bulkier or leaner.

| Creature | Where | What it does | Drops |
|---|---|---|---|
| **Dark Goo Wolf** | Forests, taigas (rarely anywhere) | Tough pack hunter, 28 HP. Packs of 2–4 follow a bigger alpha. At war with white cats | Dark Goo |
| **White Goo Cat** | Mountains, snowy biomes (rarely anywhere) | Fast but fragile, 16 HP. A stalker. At war with dark wolves | White Goo |
| **Goo Shark** | Oceans, rivers | Swims fast and charges, strong bite. Walks out of the water after you, more slowly | Goo Shark Tooth |
| **Goo Fox** | Taigas, forests | Turns invisible for a moment after every bite | Goo Fox Tail Tuft |
| **Goo Tiger** | Jungles, savannas | Huge (36 HP, 7 damage); pounces from up to 10 blocks away | Goo Tiger Claw |
| **Goo Dragon** | Badlands, mountains | Spits infectious goo from range, glides instead of falling | Goo Dragon Scale |
| **Goo Bat** | Caves (below y=50) | Small, flies and swoops down to bite | Goo Bat Wing Membrane |
| **Goo Snake** | Jungles, swamps, deserts | Hooded serpent with a poisonous bite. An ambusher | Goo Snake Fang |
| **Goo Squid** | Deep oceans | Comes up from underneath and drags you down. Bite blinds you, and it squirts blinding ink when hit. Can leave the water | Goo Ink Sac |
| **Goo Deer** | Plains, meadows, forests | Runs away from you, but charges with its antlers if you get within 4 blocks, then bounds off again | Goo Deer Antler |

None of the creatures burn in sunlight. If a creature kills a villager, the villager turns into one.

![Every creature from behind: tails, wings, fins, manes and hoods](docs/creatures_side.png)

### How they think

Goo creatures don't use Minecraft's monster AI. Each one has a brain of its own that sees, hears, hunts, searches
and gets bored, so you can sneak past them, distract them and lose them, and they can find you again.

**What they see.** A creature looks out of the front of its head, across about 160°. Stay behind it and it can't
see you at all, unless you come within two or three blocks, when it feels you there (sneaking, you have to all but
touch it). It also needs a moment to be sure of what it's looking at: half a second up close, three or four seconds
at the edge of its sight. While it's making you out it stops, stares at you and makes a low noise. That's your
warning to get out of view. Light matters: in pitch dark it sees less than half as far as in daylight. Sneaking
nearly halves the distance again, and sprinting gets you noticed sooner.

**What they hear.** They hear where a sound came from, not who made it: they walk over to the spot and look around.

| Sound | Carries |
|---|---|
| Sneaking | silent |
| Walking, swimming, eating, placing a block | 4–5 blocks |
| Buttons and levers, chests and barrels, firing a bow | 6–7 blocks |
| Landing from a fall, being hurt, breaking a block | 8–9 blocks |
| Doors, trapdoors and gates, splashing into water | 10 blocks |
| An arrow, snowball or anything else thrown, where it lands | 12 blocks |
| Sprinting | 13 blocks |
| Note blocks, jukeboxes, goat horns, lightning | 16–32 blocks |
| Explosions | 48 blocks |

Gunshots, voice chat and facility alarms count too (see below). Because a thrown snowball, egg or arrow makes its
noise where it lands, you can throw one down a corridor to send them the wrong way.

**The chase.** Once a creature is sure, it commits. Break its line of sight and for two or three seconds it still
knows where you are; after that it runs to where it last saw you. Stay out of sight for 8 seconds (12 for wolves)
and it has lost you, and starts to **search**: first the spot it last saw you, then the corners, dark places and
hiding spots around it, favouring the way you were heading, stopping at each to look around. It keeps that up for
about 35 seconds (wolves 45) and then gives up. Any noise you make while it's searching brings it straight over.

**Getting to you.** A creature that knows where you are:

* opens wooden doors (iron doors stop it, and lab doors only give way
  [without power](#doors-that-crush-creatures-that-pry));
* jumps gaps up to 3 blocks wide (tigers 4), and won't walk off a drop of more than 3 blocks unless you're down there;
* swims, about as fast as you do without sprinting, and dives after you if you hide under water, coming up for air
  when its breath runs low;
* ducks: tigers and alpha wolves are over two blocks tall, but they hunch down and follow you through a
  two-block-high corridor, a little slower;
* squeezes through [vents](#lab-building-blocks);
* goes round lava, fire and cactus instead of through them.

**Packs.** A creature that spots you calls out. Its own kind within 24 blocks join the hunt, and other strains
within 14 blocks come to see what the noise is (dark and white goo never help each other). Hurt one and its kin
within 16 blocks turn on you. Hunters of the same strain don't queue up behind each other: the nearest comes straight
at you, the others swing round to either side, and one runs ahead to cut you off.

**With nobody to hunt** they keep busy:

* **Patrol.** Most walk a circuit of three or four points, stop at each to look around, and move the circuit on
  after a couple of laps.
* **Ambush.** Some pick a dark corner or a spot beside a doorway, turn to face the open, crouch and wait, for
  half a minute to a minute and a half.
* **Guard.** One that lives by a nest of its strain's crystals stays within a few blocks of it, circles it, watches
  harder than usual and comes back after a chase.

**Each strain hunts its own way:**

| Strain | Style |
|---|---|
| **Dark wolves** | A pack. The first wolf of a pack is its **alpha**: 30% bigger, with more health and a harder hit. When any wolf spots you it howls and the whole pack knows where you are, seen or not. Packmates near the alpha get Strength and Speed, and drift back to it when there's nothing to chase. They track longest and search longest. |
| **White cats** | Stalkers. While you look at a cat that's hunting you it only creeps toward you, very slowly. Look away and it rushes you, and from a few blocks out it lunges. |
| **Foxes** | Bite, vanish, and slip round to come at you from another side. Sharp ears. |
| **Tigers** | Lie in wait more than the others, and pounce from up to 10 blocks away. |
| **Dragons** | Keep their distance: they hold 6 to 11 blocks off, sidestep, spit goo, and back away if you close in. Corner one and it bites, and if its spit keeps hitting cover it comes in to bite. |
| **Bats** | See poorly but hear very well, in every direction. They swoop in to bite, then break off to a perch above you and come again. |
| **Snakes** | Ambushers. With nothing to hunt, a snake flattens itself into what looks like a goo puddle and goes still and silent. Step within about a block and a half of it and it springs up at you; hitting the "puddle" wakes it too. A snake that loses you doesn't search: it becomes a puddle again where it is. |
| **Sharks** | At home in the water by day and night: fast, and they charge from a distance. They'll walk out after you, but slowly. |
| **Squids** | Hang in deep, dark water, come at you from below and drag you under. |
| **Deer** | Not hunters. A deer runs from you, hears you coming a long way off and ignores other creatures' calls, but get within 4 blocks (or hit it) and it charges, hits once and bounds away. |

![A tiger and an alpha wolf ducking under a low ceiling, four creatures lying in wait; a shark and a squid swimming, a wolf and a tiger diving after a villager, and the sea strains coming ashore](docs/ai.png)

![An alpha and its pack, a snake disguised as a puddle](docs/hunting.png)

### The goo war

Dark and white goo are natural enemies and attack each other on sight. When one kills the other it **absorbs**
it: it heals fully, grows a little bigger and stronger (up to 3 times), and the loser melts into a puddle of its own
goo. A juvenile that wins grows up on the spot. If you're a transformed dark or white beast, killing the rival kind
heals you and gives you a burst of Regeneration and Strength.

### Nests, crystals and juveniles

Deep in caves, goo grows **nests**: clusters of glowing **goo crystals** on the floor, walls and ceiling, with
puddles in between. Nests below y=0 are mostly dark goo; shallower ones are mostly white. Adult dark and white
beasts also seed new crystals now and then while they roam dark places.

A crystal swells over time (four sizes, glowing brighter as it grows), but only away from daylight. Fully grown,
it cracks open and **hatches a juvenile** of its strain: half the size and half the strength, with a squeakier
voice. After 20 minutes it grows into an adult. Nests stop hatching once 6 or more beasts are nearby.

Mining a crystal with a pickaxe gives 1–3 goo; with Silk Touch you get the crystal itself, to grow your own.
The `doGooSpread` game rule stops crystals growing.

![A dark goo nest with an adult and a juvenile wolf, and a white goo nest with a freshly hatched kit](docs/nests.png)

### Lumen otter

A small, rare and shy creature of glowing teal goo, found by rivers, in swamps and in lush caves. It isn't a strain
and never infects anyone. Wild otters run from you unless you're holding a fish.

* **Taming:** feed it fish (any kind). Each fish has a 1 in 3 chance to win its trust.
* **Tame otters** follow you, fight any latex beast they see, and help when you're attacked. Sneak + use with an
  empty hand to make one sit or stand. Fish heals them.
* **Trust can be lost.** Hit your otter and it turns on you at once. Leave it unfed for 3 in-game days and it gets
  hungry and tells you so; after 5 days it goes feral, forgets you and attacks. A grudge fades after a minute, and
  then you can win it back with fish.
* **Otters dive.** One that's after something under water swims down to it, and it can hold its breath for two
  minutes before it has to come up.

![Lumen otters, one sitting, next to a dark goo wolf](docs/otters.png)

## Infection

* Each beast hit adds 10–17% infection of that beast's strain. After that, it grows by 1% every 5 seconds.
* **25%**: hunger. **50%**: slowness. **60%+**: random nausea. **75%**: weakness.
* A meter in the top-left corner shows how far along you are.
* Dying before 100% clears the infection.
* **Fusion:** if a beast of a *different* strain hits you while you're already infected, the two strains mix. The
  first strain stays dominant and the newest one is mixed in (a third strain replaces the second). At 100% you
  become a **hybrid** (see below).
* **Goo puddles** slow you down and infect you while you stand in them. Beasts sometimes leave puddles
  behind, and puddles slowly spread (with a cap, so they won't cover the world).

## Transformation (100%)

You turn into the full 3D body of the creature that infected you. Your walking, swinging, sneaking and swimming
animate on the beast body, and you get a beast arm in first person. The transformation survives death.

![A player transformed into a goo wolf](docs/player_form.png)

### Armour on a beast body

Armour is rebuilt to fit whatever you have turned into, instead of floating around you as a human-shaped shell:

![Transformed players in iron, trimmed diamond, dyed leather, netherite, gold and chainmail](docs/beast_armor.png)

* **Helmets** sit on the bigger skull. Ears, horns, antlers, a cobra's hood and the muzzle come through them.
* **Chestplates** are three plates (chest, waist, hips) that step in at the waist like the body does, with pauldrons
  on the upper arms. Paws and claws stay free; tails, wings and back fins come out behind.
* **Leggings** are a belt, thigh plates with a guard over the haunch, and a greave on the shin of a bent leg.
* **Boots** are a cuff on the shin and a boot around the paw or hoof, with the toes sticking out in front.
* A **goo snake** has no legs: its leggings become a skirt of plates around the top of its tail, and boots don't show.
  A **goo squid** wears only the belt of its leggings.

It works with every armour that uses the normal armour texture layout, vanilla or modded, and keeps dyes, armour trims
and the enchantment glint. Armour that brings its own 3D model (the Hazmat Suit, or another mod's) is drawn exactly as
that model, unchanged. Only how the armour looks changes; protection is the same. During the transformation sequence
each piece switches over as the goo reaches that part of you.

| Form | Perks | Ability |
|---|---|---|
| Dark Goo Wolf | Night vision, Strength, Speed | |
| White Goo Cat | Night vision, Speed II, Jump Boost II | |
| Goo Shark | Night vision, Water Breathing, Dolphin's Grace in water | Swims more than twice as fast |
| Goo Fox | Night vision, Speed | Never takes fall damage |
| Goo Tiger | Night vision, Strength II, Resistance | Extra burst of speed while sprinting |
| Goo Dragon | Night vision, Fire Resistance | Glides instead of falling (hold sneak to drop), softer landings |
| Goo Bat | Night vision, Speed | Glides instead of falling (hold sneak to drop), softer landings |
| Goo Snake | Night vision, Speed, immune to poison | Climbs straight up walls (hold sneak to cling in place), steps up full blocks |
| Goo Squid | Night vision, Water Breathing, Conduit Power in water | Swims faster |
| Goo Deer | Night vision, Speed II | Jumps about 3 blocks high and lands softly |

### Hybrids

A fused player becomes a hybrid of both strains. You keep the dominant strain's head, body and limbs, and wear the
second strain's ears, horns, antlers, fins, wings and tail, each in its own colors. A snake or squid keeps its
serpent tail or tentacles either way. Hybrids get the **perks and abilities of both strains** (a fox/dragon hybrid
glides *and* never takes fall damage), and creatures of both strains treat you as one of their own.

Injecting a second strain's serum into someone who is already transformed (yourself, a restrained player, or a
player in a cryo chamber) also fuses it in. Purified Antiserum cures hybrids like any other form.

![Hybrids, front and back: dark/fox, tiger/dragon, white/bat, shark/deer, snake/dragon](docs/hybrids.png)

Creatures of your own strain leave you alone. Other strains still
attack you. Your attacks infect other players, and villagers you kill turn into your kind of creature.

Transformed players also sound like their creature: goo footsteps, and the creature's hurt and death sounds.
Press **V** (Beast Call, can be rebound under Controls) to howl, yowl, hiss or roar. Players up to about 48 blocks
away can hear it. There is a 3-second cooldown.

## Animations

Creatures and transformed players are animated in code on the existing models, so resource packs that retexture
them keep working.

The creatures are meant to move a little too smoothly. Nothing they do starts or stops dead: every pose flows into
the next on damped springs rather than snapping or ticking over.

![Combat swings and flinch](docs/anim_combat.png)

- **Idle:** creatures breathe, blink, tilt their heads, sniff and look around, each on its own
  rhythm. Ears flatten and tails lift when they are angry or hurt.
- **Faces:** creatures blink on their own rhythm, glare with their brows down while hunting or attacking, and squeeze
  their eyes shut when hurt.
- **Moving:** their legs fold and roll through each stride (thigh, shin and foot each move) in long, gliding steps
  that follow the ground they actually cover, with the hips turning against the shoulders and the arms swinging a
  beat behind. The whole body tips into its own acceleration, rocks back as it stops and banks into turns, while the
  head stays level and locked on whatever it's looking at. Tails, ears and wings trail after the body: a tail
  streams out behind at a run, swings wide of a turn, floats up in a fall and takes a moment to settle once the
  creature has stopped. Heads ease into every turn instead of snapping round, and are never quite still.
  Creatures paddle when swimming. Any creature lying in wait crouches low, and so does a cat that's stalking you or
  anything sheltering from gunfire. Tigers and alpha wolves hunch down to get under a low ceiling.
- **Combat:** creatures raise their claws when they have a target, pawing the air in time with their stride, head
  tipping slowly from side to side as they come. An attack has three parts that run into one another. Close to
  something it can hit, a creature **coils**: the arm (or head, or tail) it's about to use draws slowly back, so you
  can see the blow coming. The **strike** releases that in a couple of ticks, and the **follow-through** carries on
  well past the target before drifting back, by which time the other arm is already coiling. Each strain has its own
  attack: alternating claw swipes, a lunging bite (sharks and snakes), a headbutt (deer), a tentacle lash (squids),
  and a bite or a tail whip that runs down the tail segment by segment (dragons). A hit makes them flinch.
- **Actions:** alpha howls, tiger and stalker lunges, snakes melting into a puddle and springing out, the absorb pulse
  in goo wars, hatchlings squeezing out of crystals, juveniles stretching as they grow up, and the dragon rearing
  before it spits.
- **Death:** a creature takes about two seconds to die, in one slow movement. The blow arches it back with its arms
  drifting up; its legs fold and it sinks to its knees, tipping forward with its head rolling onto one shoulder; then
  it pours itself out into a flat puddle. (The red hurt tint is only a flash at the start, so you can watch it go.)

![Melt, spring and death melt](docs/anim_melt.png)

### Player transformation and emotes

At 100% infection the change happens over three seconds: legs first, then the body and arms, then the head. Ears, tail,
wings and the other features grow in at the end.

Once transformed, press **B** (Beast Emotes, can be rebound) for the emote wheel: Howl, Sit, Stretch, Wag, Sniff and
Shake off. Other players see them. Sitting lasts until you move.

![Transformation and emotes](docs/anim_player.png)

## Sounds

Every sound is custom made for the mod:

- Each strain has its own voice: idle sounds, hurt, death and a signature call (wolf howl, cat yowl, shark gurgle-roar,
  fox yips, tiger roar, dragon roar, bat screech, snake hiss-rattle, squid warble, deer bugle).
- Creatures (and transformed players) walk with wet goo footsteps.
- While you're infected you hear a heartbeat that only you can hear. It starts at 25% and speeds up as the goo spreads,
  and a creeping goo sound marks each new stage.
- Transforming, being cured and dragon spit each have their own sound.

All sounds have subtitles.

## Cures

* **Antiserum Base** (shapeless): Glass Bottle + Golden Carrot + Sugar + any creature drop (an infection sample).
  Spin it in a **Centrifuge** to get **Antiserum**, which cures any infection below 100% and gives **3 minutes of immunity**.
* **Purified Antiserum Base** (shaped): Antiserum in the middle, a Golden Apple on each side, a Diamond above and below.
  The centrifuge turns it into **Purified Antiserum**, which turns a transformed player back into a human.
* **Strain Cures**, the **Immunity Serum** and the **Hazmat Suit** are unlocked by research (next section).

## Research

Study what you fight. Build a **Research Table** (glass bottle, spyglass, glass bottle / 3 smooth stone slabs /
iron ingot, gap, iron ingot) and use a creature drop or a Serum Vial on it to study that strain. Use the table with an
empty hand to read your research notes. Research is per player, survives death, and can't be done with goo-covered
paws (transformed players can't study).

| Unlock | Needs | Recipe | What it does |
|---|---|---|---|
| **Strain Cure** (one per strain) | 3 samples of that strain | Antiserum + that strain's Serum Vial + Glowstone Dust | Cures that strain, **even a full transformation**. On a hybrid it removes only that strain and leaves the other. Cheaper than Purified Antiserum, but it does nothing against other strains. |
| **Immunity Serum** | 3 strains studied | Antiserum + Amethyst Shard + Honey Bottle + Golden Carrot | 20 minutes of immunity to new infection. It doesn't cure an infection you already have. |
| **Hazmat Suit** | 5 strains studied | Hazmat Fabric (leather + slime ball + yellow dye → 2) in the usual armor shapes; the hood needs a glass pane, the boots leather | Each piece blocks 22.5% of the goo from hits, spit and puddles. The full suit blocks 90% and makes you immune to puddles. Blocked goo wears the suit down. Syringes still go straight through. |

Until you've done the research, those recipes give no result in a crafting grid. Unlocked recipes are added to your
recipe book. Creative players can craft everything.

## Lab building blocks

![A lab built from the new blocks](docs/facility.png)
![Hazmat suit and research items, a sliding door half open, the decontamination sprayer burning a goo wolf, and a wolf squeezing through a vent](docs/facility_details.png)

* **Walls and floors:** Lab Tiles (+ stairs, slab, a cracked version from smelting), Lab Floor (+ slab), Metal Panel
  (+ stairs, slab), Metal Grate (see-through floor), Caution Block, Reinforced Glass and panes, and goo-covered tiles
  and panels that are sticky to walk on and drip from underneath.
* **Lab Lights** in white, cyan, red and amber: flat light panels for ceilings, walls and floors (full brightness).
  A redstone signal switches them off.
* **Lab Door**: a two-block-tall door whose panels slide apart into the walls. Opens by hand or with redstone.
* **Security Door**: the same, but only a **Keycard** (see [Security](#security)) or redstone opens it, and it
  closes again by itself after 3 seconds.
* Creatures can't open a door that has power. A door with no power (see [Facility power](#facility-power)) is
  another matter: see [Doors that crush, creatures that pry](#doors-that-crush-creatures-that-pry).
* **Big doors** (below).
* **Decontamination Sprayer**: mount it on a ceiling (or a wall). It sprays anyone who steps into the 3 blocks in front
  of it. Humans are **decontaminated** for a minute: their infection stops growing and puddles can't infect them. Goo
  creatures are burned and slowed, and transformed players are slowed. Two doors with sprayers between them make an
  airlock. A redstone signal switches it off.
* **Vents**: solid for people, but goo creatures and transformed players squeeze through them (and can still stand on
  top). Transformed players sneak into a vent to drop into a crawl. A creature that can't reach where it's going squeezes
  into a nearby vent and crawls through vent tunnels to get there: chasing, searching or coming to look at a noise.
  Every strain does it, sharks and squids included.
* **Furniture and props:** Lab Desk, Lab Computer (use it to read a random entry from the facility's logs), Locker (holds
  27 stacks; stack two for a full-height locker), Lab Shelf, Goo Hazard Sign and a glowing Exit Sign.

### Big doors

![The four big doors closed and opening: double lab door, bulkhead, blast door and shutter](docs/big_doors.png)

Place a big door from its bottom-left corner: it fills the blocks up and to your right. Breaking any block of it
removes the whole door. Every big door opens by hand or with redstone, and has a **secure** version that only a
**Keycard** or redstone opens and that closes again by itself (secure versions: the door + redstone + iron ingot).
You can only walk through once a door is most of the way open, and it turns solid again as soon as it starts to close.

| Door | Size | Animation | Recipe |
|---|---|---|---|
| **Large Lab Door** | 2 x 2 | Two wide panels slide apart into the walls; the light over the door turns from red to green | 2 Lab Doors + iron ingot |
| **Bulkhead Door** | 2 x 2 | The locking wheel spins, four bolts pull back, steam bursts out of the seal and the round hatch swings open on its hinge | Iron blocks, Metal Panels and an iron door |
| **Blast Door** | 3 x 3 | Warning beacons spin and an alarm wails, then the slab grinds up into the ceiling (build a ceiling over it to hide it) | Obsidian, iron blocks and a redstone block |
| **Shutter Door** | 2–4 wide, 3 tall | Rolls up slat by slat into its housing. It shrinks to fit: place it in a gap 2, 3 or 4 blocks wide | Iron ingots and chains |
| **Iris Door** | 3 x 3 | Eight overlapping blades twist back into the round frame with a whirr and a shower of sparks | Metal Panels, iron ingots and a clock |
| **Split Jaw Door** | 2 x 2 | The zigzag teeth unlock with a hiss, then the two halves part along the diagonal | Iron ingots, Metal Panels, pistons and redstone |
| **Vault Door** | 3 x 3 | The handle spins, eight bolts pull back, the round door pushes out of the wall on its arm, then swings wide on the hinge while the beacons turn | Iron blocks, obsidian and a clock |
| **Containment Cell Door** | 2 x 2 | The clamps let go and the thick glass panel rises into the header on two hydraulic rams (leave room above it) | Iron ingots, iron bars, Reinforced Glass and a piston |
| **Airlock Door** | 2 x 2 | The latches pop, the seal hisses and the panel slides aside. Three lights show sealed, cycling and open | Iron ingots, Metal Panels and a Reinforced Glass Pane |
| **Elevator Door** | 2 x 2 | Two-speed panels slide apart with a chime and close again by themselves; a floor display sits over the door | Iron ingots, gold ingots, Metal Panels and a bell |

The bulkhead is **airtight** while it's shut: goo puddles can't spread into the blocks around it. The blast door
shrugs off explosions.
The vault door is almost as tough. Every door has a status light: red when it's shut, flashing amber while it moves,
green when it's open.

![The new doors: iris, split jaw, vault, containment cell, airlock and elevator doors mid-animation, the floor hatch and the revolving door](docs/new_doors.png)

**Airlocks.** Put two Airlock Doors facing each other 2 to 12 blocks apart and they pair up by themselves. Only one can
be open at a time: opening one shuts the other, then the chamber between them **cycles** for a few seconds, filling with
decontamination mist (it decontaminates people and burns goo creatures, like the sprayer), and only then does the door
open. A lone airlock door works like any other door. A secure airlock closes again by itself.

**Elevator Door.** Sneak and use it to set the floor its display shows (B, G, 1 to 9). It always closes again by itself.

**Floor Hatch**: place it like a trapdoor, on the top or bottom half of a block. Opening it spins the locking wheel, pops
the latch and swings the heavy lid up with a clang. You can climb through an open hatch like a ladder. It opens by hand
or with redstone, and every hatch near a lockdown alarm slams shut when the alarm goes off. Recipe: an iron trapdoor,
2 iron ingots and redstone.

**Revolving Door**: a 3 x 3, two-block-tall glass drum. Place it from the side you walk in from; the block you click is
the middle of the near side. Its four glass wings turn all the time and carry you (and mobs) round with them, so walk
in, let it take you round and step out on the far side. A redstone signal, a power cut or a lockdown stops it. Recipe:
Reinforced Glass Panes, iron ingots and redstone.

### Doors that crush, creatures that pry

A closing door doesn't stop for anyone. Whatever stands in the doorway is shoved out of it and hurt while the door is
still moving, and anything still inside a shut door gets pushed clear. This applies to the Lab Door, the Security Door,
every big door and the floor hatch.

Goo creatures can't open a powered door, but a door with **no power** is only a lump of metal to them. A creature
chasing you through a dead door claws at it for a few seconds and then forces it open. A powered door holds, and so
does a locked one during a lockdown, as long as the power stays on.

![The Hazmat Suit's 3D model on armor stands and on a player](docs/hazmat_suit.png)

The **Hazmat Suit** has its own 3D model: a bulky hood with a wrap-around visor, a breathing filter and a top vent;
a jacket with a sealed collar, harness straps, reflective bands and twin air tanks with a hose up to the hood; cuffs and
thick rubber gloves; trousers with knee pads; and chunky rubber boots. Each piece shows up on its own, so a half-worn
suit looks right too.

## Security

![The security wall: card reader, keypad, gas sensor, camera, lockdown alarm and secure doors; the keypad screen; a camera feed; the lockdown alarm going off as a goo wolf walks in; the security monitor](docs/security.png)

### Keycards and clearance

There are three keycards. A card opens any secure door at its own level or lower:

| Card | Level | Recipe |
|---|---|---|
| **Green Keycard** | 1 | Paper + gold nugget + redstone |
| **Amber Keycard** | 2 | Green Keycard + gold ingot + redstone |
| **Red Keycard** | 3 | Amber Keycard + diamond + redstone |

Every secure door (the Security Door and the secure big doors) and every Card Reader starts at green. **Sneak and use a
card** on it to set it to that card's level; you can only set a door to a level your own card reaches (creative players
can set any level). A small light on the door's frame shows its level in green, amber or red. A card that's too low gets
a buzz and an "Amber clearance required" message.

### Devices

All of these go on walls and give out a redstone signal, both around themselves and through the block they're on, so
a door right behind or next to one opens when it fires.

* **Card Reader** (iron ingot + redstone + gold nugget + stone button): swipe a card that's high enough and it sends a
  2-second pulse. Use it to open ordinary doors, pistons or anything else with a card.
* **Keypad** (iron ingot + redstone + 2 stone buttons): use it to open a number pad. The first 4-digit code anyone
  enters becomes its code. After that, the right code sends a 3-second pulse. Three wrong codes in a row lock it for 10
  seconds. The player who placed it (or a creative player) can sneak and use it with an empty hand to clear the code.
  The code is never sent to other players.
* **Security Camera** (2 iron ingots + glass pane + redstone): slowly sweeps from side to side.
* **Security Monitor** (iron ingot + 2 glass panes + redstone + glowstone dust): use it to watch through every camera
  within 48 blocks. **A / D** switch cameras, **sneak** stops watching. You also stop if you get hurt or wander off.
* **Lockdown Alarm** (iron ingot + redstone + red dye + note block + glass pane): goes on walls or ceilings. When a
  goo creature or a transformed player comes within 12 blocks, it starts a **lockdown**:
  * a siren wails and the red Lab Lights within 16 blocks flash;
  * every open lab door and big door within 16 blocks slams shut;
  * while it's on, doors in range won't open by hand or with redstone, only a **Red Keycard** works on secure doors
    and card readers, and keypads refuse every code;
  * it gives off a redstone signal, so you can hook up more.

  The alarm calms down 10 seconds after the last intruder leaves (or dies).

### Security Console and the Facility Linker

![The security console's screen in normal mode and during a lockdown](docs/console.png)

The **Security Console** (security monitor + 2 iron ingots + redstone block + comparator) is the facility's central
computer. You hook things up to it with the **Facility Linker** (iron ingot + redstone + copper ingot + glass pane):

1. Click the console with the linker to select it.
2. Click doors, alarms, cameras, card readers, keypads, lights, breaker boxes or generators to link them. Click a linked
   block again to unlink it. There's no range limit, as long as both are loaded. A console takes up to 64 links.
3. Sneak-use the linker in the air to let go of the console.

Using the console opens its screen: a live list of everything linked, with whether each door is open, closed or locked,
whether each alarm is sounding, whether a camera can see intruders, and how the power is doing. It has three buttons:

* **Lockdown**: every linked door slams shut and locks (no hands, no redstone, only a Red Keycard on secure doors),
  linked card readers and keypads lock, and every linked alarm goes off and keeps going until the lockdown is lifted.
* **Evacuate**: lifts any lockdown and throws every linked door open (and keeps them open, secure doors included).
* **Normal**: back to normal. After an evacuation, secure doors close again.

Anyone can read the console. Giving orders needs a keycard at the console's clearance somewhere in your inventory
(green to start with; sneak-use a card on the console to raise it). The lockdown or evacuation keeps going while you're
away and through a reload. The console needs power if it's on a breaker.

## Gas

![Goo gas filling a sealed room seen through a window and from above, the gas mask, and the gas props: pipes, a cracked tank, vent fan and air scrubber](docs/gas.png)

Goo can turn into **gas**. Gas clouds drift slowly, sink a little, spread out into nearby open space (through open
doors, gaps and vents, but not through walls or shut doors) and fade over time. Breathing inside a cloud infects you
with its strain, faster where it's thick. Your suit doesn't help here: only a **filter** does.

Where gas comes from:

* **Burst Goo Pipe** (Goo Pipe + dark goo): hisses out a puff every few seconds from whichever side is open. Plain
  **Goo Pipes** (2 iron ingots + glass, makes 4) are safe and just look the part. A redstone signal stops a burst pipe.
* **Cracked Goo Tank** (iron ingots, glass and dark goo): leaks gas, and now and then a puddle.
* **Goo crystals** sometimes give off a small cloud (when the goo-spread game rule is on).

Gear:

* **Gas Mask** (3 leather + 2 glass panes + gas filter): goggles, a face plate and two filter canisters. While its filter
  lasts, gas can't infect you. The **Hazmat Suit**'s hood has a filter too.
* **Gas Filter** (coal or charcoal + paper + string, makes 2): use it while wearing a mask or hood to swap in a fresh
  filter. The tooltip shows how much is left. A filter lasts about 5 minutes of breathing gas, and you're told when it
  clogs.
* **Gas Detector** (iron ingot + redstone + glowstone dust + gold nugget): beeps faster the closer you are to gas, from
  anywhere in your inventory. Hold it to see a reading.
* **Gas Sensor** (iron ingot + redstone + quartz): a wall block that gives out a redstone signal as strong as the gas
  around it. Hook it to doors, fans or an alarm.
* **Air Scrubber** (iron ingots, 2 gas filters and redstone): soaks up gas within 8 blocks. A redstone signal switches it
  off.
* **Vent Fan** (iron ingots, iron bars and redstone): faces the way you look when you place it and blows gas up to 8
  blocks in that direction. Gas passes through it. A redstone signal switches it off.

### Computer and machine screens

![The security consoles in evacuate, lockdown and normal mode; the lab computer and security monitors; the generators; the breaker boxes and generators at night](docs/computers.png)

The Lab Computer, Security Monitor, Security Console, generators and breaker boxes have detailed 3D models with
animated screens and lamps that glow in the dark:

* **Lab Computer**: a scrolling log with a blinking cursor, plus a keyboard and mouse.
* **Security Monitor**: a CRT showing a flickering camera feed. It goes dark without power.
* **Security Console**: the big middle screen shows the status list in normal mode, a flashing red padlock during a
  lockdown and marching amber arrows during an evacuation. The two angled side screens show a camera feed and a
  power graph. Every screen goes dark without power.
* **Generator**: its gauges swing and its lamp blinks green while it runs. When it's wrecked the needles drop and the
  lamp flashes red.
* **Backup Generator**: its battery display drains cell by cell while it carries the load.
* **Breaker Box**: its lamp is green when live, red when the switch is on but there's no power, and dark when the
  switch is off.

## Facility power

![The lab at night with the power on, then in a blackout with the emergency lights on; the console, generator and backup generator; a generator wrecked by a goo wolf; a camera feed with no power; the power room by day](docs/power.png)

Power is optional: anything you haven't linked to a breaker always works, so older builds keep running. Once you link a
block to a breaker, it only works while that breaker is live.

* **Generator** (iron ingots, a furnace, 2 pistons and a redstone block): burns any furnace fuel. Use fuel on it to fill
  the tank (it holds about 40 coal's worth); it burns faster the more devices it's powering. Use it with an empty hand to
  read it, and sneak-use it to switch it on or off. It hums and puffs smoke while it runs.
* **Breaker Box** (2 iron ingots + lever + redstone): one power zone, mounted on a wall. Link generators to it (select the
  generator with the linker, then click the breaker), then link devices to the breaker (select the breaker, then click
  the devices; up to 64 per breaker). Use it to throw its switch. A redstone signal cuts it off for as long as the signal lasts. The lamp shows green
  when the zone is live.
* **Backup Generator** (iron ingots, copper ingots and a redstone block): link it to a breaker like a generator. Its
  battery charges while the mains are running, and when they fail (out of fuel, switched off or wrecked) it takes over
  for up to 5 minutes (less if it's carrying several breakers).
* **Emergency Light** (iron ingot + redstone torch + red stained glass pane, makes 2): link it to a breaker. It stays
  dark while the zone has power and glows red during a blackout.

What a blackout does to the blocks in a dead zone:

| Block | Without power |
|---|---|
| Lab Lights | Go dark |
| Lab doors and big doors | Freeze where they are; they won't open or close by hand, card or redstone. A secure door left open shuts once the power is back |
| Card readers, keypads | Don't respond |
| Cameras | Stop sweeping; the monitor shows NO SIGNAL for them |
| Monitor, Security Console | Screen goes dark and won't turn on |
| Lockdown Alarm | Silent |
| Air Scrubber, Vent Fan, Decontamination Sprayer | Stop |

Goo creatures are **bolder in the dark**: they move faster wherever it's dark. They also go after the power on their own:
now and then an idle creature walks up to a generator (backup ones too) or a switched-on breaker box and claws at it. A generator breaks
down (smoke and sparks; fix it with an iron ingot), and a breaker's switch flips off. Use `/gamerule doGooSabotage false`
to stop this.

## The lab

![Lab equipment](docs/lab.png)

All lab equipment uses animated [GeckoLib](https://geckolib.com/) models.

* **Trap Darts** (iron nugget, poisonous potato, feather → 4) knock things out. Fire them from the **Dart Pistol**
  (darts in your offhand or inventory) or from a **Dispenser**. A player goes down after 3 darts; a creature needs
  2 to 5 depending on its health. Wait too long between hits and the count starts over.
* **Knocked Out**: you can't move, attack, use items or break blocks. Creatures go limp.
* **Kidnapping villagers** works the same way as creatures: dart them, cage them, drag them to a pod. Villagers
  aren't stupid, though: they run from anyone holding a Dart Pistol, remember who darted them, and every iron golem
  nearby goes after the shooter.
* **Cage**: use it on a knocked-out creature or player to lock them in. Put a **Lead** on the cage to drag it around.
  Whoever is inside can't get out alone; someone else has to open it (empty hand, or hit it three times).
* **Cryo Chamber**: a big pod, 2 blocks wide, 2 deep and 3 tall (it needs that much free space to place). Right-click
  to open it: the glass front slides up into the top in segments, venting steam. Right-click it while you're dragging
  a full cage and the captive is frozen inside, standing in the middle of the pod. The cage and lead come back to you.
  Right-click again to open it and let them out. With the pod occupied:
  * an **empty Syringe** draws serum of the captive's strain (every 30 seconds)
  * a **filled Syringe** injects whoever is inside: a frozen villager (or a beast of another strain) turns into that
    creature right there in the pod, and a frozen player transforms (or is cured by antiserum)

  A frozen player is held in place until someone lets them out.
* **Centrifuge**: right-click to load up to 4 items, empty hand to spin, empty hand again to take the results out
  (sneak to take items out without spinning). It turns creature drops into **Serum Vials** of that strain and antiserum
  bases into antiserum.
* **Syringe**: fill it from a Serum Vial, Antiserum or Purified Antiserum held in your other hand. Use it on someone to
  inject them, or sneak-use to inject yourself:
  * strain serum on yourself, or on a knocked-out, caged or frozen player: instant transformation
  * strain serum on a player who is still fighting: +40% infection
  * strain serum on a villager or a beast of another strain: converts it
  * antiserum works like drinking it
* **Vials** (glass panes → 3 Empty Vials) and the **Vial Rack** (holds 6 vials, right-click to add, empty hand to take).

## Gun mods and voice chat

Both are optional: the mod notices them when they're installed and changes nothing otherwise.

**TACZ (Timeless and Classics Zero).** Guns fire fast and hit hard, so with TACZ installed the infected are tuned for a
survival-horror shootout instead of melee:

| Creature | Health with TACZ (melee) | Assault rifle body shots / headshots |
|---|---|---|
| Goo bat | 16 (10) | 3 / 1 |
| White goo cat | 30 (16) | 5 / 2 |
| Goo fox | 34 (20) | 6 / 2 |
| Goo snake, goo squid | 38 (22) | 7 / 3 |
| Goo deer | 42 (24) | 7 / 3 |
| Goo shark | 44 (24) | 7 / 3 |
| Dark goo wolf | 46 (28), alpha 62 | 8 / 3 (alpha 10 / 4) |
| Goo dragon | 60 (30) | 10 / 4 |
| Goo tiger | 84 (36) | 14 / 5 |

(Shots counted with TACZ's default AK-12, about 7.5 damage a bullet. A pistol takes about half again as many, a sniper
rifle or a shotgun blast at close range far fewer. Juveniles have half the health.)

* **Headshots** do 1.5x more on top of TACZ's own headshot bonus, so aiming pays off. The mod uses TACZ's own
  headshot check.
* **Goo absorbs bullets**: body shots lose 15% of their damage. Headshots, fire and explosions don't.
* **Flinch**: a bullet staggers a creature for a moment (at most every 1.5 seconds). Tigers and alpha wolves shrug it
  off.
* **Gunfire is loud**: every creature within 32 blocks that isn't already on someone's heels comes to where the shot
  was fired. A gun with a silencer or suppressor carries only a quarter as far.
* **They take cover**: see below.

**Taking cover.** Creatures don't run straight into gunfire. Once shots are landing on one (bullets, arrows, crossbow
bolts or tridents), or bullets are passing close by, or one of its pack is hit beside it:

* It looks for somewhere within about 12 blocks that you can't see (a wall, a tree trunk, a dip in the ground),
  preferring spots closer to you than it is now, and runs there.
* Behind cover it waits, crouched low, listening. It doesn't lose track of you while it hides.
* It moves up when the shooting stops for a second or so, **which is exactly what a reload sounds like**, or when
  it runs out of patience (four to seven seconds): to the next piece of cover closer in if there is one, otherwise
  straight at you. It also moves if you walk round and can see it again.
* One that's badly hurt (under about a third of its health) stays hidden through the pauses and waits for you to
  come to it.
* With nowhere to hide, it weaves from side to side as it closes in instead of coming in a straight line.
* Inside about 10 blocks it stops bothering and just goes for you.

Tigers and alpha wolves, which shrug off bullets, keep coming until they're below half health; bats stay in the air.
Without a gun mod the same applies to bows and crossbows. `creatures.takeCover = false` in the config turns it off.

**Simple Voice Chat.** The infected can hear you talk. Normal talking carries about 16 blocks, shouting up to 32, quiet
talk less, and whispering (Simple Voice Chat's whisper key) only 4. Creatures in earshot that aren't already hunting
come to where they heard you, through walls, so keep your voice down when they're close. Transformed players are safe from their own
strain as usual.

## Recipe viewers and tooltips

Also optional, and only switched on when the other mod is installed.

**JEI or EMI.** Both get two new recipe pages:

- **Centrifuge**: which creature drop spins into which serum vial, and the antiserum base, with the spin time.
- **Research**: which samples to study at the research table, and what each finished strain unlocks (its cure,
  then the immunity serum and the hazmat suit pieces once enough strains are done).

Serum vials, strain cures and filled syringes count as separate items per strain, so looking up "Dark Goo Serum"
finds only the dark goo recipes. Creature drops, the syringe, trap darts, the cage, the cryo pod, the centrifuge, the
research table, the facility linker, keycards, goo puddles and antiserum also get an info page that explains them.

![EMI showing the centrifuge and research pages](docs/recipes.png)

**Jade.** Point at a block or creature and the tooltip shows:

- doors and hatches: open or closed, the keycard they need, and whether their power is on
- breakers: on or off, and how many devices they power; other powered blocks show if they're offline
- generators: fuel, battery or backup charge, or that they're broken and need an iron ingot
- the centrifuge: how far along the spin is
- goo crystals: how grown they are
- the cryo pod: which creature is frozen inside
- the lockdown alarm when it's going off
- creatures: whether they hunt you or see you as one of their own
- players: their goo form, or how far their infection has got

Each group can be turned off in Jade's settings under Latex Outbreak.

![Jade tooltips on lab blocks and a creature](docs/jade.png)

## Shaders

Every model in the mod works with shader packs. It was tested in game with Iris and Sodium for NeoForge
and the Complementary Reimagined pack:

- all 74 blocks
- every big door, sliding door, hatch and the revolving door, both still and mid-animation
- the cryo pod with a creature inside
- all 11 creatures
- the hazmat suit and gas mask
- players in a goo form, in first and third person

Nothing renders wrongly or gives shader errors. Shaders light the models, cast their shadows and give them
fog the same way as vanilla blocks and mobs. Creature eyes, computer screens, door status lamps, lab lights
and goo crystals still glow in the dark.

![Creatures and doors without shaders, with shaders by day, and with shaders at night](docs/shaders.png)

**PBR.** Every block, creature and armour texture also comes with LabPBR 1.3 normal (`_n`) and specular (`_s`)
maps, so packs that read them get proper materials: bare metal is shiny and reflective, painted panels and tiles
are a little rougher, rubber and fabric are matte, glass and goo are glossy, and screens, lamps, crystals and
creature eyes glow from the emission channel. In Complementary set **RP Support** to **labPBR**; in BSL or other
packs pick their labPBR option. Packs without PBR ignore the maps. They were tested in game with Complementary in
labPBR mode.

## Commands and game rules

```
/latex status [player]
/latex infect <players> <strain> <amount>             (op)
/latex transform <players> <strain> [second strain]   (op; a second strain makes a hybrid)
/latex cure <players>                                 (op)
/latex research [player]                              show research notes
/latex research grant <players>                       (op) research every strain
/latex research reset <players>                       (op) forget all research

# strains: dark, white, shark, fox, tiger, dragon, bat, snake, squid, deer

/gamerule doLatexInfection false   # turn the infection off completely
/gamerule doGooSpread false        # stop goo puddles and crystals spreading, growing and hatching
/gamerule doGooSabotage false      # stop creatures wrecking generators and tripping breakers
```

## Config

`config/latexoutbreak-common.toml` holds the balance knobs. Changes take effect without restarting the world:

| Setting | Default | |
|---|---|---|
| `infectionMultiplier` | 1.0 | Scales infection from hits, spit, puddles and transformed players (not syringes) |
| `growthSeconds` | 5 | Seconds per 1% of infection growth (5 ≈ 8 minutes from first hit to full transformation) |
| `cureImmunitySeconds` | 180 | Immunity after antiserum or a strain cure |
| `villagerConversion` | true | Villagers killed by creatures turn into creatures |
| `spawnRate` | 1.0 | Fraction of natural creature spawns allowed (spawn eggs, spawners and nests aren't affected) |
| `healthMultiplier` / `damageMultiplier` | 1.0 | Creature health and attack damage |
| `takeCover` | true | Creatures being shot at take cover, wait for a pause in the shooting and weave as they close in |
| `samplesPerStrain` | 3 | Samples needed to research a strain |
| `immunitySerumStrains` / `hazmatStrains` | 3 / 5 | Strains needed for those unlocks |
| `guns.enabled` | true | Gun balance when TACZ is installed (see [Gun mods and voice chat](#gun-mods-and-voice-chat)) |
| `guns.healthMultiplier` | 1.0 | Scales the gun-balance health |
| `guns.headshotMultiplier` | 1.5 | Extra headshot damage on top of TACZ's own |
| `guns.bodyShotReduction` | 0.15 | Share of body-shot bullet damage the goo soaks up |
| `guns.flinch` | true | Bullets briefly stagger creatures (not tigers or alpha wolves) |
| `guns.gunshotAlertRadius` | 32 | Blocks a gunshot carries (a quarter of that with a silencer); 0 turns it off |
| `voice.creaturesHearVoices` | true | Creatures hear Simple Voice Chat |
| `voice.talkRadius` / `voice.whisperRadius` | 16 / 4 | Blocks normal talking and whispering carry; shouting carries up to twice as far |

## Building

You need Java 21.

```bash
./gradlew build
```

The mod jar ends up in `build/libs/latex-outbreak-<version>.jar`. Put it in the `mods` folder of a
[NeoForge](https://neoforged.net/) 21.1 install (Minecraft 1.21.1), together with
[GeckoLib](https://www.curseforge.com/minecraft/mc-mods/geckolib) 4.9.6 or newer for NeoForge 1.21.1.

Every push to GitHub also builds the jar automatically: open the repository's **Actions** tab, pick the latest
"Build" run and download the `latex-outbreak-jar` artifact.

To test in a development client: `./gradlew runClient` (or `./gradlew runServer` for a dedicated server).

Creature spawn biomes are data-driven: they live in `data/latexoutbreak/neoforge/biome_modifier/`, so a datapack can
change or turn off any of them.

## Changing the models and textures

All creature shapes, colors and textures come from `tools/creatures.py`. Running `tools/gen_assets.py` writes the Java
model geometry (`BeastModels.java`) from it and paints textures that line up with it, at one texel per model pixel, like a player skin.
It also writes the fitted armour (`BeastArmorModels.java`), which is worked out from each creature's own boxes, so
armour keeps fitting when a shape changes.
Change a palette or a creature's parts in `creatures.py`, then run:

```bash
python3 tools/gen_assets.py
```

To look at a shape without starting the game, `tools/preview.py` draws any creature from four sides with its texture
(it needs numpy and Pillow):

```bash
python3 tools/preview.py fox dragon --out /tmp/preview
```

The lab models (GeckoLib `.geo.json` files, their animations and box-UV textures) come from `tools/gen_lab.py`
the same way. The lab building blocks, research items and Hazmat Suit (textures, block and item models, blockstates,
loot tables and recipes) come from `tools/gen_facility.py`, the big doors from `tools/gen_doors.py`, the security and gas blocks from `tools/gen_security.py`, the emergency light and linker from `tools/gen_power.py`, and the computers and power machines (lab computer, security monitor, security console, generators, breaker box) from `tools/gen_computers.py`, and the newer doors (iris, split jaw, vault, containment cell, airlock, elevator, floor hatch, revolving door) from `tools/gen_doors_more.py`. Run them after `gen_facility.py`, in this order: `gen_doors.py`, `gen_doors_more.py`, `gen_security.py`, `gen_power.py`, `gen_computers.py`. Every door is drawn at 64 pixels per block (four times vanilla) with smooth, anti-aliased edges by `tools/hd.py`, and round parts such as the bulkhead hatch, the vault door and the iris opening are built from smooth-edged faces and 16-sided walls instead of stepped blocks. The door scripts need numpy as well as Pillow. You can also open the generated files in Blockbench and edit them there.

The PBR maps come from `tools/gen_pbr.py`, which guesses each texture's material from its name and colours. Run it
last, after the other scripts, whenever textures change:

```bash
python3 tools/gen_pbr.py
```

You can also replace the generated PNGs with hand-drawn art. As long as you don't change the model shapes afterwards,
the texture layout stays the same.

## Changing the sounds

`tools/gen_sounds.py` builds every `.ogg` in `assets/latexoutbreak/sounds/` and writes `sounds.json`. It works
from a few Splice samples that it chops, re-pitches, filters and layers with synthesized sound. The raw samples are
not in this repository, because they are licensed to the Splice account that downloaded them. Only the finished,
processed sounds ship with the mod. The script's header lists which samples it expects. With those in a folder, run:

```bash
python3 tools/gen_sounds.py /path/to/samples
```

You need numpy and ffmpeg (with libvorbis). The door and power sounds (big doors, iris whirr, jaw hiss, vault hydraulics, hatch creak, elevator chime, airlock spray, servo, prying claws, latch and revolving swish) need no samples: `python3 tools/gen_door_sounds.py` and `python3 tools/gen_power_sounds.py`
synthesize them.
