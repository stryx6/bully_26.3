package net.kraftattacke.bully.entity.ai;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Generic goal for the non-attack states (weapon switch, later stun or similar): no range, no attack cooldown, it starts when the
 * trigger says so while the boss is in fromState, plays toState for finalTick ticks and then goes to endState.
 */
public class SeraphStateGoal extends Goal {
	private final VaelithEntity boss;
	private final int fromState, toState, endState, finalTick, seeTick;
	private final BooleanSupplier trigger;
	private boolean done;

	public SeraphStateGoal(VaelithEntity boss, int fromState, int toState, int endState, int finalTick, int seeTick, BooleanSupplier trigger) {
		this.boss = boss;
		this.fromState = fromState;
		this.toState = toState;
		this.endState = endState;
		this.finalTick = finalTick;
		this.seeTick = seeTick;
		this.trigger = trigger;
		setFlags(EnumSet.of(Flag.JUMP));
	}

	@Override
	public boolean canUse() {
		return boss.getAttackState() == fromState && boss.isFree() && trigger.getAsBoolean();
	}

	@Override
	public boolean isInterruptable() {
		return false;
	}

	@Override
	public void start() {
		done = false;
		boss.setAttackState(toState);
		boss.trackUntil = seeTick;
	}

	@Override
	public boolean canContinueToUse() {
		return !done && boss.getAttackState() == toState && boss.isAlive();
	}

	@Override
	public void tick() {
		if (boss.attackTicks >= finalTick) {
			done = true;
			boss.setAttackState(endState);
		}
	}
}
