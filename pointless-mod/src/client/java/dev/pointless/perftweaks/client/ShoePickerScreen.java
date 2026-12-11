package dev.pointless.perftweaks.client;

import dev.pointless.perftweaks.Net;
import dev.pointless.perftweaks.ShoeType;
import dev.pointless.perftweaks.Shoes;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fStack;

/** The start menu: pick your shoes. Rare pairs are shown but locked until a mob drops them. */
public class ShoePickerScreen extends Screen {
	private static final int COLS = 4;
	private static final int ROWS = 3;
	private static final int GAP = 4;

	private final Net.OpenShoePicker data;
	private int selected;
	private int hovered = -1;
	private boolean sent;
	private long openedAt;

	private int previewX;
	private int previewY;
	private int previewW;
	private int previewH;
	private int gridX;
	private int gridY;
	private int cardW;
	private int cardH;

	public ShoePickerScreen(Net.OpenShoePicker data) {
		super(Component.translatable("perftweaks.picker.title"));
		this.data = data;
		this.selected = data.current();
	}

	@Override
	protected void init() {
		openedAt = System.currentTimeMillis();
		previewW = Math.clamp(width / 4, 80, 130);
		cardW = Math.clamp((width - previewW - 30) / COLS - GAP, 54, 84);
		cardH = Math.clamp((height - 96) / ROWS - GAP, 42, 64);
		int totalW = previewW + 12 + COLS * (cardW + GAP) - GAP;
		previewX = (width - totalW) / 2;
		gridX = previewX + previewW + 12;
		gridY = 40;
		previewY = gridY;
		previewH = ROWS * (cardH + GAP) - GAP;
		ClientVisuals.previewEntity = minecraft.player != null ? minecraft.player.getId() : -1;
		ClientVisuals.previewShoe = selected;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		g.fillGradient(0, 0, width, height, 0xE0101828, 0xF0201030);
		// Little diagonal stripes so it looks like a shoe shop floor.
		long t = (System.currentTimeMillis() - openedAt) / 60;
		for (int i = -height; i < width; i += 24) {
			int x = (int) (i + t % 24);
			for (int y = 0; y < height; y += 2) {
				g.fill(x + y / 2, y, x + y / 2 + 6, y + 2, 0x0CFFFFFF);
			}
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		int mouseX = g.mouseX();
		int mouseY = g.mouseY();
		hovered = cardAt(mouseX, mouseY);
		ClientVisuals.previewShoe = hovered >= 0 ? hovered : selected;

		// Title, bouncing a little.
		Matrix3x2fStack pose = g.pose();
		long ms = System.currentTimeMillis();
		pose.pushMatrix();
		pose.translate(width / 2f, 16 + Mth.sin(ms / 300f) * 1.5f);
		pose.scale(2f, 2f);
		g.centeredText(font, title.copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), 0, -4, 0xFFFFFFFF);
		pose.popMatrix();
		g.centeredText(font, Component.translatable("perftweaks.picker.subtitle").withStyle(ChatFormatting.GRAY), width / 2, 28, 0xFFFFFFFF);

		// Preview of you in the shoes.
		g.fill(previewX - 1, previewY - 1, previewX + previewW + 1, previewY + previewH + 1, 0xFF000000);
		g.fillGradient(previewX, previewY, previewX + previewW, previewY + previewH, 0xFF2B3A55, 0xFF141A28);
		// A spotlight on the floor.
		g.fill(previewX + previewW / 2 - 24, previewY + previewH - 14, previewX + previewW / 2 + 24, previewY + previewH - 8, 0x40FFFFFF);
		if (minecraft.player != null) {
			int size = (int) (previewH * 0.42f);
			EntityPortraitWidget.extractEntityInInventoryFollowsMouse(g, previewX, previewY, previewX + previewW, previewY + previewH - 6,
					size, 0.0625f, minecraft.player);
		}

		for (int i = 0; i < ShoeType.values().length; i++) {
			drawCard(g, i, ms);
		}

		// Description of the hovered (or chosen) pair.
		ShoeType shown = ShoeType.byOrdinal(hovered >= 0 ? hovered : selected);
		if (shown != null) {
			int y = gridY + ROWS * (cardH + GAP) + 4;
			Component name = Component.translatable(shown.nameKey()).withStyle(shown.tier.color, ChatFormatting.BOLD);
			Component tier = Component.translatable(shown.tier.key()).withStyle(shown.tier.color);
			g.text(font, Component.empty().append(name).append("  ").append(tier), gridX, y, 0xFFFFFFFF, true);
			g.text(font, Component.translatable(shown.traitKey()).withStyle(ChatFormatting.GRAY), gridX, y + 11, 0xFFFFFFFF, true);
			Component action = data.isUnlocked(shown)
					? Component.translatable("perftweaks.picker.click").withStyle(ChatFormatting.GREEN)
					: Component.translatable("perftweaks.picker.locked").withStyle(ChatFormatting.RED);
			g.text(font, Shoes.statsLine(shown).withStyle(ChatFormatting.DARK_GRAY).append("   ").append(action), gridX, y + 22, 0xFFFFFFFF, true);
		}
	}

