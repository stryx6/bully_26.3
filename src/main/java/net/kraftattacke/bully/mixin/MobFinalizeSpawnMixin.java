package net.kraftattacke.bully.mixin;

import net.kraftattacke.bully.entity.SculkGolemEntity;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
public abstract class MobFinalizeSpawnMixin {
	// Iron golems placed by worldgen (a village's own golem) get a tag, see SculkGolemEntity.
	@Inject(method = "finalizeSpawn", at = @At("HEAD"))
	private void bully$tagVillageGolem(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, SpawnGroupData data, CallbackInfoReturnable<SpawnGroupData> cir) {
		Mob self = (Mob) (Object) this;
		if (reason == EntitySpawnReason.STRUCTURE && self.getType() == EntityTypes.IRON_GOLEM) {
			self.addTag(SculkGolemEntity.VILLAGE_TAG);
		}
	}
}
