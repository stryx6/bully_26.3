# Bully

Bully is a Fabric mod that picks up where vanilla stops. Once you've got netherite, there isn't much left to chase, so Bully adds a long stretch of endgame progression on top of it: eight new material tiers, full tool and armor sets for each, a spell-casting wand, custom enchantments, brewable status effects, and armor trims.

It runs on **Fabric** for **Minecraft 26.3**.

## What's in it

### Material tiers past netherite
Eight tiers sit above netherite, each with its own armor set and a full tool line (sword, pickaxe, axe, shovel, hoe, plus a scythe and a spear):

Antimatter, Aetherald, Aurelith, Ambrion, Pulsyth, Mystralite, Azurith and Noctyst.

You start by upgrading netherite gear to Antimatter with the Antimatter Upgrade Template, then branch into the other variants using the Tool and Armor Upgrade Templates together with ore and gem blocks. There's also an Antimatter Elytra.

The tier ingot recipes now need a mini-elite material. One of the 4 blocks around the antimatter is replaced by it:

- **Aetherald**: Thorn Heart
- **Ambrion**: Fang Amber
- **Aurelith**: Crown Ingot
- **Azurith**: Echo Core
- **Noctyst**: Rift Crystal

All the "from antimatter" smithing upgrades for those tiers take the material as the addition.

Scythes take Sharpness, Smite, Bane of Arthropods, Knockback, Looting, Unbreaking and Mending from enchanted books in an anvil. The enchanting table does not enchant them.

### The Magic Wand
Charging draws a spinning magic circle under you, and every spell has its own circle design (fire seals, frost circles, yellow storm seals, a void-eye seal for Black Hole, departure and arrival seals for Shadow Step, green seals for Life Bloom). Nothing destroys blocks.

A three-mode wand you charge up and release. Hold to charge, sneak-use to switch mode:

- **Ember Lance** (red) — a ranged bolt that burns the target and breaks through raised shields.
- **Frost Burst** (blue) — an area hit that slows and knocks enemies back.
- **Life Bloom** (green) — heals you and your allies in range, and hits enemies with a stack of damage-over-time effects.

A freshly crafted wand only has these three spells. **Storm**, **Black Hole** and **Shadow Step** unlock when you combine the wand with a **Halo Shard** and the **Ascension Upgrade Template** (dropped by the Fallen Seraph) at a smithing table. Spell visuals are drawn on a custom render layer in line-art style, with a quick flash, a thin shock ring and a small camera kick for the caster. **Elemental reactions:** hit the same enemy with two different elements within 12 seconds (the marked enemy shows a few element particles above its head) for a bonus hit — Ember + Frost = Steam (blinds nearby enemies), Frost + Storm = Superconduct (weakness), Ember + Life Bloom = Wildfire (burning), Ember + Storm = Overload (knockback). Black Hole + any element = a purple-mixed Void reaction (Void Fire, Void Frost, Void Bloom, Void Storm). Every spell also gets an impact burst (shock ring, flash, element accent; larger when Ascended) and a small camera kick for the caster. Each reaction has its own mesh effect (grey steam column, blue ice shards, orange flame spikes, yellow lightning star; bigger when Ascended). Configurable under `magicWand.enhanced`. Bosses (tag `bully:bosses`) are immune to the Black Hole pull and take at most 6 Storm bolts per cast.

**Spell set** (config, Magic Wand tab): *Classic* keeps the three spells above exactly as they were. *Enhanced* (default) upgrades them and adds three more. No spell ever destroys, ignites or changes blocks — everything visual is particles and sound.
- Ember Lance is a long, slim fire lance that flies out of spear portals around you (the rear circle) along your view direction, with line-art fire seals on the ground and at the portals. The damage lands when the lance arrives, about 8 to 10 ticks after the cast, and the impact blast throws enemies back.
- Frost Burst draws frost circles and drops an ice crystal shard, then leaves a hex frost field that slows enemies for several seconds and shatters at the end. The hit lands when the shard arrives, about 8 to 10 ticks after the cast.
- Life Bloom throws a seed that flies to the target spot and opens into a bloom field that heals every second for about 5 seconds; petals drift up and vines sprout from the ground and climb up enemies standing in it. The first heal lands when the seed arrives, about 8 to 10 ticks after the cast.
- **Storm** (yellow) — yellow storm seals on the ground, a storm cloud builds up, then lightning bolts of several shapes strike inside the circle while the cloud stays; damages and briefly stuns enemies.
- **Black Hole** (purple) — a dark sphere with an accretion disc over a void-eye seal; pulls enemies together, then flings them away.
- **Shadow Step** (black) — a blink straight along your view up to 14 blocks (24 fully charged), stopping at the first wall; it never lands over the void or in blocks. A seal opens where you leave and another where you arrive.

