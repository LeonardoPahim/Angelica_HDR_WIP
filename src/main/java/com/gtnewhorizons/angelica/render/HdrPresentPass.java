package com.gtnewhorizons.angelica.render;

import com.gtnewhorizons.angelica.config.AngelicaConfig;
import com.gtnewhorizons.angelica.glsm.GLSMAttribStack;
import com.gtnewhorizons.angelica.glsm.GLSMBlend;
import com.gtnewhorizons.angelica.glsm.GLSMDepthStencilAlpha;
import com.gtnewhorizons.angelica.glsm.GLSMDraws;
import com.gtnewhorizons.angelica.glsm.GLSMPrograms;
import com.gtnewhorizons.angelica.glsm.GLSMQueries;
import com.gtnewhorizons.angelica.glsm.GLSMRasterizer;
import com.gtnewhorizons.angelica.glsm.GLSMTextures;
import com.gtnewhorizons.angelica.glsm.GLSMVertexInput;
import com.gtnewhorizons.angelica.glsm.StateSet;
import com.gtnewhorizons.angelica.glsm.backend.BackendManager;
import com.gtnewhorizons.angelica.glsm.backend.RenderBackend;
import net.coderbot.iris.Iris;
import net.coderbot.iris.pipeline.WorldRenderingPipeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.shader.Framebuffer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.embeddedt.embeddium.impl.gl.shader.GlProgram;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

/**
 * Fullscreen presentation pass that maps Angelica's main GL_RGBA16F framebuffer onto an active
 * HDR swapchain (scRGB linear Rec.709 or HDR10 Rec.2020 ST.2084 PQ).
 *
 * <p>Standard UI/HUD draws write SDR [0, 1] sRGB into the main framebuffer, which this pass maps
 * to {@code hdrHudNits}. HDR shaderpacks scale the 3D world by {@code HdrGamePaperWhiteBrightness / HdrUIBrightness},
 * and vanilla/non-HDR pipelines use {@link #applyWorldBrightnessIfNeeded()} before UI rendering so
 * world paper white always matches {@code hdrPaperWhiteNits} while all UI matches {@code hdrHudNits}.
 */
public final class HdrPresentPass {

    private static final Logger LOG = LogManager.getLogger("Angelica-HDR");

    private static GlProgram<Object> presentProgram;
    private static GlProgram<Object> worldScaleProgram;
    private static StateSet worldScaleState;
    private static int presentVao;
    private static int uOutputMode = -1;
    private static int uPaperWhiteScale = -1;
    private static int uPeakScale = -1;
    private static int uInputIsLinearHdr = -1;
    private static int uWorldScale = -1;

    private static int worldScaleTex;
    private static int worldScaleW;
    private static int worldScaleH;

    private HdrPresentPass() {}

    private static void ensureVao() {
        if (presentVao == 0) {
            presentVao = GLSMVertexInput.glGenVertexArrays();
        }
    }

    private static void init() {
        presentProgram = PanoramaRenderer.loadProgram(
            "angelica:hdr_present",
            "angelica:panorama_blur",
            "angelica:hdr_present",
            ctx -> ctx
        );
        final int handle = presentProgram.handle();
        presentProgram.bind();
        GLSMPrograms.glUniform1i(GLSMPrograms.glGetUniformLocation(handle, "u_Texture"), 0);
        uOutputMode = GLSMPrograms.glGetUniformLocation(handle, "u_OutputMode");
        uPaperWhiteScale = GLSMPrograms.glGetUniformLocation(handle, "u_PaperWhiteScale");
        uPeakScale = GLSMPrograms.glGetUniformLocation(handle, "u_PeakScale");
        uInputIsLinearHdr = GLSMPrograms.glGetUniformLocation(handle, "u_InputIsLinearHdr");
        presentProgram.unbind();
        ensureVao();
        LOG.info("HdrPresentPass initialized: mode={}, uOutputMode={}, uPaperWhiteScale={}, uPeakScale={}, uInputIsLinearHdr={}",
            BackendManager.RENDER_BACKEND.getHdrMode(), uOutputMode, uPaperWhiteScale, uPeakScale, uInputIsLinearHdr);
    }

    private static void initWorldScale() {
        worldScaleProgram = PanoramaRenderer.loadProgram(
            "angelica:hdr_world_scale",
            "angelica:panorama_blur",
            "angelica:hdr_world_scale",
            ctx -> ctx
        );
        final int handle = worldScaleProgram.handle();
        worldScaleProgram.bind();
        GLSMPrograms.glUniform1i(GLSMPrograms.glGetUniformLocation(handle, "u_Texture"), 0);
        uWorldScale = GLSMPrograms.glGetUniformLocation(handle, "u_WorldScale");
        worldScaleProgram.unbind();
        ensureVao();
        worldScaleState = StateSet.forMask(GL11.GL_ALL_ATTRIB_BITS);
    }

