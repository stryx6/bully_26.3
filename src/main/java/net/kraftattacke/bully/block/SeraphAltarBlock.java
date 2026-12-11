package net.kraftattacke.bully.block;

import net.kraftattacke.bully.ModSounds;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Pedestal in the Celestial Ruins arena: right-click summons the Fallen Seraph. Shows a bow until used. */
public class SeraphAltarBlock extends Block implements net.minecraft.world.level.block.EntityBlock {
	@Override
	public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SeraphAltarBlockEntity(pos, state);
	}

	public static final BooleanProperty USED = BooleanProperty.create("used");

	/** The three elements of models/block/seraph_altar.json: base slab, pillar, top plate (hitbox = outline = collision, like the anvil). */
	private static final VoxelShape SHAPE = Shapes.or(
			Block.box(1.0, 0.0, 1.0, 15.0, 3.0, 15.0),
			Block.box(4.0, 3.0, 4.0, 12.0, 12.0, 12.0),
			Block.box(2.0, 12.0, 2.0, 14.0, 14.0, 14.0));

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	public SeraphAltarBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(USED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(USED);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		ServerLevel server = (ServerLevel) level;
		// A used altar can summon again once the boss is gone (summon() refuses while one lives nearby).
		if (!VaelithEntity.summon(server, Vec3.atBottomCenterOf(pos), player)) {
			player.sendOverlayMessage(Component.translatable("message.bully.altar_dormant"));
			return InteractionResult.CONSUME;
		}
		// USED flips when the boss grabs the bow (VaelithEntity.tickSpawn).
		player.sendOverlayMessage(Component.translatable("message.bully.altar_hums"));
		activateSound(server, pos);
		return InteractionResult.CONSUME;
	}

	/** Soft glow around the floating bow while the altar is unused. */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
		if (!state.getValue(USED) && random.nextInt(4) == 0) {
			level.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,
					pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.0, pos.getY() + 0.9 + random.nextDouble() * 0.5, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.6,
					0.0, 0.01, 0.0);
		}
	}

	/** Placeholder hook for the activation sound. */
	private static void activateSound(ServerLevel level, BlockPos pos) {
		level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, ModSounds.ALTAR_ACTIVATE, SoundSource.BLOCKS, 1f, 1f);
	}
}
