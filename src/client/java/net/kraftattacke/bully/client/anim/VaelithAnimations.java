package net.kraftattacke.bully.client.anim;

// Registers the clips: the generated ones (tools/vaelith_anim/build_clips.py) and the hand made sealed pose.
import net.kraftattacke.bully.client.VaelithModel;

public class VaelithAnimations {
	public static void register() {
		VaelithModel.ANIMATIONS.put("combo_a", VaelithComboA_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("combo_a_end", VaelithComboAEnd_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("combo_b", VaelithComboB_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("combo_b_end", VaelithComboBEnd_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("combo_c", VaelithComboC_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("combo_recover", VaelithComboRecover_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("idle_scythe", VaelithIdleScythe_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("hit_stagger", VaelithHitStagger_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("stun_start", VaelithStunStart_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("stun_loop", VaelithStunLoop_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("stun_end", VaelithStunEnd_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("idle", VaelithIdle_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("weapon_switch", VaelithWeaponSwitch_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("weapon_switch_bow", VaelithWeaponSwitchBow_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("bow_draw_shoot", VaelithBowDrawShoot_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("bow_volley3", VaelithBowVolley3_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("bow_fan", VaelithBowFan_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("bow_charge", VaelithBowCharge_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("halo_throw", VaelithHaloThrow_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("halo_laser", VaelithHaloLaser_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("wing_sweep", VaelithWingSweep_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("dash_start", VaelithDashStart_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("dash_loop", VaelithDashLoop_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("dash_end", VaelithDashEnd_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("dive_start", VaelithDiveStart_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("dive_fall", VaelithDiveFall_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("dive_land", VaelithDiveLand_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("feather_rain_start", VaelithFeatherRainStart_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("feather_rain_loop", VaelithFeatherRainLoop_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("feather_rain_end", VaelithFeatherRainEnd_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("feather_wave", VaelithFeatherWave_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("light_chain", VaelithLightChain_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("blade_circle_start", VaelithBladeCircleStart_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("blade_circle_loop", VaelithBladeCircleLoop_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("blade_circle_end", VaelithBladeCircleEnd_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("collapse", VaelithCollapse_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("blade_storm", VaelithBladeStorm_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("scythe_ultimate", VaelithScytheUltimate_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("ultimate_sword", VaelithUltimateSword_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("spawn", VaelithSpawn_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("phase_transition", VaelithPhaseTransition_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("death", VaelithDeath_Animation.CLIP);
		VaelithModel.ANIMATIONS.put("sealed", VaelithSealed_Animation.SEALED);
	}
}
