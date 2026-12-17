package com.fakeawk;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

import java.util.Random;

/**
 * A animacao do AWK: ecra cheio (sem HUD) com a TUA skin a ser desenhada em 3D.
 * Sequencia (copiada do video): silhueta azul + raio dourado -> emblema dourado a rodar -> personagem
 * iluminada -> grande plano (a rodar) -> vira-se de costas -> flash -> escuro -> volta ao jogo.
 * Carrega ESC para saltar.
 */
public class AwkScreen extends Screen {
	/** Duracao total em segundos (muda aqui se a quiseres mais curta/comprida). */
	private static final float DURATION = 9.0f;

	private long start;
	private boolean sound1, sound2, sound3;
	private final Random rng = new Random();

	public AwkScreen() {
		super(Text.empty());
	}

	@Override
	protected void init() {
		if (start == 0) start = System.nanoTime();
		// esconde o cursor do rato durante a animacao
		GLFW.glfwSetInputMode(client.getWindow().getHandle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
	}

	@Override
	public void removed() {
		GLFW.glfwSetInputMode(client.getWindow().getHandle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
	}

	@Override
	public boolean shouldPause() {
		return false; // o jogo nao pausa (em singleplayer)
	}

	// ---------- pequenas funcoes de matematica ----------
	private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
	private static float ramp(float t, float a, float b) { float x = (t - a) / (b - a); return x < 0 ? 0 : (x > 1 ? 1 : x); }
	private static float ease(float x) { return x * x * (3 - 2 * x); }
	private static float easeOut(float x) { return 1 - (1 - x) * (1 - x); }
	private static float rnd(int k) { double v = Math.sin(k * 12.9898 + 78.233) * 43758.5453; return (float) (v - Math.floor(v)); }

	/** Interpolacao suave (Hermite) por uma lista de pontos-chave. */
	private static float key(float t, float[] ts, float[] vs) {
		int n = ts.length;
		if (t <= ts[0]) return vs[0];
		if (t >= ts[n - 1]) return vs[n - 1];
		int i = 0;
		while (t > ts[i + 1]) i++;
		float dt = ts[i + 1] - ts[i], u = (t - ts[i]) / dt;
		float m0 = i == 0 ? 0 : (vs[i + 1] - vs[i - 1]) / (ts[i + 1] - ts[i - 1]);
		float m1 = i + 1 == n - 1 ? 0 : (vs[i + 2] - vs[i]) / (ts[i + 2] - ts[i]);
		float u2 = u * u, u3 = u2 * u;
		return (2 * u3 - 3 * u2 + 1) * vs[i] + (u3 - 2 * u2 + u) * dt * m0 + (-2 * u3 + 3 * u2) * vs[i + 1] + (u3 - u2) * dt * m1;
	}

	// tempos e valores da camara (altura do corpo e posicao da cabeca, em fracoes da altura do ecra)
	private static final float[] KT = {0f, 1.6f, 3.0f, 3.5f, 3.9f, 5.2f, 6.2f, 9f};
	private static final float[] KBODY = {2.4f, 1.6f, 0.9f, 0.95f, 2.6f, 2.9f, 2.6f, 2.6f};
	private static final float[] KHEAD = {0.30f, 0.55f, 0.78f, 0.62f, 0.08f, 0.05f, 0.12f, 0.12f};

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		float t = (System.nanoTime() - start) / 1_000_000_000f;
		if (t >= DURATION) {
			close();
			return;
		}
		final float W = ctx.getScaledWindowWidth(), H = ctx.getScaledWindowHeight(), u = H / 540f;
		float master = ramp(t, 0f, 0.3f) * (1 - ramp(t, 8.2f, 9.0f)); // entra e sai a fazer fade

		// sons (do proprio Minecraft)
		if (!sound1) { sound1 = true; play(SoundEvents.BLOCK_BEACON_ACTIVATE, 0.6f, 0.8f); }
		if (!sound2 && t > 3.5f) { sound2 = true; play(SoundEvents.ENTITY_PLAYER_LEVELUP, 0.5f, 0.8f); }
		if (!sound3 && t > 5.9f) { sound3 = true; play(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 0.8f, 0.6f); }

		// tremer o ecra no grande plano
		float shx = 0, shy = 0;
		if (t > 4.8f && t < 5.5f) {
			shx = (rng.nextFloat() - 0.5f) * 6 * u;
			shy = (rng.nextFloat() - 0.5f) * 6 * u;
		}

		MatrixStack ms = ctx.getMatrices();
		ms.push();
		ms.translate(shx, shy, 0f);
		Matrix4f m = ms.peek().getPositionMatrix();

		RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, MinecraftClient.IS_SYSTEM_MAC); // limpa o que a HUD escreveu
		RenderSystem.disableDepthTest();
		RenderSystem.disableCull();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();

		// ---------- fundo: preto + azul que desaparece ----------
		float az = 1 - ramp(t, 0.8f, 1.6f);
		Mesh bg = new Mesh(m);
		bg.rect(-30, -30, W + 30, H + 30, Mesh.argb(master, 0, 0, 0));
		if (az > 0.01f) {
			bg.gradV(-30, -30, W + 30, H + 30, Mesh.argb(master * az, 0f, 0f, 0.78f), Mesh.argb(master * az, 0f, 0f, 0.27f));
		}
		bg.draw(false);

		// ---------- brilhos (luz somada): fumo laranja, raio dourado, particulas ----------
		float fl = 0.85f + 0.15f * (float) Math.sin(t * 4f);
		float oa = ramp(t, 1.1f, 1.9f) * master;
		Mesh gl = new Mesh(m);
		gl.disc(W * 0.45f, H * 0.55f, H * 1.1f, Mesh.argb(0.55f * oa * fl, 1f, 0.43f, 0f), Mesh.argb(0f, 1f, 0.43f, 0f));
		gl.disc(W * 0.25f, H * 0.85f, H * 0.7f, Mesh.argb(0.40f * oa * fl, 1f, 0.6f, 0.08f), Mesh.argb(0f, 1f, 0.6f, 0.08f));

		// raio dourado a cair do alto e a faisca
		float sa = (t < 1.5f ? 1f : 0.45f) * (1 - ramp(t, 3.0f, 3.8f)) * master;
		if (sa > 0.01f) {
			float px = lerp(W * 0.22f, W * 0.12f, ease(ramp(t, 0.3f, 3.0f)));
			float py = lerp(H * 0.48f, H * 0.80f, ease(ramp(t, 0.3f, 3.0f)));
			float hp = easeOut(ramp(t, 0f, 0.5f));
			float ax = px + W * 0.17f, ay = -H * 0.05f;
			float hx = lerp(ax, px, hp), hy = lerp(ay, py, hp);
			float mixc = ramp(t, 0.8f, 1.5f); // branco-amarelo -> laranja
			float cr = 1f, cg = lerp(0.94f, 0.5f, mixc), cb = lerp(0.67f, 0.08f, mixc);
			gl.line(ax, ay, hx, hy, 18 * u, Mesh.argb(0.18f * sa, cr, cg, cb));
			gl.line(ax, ay, hx, hy, 8 * u, Mesh.argb(0.5f * sa, cr, cg, cb));
			gl.line(ax, ay, hx, hy, 2.5f * u, Mesh.argb(sa, 1f, 0.97f, 0.8f));
			star(gl, hx, hy, 28 * u + 6 * u * (float) Math.sin(t * 8), t * 3f, sa, cr, cg, cb);
		}

		// particulas a flutuar
		float pa = ramp(t, 1.2f, 1.8f) * (1 - ramp(t, 8.0f, 8.6f)) * master;
		if (pa > 0.01f) {
			for (int k = 0; k < 70; k++) {
				float x = rnd(k * 3) * W;
				float spd = 0.04f + 0.14f * rnd(k * 3 + 1);
				float y = H - ((rnd(k * 3 + 2) * H + t * spd * H) % H);
				float tw = 0.5f + 0.5f * (float) Math.sin(t * 6f + k);
				float s = (1f + 2.5f * rnd(k + 500)) * u;
				int c = Mesh.argb(0.85f * tw * pa, 1f, 0.82f, 0.35f);
				gl.rect(x - s, y - s, x + s, y + s, c);
			}
		}
		gl.draw(true);

		// ---------- emblema dourado (curvas rodadas em 3D) ----------
		float ea = ramp(t, 1.0f, 1.5f) * (1 - ramp(t, 6.2f, 7.0f)) * master;
		if (ea > 0.01f) {
			float S = t < 3.6f ? lerp(2.2f * H, 0.38f * H, easeOut(ramp(t, 1.0f, 3.2f)))
					: lerp(0.38f * H, 0.68f * H, ease(ramp(t, 3.6f, 6.0f)));
			Mesh em = new Mesh(m);
			emblem(em, W * 0.5f, H * 0.40f, S, t * 0.35f, 0.30f * (float) Math.sin(t * 1.1f), 0.18f * (float) Math.sin(t * 0.8f + 1f), ea, u);
			em.draw(false);
		}

		// ---------- a TUA personagem (skin), renderizada em 3D ----------
		if (t < 6.4f) {
			float bodyH = key(t, KT, KBODY), headTop = key(t, KT, KHEAD);
			float lit = ramp(t, 2.6f, 3.5f);
			float expo = ramp(t, 3.5f, 4.0f) * (1 - ramp(t, 5.2f, 6.0f));
			float dark = ramp(t, 5.4f, 6.2f) * 0.65f;
			float cr = lerp(lerp(0f, 1.0f, lit), 1.8f, expo) * (1 - dark) * master;
			float cg = lerp(lerp(0f, 0.78f, lit), 1.55f, expo) * (1 - dark) * master;
			float cb = lerp(lerp(0f, 0.35f, lit), 1.0f, expo) * (1 - dark) * master;
			float ang = (t < 3.9f ? 0f : 25f * (float) Math.sin((Math.min(t, 5.2f) - 3.9f) * 1.4f)) + 180f * ease(ramp(t, 5.2f, 6.2f));
			float cx = W * 0.5f + (t > 3.9f ? 0.03f * W * (float) Math.sin(t * 1.5f) : 0f);
			float cy = (headTop + bodyH * 0.5f) * H;
			drawPlayer(ctx, cx, cy, bodyH * H, ang, cr, cg, cb);
			RenderSystem.disableDepthTest();
			RenderSystem.disableCull();
		}

		// ---------- por cima de tudo: riscas de velocidade e o flash ----------
		Mesh fg = new Mesh(m);
		float la = ramp(t, 4.8f, 5.0f) * (1 - ramp(t, 5.3f, 5.6f)) * master;
		if (la > 0.01f) {
			for (int k = 0; k < 40; k++) {
				float x = W * (0.05f + 0.55f * rnd(k));
				float y0 = rnd(k + 90) * H * 0.6f, len = H * (0.25f + 0.6f * rnd(k + 50));
				fg.line(x, y0, x, y0 + len, (1f + 3.5f * rnd(k + 1)) * u, Mesh.argb(la * (0.3f + 0.7f * rnd(k + 3)), 1f, 0.78f, 0.16f));
			}
		}
		float f = ramp(t, 5.9f, 6.3f) * (1 - ramp(t, 6.3f, 7.0f));
		if (f > 0.01f) {
			star(fg, W * 0.5f, H * 0.5f, H * 0.9f * f, t * 1.2f, f, 1f, 0.86f, 0.47f);
		}
		fg.draw(true);
		if (f > 0.01f) {
			Mesh wh = new Mesh(m);
			wh.rect(-30, -30, W + 30, H + 30, Mesh.argb(f * 0.9f, 1f, 1f, 1f));
			wh.draw(false);
		}

		ms.pop();
		// deixa o estado do OpenGL como o jogo espera
		RenderSystem.enableDepthTest();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
	}

