package net.kraftattacke.bully.entity.attack;

/** Touching the TYPE fields registers every Seraph attack entity type (called from Bully.onInitialize). */
public final class SeraphAttackEntities {
	private SeraphAttackEntities() {
	}

	public static void register() {
		var all = new Object[] {SeraphHaloEntity.TYPE, SeraphFeatherEntity.TYPE, SeraphRainFeatherEntity.TYPE, SeraphLaserEntity.TYPE, SeraphChainEntity.TYPE,
				SeraphBladeCircleEntity.TYPE, SeraphCageEntity.TYPE, SeraphLightBladeEntity.TYPE, SeraphJudgmentEntity.TYPE, SeraphNovaEntity.TYPE,
				SeraphShockwaveEntity.TYPE, SeraphCollapseEntity.TYPE, SeraphFeatherShieldEntity.TYPE, SeraphHaloScaleEntity.TYPE,
				SeraphClockEntity.TYPE, SeraphPillarEntity.TYPE};
		assert all.length == 16;
	}
}
