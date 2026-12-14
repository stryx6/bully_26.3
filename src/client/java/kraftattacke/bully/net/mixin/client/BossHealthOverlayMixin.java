package kraftattacke.bully.net.mixin.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.BossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws Vaelith's winged boss bar (textures/gui/boss_bar/vaelith) instead of the vanilla one:
 * a slim 232x38 gold frame with the name (1.25x) in its top plate, a 182x5 bar whose fill changes per phase and phase gems below.
 */
@Mixin(targets = "net.minecraft.client.gui.components.BossHealthOverlay")
public abstract class BossHealthOverlayMixin {
	private static final String BASE = "textures/gui/boss_bar/vaelith/";
	private static final String SERAPH_KEY = "entity.bully.vaelith";
	private static final int FRAME_W = 240, FRAME_H = 40, BAR_W = 182, BAR_H = 5;
	private static final int BAR_X = 29, BAR_Y = 25, FRAME_DY = -11;
	private static final float NAME_CY = 10.5F, NAME_SCALE = 1.25F; // centre row of the name plate
	private static final int NAME_COLOR = 0xFFFFE9B0;
	private static final long TRAIL_HOLD_MS = 600;
	private static final double TRAIL_SPEED = 0.35;
	private static final Map<UUID, double[]> TRAILS = new HashMap<>(); // shortcut: entries are never removed, one per boss bar seen this session (tiny)

	@Inject(method = "extractBar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IILnet/minecraft/world/BossEvent;)V", at = @At("HEAD"), cancellable = true)
	private void bully$seraphBar(GuiGraphicsExtractor g, int x, int y, BossEvent event, CallbackInfo ci) {
		if (!isSeraph(event.getName())) {
			return;
		}
		int cx = x + 91; // vanilla bar is 182 wide and starts at x
		int fx = cx - FRAME_W / 2, fy = y + FRAME_DY;
		int phase = event.getColor() == BossEvent.BossBarColor.WHITE ? 1 : event.getColor() == BossEvent.BossBarColor.YELLOW ? 2 : 3; // the boss sets the colour per phase
		g.blit(RenderPipelines.GUI_TEXTURED, tex("boss_track.png"), fx + BAR_X, fy + BAR_Y, 0.0F, 0.0F, BAR_W, BAR_H, BAR_W, BAR_H);
		float p = event.getProgress();
		int w = Math.round(BAR_W * p);
		int tw = Math.round(BAR_W * bully$trail(event, p));
		if (tw > w) {
			g.blit(RenderPipelines.GUI_TEXTURED, tex("boss_trail.png"), fx + BAR_X + w, fy + BAR_Y, w, 0.0F, tw - w, BAR_H, BAR_W, BAR_H);
		}
		if (w > 0) {
			g.blit(RenderPipelines.GUI_TEXTURED, tex("boss_fill_p" + phase + ".png"), fx + BAR_X, fy + BAR_Y, 0.0F, 0.0F, w, BAR_H, BAR_W, BAR_H);
		}
		g.blit(RenderPipelines.GUI_TEXTURED, tex("boss_frame_p" + phase + ".png"), fx, fy, 0.0F, 0.0F, FRAME_W, FRAME_H, FRAME_W, FRAME_H);
		Font font = Minecraft.getInstance().font;
		Component name = Component.translatable("bossbar.bully.vaelith");
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(cx, fy + NAME_CY);
		pose.scale(NAME_SCALE, NAME_SCALE);
		g.text(font, name, -font.width(name) / 2, -4, NAME_COLOR);
		pose.popMatrix();
		ci.cancel();
	}

	/** The name sits inside the frame's plate, so the vanilla name line above the bar is skipped. */
	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
	private void bully$skipSeraphName(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int color) {
		if (!isSeraph(text)) {
			g.text(font, text, x, y, color);
		}
	}

	/**
	 * Damage trail like Cataclysm: after a hit the lost piece stays visible for TRAIL_HOLD_MS, then shrinks at TRAIL_SPEED bars per second.
	 * State per bar: {trail, last progress, hold until (ms), last frame (ms)}.
	 */
	private static float bully$trail(BossEvent event, float p) {
		long now = Util.getMillis();
		double[] st = TRAILS.computeIfAbsent(event.getId(), id -> new double[] { p, p, 0, now });
		if (p < st[1]) {
			st[2] = now + TRAIL_HOLD_MS;
		}
		if (p >= st[0]) {
			st[0] = p; // healed or first frame: no trail
		} else if (now > st[2]) {
			st[0] = Math.max(p, st[0] - TRAIL_SPEED * (now - st[3]) / 1000.0);
		}
		st[1] = p;
		st[3] = now;
		return (float) st[0];
	}

	private static boolean isSeraph(Component c) {
		return c.getContents() instanceof TranslatableContents tc && tc.getKey().equals(SERAPH_KEY);
	}

	private static Identifier tex(String name) {
		return Identifier.fromNamespaceAndPath("bully", BASE + name);
	}
}