All spell effects are drawn on the same custom render layer. They respect the **Spell bloom** and **Impact frames (flashing)** toggles in the Visuals config. The magic circles stay hanging where you cast for 1.5 seconds (config: Visuals, magic circle hold time).

Hold **Alt** with the wand in hand to open the spell wheel, a honeycomb of hexagons (spell name in the middle, one icon cell per spell): move the mouse over a spell and release Alt to pick it (Shift + right click still cycles). While charging Shadow Step, a black circle on the ground previews where you would land.

Charge level scales range, damage, radius and effect duration, so a full charge hits a lot harder than a tap.

### Wand runes

Runes are applied to the Magic Wand in an anvil for 1 level. All 5 can be on one wand. The anvil refuses a rune the wand already has. Applied runes are listed in the tooltip.

- **Crown rune**: Ember Lance pierces up to 2 more enemies.
- **Fang rune**: Frost Burst freezes for 3 s, blocks jumping and knocks back harder.
- **Thorn rune**: allies healed by Life Bloom reflect 3 damage to melee attackers for 5 s.
- **Echo rune**: Black Hole gives Darkness inside the pull and does 25 % more collapse damage.
- **Rift rune**: cast Shadow Step again within 3 s to return to where you started.

### Enchantments
- **Hunger Leech** — a sword enchantment that drains hunger and saturation from whoever you hit, more per level.
- **Mace Guard** — armor enchantment that cuts the mace's fall-damage bonus. It counts all four armor pieces, so a full set holds up against a mace slam from a long fall.
- **Pull** — drags the target toward you on hit.

- **Elytra Boost** — treasure enchantment for both elytras (levels I-III). Press the keybind (default R, rebindable under Bully) while gliding for a free firework boost: flight duration 1/2/3, cooldown 60/45/30 s. Found only in End City treasure and Ancient City chests, never from villagers or the enchanting table.
- **Lightning Aspect** — treasure enchantment (levels I-II) for swords and scythes (the scythe is the main user). A hit makes vanilla lightning (visual only, no block damage or fire) jump to nearby hostile mobs: I = radius 2, up to 2 jumps, +2 damage per jump, burning 3 s, Slowness I 2 s; II = radius 3, up to 4 jumps, +3 damage, burning 5 s, Slowness II 3 s. 1 s cooldown per attacker, Other players can be shocked too (PvP, on by default, switchable in the config); tamed pets and the attacker never. Found only as a book in Trial Chambers vaults, never at the enchanting table: normal vault (I 4%), Ominous vault (I 8%, II 2%).5%), Ancient City (I 6%, II 1%), Bastion treasure (I 5%), Trial Chambers rewards (I 3%).
- **Shockwave** — treasure enchantment for the mace and scythes. A smash attack also sends out a big golden shockwave ring: everything within 4 blocks (not the target, you, or tamed pets) takes 6 damage and is pushed away; no block damage. Other players are hurt too (PvP, switchable in the config). Found as a book in Trial Chambers vaults (3%, Ominous 6%).
- **Soul Feast** — treasure enchantment for scythes only: kills with the scythe drop 50% more experience (config). Found as a book in Ancient City chests (6%).
- **Anvil limit removed** — the anvil never shows "Too Expensive!" (config switch "Anvil: no Too Expensive limit", on by default).
- **Crossbow** — vanilla Flame, Infinity and Power now work on crossbows. Apply them with an enchanted book in the anvil; the enchanting table never offers them, but randomly enchanted loot can carry them. Punch stays bow-only.

### Grievous Wounds and sword coatings
**Grievous Wounds** is a status effect that shuts off healing and regeneration, golden apples included. You brew it with a Rosarium Crystal and it comes in the usual forms: normal, long and strong, as a drinking, splash and lingering potion, and on tipped arrows. A honey bottle clears it if you get hit with it.

**Sword coatings** let you apply any potion to a sword in the anvil. The sword then passes that potion's effects to whatever you hit, at a shorter duration. Instant potions like Instant Damage are toned down so a coated weapon stays strong without being an instant kill.

### Armor trims
Five custom trim patterns — Echo, Rift, Crown, Fang and Thorn — applied with their smithing templates, plus Rosarium Crystal as a trim material.

