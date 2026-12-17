package com.fakeawk;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

/**
 * Pequeno "pincel" 2D: junta quadrados coloridos (retangulos, linhas grossas, discos com degradé)
 * e desenha tudo de uma vez com draw(). So pode haver UM Mesh ativo de cada vez.
 */
final class Mesh {
	private final Matrix4f m;
	private BufferBuilder bb;
	private int count;

	Mesh(Matrix4f m) {
		this.m = m;
	}

	static int argb(float a, float r, float g, float b) {
		return (c8(a) << 24) | (c8(r) << 16) | (c8(g) << 8) | c8(b);
	}

	private static int c8(float v) {
		int i = (int) (v * 255f + 0.5f);
		return i < 0 ? 0 : (i > 255 ? 255 : i);
	}

	private void v(float x, float y, int argb) {
		if (bb == null) {
			bb = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
		}
		bb.vertex(m, x, y, 0f).color(argb);
		count++;
	}

	void quad(float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3, float x4, float y4, int c4) {
		v(x1, y1, c1);
		v(x2, y2, c2);
		v(x3, y3, c3);
		v(x4, y4, c4);
	}

	void rect(float x1, float y1, float x2, float y2, int c) {
		quad(x1, y1, c, x2, y1, c, x2, y2, c, x1, y2, c);
	}

	/** Degradé vertical (cima -> baixo). */
	void gradV(float x1, float y1, float x2, float y2, int top, int bottom) {
		quad(x1, y1, top, x2, y1, top, x2, y2, bottom, x1, y2, bottom);
	}

	/** Linha grossa entre dois pontos. */
	void line(float x1, float y1, float x2, float y2, float w, int c) {
		float dx = x2 - x1, dy = y2 - y1;
		float len = (float) Math.sqrt(dx * dx + dy * dy);
		if (len < 0.0001f) return;
		float nx = -dy / len * w * 0.5f, ny = dx / len * w * 0.5f;
		quad(x1 + nx, y1 + ny, c, x2 + nx, y2 + ny, c, x2 - nx, y2 - ny, c, x1 - nx, y1 - ny, c);
	}

	/** Disco com degradé do centro para a borda (brilho redondo). */
	void disc(float cx, float cy, float r, int centerColor, int edgeColor) {
		int n = 40;
		for (int i = 0; i < n; i++) {
			float a1 = (float) (i * 2 * Math.PI / n), a2 = (float) ((i + 1) * 2 * Math.PI / n);
			float x1 = cx + (float) Math.cos(a1) * r, y1 = cy + (float) Math.sin(a1) * r;
			float x2 = cx + (float) Math.cos(a2) * r, y2 = cy + (float) Math.sin(a2) * r;
			quad(cx, cy, centerColor, x1, y1, edgeColor, x2, y2, edgeColor, x2, y2, edgeColor);
		}
	}

	/** Desenha tudo. additive=true soma a luz (brilhos); false mistura normal. */
	void draw(boolean additive) {
		if (count == 0 || bb == null) return;
		RenderSystem.setShader(GameRenderer::getPositionColorProgram);
		RenderSystem.enableBlend();
		if (additive) {
			RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
		} else {
			RenderSystem.defaultBlendFunc();
		}
		BufferRenderer.drawWithGlobalProgram(bb.end());
		RenderSystem.defaultBlendFunc();
		bb = null;
		count = 0;
	}
}
