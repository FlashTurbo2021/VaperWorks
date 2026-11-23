# Phone Doom runtime

Upstream: https://github.com/gaborbata/vanilla-mocha-doom
Revision: 15825a07a48806bcfb242a42afd5ee7cb3c9a3a4
Derived from Mocha Doom / id Software Doom. Engine: GPL-3.0-or-later;
individual original files also retain their GPL-2.0-or-later notices.

Vaporworks changes (2026): Engine creates no desktop window; PhoneBridge sends
320x200 ARGB frames over a loopback socket and accepts scan-code transitions.
The engine is a separate Java process, never loaded into Minecraft's JVM.
Closing the application terminates the process and its audio threads.

Standard builds run Freedoom Phase 1 0.13.0 (https://freedoom.github.io/), with
all four episodes available. Its maps, artwork and sounds differ from Doom.
See freedoom-COPYING.txt and freedoom-CREDITS*.txt for the BSD license and credits.
The legacy DOOM1.WAD shareware resource remains separately licensed under
`doom-wad-shareware-license.txt`; no registered Doom WAD is included in standard builds.
A personal build can embed the user-supplied Ultimate Doom IWAD using
`-PpersonalDoomWad=/absolute/path/to/DOOM.WAD`. It is packaged as `doom/DOOM.WAD`
and extracted on first use, with priority over Freedoom. Keep personal game data
outside the source repository; only use this option for a personal game copy. Engine sources and build instructions are included in
`doom/runtime-sources.zip` inside the mod JAR. To build standalone:
`javac -cp "lwjgl.jar:lwjgl-openal.jar" -encoding UTF-8 -d classes $(find src -name '*.java')`
`jar --create --file runtime.jar --main-class mochadoom.Engine -C classes .`
OpenAL bindings (LWJGL, BSD license) come from the Minecraft runtime. Audio uses
a software MIDI synthesizer and a PCM OpenAL sink, including on systems with
no OS MIDI device. Launch with `--add-exports=java.desktop/com.sun.media.sound=ALL-UNNAMED`
and LWJGL/OpenAL jars and native libraries on the Java class/library paths.
Defaults are in default.cfg and mochadoom.cfg. Launch integration provides
-Dphone.port and -Dphone.token; standard Doom arguments remain supported.
