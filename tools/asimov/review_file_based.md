# Audit: Asimov `games/file_based` disks with no titles list

**For Jesum to check.** Nothing here is in `overrides.json` yet.

How it was made (2026-10-25): every `file_based` disk whose card has no
`contains` list was downloaded from the apple2.org.za mirror and its DOS 3.3
catalog or ProDOS directory read (`/tmp/audit_file_based.py`, the same rules
as the app's `DiskDirectory`). 80 disks: 72 readable, 8 not.

Proposals only use what the directory shows. Helper files (shapes, data,
`.OBJ`, sub-programs, `HELLO`, `MENU`) aren't titles. Where I can't tell a
game from a demo or utility, I say so, marked **?**.

Mark each line **OK**, or write the fix next to it.

## A. One game, not a compilation: join the game's card

| Disk | Directory (what matters) | Proposal |
|---|---|---|
| `head_on.dsk` | `HEAD ON` | Join **Head On** (`head-on`), now a card of its own (`head-on-2`) |
| `flywars.dsk` | `FLY WARS`, `FW.OBJ0/1`, `DOIT` | Join **Fly Wars** (`fly-wars`) |
| `highrise.dsk` | `HIGHRISE` | Join **High Rise** (`high-rise`, from `highrise.nib`): today they're two cards |
| `viper.dsk` | `VIPER` | No other Viper in the catalog: stays one card, **Viper**. No change |
| `Compilation - Strip Poker.dsk` | `STRIP POKER` + Suzi and Melissa data files | Join **Strip Poker** (`strip-poker`): one game with its data, not a compilation |

## B. Compilations where the directory is clear

The titles are the games' own programs; everything else is shapes, data or a
loader. Where the directory shows more than the file name says, that's noted.

| Disk | Proposed titles |
|---|---|
| `8-bit Apple II game compilation - 32 games in total (cvxmelody).po` | Alien Typhoon · Apple Panic · Autobahn · Blitzkrieg · Bolo · Boulder Dash · Boulder Dash II · Centipede · Checkers · Chess · Choplifter · Dig Dug · Dogfight · Dung Beetles · Epoch · Frogger · Gobbler · Head On · Maze · Moon Patrol · Mr. Cool · Ms. Pac-Man · Night Crawler · Night Flight · Norad · Pest Patrol · Raster Blaster · Robotron · Sabotage · Space Raiders · Star Blazer · Sub Search (all 32) |
| `Air Cars II Tron.dsk` | Air Cars II · Tron |
| `Arcade3.dsk` | Ball Blaster · Big-Mac Attack · King Tut's Revenge |
| `arcade4.dsk` | Tomb of Doom · Revengeful Rabbit · Bee Crunch |
| `B-29AP (Japanese)_Twerps_Horizon V.dsk` | B-29AP Bomber · Twerps · Horizon V |
| `Crossfire Labrynth Rubiks Solver.dsk` | Crossfire · Labrynth · Hi-Res Draw Poker · Rubik's Cube Solver (**Hi-Res Draw Poker** isn't in the name) |
| `Dark Forest (Sirius 1981) Dunjonquest Sorcerer of Siva (Epyx 1981).dsk` | Dark Forest · Sorcerer of Siva |
| `diamondmine+.dsk` | Diamond Mine · Worm Wall · Picnic Paranoia · Zargs |
| `Doom Cavern and Sorcerer's Challenge (DOS 3.3 conversion).dsk` | Doom Cavern · Sorcerer's Challenge |
| `FlyWars Serpentine Bug Attack.DSK` | Fly Wars · Serpentine · Bug Attack |
| `Frogger and other games.dsk` | Frogger · Running Man · Nebraska Football · Lady Tut · Spy's Demise · Sabotage |
| `Gas Crisis-Lemonade Stand-Dave's Madlibs-Airwolf-Hockey-Fran-The Ski Game-NFL Football.dsk` | Gas Crisis · Lemonade Stand · Dave's Madlibs · Airwolf · Hockey · Fran · The Ski Game · NFL Football (the name already lists them; the build didn't split it) |
| `integerhiresarcadegames.dsk` | Fighter Pilot · Phasor Zap · Parachute · Docking Mission · Apple Trek · Alpha I · Depth Charge · Insect Repellent · Cycle Jump · Moto-Cross |
| `integerhirescardgames.dsk` | Apple 21 · Five Card Stud · Crazy Eights · Craps · Yahtzee · Gomoku · Roulette · Othello · Solitaire · Apple Bowl |
| `japanese breakout type attack etc.dsk` | Japanese Breakout · Type Attack · Fastgammon · Gomoku · Microchess · Sargon I · Sargon II |
| `jawbreakeriandiiwithcartoons.dsk` | Jawbreaker · Jawbreaker II |
| `mazecrazeconstructionset.dsk` | Maze Craze Construction Set · Lunar Explorer (**Lunar Explorer** isn't in the name) |
| `MoonPatrolMsPacmanPooyan.DSK` | Moon Patrol · Ms. Pac-Man · Pooyan |
| `Programma International - Games Collection.DSK` | 3-D Docking · Pirates · Phasor Zap · Flyswatter · Gunfight · Super Star Wars |
| `rescueatrigel.dsk` | Rescue at Rigel · Stone of Sisyphus (**Stone of Sisyphus** isn't in the name) |
| `Roach Hotel (Cracker-Jack crack) Roadblock Beachhead.dsk` | Roach Hotel · Roadblock · Beachhead |
| `SHARK_BYTE_ENGINEERING_GAMES(HotRod).dsk` | Acey Deucy · Puzzler · One World · Splat! · Sabotage II |
| `Shuffleboard.dsk` | Shuffleboard · Gold Rush · Crime Wave · Dungeon Campaign (the name has only Shuffleboard) |
| `space_quarks_etc.dsk` | Space Quarks · Draw Poker · Viper |
| `StarBlazerKidnappedGalaxyTravelKeyboard.DSK` | Star Blazer · Kidnapped · Galaxy Travel |
| `suicide_etc.dsk` | Suicide · Agent USA · Burnout · H.E.R.O. · Pooyan |
| `Time Tunnels-Police Artist.dsk` | Time Tunnels · Police Artist |
| `Tranquility Base-Head On-Rescue at Rigel.dsk` | Tranquility Base · Head On · Rescue at Rigel |


## C. Compilations with judgement calls

The directory mixes games with demos, utilities or school programs. My
proposal lists the games; **?** marks the ones I'm unsure of.

| Disk | Proposed titles | Left out / unsure |
|---|---|---|
| `ankh_etc.dsk` | Ankh · Buzzard Bait · Nazi Buster | Left out: Synthesizer, Sound Demo, Holly Macro, Auto-Number, A.L.E., Helper (utilities); **?** Ship |
| `Appleodian II, other games.dsk` | Appleodian II · Yahtzee · Bomber · Solitaire · Star Wars · Chess · Space Zap · Juggle · Five Card Stud · Gin Rummy | Left out: Apple III Demo, Color Demos, Integer Demo, Vision, Working Engine, Probability, Weird Music |
| `applesofthiresarcadegames.dsk` | Laser Wars · Lazer Blaster · Close Encounters · UFO · Flockland Island Crisis · Rigel B · Dive Bomber · Sky Bombers · Moon Landing · Artillery · Space Tilt · Ballistics · Tank Command · Tombstone City | Left out: Logos, Lunar Landscape, Crystalsonics, Sheep Shape, Printer |
| `applesoftmiscgames.dsk` | All-Star Baseball · Blobs · Brick Out · Checkers · Connect 4 · Eliza · Juggler · Kangorilla · Kill Sammy · Lemonade · Life · Madlib · Pro Golf · Qubic · Reversi · Tetrad · Tuesday Night Football (17) | **?** Lifetime |
| `Atom 20 and other games.dsk` | Atom 20 · Civil War · Deep Space · Dynasty · Haunted House · Interstellar · Oil Baron · Oregon Trail · Role Playing Star Wars · Swords and Sorcerers | |
| `BASIC_GAMES_DISK_I.dsk` | Dungeon of Danger · Horse Race · Animals · Boolean Brain · Super Star Trek · Poker · Gammon · Micro Man · Dragon Maze | **?** `DUNGEON.OF.DANG` is cut short: "Dungeon of Danger" is a guess. **?** `MM`. Dragon Mazer / Mover look like parts of Dragon Maze |
| `BASIC_GAMES_DISK_II.dsk` | L.B.O. · Football · Higher · Artillery Duel · Galaxia · Titan · Space Float · Lightsabre Battle | **?** `OB.HIGH`, `OD` |
| `bloodymurder+.dsk` | Bloody Murder · Dragon Maze · Hangman · Interna-Maze · Escape · Haunted House · Dungeon · Intercept | Left out: Plot3, BSTAT, Biorhythm, Gamepack IV (a menu?) |
| `DanTobiasProgramPak1-S1.dsk` | Warp · Fireflies · Calc-Man | Softdisk disk. **?** what `MAIN` / `CHAIN` / `SUB1`… is |
| `DanTobiasProgramPak1-S2.dsk` | Planet of the Robots · Smurk · Triple Yahtzee · Cryptograms | Left out: Cryptogram Writer, Jumbler, Musician, DOS Command Changer, Stopwatch, Sales Tax (utilities). **?** Simpson |
| `Disk_02.dsk` | Apple 21 · Apple Bowl · Mahjong · Breakthru · Penny Arcade · Invaders 2.0 · Depth Charge · Docking Mission · Phazor Zap · Rocket Pilot · Star Wars | |
| `Disk_06.dsk`, `Disk_07.dsk` | Black Jack · R&P · Baseball · Barricade · Bowling · Sub View · Bombardment · Texas Game · Car Race | **The two directories are identical.** Left out: Apple Tone, Demos. **?** R&P |
| `Disk_08.dsk` | Super Mahjong · Mahjong Game · Hyakunin Itshu · Derby | Japanese disk |
| `Dungeon of the Dragon and other games.dsk` | Dungeon of the Dragon · Canfield · High School Adventure | Left out: Address, Mini-Catalog, Cube, Case Converters |
| `firebug_etc.dsk` | Firebug · The Alien Game · Vortex · Blister Ball | |
| `FPBasicGames.dsk` | Othello · Sargon Chess · Turtle · Maze (2-D) · Maze (3-D) · Chess · Mimizu · Music · Penny Arcade · Lemonade · Galaxian · Space Invader · Head On · Brick Out | **?** Turtle, Music, FID (left out) |
| `Game and Menu Programs by Red DeGroat.dsk` | Star Trek · Hanoi Tower | Left out: Filer, Mini Menu, Mr. Ed (utilities) |
| `Game disk 1.dsk` | Warlords · Dart Room · Apple-Oids · Stroids II · Lander · D&D · Trek · Artillery · Nuclear · Genius | |
| `Game disk 2.dsk` | Haunted House · Shootout · Microchess · Applewars · Hammurabi · Oregon Trail · Geo · Pinball | |
| `GAME1.DSK` | Back Gammon · Roulette · Hyakunin Itshu · Derby · Super Invaders · Baseball · Concentration · Bomber · Galaxian | |
| `GAME2.DSK` | Apple Invader · Space Maze · Star Attack · Micro League · Jupiter Express · Invaders 2.0 · Apple Trek II · Slot Machine · Dragon Maze · Master Mind · Advanced Dragon Maze · Lemonade · Othello 2.0 · Apple 500 · Klingon Capture · Pinball (16) | |
| `GAME3.DSK` | Super Star Wars · Cycle Jump · Poker · Bouncing Ball · Lazer Blaster · Lazer Blaster 2 | |
| `GAME_DISK_3_D2.DSK` | Return of the Galaxians · Plains of Salisbury · The Parrot · Random Insult Generator · Sex I.Q. Test | Left out: cheats, patches, Program Editor, Mega Music, Fast-Calc. **?** Paipec |
| `GeneralGames.dsk` | Market · King · Hammurabi · Dukedom · African Food Game · Economics 1 · Geography · Lemonade · Wonder Word · Water Words · Rooms | **?** Stcok (Stock?), Maxpro, Accelerator |
| `GeneralGames2.dsk` | Little Brick Out · Art Auction · Hammurabi · Flight Simulation · Blackjack · Mastermind · Sargon Chess · Depth Charge · Nightmare · Noughts & Crosses · Chess · Oregon · Airfight · Morlock · Blitz | **?** Simulator |
| `Guessing Game #2 and other programs.dsk` | none: one game (Guessing Game #2) and a Mile Converter. Stays one card | |
| `INTBasicGame.dsk` | Star Trek · Cycle Jump · High-Res Sub · Star Wars · Star Wars II · Super Star Wars · Animals · Apple Vision · Bee | Left out: Talking, Piero, Demos, Biorhythm; Forte, Gensou, Rydeen (look like music) |
| `Integer Games.dsk` | AAA Game · Anti Aircraft · Apple Wars · Bagels · Bingo · Bulls and Bears · Nightmare · Guided Airplane · Hidden Mouse · Interstellar · Keno · Slot Machine · Space Pilot · Space War for Two · Star Ship Attack · Star Trek Mini · Star Wars · Star Wars Four · Trek · War Lords · Shootout (21) | Left out: Airfoil, MicroLisp, the Hi-Res Character demos, Engine |
| `integerfiles1.dsk` | Animals · Interna-Maze · Escape · Depth Charge · Apple Bowl · Star Wars | Mostly demos and music: **?** whether it's a game compilation at all |
| `Invaders (Keypunch Software).dsk` | Invaders · Arena of Octos (on disk as `AREAN OF OCTOS`) | **?** Space Games.PAC, the DEF files |
| `Lunar Landing and other programs (no boot).dsk` | Lunar Landing · Market Crash · Oil · Oregon · Rocket · Sail Plane Lander · Election Day · Star Lanes · Super Star Trek | |
| `MedflyMania-InvasionOrion.dsk` | Medfly Mania · Invasion Orion · Dungeon Campaign · Lost Dutchman | The other names (Pilgrimage, Gauntlet, Outpost…) look like Invasion Orion's scenarios. **?** Lost Dutchman |
| `Moles in Space and other programs.dsk` | The Mole Game · Mole Calculations · Valence Drill · Significant Figure Drill · Quiz on Molar Masses | A chemistry teaching disk, not games. **?** whether to list at all |
| `Mr. Stanley's Game Disk (Autobahn - The Razor crack, Stopwatch, Hopper).dsk` | Monico GP · Taxman · Sabotage · Dig Dug · Hopper · Crossfire · Dice the Second | **There's no AUTOBAHN file.** **?** Is `MONICO GP` the Autobahn the name means? Left out: Stopwatch, Dial-a-Insult, Dial-a-Complement |
| `Munch Mouse, etc.dsk` | Munch Mouse · Super Shopper | Mostly utilities (Mailing List, Birthday, Finder). **?** Baseball Stats, Make Scene |
| `Tranquility Base and other games.dsk` | Tranquility Base · Gamma Goblins · Invader Catcher · Lander · Trek · Artillery · Missile Commode · Warlords · D&D | **?** Flight |
| `wapgames.dsk` | Black Hole · Caribbean Cruise · Concentration · Dog Fight · Fifteen Game · Hangman · Horse Race · Ice Pirates · Magic Cave · Pig Latin · Reverse · Rom the Robot · Sinbad's Magic Carpet · Split Second (14) | Left out: Birth Year, Hex Converter, Digital Clock, Sound Demo, Stop Watch, Marquee, QWriter, Quizzer, Q&A |
| `YACHT RACE (ASCII).dsk` | Yacht Race · Star Wars · Sargon Chess · Othello · Shougi · Bomber | Japanese disk; on disk as `SAGON CHESS`, `OTHERO` |

## D. Unreadable: no change

No DOS 3.3 or ProDOS directory (copy-protected, or a custom loader). They
stay as they are, and the user can type the titles in the app.

`Adventurer-Plus.dsk` · `Arcade1.dsk` · `Arcade2.dsk` · `budgetrilogy.nib` ·
`compact disk #1 (san inc collection).dsk` · `GhostGobbler-Plus.dsk` ·
`missionasteroid.dsk` · `shuffleboard+.dsk`

## Spelling

Proposals fix obvious misspellings (Artillary → Artillery, Wierd → Weird,
Missle → Missile, Arean → Arena) but keep a game's own spelling when it may be
the real title (Labrynth, Lazer Blaster, Phazor Zap). Say if you'd rather
keep the disk's spelling everywhere.
