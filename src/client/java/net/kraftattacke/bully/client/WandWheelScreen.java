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
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * Spell wheel: a hexagram seal. Basic spells sit on one triangle, the advanced ones on the other (sealed until the wand is ascended).
 * Opens while the wheel key (Alt) is held, the mouse picks the nearest point, releasing the key confirms.
 */
public final class WandWheelScreen extends Screen {
	/** Spell ids clockwise from the top; every point has its opposite on the other triangle (fire-storm, ice-shadow, bloom-hole). */
	private static final String[] POINTS = {"red", "purple", "blue", "yellow", "green", "black"};
	private static final int RADIUS = 66;
	private static final int ICON = 28;
	private static final int NODE = 19;
	private static final int INNER = 29; // text has to stay inside this circle
	private static final int GOLD = 0xFFD9A93A;
	private static final int GOLD_DIM = 0xFF8A6A22;
	private static final int LOCKED_LINE = 0xFF3C3C46;

	private final KeyMapping key;
	private final List<String> ids;
	private final boolean showAdvanced;
	private String selectedId;
	private boolean pinned; // set by select(): the mouse no longer changes the choice

	public WandWheelScreen(KeyMapping key, List<String> ids, String currentId) {
		super(Component.translatable("gui.bully.wand_wheel.title"));
		this.key = key;
		this.ids = ids;
		this.showAdvanced = MagicWandItem.enhancedSpells();
		this.selectedId = ids.contains(currentId) ? currentId : ids.get(0);
	}

