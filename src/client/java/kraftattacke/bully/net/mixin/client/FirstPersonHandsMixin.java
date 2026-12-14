package kraftattacke.bully.net.mixin.client;

import net.kraftattacke.bully.item.ModItems;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The wand uses the BOW use animation (two-handed pose in third person), but the first-person bow stretch would squash the big staffs. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsMixin {
	@Redirect(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getUseAnimation()Lnet/minecraft/world/item/ItemUseAnimation;"))
	private ItemUseAnimation bully$noBowStretchForWand(ItemStack stack) {
		return stack.is(ModItems.MAGIC_WAND) ? ItemUseAnimation.NONE : stack.getUseAnimation();
	}
}
