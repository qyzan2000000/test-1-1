# Visual Client (Fabric, Minecraft Java 1.21.11)

Right Shift opens the menu. Hold C to zoom. With a sword in hand, right-click or press V to inspect the knife (rebind both under Options > Controls).

## Get the .jar without installing dev tools
1. Make a new repository on github.com.
2. "Add file" > "Upload files": drag in everything inside this folder.
3. The `.github` folder is hidden and may be skipped. If so, use "Add file" > "Create new file",
   name it `.github/workflows/build.yml` and paste that file's contents.
4. Open the Actions tab, wait for "build" to finish, download `visualclient-jar`.

Or build locally with JDK 21 or newer: `./gradlew build` (Windows: `gradlew.bat build`).
The jar lands in `build/libs/`. Use the one WITHOUT "-sources" in its name.

## Install
1. Install Fabric Loader for 1.21.11 from fabricmc.net/use.
2. Put Fabric API (for 1.21.11) and the Visual Client jar in your `mods` folder.

## Servers
Fullbright, zoom and similar features are banned on some servers. Check the rules first.
