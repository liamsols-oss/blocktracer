package com.example.blocktracer;

import java.util.List;
import java.util.Optional;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelTerrainRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelTranslucentRenderContext;

/**
 * Draws the lines and block outlines, visible through walls. Each line is a
 * thin quad turned to face the camera, so it has the same thickness everywhere.
 * Structure follows Fabric's "Rendering in the World" guide for 26.4.1.
 */
public final class TracerRenderer {
	// Line colour (red, green, blue, opacity), each from 0 to 1.
	private static final float R = 0.2f, G = 1.0f, B = 1.0f, A = 0.9f;
	// Half the line thickness, relative to distance from the camera.
	private static final float HALF_WIDTH = 0.0016f;
	// How far in front of the camera the lines start.
	private static final float START_DISTANCE = 0.5f;

	private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withLocation(Identifier.fromNamespaceAndPath("blocktracer", "pipeline/tracer"))
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withFragmentShader("core/position_color")
			.withCull(false)
			.withVertexShader("core/position_color")
			.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withDepthStencilState(Optional.empty())
			.build();

	private static final Matrix4f IDENTITY = new Matrix4f();
	private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
	private static final Vector3f MODEL_OFFSET = new Vector3f();
	private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
	private static final StagedVertexBuffer BUFFER =
			new StagedVertexBuffer(() -> "Block Tracer", RenderType.SMALL_BUFFER_SIZE);

	private record State(Vec3 look, List<BlockPos> blocks) { }

	private static State state;
	private static StagedVertexBuffer.Draw currentDraw;

	private TracerRenderer() {
	}

	public static void register() {
		LevelExtractionEvents.END_EXTRACTION.register(TracerRenderer::extract);
		LevelRenderEvents.BEFORE_RENDER_PASS.register(TracerRenderer::prepare);
		LevelRenderEvents.AFTER_TRANSLUCENT_TERRAIN.register(TracerRenderer::draw);
		LevelRenderEvents.AFTER_RENDER_PASS.register(context -> {
			if (currentDraw != null) {
				BUFFER.endFrame();
				currentDraw = null;
			}
		});
	}

	private static void extract(LevelExtractionContext context) {
		Minecraft client = Minecraft.getInstance();
		List<BlockPos> found = BlockScanner.found();

		if (client.player == null || found.isEmpty()) {
			state = null;
			return;
		}

		state = new State(client.player.getLookAngle(),
				found.subList(0, Math.min(found.size(), TracerConfig.maxLines)));
	}

	private static void prepare(LevelTerrainRenderContext context) {
		currentDraw = null;
		State current = state;

		if (current == null) {
			return;
		}

		VertexFormat format = PIPELINE.getVertexFormatBinding(0);
		StagedVertexBuffer.Draw draw = BUFFER.appendDraw(format, PrimitiveTopology.QUADS,
				RenderSystem.getProjectionType().vertexSorting());
		VertexConsumer out = BUFFER.getVertexBuilder(draw);
		Vec3 camera = context.levelState().cameraRenderState.pos;
		Vector3f start = new Vector3f((float) current.look().x, (float) current.look().y, (float) current.look().z)
				.mul(START_DISTANCE);

		for (BlockPos pos : current.blocks()) {
			// Positions relative to the camera.
			float x = (float) (pos.getX() - camera.x);
			float y = (float) (pos.getY() - camera.y);
			float z = (float) (pos.getZ() - camera.z);
			segment(out, start, new Vector3f(x + 0.5f, y + 0.5f, z + 0.5f));
			outline(out, x, y, z);
		}

		BUFFER.upload();
		currentDraw = draw;
	}

	/** The 12 edges of a block. */
	private static void outline(VertexConsumer out, float x, float y, float z) {
		for (int a = 0; a <= 1; a++) {
			for (int b = 0; b <= 1; b++) {
				segment(out, new Vector3f(x, y + a, z + b), new Vector3f(x + 1, y + a, z + b));
				segment(out, new Vector3f(x + a, y, z + b), new Vector3f(x + a, y + 1, z + b));
				segment(out, new Vector3f(x + a, y + b, z), new Vector3f(x + a, y + b, z + 1));
			}
		}
	}

	private static void segment(VertexConsumer out, Vector3f from, Vector3f to) {
		// Perpendicular to both the line and the view direction. The camera is at 0,0,0.
		Vector3f side = new Vector3f(to).sub(from).cross(from);

		if (side.lengthSquared() < 1.0e-10f) {
			return; // Seen exactly end-on: nothing to draw.
		}

		side.normalize();
		Vector3f sideFrom = new Vector3f(side).mul(HALF_WIDTH * from.length());
		Vector3f sideTo = new Vector3f(side).mul(HALF_WIDTH * to.length());

		vertex(out, from.x - sideFrom.x, from.y - sideFrom.y, from.z - sideFrom.z);
		vertex(out, from.x + sideFrom.x, from.y + sideFrom.y, from.z + sideFrom.z);
		vertex(out, to.x + sideTo.x, to.y + sideTo.y, to.z + sideTo.z);
		vertex(out, to.x - sideTo.x, to.y - sideTo.y, to.z - sideTo.z);
	}

	private static void vertex(VertexConsumer out, float x, float y, float z) {
		out.addVertex(IDENTITY, x, y, z).setColor(R, G, B, A);
	}

	private static void draw(LevelTranslucentRenderContext context) {
		// Like Fabric's example, this doesn't support the "improved transparency" video setting.
		if (context.oitStage() != null || currentDraw == null) {
			return;
		}

		StagedVertexBuffer.ExecuteInfo info = BUFFER.getExecuteInfo(currentDraw);

		if (info == null) {
			return;
		}

		RenderPass pass = context.renderPass();
		GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
				.writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

		pass.pushDebugGroup(() -> "Block Tracer");
		pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, pass.activeSubpass()));
		RenderSystem.bindDefaultUniforms(pass);
		pass.setUniform("DynamicTransforms", transforms);
		pass.setVertexBuffer(0, info.vertexBuffer().slice());
		pass.setIndexBuffer(info.indexBuffer(), info.indexType());
		pass.drawIndexed(info.indexCount(), 1, info.firstIndex(), info.baseVertex(), 0);
		pass.popDebugGroup();
	}

	public static void close() {
		BUFFER.close();
	}
}
