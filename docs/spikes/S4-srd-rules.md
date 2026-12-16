# Spike S4: SRD licence, attribution and the v1 rules subset

Status: research done (2026-12-15). This is not legal advice. It reads the publisher's own terms.
Sources were downloaded and read directly. SRD section names are cited; page numbers are
printed SRD 5.2.1 pages, which match the PDF page numbers.

| Ref | Source |
|---|---|
| [SRD-PAGE] | https://www.dndbeyond.com/srd (official SRD hub with FAQ; "last updated March 02, 2026") |
| [SRD521] | https://media.dndbeyond.com/compendium-images/srd/5.2/SRD_CC_v5.2.1.pdf (364 pp., published May 1, 2025) |
| [SRD51] | https://media.dndbeyond.com/compendium-images/srd/5.1/SRD_CC_v5.1.pdf (also at media.wizards.com/2023/downloads/dnd/SRD_CC_v5.1.pdf) |
| [SRD51-OGL] | https://media.dndbeyond.com/compendium-images/srd/5.1/SRD-OGL_V5.1.pdf (OGL edition, Product Identity list) |
| [CONV] | https://media.dndbeyond.com/compendium-images/srd/guide/converting-to-srd-5.2.1.pdf |
| [CCBY] | https://creativecommons.org/licenses/by/4.0/legalcode (.txt version read) |

## 1. Licence

- **SRD 5.2.1 uses CC-BY-4.0 only.** [SRD521] Legal Information, p.1. Per [SRD-PAGE], all future
  SRDs will also use CC-BY-4.0 only. The FAQ says the licence is irrevocable: "Wizards of the Coast
  cannot revoke or alter SRD 5.2". SRD 5.2.0 (April 22, 2025) was superseded by 5.2.1 (errata).
- **SRD 5.1 is available under CC-BY-4.0 or OGL 1.0a**, at our choice. [SRD-PAGE] says: "Content
  you publish under Creative Commons must use its attribution terms as specified in its SRD 5.1
  preamble." **Use CC, not the OGL.** The OGL would make us ship its full text and its Product
  Identity rules.
- **The licence covers a free Minecraft mod.** CC-BY-4.0 allows any use, commercial use and
  adaptation, provided we give attribution. The [SRD-PAGE] FAQ (Creative Commons FAQ, "VTTs") says:
  "No. The content of SRD 5.1 can be used in any creative expressions, like TTRPGs and VTTs."
  Nothing in either licence limits the medium.
- **Mixing versions is allowed.** The [SRD-PAGE] FAQ, "Can I use both SRD 5.1 and SRD 5.2 in the same
  product?", answers yes, with attribution for each one we use.
- **What CC-BY-4.0 requires** ([CCBY]): §3(a)(1)(A) credit as the licensor requests (statements
  below) with a URI; §3(a)(1)(B) say we modified it (paraphrases are modifications); §3(a)(1)(C)
  name CC-BY-4.0 with a link; §3(a)(2) a link to a page carrying this is acceptable; §2(a)(6) no
  implied endorsement by Wizards; §2(b)(2) **no trademark rights are licensed**; §3(a)(4) our
  licence on adapted SRD text must not stop recipients complying with CC-BY. The mod licence is
  still open (design.md): keep SRD-derived text (e.g. condition tooltips in lang files) in clearly
  marked files labelled CC-BY-4.0, separate from code.

### Exact attribution text (copy verbatim; PDF line breaks removed)

SRD 5.2.1 ([SRD521] p.1):

> This work includes material from the System Reference Document 5.2.1 ("SRD 5.2.1") by Wizards of
> the Coast LLC, available at https://www.dndbeyond.com/srd. The SRD 5.2.1 is licensed under the
> Creative Commons Attribution 4.0 International License, available at
> https://creativecommons.org/licenses/by/4.0/legalcode.

SRD 5.1 (add only if we also use 5.1 material; [SRD51] p.1):