	/** Test hook: shows the wheel with a given spell highlighted. */
	public void select(String id) {
		if (ids.contains(id)) {
			selectedId = id;
			pinned = true;
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static double angleOf(int point) {
		return Math.toRadians(-90.0 + 60.0 * point);
	}

	private int pointX(int point) {
		return width / 2 + (int) Math.round(Math.cos(angleOf(point)) * RADIUS);
	}

	private int pointY(int point) {
		return height / 2 + (int) Math.round(Math.sin(angleOf(point)) * RADIUS);
	}

	private boolean shown(int point) {
		return showAdvanced || point % 2 == 0;
	}

	private void updateSelection(double mouseX, double mouseY) {
		double dx = mouseX - width / 2.0;
		double dy = mouseY - height / 2.0;
		if (pinned || dx * dx + dy * dy < 14 * 14) {
			return; // the middle keeps the current choice
		}
		double best = Double.MAX_VALUE;
		for (int i = 0; i < POINTS.length; i++) {
			if (!shown(i) || !ids.contains(POINTS[i])) {
				continue;
			}
			double ex = pointX(i) - width / 2.0 - dx;
			double ey = pointY(i) - height / 2.0 - dy;
			double d = ex * ex + ey * ey;
			if (d < best) {
				best = d;
				selectedId = POINTS[i];
			}
		}
	}

	private static void dot(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
		graphics.fill(x - size / 2, y - size / 2, x - size / 2 + size, y - size / 2 + size, color);
	}

	/** Straight line made of small squares; dashed when dash is above zero. */
	private static void line(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color, int dash) {
		double len = Math.hypot(x1 - x0, y1 - y0);
		int steps = (int) Math.ceil(len);
		for (int i = 0; i <= steps; i++) {
			if (dash > 0 && (i / dash) % 2 == 1) {
				continue;
			}
			double t = steps == 0 ? 0 : (double) i / steps;
			dot(graphics, (int) Math.round(x0 + (x1 - x0) * t), (int) Math.round(y0 + (y1 - y0) * t), 2, color);
		}
	}

	private static void circle(GuiGraphicsExtractor graphics, int cx, int cy, double r, int color) {
		int steps = (int) (r * 6);
		for (int i = 0; i < steps; i++) {
			double a = Math.PI * 2 * i / steps;
			dot(graphics, cx + (int) Math.round(Math.cos(a) * r), cy + (int) Math.round(Math.sin(a) * r), 1, color);
		}
	}

	/** Filled disc drawn as horizontal strips. */
	private static void disc(GuiGraphicsExtractor graphics, int cx, int cy, int r, int color) {
		for (int dy = -r; dy <= r; dy++) {
			int half = (int) Math.round(Math.sqrt((double) r * r - (double) dy * dy));
			graphics.fill(cx - half, cy + dy, cx + half, cy + dy + 1, color);
		}
	}

	private static int withAlpha(int rgb, int alpha) {
		return (alpha << 24) | (rgb & 0xFFFFFF);
	}

	private static void triangle(GuiGraphicsExtractor graphics, int[] xs, int[] ys, int a, int b, int c, int color, int dash) {
		int[] p = {a, b, c};
		for (int i = 0; i < 3; i++) {
			int from = p[i];
			int to = p[(i + 1) % 3];
			line(graphics, xs[from], ys[from], xs[to], ys[to], color, dash);
		}
	}

	private static void padlock(GuiGraphicsExtractor graphics, int cx, int cy) {
		graphics.fill(cx - 5, cy - 1, cx + 5, cy + 6, 0xFF1A1A20);
		graphics.fill(cx - 4, cy, cx + 4, cy + 5, 0xFFB8B8C4);
		graphics.fill(cx - 3, cy - 6, cx - 1, cy, 0xFFB8B8C4);
		graphics.fill(cx + 1, cy - 6, cx + 3, cy, 0xFFB8B8C4);
		graphics.fill(cx - 3, cy - 7, cx + 3, cy - 5, 0xFFB8B8C4);
		graphics.fill(cx - 1, cy + 1, cx + 1, cy + 4, 0xFF1A1A20);
	}

	/**
	 * Spell name in the middle of the seal: at most two lines, shrunk until the whole block sits inside the inner circle.
	 * Words are never broken; the text shrinks instead.
	 */
	private void drawName(GuiGraphicsExtractor graphics, Component name, int cx, int cy, int color) {
		String text = name.getString();
		int lineHeight = font.lineHeight;
		for (float scale = 1.0F; scale >= 0.1F; scale -= 0.05F) {
			int wrapWidth = (int) (2 * INNER * 0.9F / scale);
			boolean wordsFit = true;
			for (String word : text.split(" ")) {
				wordsFit &= font.width(word) <= wrapWidth;
			}
			List<FormattedCharSequence> lines = font.split(name, wrapWidth);
			if (!wordsFit || lines.isEmpty() || lines.size() > 2) {
				continue;
			}
			int widest = 0;
			for (FormattedCharSequence line : lines) {
				widest = Math.max(widest, font.width(line));
			}
			double halfW = widest * scale / 2.0;
			double halfH = lines.size() * lineHeight * scale / 2.0;
			if (halfW * halfW + halfH * halfH > (double) INNER * INNER) {
				continue;
			}
			graphics.pose().pushMatrix();
			graphics.pose().translate(cx, cy);
			graphics.pose().scale(scale, scale);
			for (int i = 0; i < lines.size(); i++) {
				FormattedCharSequence line = lines.get(i);
				graphics.text(font, line, -font.width(line) / 2, Math.round(-lines.size() * lineHeight / 2.0F + i * lineHeight), color);
			}
			graphics.pose().popMatrix();
			return;
		}
	}

	private void confirm() {
		if (!ids.contains(selectedId)) {
			onClose();
			return;
		}
		var held = minecraft.player.getMainHandItem().getItem() instanceof MagicWandItem ? minecraft.player.getMainHandItem() : minecraft.player.getOffhandItem();
		if (!selectedId.equals(MagicWandItem.getModeId(held))) {
			ClientPlayNetworking.send(new WandModePayload(selectedId));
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
		double time = (minecraft.level != null ? minecraft.level.getGameTime() : 0) + delta;
		double pulse = 0.5 + 0.5 * Math.sin(time * 0.12);
		int[] xs = new int[6];
		int[] ys = new int[6];
		for (int i = 0; i < 6; i++) {
			xs[i] = pointX(i);
			ys[i] = pointY(i);
		}

		// backdrop and the two outer rings, with runes turning slowly
		disc(graphics, cx, cy, RADIUS + NODE + 6, 0x99000000);
		circle(graphics, cx, cy, RADIUS + NODE + 4, GOLD_DIM);
		circle(graphics, cx, cy, RADIUS + NODE - 2, GOLD_DIM);
		for (int i = 0; i < 36; i++) {
			double a = Math.PI * 2 * i / 36 + time * 0.01;
			int len = i % 3 == 0 ? 3 : 1;
			double r = RADIUS + NODE + 1;
			dot(graphics, cx + (int) Math.round(Math.cos(a) * r), cy + (int) Math.round(Math.sin(a) * r), len, i % 3 == 0 ? GOLD : GOLD_DIM);
		}

		// hexagram: basic triangle (points 0, 2, 4) and advanced triangle (points 1, 3, 5)
		int lineColor = withAlpha(0xFFD9A93A, 170 + (int) (pulse * 85));
		triangle(graphics, xs, ys, 0, 2, 4, lineColor, 0);
		if (showAdvanced) {
			boolean open = ids.contains("yellow");
			triangle(graphics, xs, ys, 1, 3, 5, open ? lineColor : LOCKED_LINE, open ? 0 : 3);
		}
		circle(graphics, cx, cy, INNER + 2, GOLD);
		disc(graphics, cx, cy, INNER, 0xFF14110C);

		for (int i = 0; i < 6; i++) {
			if (!shown(i)) {
				continue;
			}
			String id = POINTS[i];
			boolean open = ids.contains(id);
			boolean on = id.equals(selectedId);
			int rgb = MagicWandItem.modeColor(id);
			if (on) {
				int glow = NODE + 2 + (int) Math.round(pulse * 3);
				for (int g = 0; g < 4; g++) {
					disc(graphics, xs[i], ys[i], glow + (3 - g) * 2, withAlpha(rgb == 0x0A0710 ? 0xB8B8C8 : rgb, 36 + g * 18));
				}
			}
			disc(graphics, xs[i], ys[i], NODE, open ? (on ? 0xFF2A2418 : 0xFF181510) : 0xFF0C0C10);
			circle(graphics, xs[i], ys[i], NODE, open ? (on ? 0xFFFFFFFF : GOLD) : LOCKED_LINE);
			graphics.blit(Identifier.fromNamespaceAndPath("bully", "textures/gui/wand_icon_" + id + ".png"), xs[i] - ICON / 2, ys[i] - ICON / 2, xs[i] + ICON / 2, ys[i] + ICON / 2, 0.0F, 1.0F, 0.0F, 1.0F);
			if (!open) {
				disc(graphics, xs[i], ys[i], NODE - 1, 0xC00A0A0E);
				padlock(graphics, xs[i], ys[i] - 1);
			}
		}

		Component name = Component.translatable(MagicWandItem.modeTranslationKey(selectedId));
		drawName(graphics, name, cx, cy, 0xFFFFFFFF);
	}
}