	private void play(net.minecraft.sound.SoundEvent ev, float pitch, float volume) {
		client.getSoundManager().play(PositionedSoundInstance.master(ev, pitch, volume));
	}

	/** Clarao com raios (faisca). */
	private void star(Mesh mesh, float x, float y, float r, float rot, float a, float cr, float cg, float cb) {
		if (a <= 0.01f || r < 1f) return;
		mesh.disc(x, y, r, Mesh.argb(a, cr, cg, cb), Mesh.argb(0f, cr, cg, cb));
		for (int k = 0; k < 8; k++) {
			float an = rot + k * (float) Math.PI / 4;
			float len = (k % 2 == 0 ? 1f : 0.55f) * r * 1.2f, w = k % 2 == 0 ? Math.max(1.5f, r * 0.05f) : Math.max(1f, r * 0.025f);
			mesh.line(x - (float) Math.cos(an) * len, y - (float) Math.sin(an) * len, x + (float) Math.cos(an) * len, y + (float) Math.sin(an) * len, w, Mesh.argb(a, 1f, 1f, 1f));
		}
	}

	// ---------- emblema ----------
	/** Ponto f (0..1) da curva k do emblema, em coordenadas locais. */
	private static float[] embPt(int k, float f) {
		float uu = f * 2f * (float) Math.PI, rr;
		float z = k == 0 ? 0f : (k == 1 ? 0.12f : (k == 2 ? 0.22f : (k == 3 ? -0.1f : -0.05f * (k - 3))));
		if (k == 0) rr = 0.62f + 0.20f * (float) Math.cos(6 * uu);
		else if (k == 1) rr = 0.42f + 0.14f * (float) Math.cos(8 * uu + 3.1416f);
		else if (k == 2) rr = 0.20f + 0.07f * (float) Math.cos(10 * uu);
		else if (k == 3) rr = 1.28f;
		else rr = 0.08f + 0.92f * (float) Math.pow(f, 0.8);
		float an = k >= 4 ? (k - 4) * (float) Math.PI / 3 + f * 2.2f : uu;
		return new float[]{rr * (float) Math.cos(an), rr * (float) Math.sin(an), z};
	}