> This work includes material taken from the System Reference Document 5.1 ("SRD 5.1") by Wizards of
> the Coast LLC and available at https://dnd.wizards.com/resources/systems-reference-document. The
> SRD 5.1 is licensed under the Creative Commons Attribution 4.0 International License available at
> https://creativecommons.org/licenses/by/4.0/legalcode.

The originals use curly quotes. Both preambles also say: "Please do not include any other
attribution to Wizards [or its parent or affiliates] other than that provided above. You may,
however, include a statement on your work indicating that it is 'compatible with fifth edition' or
'5E compatible.'"

**Where:** `ATTRIBUTION.md`/`NOTICE` in the repo root and packed into the jar; README and
Modrinth/CurseForge description; the `neoforge.mods.toml` description (in-game mod list). Add
"Rules text has been paraphrased and adapted for Minecraft." to cover §3(a)(1)(B).

### Names and terms to avoid

These are trademarks or excluded content, and CC-BY does not license trademarks (§2(b)(2)).
- **Brands:** Dungeons & Dragons, D&D, D&D Beyond, Wizards of the Coast (outside the attribution
  line), the dragon-ampersand logo, "The World's Greatest Roleplaying Game", Player's Handbook,
  Dungeon Master's Guide, Monster Manual, "Dungeon Master". The SRD itself says "Game Master/GM".
  Also Baldur's Gate (design.md rule) and any other Wizards product name. The trademark notice is
  in the [SRD-PAGE] footer.
- **Settings and places:** Forgotten Realms, Faerûn, Underdark, Sigil, Lady of Pain, Red Wizard of
  Thay, and the named planes ("Nine Hells of Baator", "Clockwork Nirvana of Mechanus", ...).
  These come from the [SRD51-OGL] Product Identity list. The FAQ adds Strahd, Orcus and Tiamat.
- **Monsters and creatures not in the SRD:** beholder, gauth, carrion crawler, mind flayer,
  illithid, displacer beast, githyanki, githzerai, umber hulk, yuan-ti, tanar'ri, baatezu
  ([SRD51-OGL] Product Identity). Also anything else not in the SRD: Artificer, Aasimar, Beholder
  ([SRD-PAGE] FAQ, "Why is ... not in SRD 5.2?"). **Rule: if a name is not in SRD 5.2.1, we don't
  use it.**
- **Renamed items:** use "Mysterious Deck" and "Dragon Orb". Do not use "Deck of Many Things" or
  "Orb of Dragonkind" ([SRD-PAGE] FAQ: renamed "to avoid using protected trademarks").
- **Brand words in the SRD text itself.** The SRD body text contains "D&D" (5.2.1 p.5 "Rhythm of
  Play": "The three main pillars of D&D play...") and setting words such as "Far Realm" (in the
  Aboleth stat block). Verbatim reuse is licensed, but the mark is not. **Always paraphrase, and
  remove those words.**

### "5e-compatible" wording and "d20"

- **Allowed:** exactly "compatible with fifth edition" / "5E compatible" (both preambles). Not
  "for D&D", "D&D 5e rules", "official". "5.5e"/"2024 rules" are Wizards' informal labels on
  [SRD-PAGE], not granted phrasing: avoid.
