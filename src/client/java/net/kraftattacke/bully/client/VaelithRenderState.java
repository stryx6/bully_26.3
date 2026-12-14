package net.kraftattacke.bully.client;

import java.util.HashMap;
import java.util.Map;
import net.kraftattacke.bullyanim.AnimBlender;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** Render state of the Fallen Seraph (vanilla model, see VaelithModel). */
public class VaelithRenderState extends LivingEntityRenderState {
	/** Boss phase 1..3: picks model and texture. */
	public int phase = 1;
	/** Scythe in hand instead of the bow. */
	public boolean holdsScythe;
	/** Sealed in the crystal: neither bow nor scythe (the bow still lies on the altar). */
	public boolean hideWeapons;
	/** First spawn ticks: the boss is still in the crystal (SealedCrystal), drawn with its world-time bob. */
	public boolean sealed;
	public float crystalTime;
	public int entityId = -1;
	/** Stance aura from phase 2: 0 none, 1 gold stance, 2 black stance. */
	public int stance;
	/** Animation name -> state copied from the entity each frame; VaelithModel plays every entry whose name is in VaelithModel.ANIMATIONS. */
	public final Map<String, AnimationState> animations = new HashMap<>();
	/** Cross-fade of the clips above, one per boss (VaelithRenderer); VaelithModel poses from it. */
	public AnimBlender blender;
	/** Smoothed flight direction relative to the body, -1..1 (forward, right) and a slower forward copy for the trailing legs; VaelithModel leans with it. */
	public float moveFwd, moveSide, moveFwdSlow;
	/** Springs of the cloth, wings and halo, one per boss (VaelithRenderer); VaelithModel adds them after the clips. */
	VaelithSecondary secondary;
	/** Dead or dying: the procedural motion layer stays off so the death clip keeps its pose. */
	public boolean dying;
	/** Chest of the bow target, where the arrows are aimed; null when it is not loaded. */
	public net.minecraft.world.phys.Vec3 aimAt;
}