	private void emblem(Mesh mesh, float cx, float cy, float S, float spin, float yaw, float pit, float a, float u) {
		float cs = (float) Math.cos(spin), ss = (float) Math.sin(spin);
		float cyw = (float) Math.cos(yaw), syw = (float) Math.sin(yaw), cp = (float) Math.cos(pit), sp = (float) Math.sin(pit);
		float w = Math.max(1.5f * u, Math.min(7f * u, S * 0.011f));
		for (int pass = 0; pass < 3; pass++) {
			for (int k = 0; k < 10; k++) {
				int n = k >= 4 ? 36 : 100;
				float cr = 1f, cg = k >= 4 ? 0.43f : 0.75f, cb = k >= 4 ? 0.04f : 0.12f;
				float aa = k == 3 ? a * 0.85f : (k >= 4 ? a * 0.7f : a);
				float ww = k == 3 ? w * 1.2f : (k >= 4 ? w * 0.8f : w);
				float px = 0, py = 0;
				for (int s = 0; s <= n; s++) {
					float[] p = embPt(k, (float) s / n);
					float x1 = p[0] * cs - p[1] * ss, y1 = p[0] * ss + p[1] * cs;
					float x2 = x1 * cyw + p[2] * syw, z2 = -x1 * syw + p[2] * cyw;
					float y3 = y1 * cp - z2 * sp, z3 = y1 * sp + z2 * cp;
					float kk = 1f / (1f + z3 * 0.9f);
					float sx = cx + x2 * S * kk, sy = cy + y3 * S * kk;
					if (s > 0) {
						if (pass == 0) mesh.line(px, py, sx, sy, Math.min(ww * 3.5f, 20f * u), Mesh.argb(aa * 0.20f, cr, cg, cb));
						else if (pass == 1) mesh.line(px, py, sx, sy, ww, Mesh.argb(aa * 0.6f, cr, cg, cb));
						else mesh.line(px, py, sx, sy, Math.max(1f * u, ww * 0.35f), Mesh.argb(aa, 1f, 0.96f, 0.78f));
					}
					px = sx;
					py = sy;
				}
			}
		}
	}

