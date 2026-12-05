# Angelica HDR (WIP)

Personal fork of [GTNewHorizons/Angelica](https://github.com/GTNewHorizons/Angelica) for adding native Windows HDR support through the SDL GPU backend.

## Usage

Requires Windows with HDR enabled in Display Settings, LWJGL3ify 3.0.25+, and the following options in `config/angelica-modules.cfg`:

```
S:renderBackend=SDL_GPU
S:sdlGpuDriver=AUTO
B:enableHdr=true
```

Optional luminance settings in `config/angelica-modules.cfg` (adjustable live in Mod Options):

```
I:hdrPaperWhiteNits=200  # 3D world paper white (80-800 nits)
I:hdrPeakNits=1000       # Peak HDR highlight ceiling (200-4000 nits)
I:hdrHudNits=200         # Unified UI & HUD brightness (80-800 nits)
```

## Compatible HDR Shaderpacks

Exposes both Angelica HDR defines/uniforms (`ANGELICA_HDR`, `hdrPaperWhiteNits`, `hdrPeakNits`) and compatibility aliases for [rrtt217's Shaders + HDR](https://github.com/rrtt217/Minecraft-HDR-Mod) (`HDR_MOD_INSTALLED`, `HDR_ENABLED`, `HDR_MOD_VERSION`, `HdrGameMinimumBrightness`, `HdrGamePeakBrightness`, `HdrGamePaperWhiteBrightness`, `HdrUIBrightness`).

Tested on Windows (Vulkan + scRGB):
- [Complementary Reimagined HDR](https://github.com/rrtt217/ComplementaryReimagined-hdr/tree/hdr-clean) (BT.709)
- [Photon HDR](https://github.com/rrtt217/photon/tree/hdr-clean) (BT.2020 wide color gamut)
- [Bliss HDR](https://github.com/XgarhontX/Bliss-Shader-hdr/tree/hdr-clean) (BT.709)

More HDR-patched packs are listed on the [Minecraft HDR Mod Shaderpacks Wiki](https://github.com/rrtt217/Minecraft-HDR-Mod/wiki/HDR-Shaderpacks).

## Building

```bash
./gradlew reobfJar
```