**Finding templates.** Templates are moving from crafting to exploration, one trim at a time:
- **Thorn** — the **Thorn Grove**, a small ruin in the desert: an old well in a ring of cacti, with one chest and one barrel. It is guarded by the **Thorned Husk**, a husk grown through with cactus. It hits back with thorn damage when you strike it in melee, and its blows slow you. It always drops the Thorn template. Ordinary husks anywhere drop it rarely (1 %). The Thorned Husk drops 3-4 Thorn Hearts and exactly 1 Thorn rune.
- **Fang** — the **Giant Skull**, the bleached skull of a huge horned beast half sunk in the badlands, with curled horns, deep eye sockets and a few cacti around it. It is made of bone, smooth quartz and calcite, and its open jaw is lined with dripstone teeth. Inside the cranium wait one chest and one barrel, and the **Fang Ravager** (150 health) lairs right there. Its warm badlands hide carries ribs that wrap over the back into its spine and bone bands on the legs, and never joins raids. Its bite inflicts Grievous Wounds I for 8 seconds. It always drops the Fang template. Ordinary ravagers drop it rarely (1 %). The Fang Ravager drops 3-4 Fang Ambers and exactly 1 Fang rune.
- **Crown** — the **Ruined Throne Hall**, a crumbling hall of polished blackstone and gold in the Nether, with a red carpet leading up to a gilded throne, one chest and one barrel. Two piglin guards stand by the throne, and on it sits the **Crowned Brute** (100 health), a gold-crowned piglin brute that never zombifies. Its first hit triggers **Royal Command**: nearby piglins turn on the attacker with Strength I for 30 seconds. It always drops the Crown template. Ordinary piglin brutes drop it rarely (1 %). From outside the hall is a fallen fortress: three broken towers of different heights, slanted buttresses, a collapsed side room, a stepped gable over the door and a ragged ring of rubble. It keeps the surrounding rock instead of cutting out a box. The Crowned Brute drops 3-4 Crown Ingots and exactly 1 Crown rune.
- **Echo** — the **Echo Shrine**, a ruined altar sanctum in open cave rooms at roughly Ancient City depth (floor between Y -58 and -40). It has a stepped oval podium with a tuff altar and a sculk catalyst, a curved deepslate wall behind it with soul lanterns, and a path leading up. Its sculk shriekers only give Darkness and never summon a warden, and one chest and one barrel sit inside. Within about 24 blocks of the altar the area becomes real **deep dark** biome. The **Sculk Golem** (120 health, an iron golem the sculk grew over) guards it and hunts players. Its **Echo Slam** hits twice, one second apart: 3 hearts and Darkness for 10 seconds to everyone within 7 blocks who is standing on the ground (jump to avoid it). It always drops the Echo template. Only iron golems that came with a village and are killed by a player drop it rarely (1 %); golems you built or that villagers summoned never do. Echo is no longer craftable. The Sculk Golem drops 3-4 Echo Cores and exactly 1 Echo rune.
- **Rift** — the **Rift Scar**, a meteor impact crater carved into the large outer End islands, about 31 blocks across and 8 deep. It is ringed by 11 inward-leaning obsidian spikes with crying obsidian tips. Rays of thrown rock run outward, and a cracked meteor is half buried at the bottom. On the meteor stands a purpur altar, and the **Rift Shulker** sits on it (60 health, 4 armor). It fires faster than a normal shulker, and its bullets do not cause Levitation. Instead they blink you up to 16 blocks away, like a chorus fruit. It always drops the Rift template, and one chest is half buried in the crater wall. Vanilla shulkers drop the Rift template with a 1 % chance when killed by a player. The Rift Shulker drops 3-4 Rift Crystals and exactly 1 Rift rune.

Vanilla husks (Thorn Heart), ravagers (Fang Amber), piglin brutes (Crown Ingot), shulkers (Rift Crystal) and iron golems that spawned in villages (Echo Core) drop their material with a 2 % chance when a player kills them.

Structure chests (Sky Ruins, Giant Skull, Thorn Grove, Throne Hall) hold mostly everyday items, each stack kept together in one slot instead of being scattered as singles, with plenty of empty slots, a little treasure, and only a small chance of something rare.

### Music and the Discographer
Eight collectible music discs, and a new villager profession — the **Discographer** — who trades them. Track one down and you can buy your way to the full set instead of hoping they drop. If you'd rather not go hunting, you can complete the set through trading.

