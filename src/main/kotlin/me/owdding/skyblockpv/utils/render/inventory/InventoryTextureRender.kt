package me.owdding.skyblockpv.utils.render.inventory

import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.renderpearl.api.pipeline.BindGroupLayout
import com.mojang.renderpearl.api.pipeline.BlendFunction
import com.mojang.renderpearl.api.pipeline.ColorTargetState
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import earth.terrarium.olympus.client.utils.Orientation
import me.owdding.lib.layouts.ScalableWidget
import me.owdding.skyblockpv.SkyBlockPv
import me.owdding.skyblockpv.utils.theme.ThemeSupport
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.BindGroupLayouts
import net.minecraft.client.renderer.pipeline.RenderPipelines
import net.minecraft.util.ARGB
import org.joml.Matrix3x2f
import org.joml.Vector2i
import tech.thatgravyboat.skyblockapi.platform.GUI_TEXTURED_PIPELINE
import tech.thatgravyboat.skyblockapi.platform.scale
import tech.thatgravyboat.skyblockapi.utils.extentions.scaled

object InventoryTextureRender {

    /*

    //~ if >= 26.4 'GUI_TEXTURED_SNIPPET' -> 'GLOBALS_SNIPPET'
    val INVENTORY_BACKGROUND = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
        //? if >= 26.4 *they inlined the gui textured snippet, this is just what it did* {
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withColorTargetState(ColorTargetState(BlendFunction.TRANSLUCENT))
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
        .withVertexShader("core/position_tex_color")
        //? }

        .withLocation(SkyOcean.id("inventory"))
        .withFragmentShader(SkyOcean.id("core/inventory"))
        .withCull(false)
        //? < 26.3
        //.withShaderDefine("NO_LAYOUT")
        .withBindGroupLayout(
            BindGroupLayout.builder()
                .withUniform(POLY_UNIFORM_NAME, UniformType.UNIFORM_BUFFER)
                .build(),
        )
        .build()
    val MONO_INVENTORY_BACKGROUND: RenderPipeline = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)

        .withLocation(SkyOcean.id("mono_inventory"))
        .withFragmentShader(SkyOcean.id("core/mono_inventory"))
        .withCull(false)
        //? < 26.3
        //.withShaderDefine("NO_LAYOUT")
        .withBindGroupLayout(
            BindGroupLayout.builder()
                .withUniform(MONO_UNIFORM_NAME, UniformType.UNIFORM_BUFFER)
                .build(),
        )
        .build()
     */

    //~ if >= 26.4 'RenderPipelines.register(' -> '('
    val INVENTORY_BACKGROUND: RenderPipeline = (
        //~ if >= 26.4 'GUI_TEXTURED_SNIPPET' -> 'GLOBALS_SNIPPET'
        RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)

            //? if >= 26.4 *they inlined the gui textured snippet, this is just what it did* {
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withColorTargetState(ColorTargetState(BlendFunction.TRANSLUCENT))
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withVertexShader("core/position_tex_color")
            //? }

            .withLocation(SkyBlockPv.id("inventory"))
            .withFragmentShader(SkyBlockPv.id("core/inventory"))
            .withShaderDefine("VERSION", 330)
            //? < 26.3
            //.withShaderDefine("NO_LAYOUT")
            .withBindGroupLayout(
                BindGroupLayout.builder()
                    .withUniform(POLY_UNIFORM_NAME, UNIFORM_BUFFER)
                    .build(),
            )
            .build()
        )

    //~ if >= 26.4 'RenderPipelines.register(' -> '('
    val MONO_INVENTORY_BACKGROUND: RenderPipeline = (
        //~ if >= 26.4 'GUI_TEXTURED_SNIPPET' -> 'GLOBALS_SNIPPET'
        RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)

            //? if >= 26.4 *they inlined the gui textured snippet, this is just what it did* {
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withColorTargetState(ColorTargetState(BlendFunction.TRANSLUCENT))
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withVertexShader("core/position_tex_color")
            //? }

            .withLocation(SkyBlockPv.id("mono_inventory"))
            .withFragmentShader(SkyBlockPv.id("core/mono_inventory"))
            .withShaderDefine("VERSION", 330)
            //? < 26.3
            //.withShaderDefine("NO_LAYOUT")
            .withCull(false)
            .withBindGroupLayout(
                BindGroupLayout.builder()
                    .withUniform(MONO_UNIFORM_NAME, UNIFORM_BUFFER)
                    .build(),
            )
            .build()
        )


    fun drawInventory(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        size: Int,
        orientation: Orientation,
        color: Int,
    ) {
        graphics.scale(1 / ScalableWidget.getCurrentScale(), 1 / ScalableWidget.getCurrentScale())
        if (size == 1) {
            graphics.blit(
                GUI_TEXTURED_PIPELINE,
                ThemeSupport.texture(SINGULAR_TEXTURE),
                x, y,
                0f, 0f,
                (width * ScalableWidget.getCurrentScale()).toInt(),
                (height * ScalableWidget.getCurrentScale()).toInt(),
                (width * ScalableWidget.getCurrentScale()).toInt(),
                (height * ScalableWidget.getCurrentScale()).toInt(),
                ARGB.opaque(color),
            )
        } else {
            graphics.guiRenderState.addPicturesInPictureState(
                MonoInventoryPipState(
                    x,
                    y,
                    ((x + width) * ScalableWidget.getCurrentScale()).toInt(),
                    ((y + height) * ScalableWidget.getCurrentScale()).toInt(),
                    graphics.scissorStack.peek(),
                    Matrix3x2f(graphics.pose()),
                    size,
                    color,
                    orientation == VERTICAL,
                ),
            )
        }
        graphics.scale(ScalableWidget.getCurrentScale(), ScalableWidget.getCurrentScale())
    }

    fun drawInventory(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        columns: Int,
        rows: Int,
        color: Int,
    ) {
        graphics.scaled(1 / ScalableWidget.getCurrentScale(), 1 / ScalableWidget.getCurrentScale()) {
            graphics.guiRenderState.addPicturesInPictureState(
                PolyInventoryPipState(
                    x,
                    y,
                    ((x + width) * ScalableWidget.getCurrentScale()).toInt(),
                    ((y + height) * ScalableWidget.getCurrentScale()).toInt(),
                    graphics.scissorStack.peek(),
                    Matrix3x2f(graphics.pose()),
                    Vector2i(columns, rows),
                    color,
                ),
            )
        }
    }
}
