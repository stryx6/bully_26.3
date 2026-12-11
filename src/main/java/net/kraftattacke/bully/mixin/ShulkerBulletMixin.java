package net.kraftattacke.bully.mixin;

import net.kraftattacke.bully.entity.RiftShulkerEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ShulkerBullet.class)
public abstract class ShulkerBulletMixin {
	// The bullet still hurts, but a Rift Shulker's bullet blinks the target away where a normal one adds Levitation.
	@Redirect(method = "onHitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
	private boolean bully$riftBulletBlinks(LivingEntity target, MobEffectInstance effect, Entity source) {
		if (((ShulkerBullet) (Object) this).getOwner() instanceof RiftShulkerEntity) return RiftShulkerEntity.blink(target);
		return target.addEffect(effect, source);
	}
}
