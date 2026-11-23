# Phone browser 1.28.2

Default: isolated headless Google Chrome, using a dedicated chrome-profile.
Installed Chrome is preferred; otherwise official Chrome for Testing is downloaded
to managed-chrome on first launch. User Chrome profiles are never opened.
H.264/AAC media uses native Chrome codecs and audio. Device-resolution JPEG screencast frames (quality 95, latest-frame delivery)
are sent over the authenticated loopback bridge, with native mouse/keyboard input.
Minecraft texture uploads work independently of Vulkan/OpenGL.
Chrome uses native DSF 4 and explicit stream bounds to preserve device resolution.
CDP writes are serialized; input never waits for framebuffer socket writes.
Wheel packets contain signed CSS pixel distances (positive means down).

Chrome distributions retain their upstream licenses and notices.
https://developer.chrome.com/blog/chrome-for-testing/

Legacy CEF can be selected explicitly with VAPORWORKS_BROWSER=cef. Its previous
implementation and dependency license details follow.

# Phone Chromium bridge

The phone browser runs a separate Java process using jcefmaven 146.0.10 and
CEF/Chromium 146. It implements CPU offscreen rendering without JOGL canvas.
Minecraft uploads the resulting pixels through its texture API, for Vulkan and
OpenGL alike. Input is sent over an authenticated loopback connection.

The Java dependencies are bundled as intact JARs (including their notices).
On first launch jcefmaven downloads the matching native distribution from its
upstream mirrors. Native licenses remain in the installed distribution.
Linux currently requires X11/Xwayland even when Minecraft uses native Wayland.
No native installation is performed on dedicated servers.

Upstream projects and licenses:
- https://github.com/jcefmaven/jcefmaven (Apache-2.0)
- https://github.com/chromiumembedded/java-cef (BSD-3-Clause)
- https://github.com/chromiumembedded/cef (BSD-3-Clause)
- https://www.chromium.org/Home/ (Chromium and third-party notices)
- Apache Commons Compress (Apache-2.0)
- Gson (Apache-2.0)
- JOGL / GlueGen (BSD-style; see notices in their JARs)

The browser profile is local to this Minecraft instance, in
vaporworks/browser/profile. It is not uploaded to the Minecraft server or
shared through the phone item.

1.25.9 uses one persistent browser process per Minecraft client. Closing a phone
only detaches its view, reduces CEF's frame rate and pauses HTML media. Client
shutdown terminates Chromium. Navigation shortcuts share the local browser
profile; Neft Games restricts top-level navigation to neft.games subdomains.
Frames use packed RGBA bytes, and controls are queued off the render thread.
The latest pointer motion replaces older unprocessed hover events.

macOS launches the child with the three java.desktop --add-opens required by
jcefmaven, and uses MavenCefAppHandlerAdapter through the builder. Windows uses
java.exe and platform-separated classpaths. Native distributions are selected
by jcefmaven. Linux Vulkan and OpenGL are tested locally; Windows/macOS require
validation on their respective hardware. This custom render handler does not
instantiate the JOGL OSR canvas (including on Windows ARM), but that platform
has not been validated here.
