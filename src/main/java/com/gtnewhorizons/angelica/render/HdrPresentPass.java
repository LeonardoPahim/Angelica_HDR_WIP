package com.gtnewhorizons.angelica.render;

import com.gtnewhorizons.angelica.config.AngelicaConfig;
import com.gtnewhorizons.angelica.glsm.GLSMBlend;
import com.gtnewhorizons.angelica.glsm.GLSMDepthStencilAlpha;
import com.gtnewhorizons.angelica.glsm.GLSMDraws;
import com.gtnewhorizons.angelica.glsm.GLSMPrograms;
import com.gtnewhorizons.angelica.glsm.GLSMQueries;
import com.gtnewhorizons.angelica.glsm.GLSMRasterizer;
import com.gtnewhorizons.angelica.glsm.GLSMTextures;
import com.gtnewhorizons.angelica.glsm.GLSMVertexInput;
import com.gtnewhorizons.angelica.glsm.backend.BackendManager;
import com.gtnewhorizons.angelica.glsm.backend.RenderBackend;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.embeddedt.embeddium.impl.gl.shader.GlProgram;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

/**
 * Fullscreen presentation pass that maps Angelica's main GL_RGBA16F framebuffer onto an active
 * HDR swapchain (scRGB linear Rec.709 or HDR10 Rec.2020 ST.2084 PQ).
 */
public final class HdrPresentPass {

    private static final Logger LOG = LogManager.getLogger("Angelica-HDR");

    private static GlProgram<Object> presentProgram;
    private static int presentVao;
    private static int uOutputMode = -1;
    private static int uPaperWhiteScale = -1;
    private static int uPeakScale = -1;
    private static int uInputIsLinearHdr = -1;

    private HdrPresentPass() {}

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
        presentVao = GLSMVertexInput.glGenVertexArrays();
        LOG.info("HdrPresentPass initialized: mode={}, uOutputMode={}, uPaperWhiteScale={}, uPeakScale={}, uInputIsLinearHdr={}",
            BackendManager.RENDER_BACKEND.getHdrMode(), uOutputMode, uPaperWhiteScale, uPeakScale, uInputIsLinearHdr);
    }

    public static void render(int framebufferTexture, int width, int height) {
        if (presentProgram == null) {
            init();
        }
        final RenderBackend.HdrMode mode = BackendManager.RENDER_BACKEND.getHdrMode();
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
                GLSMPrograms.glUniform1f(uPaperWhiteScale, Math.max(80, AngelicaConfig.hdrPaperWhiteNits) / 80.0f);
            }
            if (uPeakScale >= 0) {
                GLSMPrograms.glUniform1f(uPeakScale, Math.max(200, AngelicaConfig.hdrPeakNits) / 80.0f);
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