- **"d20" as the die name is fine:** SRD 5.2.1 (CC-BY) uses it as a plain term ("D20 Tests", p.6),
  and [SRD51-OGL]'s Product Identity reserves only "d20 System" and "d20 (when used as a
  trademark)". Fine: "roll a d20", "d20 test". Avoid: "d20 System", a d20 logo, "d20" as a
  brand/product name (the d20 System Trademark License was withdrawn in 2008; mark is Wizards').

## 2. The v1 rules subset (SRD 5.2.1, our wording)

### 2.1 Initiative, rounds and turns
5.2.1 "Combat": "The Order of Combat", "Combat Step by Step", "Initiative" (p.13); Rules Glossary
"Initiative".
- A round is ~6 s; each participant takes one turn per round; the order is fixed for the fight.
- Initiative = Dexterity check (d20 + Dex mod), high to low. Surprised: Disadvantage on it (they
  still get their turn). Optional static score 10 + Dex mod (±5 for Adv/Disadv); 5.2.1 stat blocks
  print it ("Initiative +5 (15)"), handy for mobs. Identical monsters may share one roll.
- Ties: GM/players decide. **Engine needs its own rule** (e.g. Dex score, then players first,
  then random).
- Your turn: move up to your Speed and take one action, either order (p.14 "Your Turn"); movement
  can be split around actions ("Breaking Up Your Move").
- Combat ends when one side is dead, knocked out, surrendered or fled, or both sides agree.

### 2.2 Action economy
5.2.1 "Actions", "Bonus Actions", "Reactions" (pp.9–10); "Your Turn"; "Interacting with Objects"
(p.11); Glossary "Speed", "Bonus Action", "Reaction".
- **Movement:** up to Speed (usually 30 ft). Difficult Terrain, and climbing/swimming without a
  matching speed, cost double. Standing from Prone costs half Speed; dropping Prone is free.
- **Action:** one per turn.
- **Bonus Action:** at most one per turn, **only if a feature grants a Bonus Action option**.
  Vanilla-relevant grants in 5.2.1: the **Light** weapon property (Equipment, "Weapon Properties":
  after attacking with a Light weapon, one extra attack with a different Light weapon, no ability
  mod to damage unless negative) and **Potion of Healing** (drink or administer within 5 ft).
- **Reaction:** one; it returns at the **start of your own turn** (not "per round"); can happen on
  anyone's turn, resolves right after its trigger.
- **Free object interaction:** one per turn during move or action (door, lever, pick up); a second
  costs Utilize. Drawing/stowing one weapon is also part of Attack (Glossary "Attack").
  Brief speech is free.

### 2.3 Standard actions (5.2.1 Actions table p.9 and Rules Glossary entries)

| Action | Effect (our words) | Minecraft equivalent |
|---|---|---|
| Attack | One weapon or Unarmed Strike attack roll. You may equip or unequip one weapon as part of it. Extra attacks (Multiattack, Extra Attack) can be split by movement. | Melee swing; bow, crossbow or trident shot. Hotbar swap = equip. |
| Dash | Extra movement this turn equal to your current Speed. | Doubles the movement budget. |
| Disengage | Your movement this turn provokes no Opportunity Attacks. | None in vanilla; pure engine rule. |
| Dodge | Until your next turn, attacks against you have Disadvantage (if you see the attacker) and you have Advantage on Dex saves. Lost if Incapacitated or Speed 0. | Nearest feel: raising a shield. No real equivalent. |
| Help | Give an ally Advantage on their next check with one of your proficiencies, or Advantage on the next ally attack against an enemy within 5 ft of you. Also used to stabilise a dying creature (DC 10 Wis (Medicine)). | None. |
| Hide | DC 15 Dex (Stealth) check, only while Heavily Obscured or behind ¾/total cover and out of enemies' sight. On success you are Invisible until you make noise, attack, are found, or cast a verbal spell. | Sneaking or the Invisibility effect only roughly. Needs line-of-sight and cover checks. |
| Influence *(5.2 only)* | Cha (or Wis, Animal Handling) check to change a creature's attitude. | None in combat. Out of v1. |
| Magic *(5.2; 5.1 "Cast a Spell")* | Cast a spell, use a magic item or feature. | Not vanilla. Hook point for the add-on action API. |
| Ready | Choose a trigger plus an action (or a move). Spend your Reaction when it happens, before your next turn. | None. Needs a trigger model; the SRD leaves the trigger to GM judgement. |
| Search | Wisdom check (Insight/Medicine/Perception/Survival) to notice something. | None, apart from the Glowing effect. Out of v1. |
| Study *(5.2 only)* | Intelligence check to recall or deduce. | None. Out of v1. |
| Utilize *(5.2; 5.1 "Use an Object")* | Use an object that needs an action, or a second object interaction. | Eat, drink milk, throw a splash potion, ender pearl or snowball, flint and steel, place a block. |

Two more rules, from the Glossary: **Opportunity Attack** (a universal Reaction, §2.4) and
**Unarmed Strike**. An Unarmed Strike is one of three options: damage (1 + Str mod, Bludgeoning),
Grapple, or Shove (push 5 ft or knock Prone; the target makes a Str or Dex save against
DC 8 + Str mod + PB).

**Settles design.md TBDs:** Disengage and Dodge are full **actions**; pick up / swap item are the
**free object interaction** (or equipping within Attack), not bonus actions; opportunity attack
is the standard **reaction**; the bonus-action slot is used by vanilla only via granted options
(Light dual-wield, healing potion). Making *every* vanilla potion a Bonus Action is a house rule.

### 2.4 Opportunity attacks
5.2.1 "Opportunity Attacks" (p.15) and Glossary. Trigger: a creature you can see leaves your reach
(5 ft) using its own movement, action, Bonus Action or Reaction. Spend your Reaction for one melee
attack, resolved just before it leaves. None if it Disengaged, teleported, or was moved
involuntarily (pushed, fell).

### 2.5 Attack rolls, AC, Advantage, crits
5.2.1 "D20 Tests", "Attack Rolls", "Advantage/Disadvantage" (pp.6–8); "Making an Attack", "Cover",
"Ranged Attacks", "Melee Attacks" (pp.14–15); "Critical Hits" (p.16).
- **Roll:** d20 + ability mod (Str melee, Dex ranged, Finesse either) + PB if proficient +
  bonuses; hits if total ≥ AC. **Nat 20** always hits and is a Critical Hit; **nat 1** always misses.
- **AC:** base 10 + Dex mod, modified by armour/shield/effects; only one base formula applies.
- **Advantage/Disadvantage:** roll two d20s, take higher/lower. Multiple sources don't stack; any
  Adv + any Disadv cancel to a straight roll; a reroll replaces only one of the two dice.
- **Cover:** half +2 AC and Dex saves, three-quarters +5, total = can't be targeted directly.
- **Ranged:** Disadv beyond normal range, impossible beyond long range; Disadv if a
  non-Incapacitated enemy that sees you is within 5 ft. Unseen target: Disadv; target can't see
  you: Adv.
- **Critical Hit:** roll all the attack's damage dice twice, add modifiers once.
- **Damage:** weapon dice + same ability mod (min 0). Resistance halves, Vulnerability doubles
  (neither stacks); order: flat adjustments → Resistance → Vulnerability. Immunity = none.

### 2.6 Ability scores, modifiers, proficiency
5.2.1 "The Six Abilities" (p.5), "Proficiency" (p.8).
- Str, Dex, Con, Int, Wis, Cha; scores 1–20 for player characters, up to 30 for monsters.
- **Modifier** = floor((score − 10) / 2) (1→−5, 10→0, 30→+10). Java `/` truncates toward zero:
  use `Math.floorDiv(score - 10, 2)`. The SRD's general "round down" rule applies elsewhere too.
- **Proficiency Bonus** by level, or by CR for monsters:

| Level / CR | Up to 4 | 5–8 | 9–12 | 13–16 | 17–20 | 21–24 | 25–28 | 29–30 |
|---|---|---|---|---|---|---|---|---|
| PB | +2 | +3 | +4 | +5 | +6 | +7 | +8 | +9 |

  PB is never added twice. Doubling or halving it is applied at most once each.
- **Typical DCs:** 5 very easy, 10 easy, 15 medium, 20 hard, 25 very hard, 30 nearly impossible.

### 2.7 Saving throws
5.2.1 "Saving Throws" (p.7).
- d20 + ability mod + PB (if proficient in that save) vs the effect's DC. Spell save DC = 8 +
  spellcasting mod + PB (Spells chapter); monster stat blocks state their DC. You may choose to fail.
- One damage roll for all targets; "half damage on success" rounds down.
- Uses: Str resists force, Dex dodges harm, Con endures toxins, Int sees through illusions, Wis
  resists mental assault, Cha asserts identity.

### 2.8 Hit points, 0 HP, death saves
5.2.1 "Damage and Healing" (pp.16–18).
- HP from max down to 0 (never below); healing caps at max. At ≤ half HP a creature is
  **Bloodied** (5.2 term, no effect itself; good boss-phase trigger). Temporary HP is lost first,
  doesn't stack (keep one pool), isn't healing.
- At 0 HP: **monsters die** (unless the GM treats them as characters). A player character dies
  outright if leftover damage ≥ max HP (massive damage), else is **Unconscious**. A melee attacker
  may instead leave the target at 1 HP and Unconscious (knock out).
- **Death Saving Throw** at the start of each turn at 0 HP: d20 ≥ 10 success, else failure;
  3 successes = Stable, 3 failures = dead; nat 1 = two failures, nat 20 = regain 1 HP. Damage at
  0 HP = one failure (two on a crit; death if ≥ max HP). Help + DC 10 Wis (Medicine) stabilises;
  any healing wakes you, temporary HP doesn't.

### 2.9 Conditions (5.2.1 Rules Glossary; same 15 names in 5.1 Appendix "Conditions")

| Condition | One-line effect | Minecraft note |
|---|---|---|
| Blinded | Can't see. Attacks against it have Adv; its attacks have Disadv. | Blindness or Darkness effect (visual only). |
| Charmed | Can't attack or harm the charmer; the charmer has Adv on social checks. | None. |
| Deafened | Can't hear; auto-fails hearing checks. | None (cosmetic). |
| Exhaustion | Levels 1–6. Each level: −2 to d20 tests and −5 ft Speed. Level 6 = death. | Loose parallel: hunger. No real equivalent. |
| Frightened | Disadv on checks and attacks while the source is in sight; can't willingly move closer. | None (mob "flee" AI is similar). |
| Grappled | Speed 0; Disadv attacking anyone but the grappler; can be dragged. | None (cobweb or lead are loose analogues). |
| Incapacitated | No actions, Bonus Actions or Reactions; Concentration breaks; can't speak. | None. Engine skips the turn. |
| Invisible | Adv on initiative; not targetable by "seen" effects; attacks against it Disadv, its attacks Adv. | Invisibility effect, though worn armour still shows in vanilla. |
| Paralyzed | Incapacitated, Speed 0, auto-fails Str/Dex saves, attacks against it have Adv, hits within 5 ft are crits. | None. |
| Petrified | Turned to stone: Incapacitated, Speed 0, auto-fails Str/Dex saves, attacks have Adv, Resistance to all damage, immune to Poisoned. | None. |
| Poisoned | Disadv on attack rolls and ability checks. | Name clash: vanilla Poison does damage over time. Keep them separate. |
| Prone | Can only crawl, or spend half Speed to stand. Its attacks Disadv. Attacks against it Adv within 5 ft, Disadv beyond. | Crawl/swim pose exists visually. |
| Restrained | Speed 0; attacks against it Adv, its attacks Disadv; Disadv on Dex saves. | Cobweb or powder snow are close. |
| Stunned | Incapacitated, auto-fails Str/Dex saves, attacks against it have Adv. | None. |
| Unconscious | Incapacitated and Prone, drops held items, Speed 0, auto-fails Str/Dex saves, attacks Adv, hits within 5 ft are crits. | None. A downed state must be built. |

### 2.10 Bosses: Multiattack, Legendary Actions, Legendary Resistance, lair
5.2.1 "Monsters": "Running a Monster", "Parts of a Stat Block" (pp.255–257); stat blocks such as
the Aboleth (p.258). 5.1 "Monsters": "Legendary Creatures".
- **Multiattack.** A monster entry listing several attacks, sometimes with other abilities, made
  *as its Attack action*. Example: "two Tentacle attacks and uses Consume Memories". This maps
  cleanly to a data-driven list of sub-actions.
- **Legendary Actions.** N uses (typically 3; 4 in lair). Right after **another creature's turn
  ends**, the boss spends one use on one listed option (5.2.1: each costs 1; 5.1 blocks had
  "Costs 2 Actions" options). Uses return at the **start of its own turn**; none while
  Incapacitated. Engine: a per-round pool plus a hook on every "turn ended" event.
- **Legendary Resistance (X/Day).** When the boss fails a save it may choose to succeed instead,
  using up one charge. 5.2.1 uses 3/Day (4 in lair), and 5.1 uses 3/Day. In the engine: a counter
  checked after each failed save; reset it per encounter or per day (our choice).
- **Lair actions.** 5.1: a legendary creature in its lair takes one lair action on **initiative
  count 20** (losing ties); the rule exists but no 5.1 stat block lists any. 5.2.1: no lair-action
  mechanic (zero hits for "lair action" / "initiative count 20"); a lair only raises counts
  ("Legendary Action Uses: 3 (4 in Lair)", "3/Day, or 4/Day in Lair") and XP. For us a
  "lair/environment turn" is our own feature: a synthetic participant at fixed initiative (5.1
  gives precedent) owned by region-bound bosses.
- **Recharge X–Y.** At the start of each of the monster's turns, roll 1d6; on X–Y the ability
  returns. **X/Day** means it comes back after a Long Rest. Useful for boss "breath" attacks.
- **AI guidance.** Use limited big abilities early; otherwise Multiattack; use Bonus Actions,
  Reactions and Legendary Actions whenever possible ("Running a Monster").

## 3. Minecraft mapping notes

Gameplay-level notes. The MC numbers below are not verified against MC source; check them in the
Gradle cache before relying on them.
- **Distance:** SRD "Each square represents 5 feet" (5.2.1 "Playing on a Grid", p.14; 5.1 has
  no grid rules). **Recommend 1 block = 1 square = 5 ft**: Speed 30 ft = 6 blocks, Dash = 12;
  difficult terrain (soul sand, cobweb, shallow water, snow, ladders?) costs 2/block. 5.2.1
  diagonals cost 1 square, so use Chebyshev distance. Real scale (1 block ≈ 1 m ≈ 3.3 ft) doesn't
  fit; don't use it.
- **Vertical:** SRD Long Jump = Str score in ft with a 10 ft run-up (half standing), High Jump =
  3 + Str mod ft; vanilla jumping is free and fixed. **Recommend** charging each block climbed or
  jumped as movement; falling is free and provokes no Opportunity Attack.
- **Reach:** SRD 5 ft = one adjacent block incl. diagonals. Vanilla player reach (entity
  interaction range attribute, ~3 blocks; verify) is larger. **Enforce SRD reach in encounters.**
- **Objects:** free interaction (1/turn) = door, trapdoor, lever, button, open chest, pick up,
  swap hotbar slot. Utilize = eat, drink, throw potion/pearl, place block, flint and steel, a
  second interaction. Bonus Action = healing potion (SRD), off-hand Light weapon attack.
- **AC vs armour points:** vanilla armour reduces damage, SRD AC gates the hit roll. Derive AC
  from armour (e.g. 10 + Dex + armour tier) and turn off vanilla armour reduction in encounters,
  or they double-count.
- **HP:** vanilla max health is 20; SRD HP scales with level/CR. Needs a scaling decision (e.g.
  the max_health attribute).
- **Crits:** vanilla jump-crit and sweep conflict with nat-20 crits; disable in encounters.
- **Damage types:** vanilla types (fire, fall, magic, ...) map only partly onto SRD types. The
  vanilla Resistance effect is a percentage, not halving; keep SRD resistance as our own data.
- **No Minecraft equivalent:** initiative, reactions/Ready, Disengage, Help, Search/Study,
  Charmed/Frightened/Paralyzed/Stunned/Incapacitated, death saves and the downed state, Bloodied,
  Legendary Actions/Resistance, cover. All of these are engine features.
- **Vanilla extras the SRD lacks:** knockback (the closest SRD match is the 5.2 "Push" weapon
  mastery, 10 ft), shields blocking, sprint, elytra, mounts (SRD "Mounted Combat" exists:
  mounting costs half Speed). Decide per feature whether to disable or translate them during
  encounters.

## 4. SRD 5.1 vs 5.2.1 differences that matter here

| Topic | 5.1 | 5.2.1 |
|---|---|---|
| Surprise | Surprised creatures can't move, act or react on their first turn | Disadvantage on the initiative roll only |
| Initiative score | Dex check only | Also a static score of 10 + Dex (±5); printed in stat blocks |
| Action names | Cast a Spell, Use an Object; Search = Perception/Investigation | Magic, Utilize; new Influence and Study; Search = Wis check |
| Hide | Stealth check; GM judgement | DC 15, cover/obscurement needed; grants the Invisible condition (codifiable) |
| Opportunity attack | Hostile creature leaves your reach | Must be the mover's own move/action/BA/reaction; teleport and forced movement excluded |
| Healing potion | Takes an action | Bonus Action |
| Two-weapon | Rogue/fighter rule ("Two-Weapon Fighting") | Light weapon property (Bonus Action attack); new Weapon Mastery (Push, Slow, ...) |
| Unarmed / grapple | Grapple as an ability-check contest | Unarmed Strike: damage, Grapple or Shove via a save DC |
| Exhaustion | 6-level table of escalating effects | −2 per level to d20 tests and −5 ft Speed per level |
| Bloodied, Heroic Inspiration, Rules Glossary | Absent | Present |
| Grid | Not in the SRD | "Playing on a Grid", 5 ft squares |
| Legendary Actions | End of another creature's turn; not if surprised | Immediately after another creature's turn; extra uses in lair |
| Lair actions | Initiative count 20 (rule only) | Removed; lair = extra uses |
| Multiattack | Stat-block action | Explicitly part of the Attack action |
| Naming | Some trademark-adjacent names | Cleaned: renamed items, no named villains ([SRD-PAGE] FAQ) |

Unchanged: the ability modifier table, PB, Advantage rules, nat 20/nat 1, crit dice doubling,
death saves, the 15 condition names, Dash, Disengage, Dodge.

**Recommendation: base the mod on SRD 5.2.1.** (1) Its Rules Glossary gives one crisp definition
per action and condition, close to directly implementable in `rules/`. (2) Tactical fit: grid
rules, codified Hide, static initiative for mobs, Bloodied for boss phases, Bonus Action potions.
(3) Cleaner licensing: CC only, names scrubbed of trademarks. (4) Current, and receives errata.
Use only the 5.2.1 attribution unless we quote 5.1 text (e.g. for initiative-count-20 lair
actions); paraphrasing that one mechanic in our own words is simplest, otherwise add the 5.1
statement too.

## 5. Open points for the lead

- **Rules the SRD leaves to the GM need an engine rule:** initiative ties, who counts as
  surprised, what counts as "heavily obscured" or cover from blocks, Ready triggers, improvised
  actions, and when an encounter "ends by agreement".
- **Mod licence (open question).** Pick one compatible with keeping the SRD-derived text under
  CC-BY, or keep that text in separately licensed asset files (§1).
- **Monster stat blocks.** Don't ship SRD monster names or stat blocks for vanilla mobs (e.g. a
  "Zombie" block is fine in itself, since it is in the SRD, but avoid pulling in flavour text).
  Derive mob stats from attributes, as design.md already says.
