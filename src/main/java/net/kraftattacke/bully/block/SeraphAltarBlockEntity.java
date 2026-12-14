package net.kraftattacke.bully.block;

import java.util.Set;
import net.kraftattacke.bully.Bully;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** No data: only there so the client can draw the sealed crystal with the Fallen Seraph above the altar (SeraphAltarRenderer). */
public class SeraphAltarBlockEntity extends BlockEntity {
	public static final BlockEntityType<SeraphAltarBlockEntity> TYPE = new BlockEntityType<>(SeraphAltarBlockEntity::new, Set.of(ModBlocks.SERAPH_ALTAR));

	public SeraphAltarBlockEntity(BlockPos pos, BlockState state) {
		super(TYPE, pos, state);
	}

	public static void register() {
		Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "seraph_altar"), TYPE);
	}
}