### Fallen Seraph (boss)
The Fallen Seraph waits in the arena of the Sky Ruins. Right-click the altar there to summon it (ops can also use `/bully summon_seraph`). Until then the bow is shown on the altar like a dropped item that always turns its front to you. The fight has three phases, and its winged gold boss bar, with the name "Vaelith" in its top plate, shows which one you're in: white wings in phase 1, wider wings and a glowing halo in phase 2, black wings with red tips and cracks in phase 3. When you land a hit, the lost health stays visible for a moment as a pale trail before the bar catches up.
- Achievements: a new **Bully** tab tracks finding the Sky Ruins, summoning Vaelith and defeating it, plus two hidden challenges.
- Smoother animation: the boss now blends between its moves instead of snapping, and the big impacts (dive landing, collapse, judgment, nova, phase change) shake the camera (can be turned off in the Visuals config).
- Scythe combos that branch depending on where you stand: step sideways and it follows with a backhand, back off and it leaps after you.
- Halo Scales: shields that stay up for 8 seconds. Break them before its sword lands, or you lose your sword and are stunned.
- Feather Reflection, Judgement Chain, a light cage, wing sweeps, feather waves, a nova and a blade storm.
- **Attack visuals**: every dodgeable attack has a clear telegraph. Melee shows weapon arcs, a sweep warning ring and landing seals for the leap and dive. The bow fires light arrows, with fan lane lines and an aim line on the charged shot. Halo, laser, chains, the blade circle and the cage have their own seals, and the blade circle and cage use a new light-blade sword model. Feather rain, wave and reflect use a painted feather sprite and rain landing seals. The ultimates have a Judgment sky sword, a Nova sun seal, a Golden Clock face and a Collapse, and the phase change shifts the effects from gold to crimson. The same "Spell bloom" and "Impact frames (flashing)" toggles apply.
- Dive: the plain Dive landing now deals damage, the same 22 base as the Wing Sweep, in a radius of 5, with Grievous Wounds in phases 2 and 3. Dive Sweep still only hits once.
- A gold and a black stance that change which weapons hurt it most.
- Wound Hunger: hitting a target that has Grievous Wounds heals the boss.
- Health: 300 / 450 / 600 per phase. Every player who deals at least 5% of a phase's health counts as a fighter: the second fighter adds +50% health, each one after that +25%.
- Loot: the Seraph Bow and the Vaelith music disc once, plus a Dark Star, a Halo Shard and an Ascension Upgrade template. Each fighter beyond the first gives a 50% chance of one more of each of those three.

### Seraph Bow
Craft it from a Halo Shard, a netherite ingot and a bow (shapeless). Every shot fires three bolts: one main bolt plus two side bolts that home in on enemies. Hold the draw for a full second for a **Halo Shot**: about 30% more damage and a halo burst on impact. It takes the usual bow enchantments; Flame sets all three bolts on fire and Power applies to all of them.

### Sky Ruins building blocks

38 new decorative blocks for the floating Sky Ruins: weathered sky marble in several variants (bricks, cracked, mossy, overgrown, chiseled, polished) with stairs, slabs and walls, fluted columns with base, capital and broken top, arena floor tiles (light, dark, gold and turquoise inlay, glowing rune tile), gold trim, turquoise crystal, gold lantern, gold chain, gold torch, sky rock variants and small ruin plants (hanging ivy, sky fern, glowing bloom). All are craftable or stonecutter-able and live in the Antimatter section of the creative tab.

- **Gold Chain**: gold nugget, gold ingot, gold nugget in a column. The Sky Ruins and the Ruined Throne Hall use it instead of iron chains.
- **Gold Torch**: gold nugget, coal or charcoal, stick in a column (makes 4). Light level 15, pale white-gold flame, stands or hangs on walls. It is not placed in the structure.
- **Hanging ivy** can be stacked downward like cave vines. **Sky fern** and **glowing bloom** have the same small hitbox as vanilla flowers.

### Utility menu (portable workbenches)
Press the **Utility Menu** keybind and it opens the workbench of a block you're carrying — no need to place it down. Works for crafting table, anvil (chipped/damaged too), smithing table, grindstone, stonecutter, loom and cartography table. If you carry several, the arrows on the left and right of the window switch between them, in inventory-slot order. Carry none and nothing happens.

A couple of balance things: the portable crafting table has no recipe book, and recipe mods like JEI or REI can't push recipes into these menus (that only works at placed blocks). The portable anvil wears down too — it degrades off the carried item (anvil → chipped → damaged → gone), and a bit faster than a placed one (about 75% of the uses, tunable).

It's **on by default** (`utilityMenuEnabled`) and its keybind sits under the new **Bully** category in Options → Controls, **unbound by default**.