    private static void ensureWorldScaleTexture(int width, int height) {
        if (worldScaleTex != 0 && worldScaleW == width && worldScaleH == height) {
            return;
        }
        if (worldScaleTex == 0) {
            worldScaleTex = GLSMTextures.glGenTextures();
        }
        GLSMTextures.glBindTexture(GL11.GL_TEXTURE_2D, worldScaleTex);
        GLSMTextures.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GLSMTextures.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GLSMTextures.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GLSMTextures.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GLSMTextures.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F, width, height, 0, GL11.GL_RGBA, GL30.GL_HALF_FLOAT, (ByteBuffer) null);
        worldScaleW = width;
        worldScaleH = height;
    }

    /**
     * Scales the rendered 3D world in the main GL_RGBA16F framebuffer from {@code hdrPaperWhiteNits}
     * into the unified UI reference ({@code hdrHudNits}) before HUD and GUI screens are drawn.
     *
     * <p>HDR shaderpacks that already scale by {@code HdrGamePaperWhiteBrightness / HdrUIBrightness}
     * skip this pass.
     */
    public static void applyWorldBrightnessIfNeeded() {
        if (!BackendManager.RENDER_BACKEND.isHdrActive()) {
            return;
        }
        final float paperWhiteNits = Math.max(80, AngelicaConfig.hdrPaperWhiteNits);
        final float uiNits = Math.max(80, AngelicaConfig.hdrHudNits);
        if (paperWhiteNits == uiNits) {
            return;
        }
        final WorldRenderingPipeline pipeline = Iris.getPipelineManager().getPipelineNullable();
        if (pipeline != null && pipeline.managesHdrUiScaling()) {
            return;
        }
        final Framebuffer main = Minecraft.getMinecraft().getFramebuffer();
        if (main == null || main.framebufferWidth <= 0 || main.framebufferHeight <= 0) {
            return;
        }
        if (worldScaleProgram == null) {
            initWorldScale();
        }
        final int width = main.framebufferWidth;
        final int height = main.framebufferHeight;
        final int prevProgram = GLSMPrograms.getActiveProgram();
        final int prevVao = GLSMQueries.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        final int prevActiveTex = GLSMTextures.getActiveTextureUnit();
        final int stateDepth = GLSMAttribStack.pushState(worldScaleState);
        try {
            main.bindFramebuffer(true);
            GLSMTextures.glActiveTexture(GL13.GL_TEXTURE0);
            ensureWorldScaleTexture(width, height);
            GLSMTextures.glBindTexture(GL11.GL_TEXTURE_2D, worldScaleTex);
            GLSMTextures.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);

            GLSMBlend.glColorMask(true, true, true, true);
            GLSMDepthStencilAlpha.disableDepthTest();
            GLSMDepthStencilAlpha.glDepthMask(false);
            GLSMDepthStencilAlpha.disableAlphaTest();
            GLSMBlend.disableBlend();
            GLSMRasterizer.disableCull();
            GLSMRasterizer.disableScissorTest();
            GLSMRasterizer.glViewport(0, 0, width, height);

            worldScaleProgram.bind();
            if (uWorldScale >= 0) {
                GLSMPrograms.glUniform1f(uWorldScale, paperWhiteNits / uiNits);
            }
            GLSMVertexInput.glBindVertexArray(presentVao);
            GLSMDraws.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
        } finally {
            GLSMVertexInput.glBindVertexArray(prevVao);
            GLSMPrograms.glUseProgram(prevProgram);
            GLSMTextures.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            GLSMTextures.glActiveTexture(GL13.GL_TEXTURE0 + prevActiveTex);
            GLSMAttribStack.popStateTo(stateDepth);
            main.bindFramebuffer(true);
        }
    }

    public static void render(int framebufferTexture, int width, int height) {
        if (presentProgram == null) {
            init();
        }
        final RenderBackend.HdrMode mode = BackendManager.RENDER_BACKEND.getHdrMode();
        final float uiNits = Math.max(80, AngelicaConfig.hdrHudNits);
        final float peakNits = Math.max(Math.max(200, AngelicaConfig.hdrPeakNits), uiNits);
        final int prevProgram = GLSMPrograms.getActiveProgram();
        final int prevVao = GLSMQueries.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        final int prevActiveTex = GLSMTextures.getActiveTextureUnit();

        GLSMBlend.glColorMask(true, true, true, true);
        GLSMDepthStencilAlpha.disableDepthTest();
        GLSMDepthStencilAlpha.glDepthMask(false);
        GLSMDepthStencilAlpha.disableAlphaTest();
        GLSMBlend.disableBlend();
        GLSMRasterizer.disableCull();
        GLSMRasterizer.glViewport(0, 0, width, height);

        try {
            GLSMTextures.glActiveTexture(GL13.GL_TEXTURE0);
            GLSMTextures.glBindTexture(GL11.GL_TEXTURE_2D, framebufferTexture);

            presentProgram.bind();
            if (uOutputMode >= 0) {
                GLSMPrograms.glUniform1i(uOutputMode, mode == RenderBackend.HdrMode.HDR10_PQ ? 1 : 0);
            }
            if (uPaperWhiteScale >= 0) {
                GLSMPrograms.glUniform1f(uPaperWhiteScale, uiNits / 80.0f);
            }
            if (uPeakScale >= 0) {
                GLSMPrograms.glUniform1f(uPeakScale, peakNits / 80.0f);
            }
            if (uInputIsLinearHdr >= 0) {
                // Default to sRGB EOTF (sign-preserving extended range) so both vanilla and standard
                // Iris shaders display accurately with extended highlights when unclamped > 1.0.
                GLSMPrograms.glUniform1i(uInputIsLinearHdr, 0);
            }

            GLSMVertexInput.glBindVertexArray(presentVao);
            GLSMDraws.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
        } finally {
            GLSMVertexInput.glBindVertexArray(prevVao);
            GLSMPrograms.glUseProgram(prevProgram);
            GLSMTextures.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            GLSMTextures.glActiveTexture(GL13.GL_TEXTURE0 + prevActiveTex);
            GLSMDepthStencilAlpha.glDepthMask(true);
            GLSMBlend.glColorMask(true, true, true, true);
        }
    }
}
