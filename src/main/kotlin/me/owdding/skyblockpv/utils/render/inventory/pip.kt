package me.owdding.skyblockpv.utils.render.inventory

import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import com.mojang.blaze3d.pipeline.RenderPipeline
import earth.terrarium.olympus.client.pipelines.pips.OlympusPictureInPictureRenderState
import earth.terrarium.olympus.client.pipelines.renderer.PipelineSubmit
import earth.terrarium.olympus.client.pipelines.uniforms.RenderPipelineUniforms
import me.owdding.skyblockpv.SkyBlockPv
import me.owdding.skyblockpv.utils.theme.ThemeSupport
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.render.TextureSetup
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer
import net.minecraft.client.renderer.DynamicGpuDataStorage
import net.minecraft.client.renderer.SubmitNodeCollector
import org.joml.Matrix3x2f
import org.joml.Vector2i
import tech.thatgravyboat.skyblockapi.helpers.McClient
import java.util.function.Supplier
import com.mojang.blaze3d.vertex.BufferBuilder
import com.mojang.blaze3d.vertex.ByteBufferBuilder

val SINGULAR_TEXTURE = SkyBlockPv.id("textures/gui/inventory/singular.png")
val MONO_TEXTURE = SkyBlockPv.id("textures/gui/inventory/mono.png")
val POLY_TEXTURE = SkyBlockPv.id("textures/gui/inventory/poly.png")

abstract class SkyBlockPvPipState<T : OlympusPictureInPictureRenderState<T>>() : OlympusPictureInPictureRenderState<T> {
    abstract val x0: Int
    abstract val y0: Int
    abstract val x1: Int
    abstract val y1: Int

    open val scale: Float = 1f

    abstract val scissorArea: ScreenRectangle?
    abstract val pose: Matrix3x2f

    open val shrinkToScissor: Boolean = true

    val bounds: ScreenRectangle? by lazy {
        if (scissorArea != null && shrinkToScissor) {
            scissorArea!!.intersection(ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformMaxBounds(pose))
        } else {
            ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformMaxBounds(pose)
        }
    }

    override fun x0() = x0
    override fun y0() = y0
    override fun x1() = x1
    override fun y1() = y1
    override fun scissorArea() = scissorArea
    override fun pose() = pose
    override fun scale() = scale
    override fun bounds() = bounds
}

data class MonoInventoryPipState(
    override val x0: Int, override val y0: Int, override val x1: Int, override val y1: Int,
    override val scissorArea: ScreenRectangle?,
    override val pose: Matrix3x2f,
    val size: Int,
    val color: Int,
    val vertical: Boolean,
) : SkyBlockPvPipState<MonoInventoryPipState>() {
    override fun getFactory(): Supplier<PictureInPictureRenderer<MonoInventoryPipState>> = Supplier { MonoInventoryPipRenderer() }

    override val shrinkToScissor: Boolean = false
}

data class PolyInventoryPipState(
    override val x0: Int, override val y0: Int, override val x1: Int, override val y1: Int,
    override val scissorArea: ScreenRectangle?,
    override val pose: Matrix3x2f,
    val size: Vector2i,
    val color: Int,
) : SkyBlockPvPipState<PolyInventoryPipState>() {
    override fun getFactory(): Supplier<PictureInPictureRenderer<PolyInventoryPipState>> = Supplier { PolyInventoryPipRenderer() }

    override val shrinkToScissor: Boolean = false
}

private fun <Uniform : RenderPipelineUniforms> submit(
    pipeline: RenderPipeline,
    width: Float,
    height: Float,
    uniformStorage: Supplier<DynamicGpuDataStorage<Uniform>>,
    uniform: Uniform,
    texture: TextureSetup,
    color: Int,
    submitNodeCollector: SubmitNodeCollector,
) {
    //? if 26.2 {
    /*ByteBufferBuilder.exactlySized(DefaultVertexFormat.POSITION_TEX_COLOR.vertexSize * 4).use {
        val bufferBuilder = BufferBuilder(it, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR)
    *///? }

    //? if >= 26.3 {

    PipelineSubmit.builder(pipeline)
        .vertices(DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS) { bufferBuilder ->

            //? }

            bufferBuilder.addVertex(0f, 0f, 0f).setUv(0f, 0f).setColor(color)
            bufferBuilder.addVertex(0f, height, 0f).setUv(0f, 1f).setColor(color)
            bufferBuilder.addVertex(width, height, 0f).setUv(1f, 1f).setColor(color)
            bufferBuilder.addVertex(width, 0f, 0f).setUv(1f, 0f).setColor(color)

            //? if >= 26.3
        }
        //? < 26.3
        //PipelineSubmit.builder(pipeline, bufferBuilder.buildOrThrow())
        .uniform(uniformStorage, uniform)
        .textures(texture).color(color)
        //~ if >= 26.3 'draw(' -> 'submit(submitNodeCollector'
        .submit(submitNodeCollector)

    //? = 26.2
    //}

}

class MonoInventoryPipRenderer : PictureInPictureRenderer<MonoInventoryPipState>() {
    private var lastState: MonoInventoryPipState? = null

    override fun getRenderStateClass() = MonoInventoryPipState::class.java

    override fun textureIsReadyToBlit(state: MonoInventoryPipState): Boolean {
        return lastState != null && lastState == state
    }

    override fun renderToTexture(state: MonoInventoryPipState, stack: PoseStack, submitNodeCollector: SubmitNodeCollector) {
        val bounds = state.bounds ?: return

        val scale = McClient.window.guiScale.toFloat()
        val scaledWidth = (bounds.width) * scale
        val scaledHeight = bounds.height * scale

        val texture = McClient.self.textureManager.getTexture(ThemeSupport.texture(MONO_TEXTURE))

        submit(
            InventoryTextureRender.MONO_INVENTORY_BACKGROUND,
            scaledWidth,
            scaledHeight,
            MonoInventoryUniform.STORAGE,
            MonoInventoryUniform(state.size, if (state.vertical) 1 else 0),
            //~ if >= 26.4 'textureView' -> 'textureView()', 'sampler' -> 'sampler()'
            TextureSetup.singleTexture(texture.textureView(), texture.sampler()),
            state.color,
            submitNodeCollector,
        )

        lastState = state
    }

    override fun getTextureLabel() = "skyblockpv_mono_inventory"

}

class PolyInventoryPipRenderer : PictureInPictureRenderer<PolyInventoryPipState>() {
    private var lastState: PolyInventoryPipState? = null

    override fun getRenderStateClass() = PolyInventoryPipState::class.java

    override fun textureIsReadyToBlit(state: PolyInventoryPipState): Boolean {
        return lastState != null && lastState == state
    }

    override fun renderToTexture(state: PolyInventoryPipState, stack: PoseStack, submitNodeCollector: SubmitNodeCollector) {
        val bounds = state.bounds ?: return

        val scale = McClient.window.guiScale.toFloat()
        val scaledWidth = bounds.width * scale
        val scaledHeight = bounds.height * scale


        val texture = McClient.self.textureManager.getTexture(ThemeSupport.texture(POLY_TEXTURE))

        submit(
            InventoryTextureRender.INVENTORY_BACKGROUND,
            scaledWidth,
            scaledHeight,
            PolyInventoryUniform.STORAGE,
            PolyInventoryUniform(state.size),
            //~ if >= 26.4 'textureView' -> 'textureView()', 'sampler' -> 'sampler()'
            TextureSetup.singleTexture(texture.textureView(), texture.sampler()),
            state.color,
            submitNodeCollector,
        )

        lastState = state
    }

    override fun getTextureLabel() = "skyblockpv_poly_inventory"

}
