# Block Tracer (Minecraft 26.4.1, Fabric)

Press **B** in a world, search for a block and click it. Lines are drawn from
your crosshair to the nearest ones, and each block gets an outline.

## Build on Windows
1. Install a Java 25 **JDK** (for example Temurin 25 from adoptium.net).
2. Double-click `build.bat`. The first run downloads Minecraft, so give it a few minutes.
3. The mod is `build/libs/blocktracer-1.0.0.jar`.

Mac/Linux: run `./gradlew build`.

## Install
1. Install Fabric Loader for 26.4.1 (fabricmc.net).
2. Put Fabric API for 26.4.1 and `blocktracer-1.0.0.jar` in `.minecraft/mods`.
3. Start the Fabric profile.

If no lines show up, turn off "improved transparency" in the video settings.
Colour and thickness are at the top of `TracerRenderer.java`.
