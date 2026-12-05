package com.gtnewhorizons.angelica.sdlgpu.device;

import com.gtnewhorizons.angelica.glsm.backend.RenderBackend.HdrMode;
import org.junit.jupiter.api.Test;
import org.lwjgl.system.Platform;

import static com.gtnewhorizons.angelica.sdlgpu.device.Device.compositionForHdrMode;
import static com.gtnewhorizons.angelica.sdlgpu.device.Device.selectHdrMode;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.lwjgl.sdl.SDLGPU.SDL_GPU_SWAPCHAINCOMPOSITION_HDR10_ST2084;
import static org.lwjgl.sdl.SDLGPU.SDL_GPU_SWAPCHAINCOMPOSITION_HDR_EXTENDED_LINEAR;
import static org.lwjgl.sdl.SDLGPU.SDL_GPU_SWAPCHAINCOMPOSITION_SDR;

class HdrSwapchainSelectionTest {

    @Test
    void nonWindowsAlwaysUsesSdr() {
        assertEquals(HdrMode.SDR, selectHdrMode(Platform.LINUX, true, true, true));
        assertEquals(HdrMode.SDR, selectHdrMode(Platform.MACOSX, true, true, true));
    }

    @Test
    void disabledConfigAlwaysUsesSdr() {
        assertEquals(HdrMode.SDR, selectHdrMode(Platform.WINDOWS, false, true, true));
    }

    @Test
    void disabledWindowsDisplayHdrAlwaysUsesSdr() {
        assertEquals(HdrMode.SDR, selectHdrMode(Platform.WINDOWS, true, false, true, true));
    }

    @Test
    void windowsPrefersExtendedLinearOverPq() {
        assertEquals(HdrMode.SCRGB_LINEAR, selectHdrMode(Platform.WINDOWS, true, true, true));
        assertEquals(HdrMode.SCRGB_LINEAR, selectHdrMode(Platform.WINDOWS, true, true, false));
    }

    @Test
    void windowsFallsBackToPqThenSdr() {
        assertEquals(HdrMode.HDR10_PQ, selectHdrMode(Platform.WINDOWS, true, false, true));
        assertEquals(HdrMode.SDR, selectHdrMode(Platform.WINDOWS, true, false, false));
    }

    @Test
    void compositionMatchesHdrMode() {
        assertEquals(SDL_GPU_SWAPCHAINCOMPOSITION_SDR, compositionForHdrMode(HdrMode.SDR));
        assertEquals(SDL_GPU_SWAPCHAINCOMPOSITION_HDR_EXTENDED_LINEAR, compositionForHdrMode(HdrMode.SCRGB_LINEAR));
        assertEquals(SDL_GPU_SWAPCHAINCOMPOSITION_HDR10_ST2084, compositionForHdrMode(HdrMode.HDR10_PQ));
    }
}
