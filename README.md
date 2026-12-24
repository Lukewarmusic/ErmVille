# ErmVille 3D: Lukewarm Mine and Build Simulator

A desktop voxel sandbox with first-person and third-person cameras. Start in the grasslands, build a shelter and follow the trail into the mine. Creative and Survival each have their own local world.

## Meet TRAVYLEW

Look just right of the trail at spawn, near X 66 and Z 75. TRAVYLEW wanders around the meadow in Creative and Survival. Approach him for a greeting, then press **T** when the prompt appears to hear the next line. Subtitles stay on when you mute the game with **F6**.

The local build plays the supplied stereo track in the main menu at 10% gain. Music fades out when you enter a world. The supplied portrait and song stay local. Without `assets/travylew.png` and `assets/audio/menu.wav`, the renderer uses a plain face and the menu stays silent. The three AI voice clips and six walking clips are included.

## Survival objectives

Press **O** during play or choose **Esc → Objectives**. The guide starts on and remembers your preference. It stays out of Creative, combat practice and the store tour.

The upper-right panel shows the next action and material counts. Follow it from collecting logs to making tools, smelting iron and finding a Cinder Vault with **F7**. Taking a shortcut works too. Inside the vault, the panel tracks defeated guards and warns you about the King's attacks. Claim the purple chest after the fight to finish the guide. Your world stays open for building and exploration.

Existing Survival saves use your current inventory and vault progress. No restart is needed.

![The Survival objective tracker at spawn](docs/objectives.jpg)

## Store and ghost update

Start **Test Stores and Ghost.bat** or run `bash start.sh --tour`. **F8** cycles through Walmart, Food Lion, Target and a ghost encounter. Each stop uses a fresh temporary world. Press **M** for the main menu.

| Store | Floor in blocks | Compared with the original 19 × 13 |
| --- | --- | --- |
| Walmart | 33 × 37 | 4.9 times the floor area |
| Target | 31 × 33 | 4.1 times |
| Food Lion | 27 × 25 | 2.7 times |

Cross the marked parking lot and pass the checkout counters. Search the side aisles and stockroom for five crates per store. In older Cinder Vaults worlds, regions containing edits or the returning player keep their original stores. The first save after upgrading keeps a `.pre-stores` backup if one does not already exist.

Ghosts wear a ragged purple cloak and a bone mask. Watch for orange eyes turning red and the jaw dropping just before an attack.

## Cinder Vaults

Press **F7** to cycle through a nearby vault entrance, Walmart, Food Lion, Target, a ranger lodge, the Amcor hut and off. Follow the turn and distance readout. Use **F3** for coordinates. The hut sits just west of spawn at X 56, Z 78. Take a raft across the water to reach the other sites.

![Amcor Specialty Cartons near the island trail](docs/hut.jpg)

Look for **Walmart**, **Food Lion** and **Target** storefronts and smaller ranger lodges. In Survival, right-click the crates with gold latches to transfer their contents to your bag. They can hold supplies, ammunition, silk, iron bars or healing tonics. Each opens once. The taped shipping cartons inside the hut are decorative.

![The three new storefronts and the interior of Walmart](docs/shops.jpg)

### Taking on the Cinder King

Ordinary caves still form. In roughly half the 64 × 64 regions sampled outside the home island, a brick arch with blue lights marks a staircase into a vault. Take armor, a hammer or a ranged weapon, and an iron pickaxe. Use Survival with Peaceful off.

1. Clear the two zombies and ghost to open the gate. The side crates each contain an Ember tonic. Equip a tonic and right-click to restore 6 health.
2. Enter the arena to wake the Cinder King. Move outside the red ring before the attack lands. At close range the ring surrounds the King. At range it marks your current position.
3. At half health, two ghosts join the fight and the warning time drops from 1.08 seconds to 0.78 seconds. A retreat gives the King time to recover. If you die or reload, the fight resets and an opened gate stays open.
4. Claim the purple chest at the back. Mine the blue Starsteel and orange Ember crystal veins with an iron or Starsteel pickaxe. Cleared vaults and emptied chests persist.

![Cinder King warning before a ground strike](docs/king.jpg)

| Reward | How to get it | Effect |
| --- | --- | --- |
| Sunflare saber | Relic chest | 10 melee damage and 2 health on a kill |
| Frost arbalest | Relic chest | 13 damage per arrow and a short stun against ordinary enemies |
| Starsteel pickaxe | 3 Starsteel and 2 sticks at a workbench | Breaks stone and ores in 0.135 seconds |
| Two Ember tonics | 1 Ember crystal and 1 toadstool by hand | Each restores 6 of 16 health |

Each boss chest awards one rare weapon, 24 arrows, two Starsteel and two Ember crystals. The first two clears give different weapons. Creative includes the new gear in its palette and has no boss fights.

## Hills and wheels

![Wooden cart on the grassland trail](docs/cart.jpg)

