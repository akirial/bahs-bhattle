package dev.pointless.perftweaks.client;

import dev.pointless.perftweaks.Net;
import dev.pointless.perftweaks.ShoeType;
import dev.pointless.perftweaks.Shoes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.Random;

/** The lung meter, the "Press E" prompt, the blue screen when out of air, and the shoe icon. */
public final class LungHud {
	private static final String[] LUNG = {
			"....#....",
			"....#....",
			".##.#.##.",
			"####.####",
			"####.####",
			"####.####",
			"####.####",
			".###.###.",
			"..#...#..",
	};
	private static final int FULL = 0xFFFF8FA3;
	private static final int FULL_DARK = 0xFFD4566F;
	private static final int EMPTY = 0xFF3A3138;
	private static final int OUTLINE = 0xFF2A0F16;
	private static final Random SHAKE = new Random();

	private LungHud() {
	}

	/** Screen tint, drawn under everything else on the HUD. */
	public static void overlay(GuiGraphicsExtractor g) {
		Net.State s = ClientState.state();
		if (!ClientState.running() || !s.has(Net.State.SUFFOCATING)) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		float f = Math.clamp(s.suffocation(), 0f, 1f);
		int alpha = (int) (40 + 150 * f);
		g.fill(0, 0, w, h, (alpha / 3) << 24 | 0x0A1A60);
		int edge = (int) (30 + 60 * f);
		int c = alpha << 24 | 0x050B30;
		g.fillGradient(0, 0, w, edge, c, 0x00050B30);
		g.fillGradient(0, h - edge, w, h, 0x00050B30, c);
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null) {
			return;
		}
		Net.State s = ClientState.state();
		int w = g.guiWidth();
		int h = g.guiHeight();

		if (ClientState.running()) {
			if (!s.has(Net.State.UNDERWATER) && !player.isCreative() && !player.isSpectator()) {
				drawLungs(g, w, h, s);
			}
			if ((s.lung() < 0.35f || s.has(Net.State.SUFFOCATING)) && !s.has(Net.State.UNDERWATER) && !s.has(Net.State.FAINTED)) {
				drawPrompt(g, mc.font, w, h, s);
			}
		}
		if (ClientState.stage() >= 1) {
			drawShoe(g, mc, w, h, s);
		}
	}

	private static void drawLungs(GuiGraphicsExtractor g, int w, int h, Net.State s) {
		float lung = Math.clamp(s.lung(), 0f, 1f);
		int right = w / 2 + 91;
		int y = h - 49;
		boolean low = lung < 0.3f;
		long tick = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime();
		for (int i = 0; i < 10; i++) {
			int x = right - i * 8 - 9;
			int dy = low && SHAKE.nextInt(3) == 0 ? SHAKE.nextInt(3) - 1 : 0;
			// Each icon is 10% of a breath. Fill from the bottom.
			float fill = Math.clamp(lung * 10f - i, 0f, 1f);
			// Breathing in makes the icons bounce once.
			float bounce = s.lung() > 0.97f ? Mth.sin((tick % 20) / 20f * Mth.PI) : 0;
			drawLung(g, x, y + dy - (int) (bounce * (i % 2 == 0 ? 1 : 0)), fill);
		}
	}

	private static void drawLung(GuiGraphicsExtractor g, int x, int y, float fill) {
		int filledFromRow = Math.round(9 - fill * 9);
		for (int row = 0; row < 9; row++) {
			String line = LUNG[row];
			for (int col = 0; col < 9; col++) {
				if (line.charAt(col) != '#') {
					continue;
				}
				boolean edge = isEdge(row, col);
				int color;
				if (row >= filledFromRow && fill > 0) {
					color = edge ? FULL_DARK : FULL;
				} else {
					color = edge ? OUTLINE : EMPTY;
				}
				g.fill(x + col, y + row, x + col + 1, y + row + 1, color);
			}
		}
	}

	private static boolean isEdge(int row, int col) {
		return at(row - 1, col) || at(row + 1, col) || at(row, col - 1) || at(row, col + 1);
	}

	private static boolean at(int row, int col) {
		return row < 0 || row > 8 || col < 0 || col > 8 || LUNG[row].charAt(col) != '#';
	}

	private static void drawPrompt(GuiGraphicsExtractor g, Font font, int w, int h, Net.State s) {
		long ms = System.currentTimeMillis();
		boolean urgent = s.has(Net.State.SUFFOCATING);
		float pulse = 1f + (urgent ? 0.18f : 0.08f) * Mth.sin(ms / (urgent ? 70f : 160f));
		Component before = Component.translatable("perftweaks.hud.press");
		Component after = Component.translatable("perftweaks.hud.to_breathe");
		int bw = font.width(before);
		int aw = font.width(after);
		int key = 13;
		int total = bw + 4 + key + 4 + aw;
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(w / 2f, h / 2f + 34);
		pose.scale(2f * pulse, 2f * pulse);
		int x = -total / 2;
		int textColor = urgent ? 0xFFFF5555 : 0xFFFFFFFF;
		g.text(font, before, x, -4, textColor, true);
		int kx = x + bw + 4;
		// A little keyboard key with E on it.
		g.fill(kx, -7, kx + key, -7 + key + 1, 0xFF1C1C1C);
		g.fill(kx + 1, -6, kx + key - 1, -7 + key - 1, 0xFFE8E8E8);
		g.fill(kx + 1, -7 + key - 1, kx + key - 1, -7 + key, 0xFF8A8A8A);
		g.text(font, "E", kx + 4, -4, 0xFF1C1C1C, false);
		g.text(font, after, kx + key + 4, -4, textColor, true);
		pose.popMatrix();
	}

	private static void drawShoe(GuiGraphicsExtractor g, Minecraft mc, int w, int h, Net.State s) {
		ShoeType type = ClientVisuals.shoe(mc.player.getId());
		if (type == null) {
			return;
		}
		boolean untied = s.has(Net.State.UNTIED);
		int x = w / 2 + 91 + 6;
		int y = h - 19;
		long ms = System.currentTimeMillis();
		if (untied) {
			x += (int) (Mth.sin(ms / 40f) * 1.5f);
			boolean blink = (ms / 300) % 2 == 0;
			g.fill(x - 2, y - 2, x + 18, y + 18, blink ? 0xAAE02020 : 0x66E02020);
		}
		ItemStack stack = Shoes.stack(type);
		g.item(stack, x, y);
		if (untied) {
			g.text(mc.font, "!", x + 13, y - 3, 0xFFFFFF55, true);
			if (s.tie() > 0f) {
				int bar = (int) (18 * Math.clamp(s.tie(), 0f, 1f));
				g.fill(x - 1, y + 18, x + 17, y + 21, 0xFF202020);
				g.fill(x - 1, y + 18, x - 1 + bar, y + 21, 0xFF55FF55);
			}
		}
	}
}
