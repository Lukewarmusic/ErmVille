# ErmVille

A first-person desktop voxel sandbox. Start in the grasslands, build a shelter and follow the trail into the mine. Creative and Survival each have their own local world.

## Run the desktop test build

Install a [64-bit JDK 21](https://adoptium.net/) or newer. Windows and Linux builds target x64. macOS supports Intel and Apple Silicon. The renderer requires OpenGL 3.3.

* **Windows** — Double-click `Play ErmVille.bat` to play or `Test PC.bat` to benchmark.
* **Bash** — Run `bash start.sh` to play or `bash start.sh --pc-check` to benchmark.

The first run fetches six LWJGL libraries from Maven Central and verifies them against `libraries.properties`. Subsequent launches use the cache. The launch scripts compile the Java source automatically. Gradle is optional.

## Hardware check

From PowerShell in this folder, run `java "-Djava.awt.headless=true" Setup.java --pc-check` with a JDK on PATH. Alternatively, double-click the test launcher. The check tests gameplay and renders a camera sweep past trees and reflective water. It does not open your saved worlds. Press Escape to stop early.

The test uses the primary display at up to 2560 × 1440. Each preset gets five seconds of warmup and fifteen seconds of sampling. The test requests uncapped presentation and waits for GPU completion each frame. Display drivers may still cap frame rates. The local report in `build/pc-check.txt` shows the active renderer, frame time at the 99th percentile, average FPS, fraction of frames within the 60 FPS budget, and final internal resolution. This scene cannot guarantee performance everywhere. No report is uploaded.

## Controls

Use WASD to move, Space to jump, Ctrl to run, and the mouse to look. Hold left click to break or attack. Right click places a block or uses a station. Press E for inventory and crafting, 1–7 or the wheel to select an item, M to change worlds and Escape to pause. F3 shows performance. F4 cycles Auto, Max and Fast.

In Survival, collect three logs, craft planks, make sticks and a workbench, then place the workbench and craft a wood pickaxe nearby. Follow the trail into the hillside. In Creative, open E for unlimited blocks. G toggles flight, Space climbs and Shift descends. Each mode saves independently under `~/.ermville`.

<details>
<summary>Local real estate</summary>

![A fox offering a tiny dirt hut for $485,000](docs/listing.jpg)

</details>

## Rendering

The renderer traces rays directly through the voxel grid in GLSL. This is a programmable OpenGL renderer. It does not invoke NVIDIA RTX hardware APIs. Adaptive resolution targets a 16.7 ms frame budget. Performance depends on the GPU and scene.

## Assets

The grassland, artwork and game code come from the original project. The map is a gzipped 128 × 68 × 128 byte array, indexed by x + 128z + 16384y. The texture and item sheets use eight columns indexed by block ID. Third-party license notices are included in assets.


## Troubleshooting

Run `java -version` and check your JDK and graphics driver. If the report shows a software renderer, check which GPU runs Java in Windows Graphics settings.

<details>
<summary>Meet support</summary>

![A fox in a suit has eaten the support ticket](docs/support.jpg)

</details>
