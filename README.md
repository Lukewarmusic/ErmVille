# ErmVille

A desktop voxel sandbox with first-person and third-person cameras. Start in the grasslands, build a shelter and follow the trail into the mine. Creative and Survival each have their own local world.

## Hills and wheels

![Wooden cart on the grassland trail](docs/cart.jpg)

Press **Esc** and drag **Render distance** from 32 to 96 blocks in steps of eight. The default is 80. The strongest haze is confined to the last 16% of the view distance. Try 64 if travel feels choppy. Reduce the distance before switching to Fast if you prefer to keep the detailed lighting.

Walk or drive straight up the sloped faces on exposed grass and sand. Look for two or more matching steps side by side with a flat landing above. Covering a slope with a building block restores its square top. Stone walls, lumber and steep ledges stay square.

| Vehicle | Workbench recipe | Where to start |
| --- | --- | --- |
| Wooden cart | 6 planks and 4 sticks | Stand on dry ground with room on either side |
| Log raft | 3 logs of any kind, 2 planks and 2 sticks | Swim to the surface in open water |

Both are reusable. In Creative, pick either from the last row of **E**. Select the vehicle and press **R** to ride. Use **W** to accelerate, **S** to reverse, **A/D** or mouse to steer, and **Space** to brake. Press **R** again to pack it and return to your chosen camera. Pack before mining, fighting, building or flying. You can still take damage while riding. Vehicles return to your bag when you reload.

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
| F5 | Switch between the 3D hand and over-the-shoulder view |
| Escape | Pause, change render distance, adjust the 60°–120° field of view or edit the character |
| R | Ride or pack the selected vehicle |
| F3, F4, F6, F11 | Coordinates and stats, graphics presets, sound, fullscreen |
| M, G | Save and change worlds, toggle flight in Creative |

## Starting out

In Survival, break three logs and walk over the drops. Loose items bounce, float, attract within reach and expire after five minutes of play. Press E and select a recipe to compare quantities and station requirements. Use **Ready to make** to filter the list. Turn logs into planks, craft sticks and a workbench, then place the workbench and craft a wood pickaxe nearby.

Follow the trail into the hillside. Look for cows, pigs and worms on the grasslands. Watch for zombies and ghosts after dark or underground. Each world entry has a 1-in-100 chance of a brief encounter with a white-eyed double if a nearby hiding place is available.

Creative gives unlimited blocks. Use Space and Shift to climb and descend in flight. Hold Ctrl for fast flight. Middle-click a block to copy it. Water flows down into openings and spreads over solid surfaces. Hold Space while moving towards a bank to climb out.

Each mode saves separately under `~/.ermville`. Existing desktop worlds load automatically. On first save after migration, the game keeps the old file with a `.pre-armor` suffix if a backup does not already exist. When saving a vehicle to an existing Frontier world for the first time, the game keeps a separate `.pre-vehicles` backup. Older game versions cannot read upgraded saves. Keep an independent copy of important worlds before upgrading.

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
