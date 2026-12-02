package com.gtnewhorizons.angelica.glsm.backend;

import com.gtnewhorizons.angelica.config.SystemProperties;

public final class BackendOptions {

    private static boolean configSdlGpu;
    private static String configDriver = "";
    private static int configGlVersion;
    private static boolean configHdr;

    private BackendOptions() {}

    public static void latch(boolean sdlGpu, String driver, int glVersion) {
        latch(sdlGpu, driver, glVersion, false);
    }

    public static void latch(boolean sdlGpu, String driver, int glVersion, boolean hdr) {
        configSdlGpu = sdlGpu;
        configDriver = driver;
        configGlVersion = glVersion;
        configHdr = hdr;
    }

    public static boolean sdlGpuRequested() {
        return SystemProperties.SDL_GPU_OVERRIDE != null ? SystemProperties.SDL_GPU_OVERRIDE : configSdlGpu;
    }

    public static boolean hdrRequested() {
        return SystemProperties.SDL_GPU_HDR_OVERRIDE != null ? SystemProperties.SDL_GPU_HDR_OVERRIDE : configHdr;
    }

    public static boolean configHdr() {
        return configHdr;
    }

    public static String sdlGpuDriver() {
        return sdlGpuDriver(configDriver);
    }

    public static String sdlGpuDriver(String driver) {
        return SystemProperties.SDL_GPU_DRIVER_OVERRIDE != null ? SystemProperties.SDL_GPU_DRIVER_OVERRIDE : driver;
    }

    public static boolean configSdlGpu() {
        return configSdlGpu;
    }

    public static String configDriver() {
        return configDriver;
    }

    public static int configGlVersion() {
        return configGlVersion;
    }
}
