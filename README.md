# ErmVille

A first-person desktop voxel sandbox. Start in the grasslands, build a shelter and follow the trail into the mine. Creative and Survival each have their own local world.

## Run

Use a 64-bit JDK 21, Gradle 8.7+ and an OpenGL 3.3 capable desktop GPU. From this directory, run `gradle run`. Build a standalone JAR with `gradle clean check jar`. The JAR includes LWJGL and native libraries for Windows x64, Linux x64 and Intel or Apple Silicon macOS.

Run `java -jar build/libs/ErmVille.jar` or, on macOS, `java -XstartOnFirstThread -jar build/libs/ErmVille.jar`.

## Rendering

The renderer traces rays directly through the voxel grid in GLSL. This is a programmable OpenGL renderer. It does not invoke NVIDIA RTX hardware APIs. Adaptive resolution targets a 16.7 ms frame budget. Performance depends on the GPU and scene.

## Assets

The grassland, artwork and game code come from the original project. The map is a gzipped 128 × 68 × 128 byte array, indexed by x + 128z + 16384y. The texture and item sheets use eight columns indexed by block ID. Third-party license notices are included in assets.