Press **Esc** and drag **Render distance** from 32 to 96 blocks in steps of eight. The default is 80. The strongest haze is confined to the last 16% of the view distance. Try 64 if travel feels choppy. Reduce the distance before switching to Fast if you prefer to keep the detailed lighting.

Walk or drive straight up the sloped faces on exposed grass and sand. Look for two or more matching steps side by side with a flat landing above. Covering a slope with a building block restores its square top. Stone walls, lumber and steep ledges stay square.

| Vehicle | Workbench recipe | Where to start |
| --- | --- | --- |
| Wooden cart | 6 planks and 4 sticks | Stand on dry ground with room on either side |
| Log raft | 3 logs of any kind, 2 planks and 2 sticks | Swim to the surface in open water |

Both are reusable. In Creative, open **E** and pick either vehicle. Select the vehicle and press **R** to ride. Use **W** to accelerate, **S** to reverse, **A/D** or mouse to steer, and **Space** to brake. Press **R** again to pack it and return to your chosen camera. Pack before mining, fighting, building or flying. You can still take damage while riding. Vehicles return to your bag when you reload.

![A slatted log raft in the grassland pond](docs/raft.jpg)

## Run the desktop test build

For the portable Windows build, extract the whole ZIP and double-click **Play ErmVille.bat**. The included Java runtime works offline.