	private void drawCard(GuiGraphicsExtractor g, int i, long ms) {
		ShoeType type = ShoeType.values()[i];
		int col = i % COLS;
		int row = i / COLS;
		int x = gridX + col * (cardW + GAP);
		int y = gridY + row * (cardH + GAP);
		boolean unlocked = data.isUnlocked(type);
		boolean isHovered = i == hovered;
		boolean isSelected = i == selected;
		int border = unlocked ? type.tier.argb : 0xFF4A4A4A;
		if (isSelected) {
			border = 0xFFFFFFFF;
		}
		if (isHovered) {
			y -= 2;
		}
		// Border, then the card.
		g.fill(x - 1, y - 1, x + cardW + 1, y + cardH + 1, border);
		int top = unlocked ? darken(type.tier.argb, 0.35f) : 0xFF262626;
		g.fillGradient(x, y, x + cardW, y + cardH, top, 0xFF101010);
		if (isSelected) {
			g.fill(x, y, x + cardW, y + 2, 0xFFFFFFFF);
		}

		// The shoe icon, big, wiggling when hovered.
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x + cardW / 2f, y + cardH / 2f - 5);
		float scale = isHovered ? 2.4f : 2f;
		if (isHovered) {
			pose.rotate(Mth.sin(ms / 120f) * 0.12f);
		}
		pose.scale(scale, scale);
		g.item(Shoes.stack(type), -8, -8);
		pose.popMatrix();

		Component name = Component.translatable(type.nameKey());
		int color = unlocked ? 0xFFFFFFFF : 0xFF8A8A8A;
		// Long names shrink to fit the card instead of getting cut off.
		float fit = Math.min(1f, (cardW - 6) / (float) Math.max(1, font.width(name)));
		pose.pushMatrix();
		pose.translate(x + cardW / 2f, y + cardH - 11 + (1f - fit) * 4f);
		pose.scale(fit, fit);
		g.centeredText(font, name, 0, 0, color);
		pose.popMatrix();

		if (!unlocked) {
			// Locked: dark glass and a padlock.
			g.fill(x, y, x + cardW, y + cardH, 0x99000000);
			int lx = x + cardW - 11;
			int ly = y + 3;
			g.fill(lx + 2, ly, lx + 6, ly + 1, 0xFFB0B0B0);
			g.fill(lx + 1, ly + 1, lx + 2, ly + 4, 0xFFB0B0B0);
			g.fill(lx + 6, ly + 1, lx + 7, ly + 4, 0xFFB0B0B0);
			g.fill(lx, ly + 4, lx + 8, ly + 10, 0xFFD8A830);
			g.fill(lx + 3, ly + 6, lx + 5, ly + 8, 0xFF5A3A00);
			g.text(font, Component.translatable(type.tier.key()).withStyle(type.tier.color), x + 3, y + 3, 0xFFFFFFFF, true);
		}
	}

	private static int darken(int argb, float f) {
		int r = (int) (((argb >> 16) & 0xFF) * f);
		int gg = (int) (((argb >> 8) & 0xFF) * f);
		int b = (int) ((argb & 0xFF) * f);
		return 0xFF000000 | r << 16 | gg << 8 | b;
	}

	private int cardAt(double mx, double my) {
		for (int i = 0; i < ShoeType.values().length; i++) {
			int x = gridX + (i % COLS) * (cardW + GAP);
			int y = gridY + (i / COLS) * (cardH + GAP);
			if (mx >= x && mx < x + cardW && my >= y && my < y + cardH) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int i = cardAt(event.x(), event.y());
		if (i >= 0) {
			ShoeType type = ShoeType.values()[i];
			if (data.isUnlocked(type)) {
				selected = i;
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ARMOR_EQUIP_LEATHER, 1f, 1f));
				send(i);
				minecraft.gui.setScreen(null);
			} else {
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 0.5f, 0.6f));
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void send(int shoe) {
		if (!sent && ClientPlayNetworking.canSend(Net.PickShoe.TYPE)) {
			sent = true;
			ClientPlayNetworking.send(new Net.PickShoe(shoe));
		}
	}

	@Override
	public void removed() {
		send(-1);
		ClientVisuals.previewEntity = -1;
		ClientVisuals.previewShoe = -1;
		super.removed();
	}
}