### Bully menu
A separate in-game menu with three pages. The middle page has an item **Dupe** grid; the left arrow opens an **effects** page (infinite max-level buffs — haste, saturation, night vision, invisibility, strength, a water set, a **Semi-God** combo, and a clear-all button), and the right arrow opens a **Command** page with a text field (vanilla-style command suggestions and Tab completion; run the command with the Execute button or by pressing Enter). It is **off by default** and has to be switched on in the config (`bullyMenuEnabled`), so it never opens unless you turn it on. On a server, only the **server's** config decides this. Its keybind is called **Debugger** (also under the Bully category) and is **unbound by default**.

## Config

Every enchantment, the Grievous Wounds potions, scythes, sword coatings and the Magic Wand can be switched off with the `features` block (all default to true; off = cannot be obtained, recipe changes need a restart). All the tuning values live in `config/bully.json`, created the first time the mod loads. You can toggle the two menus (`bullyMenuEnabled`, `utilityMenuEnabled`), set the portable anvil's degrade rate (`portable.anvilDegradeUseFraction`), change sword-coating numbers (hits per potion, duration scale, anvil cost, the instant-potion nerf) and every Magic Wand value (damage, range, radius, healing, effect durations, cooldowns, charge time).

- **3D scythes** (`visuals.scythe3d`, default on): every scythe is shown as a 3D model in hand, with crystal colors matching its tier; switch it off for the classic 2D sprites. The inventory always shows the sprite. This setting is client-only — each player sees their own choice, also on servers, nothing is synced.
- Edit the file and restart, or run **`/bully reload`** (op level 2) to apply changes live without a restart. On a server, edit the server's copy of the file.
- If you have **Mod Menu** and **Cloth Config** installed, there's also an in-game config screen: open Mod Menu, find Bully, click the gear. Both mods are optional — without them the mod runs fine, you just edit the JSON directly.

## Requirements

- Minecraft 26.3
- Fabric Loader 0.20.1 or newer
- Fabric API
- Java 25
- GeckoLib 5.5.7 (MIT license, by Tslat), which animates the spell effects. It is bundled inside the Bully jar, so you do not need to install it separately; if you also install GeckoLib 5 yourself, the newer copy is used.

Mod Menu and Cloth Config are optional, and only used for the config screen.

## Sound credits
Boss, Seraph Bow and effect sounds (`sounds/fx/`) and the three boss music tracks (`sounds/music/`, composed in `tools/sounds/music.mjs`) are synthesised from scratch by `tools/sounds/gen.mjs` (Node + ffmpeg), no third-party samples. Preview in game with `/bully sound <key>`.

### Sky Ruins structure (Himmelruine)

A huge floating temple complex over warm oceans (structure id `bully:celestial_ruins`, Fallen Seraph boss arena). It only generates over `minecraft:warm_ocean` and `minecraft:deep_lukewarm_ocean` (biome tag `bully:has_structure/celestial_ruins`) and is rare (random spread, spacing 80, separation 40). A fixed core is identical in every world: a large main island with a round arena with concentric gold-inlaid floor rings, the altar, a closed two-storey arcade of arches (continuous piers, cornices, balustrade, lanterns on gold chains) with stepped terraces, four huge crossing ribs overhead, an outer column wreath, a main gate with stairs, and eleven overgrown halls. Around it, 12-24 modular islands (16 module types such as temple ruin, shrine, gate complex, garden, terrace, waterfall rock, lone arch) sit in an inner and an outer ring; module, position, rotation, mirroring and material are chosen per world seed. Only a few collapsed bridges connect the islands. Everything is heavily overgrown (vines, cave vines, hanging roots, moss). Waterfalls fall freely into the sea; where one lands on solid ground it ends in a small overgrown pond with rubble. Nothing is destroyed at runtime.

Config (`BullyConfig`): `celestialRuinsChance`, `celestialRuinsIslands` (target island count), `celestialRuinsWaterfalls`, `celestialRuinsVegetation` (density multiplier), and the feature switch. Add a module: add a `Type`, a `Def` in `SkyModules.LIBRARY` and a branch in `SkyModules.decor`. Debug: every placement logs `Himmelruine @x,z: N islands, M bridges` with each module. Limits: total extent is capped at about 252 blocks by the structure reference radius; layout/visual tests exist as an opt-in client gametest (`runClientGameTest -PruinsShots`).

Boss and effect sounds in `sounds/fx/` are layered, pitched and mixed (`tools/sounds/pro.mjs`) from recordings under the [Mixkit](https://mixkit.co/free-sound-effects/) Sound Effects Free License (IDs 309, 790, 1469, 1491, 1686, 2183, 2186, 2584, 2600, 2623, 2638, 2353, 2901). Mixkit does not require attribution.
