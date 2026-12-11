package net.kraftattacke.bully.item;

import net.kraftattacke.bully.ModSounds;
import net.kraftattacke.bully.entity.SeraphArrow;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Bow that fires {@link SeraphArrow}s; drawing fully for 1 second makes the shot a soft-homing Halo Shot. */
public class SeraphBowItem extends BowItem {
	private static final int HALO_TICKS = 20;
	private static final double ARROW_DAMAGE = 2.6; // per bolt, 3 bolts per shot (vanilla arrow 2.0)
	private static final double HALO_DAMAGE_MULT = 1.3;
	private static final double SIDE_BOLT_ANGLE = Math.toRadians(10.0);
	/** Set only while releaseUsing runs (single server thread), read by createProjectile. */
	private static boolean haloShot;
	private static SeraphArrow mainBolt;

	public SeraphBowItem(Properties properties) {
		super(properties);
	}

	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
		int t = getUseDuration(stack, entity) - remaining;
		SoundEvent cue = t == 6 ? ModSounds.BOW_DRAW1 : t == 13 ? ModSounds.BOW_DRAW2 : t == HALO_TICKS ? ModSounds.BOW_DRAW3 : null;
		if (cue != null && !level.isClientSide()) {
			level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), cue, SoundSource.PLAYERS, 0.8F, 1.0F);
		}
		super.onUseTick(level, entity, stack, remaining);
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
		haloShot = getUseDuration(stack, entity) - remaining >= HALO_TICKS;
		try {
			mainBolt = null;
			boolean fired = super.releaseUsing(stack, level, entity, remaining);
			if (fired && mainBolt != null && !level.isClientSide()) {
				fireSideBolts(level, mainBolt, stack);
			}
			if (fired && !level.isClientSide()) {
				level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), haloShot ? ModSounds.BOW_HALO_SHOT : ModSounds.BOW_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
			}
			return fired;
		} finally {
			haloShot = false;
			mainBolt = null;
		}
	}

	/** Two extra bolts fanned out left/right of the main bolt; they home in on enemies, cannot be picked up and skip the impact wave. */
	private void fireSideBolts(Level level, SeraphArrow main, ItemStack weapon) {
		Vec3 v = main.getDeltaMovement();
		for (int sign = -1; sign <= 1; sign += 2) {
			SeraphArrow side = new SeraphArrow(level, (LivingEntity) main.getOwner(), new ItemStack(Items.ARROW), weapon);
			side.setPos(main.position());
			Vec3 dir = v.yRot((float) (sign * SIDE_BOLT_ANGLE));
			side.shoot(dir.x, dir.y, dir.z, (float) v.length(), 0.0F);
			side.setCritArrow(main.isCritArrow());
			side.setBaseDamage(haloShot ? ARROW_DAMAGE * HALO_DAMAGE_MULT : ARROW_DAMAGE);
			side.pickup = AbstractArrow.Pickup.DISALLOWED;
			side.setHalo(true);
			side.setFlat(haloShot);
			side.markSideBolt();
			// vanilla applies Flame and the other spawn enchantments to the main bolt only; the side bolts need the same hook
			if (level instanceof net.minecraft.server.level.ServerLevel server) {
				net.minecraft.world.item.enchantment.EnchantmentHelper.onProjectileSpawned(server, weapon, side, item -> { });
			}
			level.addFreshEntity(side);
		}
	}

	@Override
	protected Projectile createProjectile(Level level, LivingEntity shooter, ItemStack weapon, ItemStack ammo, boolean crit) {
		SeraphArrow arrow = new SeraphArrow(level, shooter, ammo.copyWithCount(1), weapon);
		arrow.setCritArrow(crit);
		arrow.setHalo(haloShot);
		arrow.setFlat(haloShot);
		arrow.setBaseDamage(haloShot ? ARROW_DAMAGE * HALO_DAMAGE_MULT : ARROW_DAMAGE);
		mainBolt = arrow;
		return arrow;
	}
}
