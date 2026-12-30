# NEI Planner

[![CurseForge downloads](https://cf.way2muchnoise.eu/1899410.svg)](https://www.curseforge.com/minecraft/mc-mods/nei-planner)

A factory planner you use inside the game, for JEI and NEI Rewrite. It's a port of
[GTNH Planner](https://github.com/jackwrichards/gtnh-planner-mod) by jackwrichards, following release 0.2.0-beta.3 of
that mod, and runs on Minecraft 1.20.1 (Forge, Fabric) and on 1.21.1, 26.1.2, 26.2, 26.3 and 26.4
(NeoForge, Fabric). It is client side only and isn't affiliated with the GTNH team.

It needs JEI or NEI Rewrite to read recipes. On 26.4, NeoForge must be 26.4.0.9-beta or newer.

## Using it

Press F8 in a world to open the planner. You can change the key under Controls > NEI Planner.

Recipe pages get a small plan button that puts the recipe on a board; while the planner is open, the recipe's + button
does the same. Then set the rate you want, or how many machines you have, and the planner works out the rest. With NEI
Rewrite, the plan button needs a version newer than 1.4.2. An older JEI, such as the one ATM9 or ATM10 ships, has no
plan button either: open the planner first and use + on the recipe page.

The key next to redo, which reads Auto at first, picks how the planner counts machines, as in PlanNH. Auto allows
fractions of a machine. Out and In count whole machines, meeting the outputs you ask for or using up the inputs you
connect, and they ignore rates set on drawers. Off shows the counts you set.

The power key switches between EU/t, amps at each machine's tier, FE/t and AE/t. At first it reads EU/t, or the plan's
own unit when every powered card uses another one, such as FE/t. FE and AE convert at the mods' default rates (1 EU is
4 FE, 5 HE are 1 FE, 1 AE is 2 FE), so a changed config won't show.
The custom rate card's dial and the generator cards' own descriptions and readings stay in EU and HE.

Plans are saved where NEI kept them: per world under `saves/NEI/local/`, and per server under `saves/NEI/remote/`.

## While playing

You can lay a plan out in the world. Click the pin button on a card's header, pick "Place in the world", and click the
block face where the machine goes, once for each machine. R turns it, and right-click or Esc stops. Y hides or shows
the plan in the world. While you sneak and look at a placed machine, R turns it, G picks it up to put it down somewhere
else and Delete takes it out of the world.

N shows the minimap, a small map of the plan you had open last, in a corner of the screen. [ and ] zoom it, the arrow
keys move it and its size, shape and corner are in the planner's settings. Cards you pin with "Pin to the screen" are
listed beside it. You can set a key to show or hide that list.

## HBM's Nuclear Tech Mod

With NTM installed (NTM Continuum on 1.20.1, 1.21.1 and 26.1.2, NTM NEXT on 26.2 and 26.3), its recipe pages make cards
that use each machine's own time, draw in HE/t and output chances. Set the levels of a machine's speed, power saving,
overdrive and effect upgrades with the gear on its card. Heat, flux, laser and hand-driven machines have no fixed time,
so set it on the card. An arc furnace card assumes every slot is as full as its upgrades allow.

The toolbar's bolt key lists NTM's generators and reactors as cards: diesel, combustion, turbofan and gas turbine
engines, the wood burner, RTGs, radiolysis, RadGen, self-charging batteries, the flare stack, boilers and Stirlings on
their heat sources, the steam turbines and condensers, ZIRNOX, the solar tower, fusion and the DFC. Their power is in
HE/t, and the numbers are NTM's defaults, so a changed config or datapack won't show. PWR, RBMK, Watz, ICF, geothermal
and the research, breeder and pile reactors have no card yet.

## GregTech CEu Modern

With GregTech CEu installed (1.20.1 Forge), its recipe pages make GregTech cards with a tier, amps and, for coil
machines, a coil. The numbers follow GregTech CEu's own overclocks, parallel hatches, coil bonuses and chance boosts.
A smelting card becomes a GregTech card when you pick a GregTech furnace or the multi smelter for it. The card assumes
inputs and energy hatches keep up, and leaves batch mode and cleanrooms out.

## Botania

The toolbar's bolt key lists these flowers as cards, with mana per second: Endoflame, Hydroangeas, Thermalily,
Gourmaryllis, Kekimurus, Munchdew and Entropinnyum. The numbers are Botania's own and assume a spreader carries the
mana away. The other generating flowers depend on a farm or a layout, so they have no card.

## Other mods

With the mods below, a recipe page makes a card with the recipe's time, power and output chances, and the gear on the
card has the machine's upgrades or speed.

- Tech Reborn, in FE/t. On Fabric before 26.1 it also needs the TechRebornJEI add-on. The Fluid Tank card, under the
  toolbar's bolt key, empties and fills its cells, so a cell can feed a machine that takes the fluid.
- Modern Industrialization, in EU/t.
- Immersive Engineering, in FE/t.
- Mekanism, in FE/t. Chemicals are inputs and outputs of their own. The fission reactor, boiler, evaporation
  tower and a few other pages give no time or power, so their cards are plain.
- Create and Create Fly, in stress units at the speed you set.
- Botania and Botania Revived, with mana per second.
- Ars Nouveau, with source per second.
- Occultism and Theurgy, with Theurgy's mercury flux per second.

Where a mod gives no time for a recipe, set it on the card. Pages that only show information make a plain card. A
changed config or datapack may not show in the numbers.

## Differences from the original

- The online library, sign-in, cloud plans, sharing to the website, feedback, crash reports and the update check are
  left out.
- Recipes come from JEI, so the machines a card offers are the ones the recipe category lists.
- The original's generator cards are replaced by NTM's and Botania's flowers. A plan that holds one of the original's generators still opens.
- Taking a screenshot draws the picture on screen a piece at a time, so the planner flickers for a second or two.
- Copy in the screenshot box needs a mod that gives the game an image clipboard. Save always works.
- Sharing a plan in chat needs NEI Rewrite on your client and on the server. The original always has NEI.
- Plan files hold the planner's own plan data. The original writes the website's project format, which this version can't read yet.
- A vanilla furnace card has no voltage chip. In the 1.7.10 pack the furnace was a GregTech recipe.
- With NEI Rewrite 1.5.0 or later, the planner has its button on NEI's bar, favourite items pick a new card's
  ingredients, and clicking an item in the list while the planner is open shows its recipes, as in the original. Opened from a chest or a machine, the
  button closes the planner to your inventory instead. With JEI or an
  older NEI there is no button (use F8), favourites are ignored, and in cheat mode the click gives you the item.

## Not ported yet

- Power cards for PWR, RBMK, Watz, ICF and geothermal
- Output chances from mods not listed above, when JEI is used without NEI Rewrite
- Website plan links
- The tour

## Building

`tools/build.sh all` builds every version and puts the jars to test in `dist/dev/`. `tools/build.sh 26.2` builds one.

License: MIT, as the original. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
