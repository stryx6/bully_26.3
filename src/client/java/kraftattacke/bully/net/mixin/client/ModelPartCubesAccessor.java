package kraftattacke.bully.net.mixin.client;

import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets VaelithModel swap its cubes for per-face UV cubes (Sodium draws vanilla cubes from box UV and ignores replaced polygons). */
@Mixin(ModelPart.class)
public interface ModelPartCubesAccessor {
	@Accessor("cubes")
	List<ModelPart.Cube> bully$cubes();

	@Mutable
	@Accessor("cubes")
	void bully$setCubes(List<ModelPart.Cube> cubes);
}
