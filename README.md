# ErmVille

A desktop voxel sandbox with first-person and third-person cameras. Start in the grasslands, build a shelter and follow the trail into the mine. Creative and Survival each have their own local world.

## Run the desktop test build

Install a [64-bit JDK 21](https://adoptium.net/) or newer. Windows and Linux builds target x64. macOS supports Intel and Apple Silicon. The renderer requires OpenGL 3.3.

* **Windows** — Double-click `Play ErmVille.bat` to play or `Test PC.bat` to benchmark.
* **Bash** — Run `bash start.sh` to play or `bash start.sh --pc-check` to benchmark.

Both Windows launchers look for a portable JDK in `lib\jdk` first, then check `JAVA_HOME` and the system path. To keep an older Java installation unchanged, extract the JDK so that `lib\jdk\bin\java.exe` exists. Run `.\Play ErmVille.bat` from Explorer or use `& '.\Play ErmVille.bat' --check` in PowerShell for the gameplay tests.

The first run fetches six LWJGL libraries from Maven Central and verifies them against `libraries.properties`. Subsequent launches use the cache. The launch scripts compile the Java source automatically. Gradle is optional.

For a quick graphics check from PowerShell, run `& '.\Play ErmVille.bat' --test` to capture gameplay and menu screens in `build\screens`. Run `& '.\Play ErmVille.bat' --pc-check --smoke` to check both graphics presets. Windows uses a hidden window on the active desktop for these checks.

## Hardware check

From PowerShell in this folder, run `java "-Djava.awt.headless=true" Setup.java --pc-check` with a JDK on PATH. Alternatively, double-click the test launcher. The check tests gameplay and renders a camera sweep past trees and reflective water. It does not open your saved worlds. Press Escape to stop early.

The test uses the primary display at up to 2560 × 1440. Each preset gets five seconds of warmup and fifteen seconds of sampling. The test requests uncapped presentation and waits for GPU completion each frame. Display drivers may still cap frame rates. The local report in `build/pc-check.txt` shows the active renderer, frame time at the 99th percentile, average FPS, fraction of frames within the 60 FPS budget, and final internal resolution. This scene cannot guarantee performance everywhere. No report is uploaded.

Run `& '.\Play ErmVille.bat' --pc-check --stress` for the third-person scene at a 120° horizontal FOV. It adds creatures, dropped items, and lights and sweeps from morning to night. Results go to `build/stress.txt`.

## Your character

Choose a world to open the character editor on first play. Select skin, hair, eyes, jacket, trousers and hairstyle, then save. Open the editor again from the title or pause menu. Both modes share the appearance, camera preference and horizontal FOV in `~/.ermville/player.dat`.

| Control | Action |
| --- | --- |
| WASD, mouse, Ctrl | Move, look and run |
| Space, Shift | Jump or swim up, dive down |
| Left mouse, right mouse | Hold to mine or attack, place or use a station |
| E, 1–7, wheel | Open the bag, select a slot, cycle items or recipes |
| F5 | Switch between the 3D hand and over-the-shoulder view |
| Escape | Pause, adjust the 60°–120° field of view or edit the character |
| F3, F4, F11 | Show stats, cycle graphics presets, toggle fullscreen |
| M, G | Save and change worlds, toggle flight in Creative |

## Starting out

In Survival, break three logs and walk over the drops. Loose items bounce, float, attract within reach and expire after five minutes of play. Press E and select a recipe to compare quantities and station requirements. Use **Ready to make** to filter the list. Turn logs into planks, craft sticks and a workbench, then place the workbench and craft a wood pickaxe nearby.

Follow the trail into the hillside. Look for cows, pigs and worms on the grasslands. Watch for spiders after dark or underground. Each world entry has a 1-in-100 chance of a brief encounter with a white-eyed double if a nearby hiding place is available.

Creative gives unlimited blocks. Use Space and Shift to climb and descend in flight. Water flows down into openings and spreads over solid surfaces. Hold Space while moving towards a bank to climb out.

Each mode saves separately under `~/.ermville`. Existing desktop worlds load automatically. This version adds loose items and pending water updates to world files. Back up old saves before switching versions, since older builds cannot read the extended format.

<details>
<summary>Local real estate</summary>

![A fox offering a tiny dirt hut for $485,000](docs/listing.jpg)

</details>

## Rendering

The renderer traces rays directly through the voxel grid in GLSL. This is a programmable OpenGL renderer. It does not invoke NVIDIA RTX hardware APIs. The renderer combines procedurally generated relief maps, soft sunlight, bounce lighting, animated reflections, refraction, underwater caustics and a final edge and glow pass. Instanced geometry draws the character, held tools, drops and wildlife. Auto starts at native resolution and adjusts to target a 16.7 ms frame budget. Max keeps full resolution and quality. Fast reduces both. Performance depends on the GPU and scene.

## Assets

The grassland, artwork and game code come from the original project. The map is a gzipped 128 × 68 × 128 byte array, indexed by x + 128z + 16384y. The texture and item sheets use eight columns indexed by block ID. Third-party license notices are included in assets.


## Troubleshooting

Run `java -version` and check your JDK and graphics driver. If the report shows a software renderer, check which GPU runs Java in Windows Graphics settings.

<details>
<summary>Meet support</summary>

![A fox in a suit has eaten the support ticket](docs/support.jpg)

</details>
