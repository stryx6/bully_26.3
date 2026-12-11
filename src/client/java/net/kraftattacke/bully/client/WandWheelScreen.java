package net.kraftattacke.bully.client;

import java.util.List;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.kraftattacke.bully.item.MagicWandItem;
import net.kraftattacke.bully.network.WandModePayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Spell wheel: opens while the wheel key (Alt) is held, mouse over a segment selects it, releasing the key confirms. */
public final class WandWheelScreen extends Screen {
	private static final int HEX = 38; // circumradius of one honeycomb cell
	private static final int GAP = 3;

	private final KeyMapping key;
	private final List<String> ids;
	private int selected;

	public WandWheelScreen(KeyMapping key, List<String> ids, String currentId) {
		super(Component.translatable("gui.bully.wand_wheel.title"));
		this.key = key;
		this.ids = ids;
		this.selected = Math.max(0, ids.indexOf(currentId));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Honeycomb slot of spell i: pointy-top cells around the middle one; three spells take every other slot. */
	private double angleOf(int i) {
		int step = ids.size() <= 3 ? 2 : 1;
		return Math.toRadians(-60.0 + 60.0 * step * i);
	}

	private double spacing() {
		return Math.sqrt(3.0) * HEX + GAP;
	}

	private void updateSelection(double mouseX, double mouseY) {
		double dx = mouseX - width / 2.0;
		double dy = mouseY - height / 2.0;
		if (dx * dx + dy * dy < 14 * 14) {
			return; // the middle cell keeps the current choice
		}
		double best = Double.MAX_VALUE;
		for (int i = 0; i < ids.size(); i++) {
			double ex = Math.cos(angleOf(i)) * spacing() - dx;
			double ey = Math.sin(angleOf(i)) * spacing() - dy;
			double d = ex * ex + ey * ey;
			if (d < best) {
				best = d;
				selected = i;
			}
		}
	}

	/** Filled pointy-top hexagon drawn as horizontal strips. */
	private static void hex(GuiGraphicsExtractor graphics, int cx, int cy, int r, int color) {
		for (int dy = -r; dy <= r; dy++) {
			double half = Math.abs(dy) <= r / 2.0 ? Math.sqrt(3.0) / 2.0 * r : Math.sqrt(3.0) * (r - Math.abs(dy));
			graphics.fill(cx - (int) Math.round(half), cy + dy, cx + (int) Math.round(half), cy + dy + 1, color);
		}
	}

	/** Spell name inside a cell, one word per line so even the longest name fits the honeycomb. */
	private void drawName(GuiGraphicsExtractor graphics, Component name, int x, int y, int color) {
		String[] words = name.getString().split(" ");
		for (int i = 0; i < words.length; i++) {
			graphics.text(font, words[i], x - font.width(words[i]) / 2, y + i * 10, color);
		}
	}

	private void confirm() {
		String id = ids.get(selected);
		if (!id.equals(MagicWandItem.getModeId(minecraft.player.getMainHandItem().getItem() instanceof MagicWandItem ? minecraft.player.getMainHandItem() : minecraft.player.getOffhandItem()))) {
			ClientPlayNetworking.send(new WandModePayload(id));
		}
		onClose();
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (key.matches(event)) {
			confirm();
			return true;
		}
		return super.keyReleased(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		confirm();
		return true;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		updateSelection(mouseX, mouseY);
		int cx = width / 2;
		int cy = height / 2;
		Component name = Component.translatable(MagicWandItem.modeTranslationKey(ids.get(selected)));
		// middle cell with the chosen spell name
		hex(graphics, cx, cy, HEX + 2, 0xFF6A6A6A);
		hex(graphics, cx, cy, HEX, 0xFF2A2A2A);
		drawName(graphics, name, cx, cy - 8, 0xFFFFFFFF);
		for (int i = 0; i < ids.size(); i++) {
			int x = cx + (int) Math.round(Math.cos(angleOf(i)) * spacing());
			int y = cy + (int) Math.round(Math.sin(angleOf(i)) * spacing());
			int color = 0xFF000000 | MagicWandItem.modeColor(ids.get(i));
			boolean on = i == selected;
			hex(graphics, x, y, HEX + 2, on ? 0xFFFFFFFF : 0xFF6A6A6A);
			hex(graphics, x, y, HEX, on ? ((color >> 1 & 0x7F7F7F) | 0xFF000000) + 0x00202020 : 0xFF2A2A2A);
			graphics.blit(net.minecraft.resources.Identifier.fromNamespaceAndPath("bully", "textures/gui/wand_icon_" + ids.get(i) + ".png"), x - 12, y - 27, x + 12, y - 3, 0.0F, 1.0F, 0.0F, 1.0F);
			drawName(graphics, Component.translatable(MagicWandItem.modeTranslationKey(ids.get(i))), x, y + 1, 0xFFFFFFFF);
		}
	}
}