For a GitHub checkout, install a [64-bit JDK 21](https://adoptium.net/) or newer. Windows and Linux builds target x64. macOS supports Intel and Apple Silicon. The renderer requires OpenGL 3.3.

* **Windows** — Double-click `Play ErmVille.bat` to play or `Test PC.bat` to benchmark.
* **Bash** — Run `bash start.sh` to play or `bash start.sh --pc-check` to benchmark.

The Windows launchers prefer the packaged runtime. For source builds, they look for a portable JDK in `lib\jdk` first, then check `JAVA_HOME` and the system path. To keep an older Java installation unchanged, extract the JDK so that `lib\jdk\bin\java.exe` exists. Run `.\Play ErmVille.bat` from Explorer or use `& '.\Play ErmVille.bat' --check` in PowerShell for the gameplay tests.

The first source run fetches six LWJGL libraries from Maven Central and verifies them against `libraries.properties`. Subsequent launches use the cache. The launch scripts compile the Java source automatically. Gradle is optional.

For a quick graphics check from PowerShell, run `& '.\Play ErmVille.bat' --test` to capture gameplay and menu screens in `build\screens`. Run `& '.\Play ErmVille.bat' --pc-check --smoke` to check both graphics presets. Windows uses a hidden window on the active desktop for these checks.

## Hardware check

From PowerShell in this folder, run `java "-Djava.awt.headless=true" Setup.java --pc-check` with a JDK on PATH. Alternatively, double-click the test launcher. The check tests gameplay and renders a camera sweep past trees and reflective water. It does not open your saved worlds. Press Escape to stop early.

The test uses the primary display at up to 2560 × 1440. Each preset gets five seconds of warmup and fifteen seconds of sampling. The test requests uncapped presentation and waits for GPU completion each frame. Display drivers may still cap frame rates. The local report in `build/pc-check.txt` shows the active renderer, frame time at the 99th percentile, average FPS, fraction of frames within the 60 FPS budget, and final internal resolution. This scene cannot guarantee performance everywhere. No report is uploaded.

Run `& '.\Play ErmVille.bat' --pc-check --stress` for the third-person scene at a 120° horizontal FOV. It adds creatures, dropped items, and lights and sweeps from morning to night. Results go to `build/stress.txt`.

**Test Exploration.bat** flies across generated terrain at 96 blocks on both graphics presets and records frame times during chunk changes in `build/exploration.txt`. From Bash use `bash start.sh --pc-check --travel`.

## Combat and exploration

Start **Combat practice** from the title to try all three weapons. Select the bat with **2**, hammer with **3** or slingshot with **4**. You start beside a workbench with 48 iron bars. Press **E** to craft armor, then **M** to leave. Practice uses a temporary world and never saves to Survival or Creative.

![A zombie and a ghost approaching the practice workbench](docs/practice.jpg)

### Equipment

Hold the left mouse button to attack. A hit briefly shows the enemy's remaining health. A missed bat or hammer swing won't dig up your house.

| Recipe | Materials | Effect |
| --- | --- | --- |
| 8 rocks by hand | 1 stone | Slingshot ammunition |
| Slingshot | 3 sticks, 1 silk | 4 damage per shot with a falling arc |
| Baseball bat | 3 planks, 1 stick | 5 damage and strong knockback |
| Hammer | 5 stone, 2 sticks | 9 damage, a stun and 4 splash damage to nearby enemies |

At night or below Y 21, zombies pursue you on foot and ghosts float through obstacles. Dodge when a zombie reaches out or a ghost turns pink. Ghosts must come into view before striking. Ghosts and passive spiders drop silk. Zombies drop bones, feathers and arrows.

### Armor

Use a workbench and iron bars. Each craft equips one random upgrade you haven't unlocked for that slot. **E → Armor** shows the collection. Hover for details and click a variant to equip or remove it. Each worn piece absorbs 10% of incoming damage over time, up to 40% for a full set. Your previous rolls stay unlocked. After three crafts of one piece the recipe stops consuming materials.

| Piece | Iron bars | Possible upgrades |
| --- | ---: | --- |
| Iron helm | 3 | Night vision, larger pickup radius, stronger projectiles |
| Breastplate | 5 | Faster recovery, thorns, a shield every 12 seconds |
| Greaves | 4 | Faster ranged attacks, heavier melee hits, faster mining |
| Iron boots | 2 | Double jump, faster sprinting, faster swimming |

With Double jump equipped, release Space after jumping and press it again in midair.

### Beyond the grasslands

Cross the water in any direction to leave the original island. The world continues with seeded hills, forests, beaches, snow, lakes, underground caves and ore deposits. **F3** shows absolute coordinates and directions home. In Creative, **Home** returns you to spawn.

The simulation keeps an 8 × 8 window of 16-block chunks around you and prepares the next ring in the background. It saves the original island, terrain seed, distant block changes and pending water updates. Horizontal travel has no fixed map edge. Build height stays at 68 blocks. Long views use extra terrain outside the simulation, including your buildings. Loose drops still expire after five minutes. Distant creatures can despawn.

## Your character

Choose a world to open the character editor on first play. Select skin, hair, eyes, jacket, trousers and hairstyle, then save. Open the editor again from the title or pause menu. Both modes share the appearance, camera preference, view distance and horizontal FOV in `~/.ermville/player.dat`.

| Control | Action |
| --- | --- |
| WASD, mouse, Shift | Move, look and sprint without a stamina limit |
| Space, Ctrl | Jump or swim up, dive down |
| Left mouse, right mouse | Hold to mine or attack, place or use a station |
| E, 1–7, wheel | Open the bag, select a slot, cycle items or recipes |
| O | Show or hide Survival objectives |
| F7 | Cycle survey destinations or switch the locator off |
| F5 | Switch between the 3D hand and over-the-shoulder view |
| Escape | Pause, change render distance, adjust the 60°–120° field of view or edit the character |
| R | Ride or pack the selected vehicle |
| F3, F4, F6, F11 | Coordinates and stats, graphics presets, sound, fullscreen |
| M, G | Save and change worlds, toggle flight in Creative |

## Starting out

In Survival, break three logs and walk over the drops. Loose items bounce, float, attract within reach and expire after five minutes of play. Press E and select a recipe to compare quantities and station requirements. Use **Ready to make** to filter the list. Turn logs into planks, craft sticks and a workbench, then place the workbench and craft a wood pickaxe nearby.

Follow the trail into the hillside. Look for cows, pigs and worms on the grasslands. Watch for zombies and ghosts after dark or underground. Each world entry has a 1-in-100 chance of a brief encounter with a white-eyed double if a nearby hiding place is available.

Creative gives unlimited blocks. Use Space and Shift to climb and descend in flight. Hold Ctrl for fast flight. Middle-click a block to copy it. Water flows down into openings and spreads over solid surfaces. Hold Space while moving towards a bank to climb out.

Each mode saves separately under `~/.ermville`. The new title keeps the same save folder. On migration, existing edits outside the island protect their 64 × 64 regions from new buildings and dungeons. The hut is skipped if its plot was edited or you are standing in it when the old save loads. The first upgraded save keeps a `.pre-vaults` backup, or `.pre-armor` for very old versions, when that backup does not already exist. Back up important worlds independently before upgrading. Older builds cannot load the new format.

<details>
<summary>Local real estate</summary>

![A fox offering a tiny dirt hut for $485,000](docs/listing.jpg)

</details>

## Rendering

The renderer traces rays directly through the voxel grid in GLSL. This is a programmable OpenGL renderer. It does not invoke NVIDIA RTX hardware APIs. The renderer combines relief maps for bark, leaves, grass, mineral fractures, wood grain and sand with soft sunlight, warm reflected light, shadows from nearby torchlight, animated reflections, refraction, underwater caustics and a final edge and glow pass. Instanced geometry draws the character, held tools, drops and wildlife. Auto starts at native resolution and adjusts to target a 16.7 ms frame budget. Max keeps full resolution and quality. Fast reduces both. Performance depends on the GPU and scene.

## Assets

The grassland, artwork and game code come from the original project. The starting island is a gzipped 128 × 68 × 128 byte array, indexed by x + 128z + 16384y. The texture and item sheets use eight columns indexed by block ID. Third-party license notices are included in assets.


## Troubleshooting

Run `java -version` and check your JDK and graphics driver. If the report shows a software renderer, check which GPU runs Java in Windows Graphics settings.

<details>
<summary>Meet support</summary>

![A fox in a suit has eaten the support ticket](docs/support.jpg)

</details>
