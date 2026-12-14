package net.kraftattacke.bully.entity.ai;

import java.util.EnumSet;
import java.util.function.IntSupplier;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Generic attack goal, configured only by numbers. It starts when the boss is in fromState (and, for entry goals, an attack
 * slot is ready and the target is in range), switches to toState and ends in endState after maxTick ticks.
 * The boss tracks the target until seeTick; after that the strike is committed and can be dodged.
 * Chains (combos) are built by pointing endState at the fromState of the next goal; a chain goal uses slot -1 (no cooldown, no range).
 * Hit frames are not here: they live in VaelithEntity#tickAttackState, keyed by state and attackTicks.
 */
public class SeraphAttackGoal extends Goal {
	private final VaelithEntity boss;
	private final int fromState, toState, maxTick, seeTick, slot;
	private final IntSupplier endState;
	private final double minRange, maxRange;
	private boolean done;

	public SeraphAttackGoal(VaelithEntity boss, int fromState, int toState, int endState, int maxTick, int seeTick, double minRange, double maxRange, int slot) {
		this(boss, fromState, toState, () -> endState, maxTick, seeTick, minRange, maxRange, slot);
	}

	public SeraphAttackGoal(VaelithEntity boss, int fromState, int toState, IntSupplier endState, int maxTick, int seeTick, double minRange, double maxRange, int slot) {
		this.boss = boss;
		this.fromState = fromState;
		this.toState = toState;
		this.endState = endState;
		this.maxTick = maxTick;
		this.seeTick = seeTick;
		this.minRange = minRange;
		this.maxRange = maxRange;
		this.slot = slot;
		setFlags(EnumSet.of(Flag.JUMP)); // one attack goal at a time
	}

	@Override
	public boolean canUse() {
		if (boss.getAttackState() != fromState) {
			return false;
		}
		return slot < 0 || boss.canBegin(slot, minRange, maxRange);
	}

	@Override
	public boolean isInterruptable() {
		return false;
	}

	@Override
	public void start() {
		done = false;
		if (slot >= 0) {
			boss.markBegun(slot);
		}
		boss.setAttackState(toState);
		boss.trackUntil = seeTick;
	}

	@Override
	public boolean canContinueToUse() {
		return !done && boss.getAttackState() == toState && boss.isAlive();
	}

	@Override
	public void tick() {
		if (boss.attackTicks >= maxTick) {
			done = true;
			boss.setAttackState(endState.getAsInt());
		}
	}
}