	// ---------- a personagem: o jogador local com a skin dele ----------
	private void drawPlayer(DrawContext ctx, float cx, float cy, float bodyPx, float yawDeg, float r, float g, float b) {
		ClientPlayerEntity p = client.player;
		if (p == null) return;
		float size = bodyPx / p.getHeight(); // pixeis por bloco

		// guarda a rotacao real do jogador e poe-no virado para a camara
		float oBody = p.bodyYaw, oPrevBody = p.prevBodyYaw, oYaw = p.getYaw(), oPrevYaw = p.prevYaw;
		float oPitch = p.getPitch(), oPrevPitch = p.prevPitch, oHead = p.headYaw, oPrevHead = p.prevHeadYaw;
		float face = 180f + yawDeg;
		p.bodyYaw = face;
		p.prevBodyYaw = face;
		p.setYaw(face);
		p.prevYaw = face;
		p.setPitch(0f);
		p.prevPitch = 0f;
		p.headYaw = face;
		p.prevHeadYaw = face;

		MatrixStack ms = ctx.getMatrices();
		ms.push();
		ms.translate(cx, cy, 0f);
		ms.scale(size, size, -size);
		ms.translate(0f, p.getHeight() / 2f, 0f);
		ms.multiply(new Quaternionf().rotateZ((float) Math.PI));

		RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, MinecraftClient.IS_SYSTEM_MAC);
		RenderSystem.enableDepthTest();
		DiffuseLighting.enableGuiDepthLighting();
		RenderSystem.setShaderColor(r, g, b, 1f); // tinge a skin: preto = silhueta, dourado = iluminada
		EntityRenderDispatcher d = client.getEntityRenderDispatcher();
		d.setRenderShadows(false);
		try {
			d.render(p, 0.0, 0.0, 0.0, 0.0f, 1.0f, ms, ctx.getVertexConsumers(), 15728880);
			ctx.draw();
		} finally {
			RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
			d.setRenderShadows(true);
			ms.pop();
			p.bodyYaw = oBody;
			p.prevBodyYaw = oPrevBody;
			p.setYaw(oYaw);
			p.prevYaw = oPrevYaw;
			p.setPitch(oPitch);
			p.prevPitch = oPrevPitch;
			p.headYaw = oHead;
			p.prevHeadYaw = oPrevHead;
		}
	}
}
