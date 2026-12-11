package net.kraftattacke.bully.worldgen.sky;

import com.mojang.serialization.MapCodec;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Buildings and plants of one outer island, loaded from data/bully/structure/celestial_ruins/islands/&lt;module&gt;_v&lt;variant&gt;.nbt and placed
 * with the island's rotation / mirroring. Exported at rot 0 without paths, so the processor clears bridge paths, the waterfall basin and
 * every column outside this island's own rock outline.
 */
public final class IslandTemplatePiece extends TemplateStructurePiece {
	public static StructurePieceType TYPE;

	public static Identifier template(String module, int variant) {
		return Identifier.fromNamespaceAndPath(Bully.MOD_ID, "celestial_ruins/islands/" + module + "_v" + variant);
	}

	public IslandTemplatePiece(StructureTemplateManager mgr, SkyIsland is, long pieceSeed, boolean falls) {
		this(mgr, data(is, pieceSeed, falls), 0);
	}

	private IslandTemplatePiece(StructureTemplateManager mgr, CompoundTag data, int genDepth) {
		super(TYPE, genDepth, mgr, template(data.getStringOr("Def", ""), data.getIntOr("Var", 0)), template(data.getStringOr("Def", ""), data.getIntOr("Var", 0)).toString(),
				settings(data), origin(mgr, data));
		this.data = data;
	}

	public IslandTemplatePiece(StructureTemplateManager mgr, CompoundTag tag) {
		super(TYPE, tag, mgr, id -> settings(tag.getCompoundOrEmpty("Isl")));
		this.data = tag.getCompoundOrEmpty("Isl");
	}

	private final CompoundTag data;

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
		super.addAdditionalSaveData(ctx, tag);
		tag.put("Isl", data);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager sm, ChunkGenerator gen, RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos pivot) {
		super.postProcess(level, sm, gen, random, chunkBB, chunkPos, pivot);
		// the template stands on the code-painted ground, which the same moss rule covers
		for (var block : new Block[] { ModBlocks.SKY_ROCK, Blocks.MOSS_BLOCK })
			for (var info : template.filterBlocks(templatePosition, placeSettings, block))
				if (chunkBB.isInside(info.pos())) SkyGeo.mossOnTop(level, info.pos());
	}

	public boolean rotatedOrMirrored() {
		return data.getIntOr("Rot", 0) != 0 || data.getBooleanOr("Mir", false);
	}

	/** Test hook: {template blocks of these types the processor keeps, how many of them stand at their transformed world spot, template volume}. */
	public int[] check(LevelReader level, net.minecraft.world.level.block.Block... blocks) {
		int kept = 0, hit = 0;
		for (var b : blocks) for (var info : template.filterBlocks(templatePosition, placeSettings, b)) {
			boolean drop = false;
			for (var p : placeSettings.getProcessors()) if (p.processBlock(level, templatePosition, BlockPos.ZERO, info.pos(), info, placeSettings) == null) drop = true;
			if (drop) continue;
			kept++;
			if (level.getBlockState(info.pos()).is(b)) hit++;
		}
		var s = template.getSize();
		return new int[] { kept, hit, s.getX() * s.getY() * s.getZ() };
	}

	@Override
	protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
	}

	private static CompoundTag data(SkyIsland is, long pieceSeed, boolean falls) {
		CompoundTag t = new CompoundTag();
		t.putInt("Id", is.id); t.putInt("X", is.cx); t.putInt("Z", is.cz); t.putInt("Top", is.topY);
		t.putString("Def", is.def.id()); t.putInt("Var", is.variant); t.putInt("Rot", is.rot); t.putBoolean("Mir", is.mirror);
		t.putLong("Seed", pieceSeed); t.putBoolean("Falls", falls);
		int[] a = new int[is.usedAnchors.size() * 2];
		for (int i = 0; i < is.usedAnchors.size(); i++) { a[2 * i] = is.usedAnchors.get(i)[0]; a[2 * i + 1] = is.usedAnchors.get(i)[1]; }
		t.putIntArray("Anchors", a);
		if (is.waterfall != null) t.putIntArray("Fall", is.waterfall);
		return t;
	}

	/** Rebuilds the island (shape, paths, waterfall) from the saved data; pure function of the seed, so it matches the rock exactly. */
	private static SkyIsland island(CompoundTag t) {
		String defId = t.getStringOr("Def", "");
		SkyModules.Def def = SkyModules.LIBRARY.stream().filter(d -> d.id().equals(defId)).findFirst().orElse(SkyModules.LIBRARY.getFirst());
		SkyIsland is = new SkyIsland(t.getIntOr("Id", 0), t.getIntOr("X", 0), t.getIntOr("Z", 0), t.getIntOr("Top", 0), def, t.getIntOr("Rot", 0),
				t.getBooleanOr("Mir", false), t.getLongOr("Seed", 0L));
		int[] a = t.getIntArray("Anchors").orElse(new int[0]);
		for (int i = 0; i + 1 < a.length; i += 2) is.usedAnchors.add(new int[] { a[i], a[i + 1] });
		t.getIntArray("Fall").ifPresent(f -> is.waterfall = f);
		return is;
	}

	private static Rotation rotation(CompoundTag t) {
		return Rotation.values()[Math.floorMod(t.getIntOr("Rot", 0), 4)]; // NONE, CW90, CW180, CCW90 = SkyIsland.toWorld steps
	}

	private static Mirror mirror(CompoundTag t) {
		return t.getBooleanOr("Mir", false) ? Mirror.FRONT_BACK : Mirror.NONE; // FRONT_BACK negates x, like SkyIsland's mirror
	}

	/** Template corner so that the template centre (exported island centre) lands on the island centre after mirror + rotation. */
	private static BlockPos origin(StructureTemplateManager mgr, CompoundTag t) {
		var size = mgr.getOrCreate(template(t.getStringOr("Def", ""), t.getIntOr("Var", 0))).getSize();
		BlockPos c = StructureTemplate.transform(new BlockPos(size.getX() / 2, 0, size.getZ() / 2), mirror(t), rotation(t), BlockPos.ZERO);
		return new BlockPos(t.getIntOr("X", 0) - c.getX(), t.getIntOr("Top", 0) + 1, t.getIntOr("Z", 0) - c.getZ());
	}

	private static StructurePlaceSettings settings(CompoundTag t) {
		return new StructurePlaceSettings().setIgnoreEntities(true).setRotation(rotation(t)).setMirror(mirror(t)).addProcessor(new Clip(island(t), t.getBooleanOr("Falls", true)));
	}

	/** Drops template blocks off this island's rock, on bridge paths and on the waterfall basin; gives every chest its own loot roll. */
	private record Clip(SkyIsland is, boolean falls) implements StructureProcessor {
		@Override
		public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos offset, BlockPos pivot, BlockPos local,
				StructureTemplate.StructureBlockInfo info, StructurePlaceSettings settings) {
			int x = info.pos().getX(), z = info.pos().getZ();
			if (!is.inside(x, z)) return null;
			int[] loc = is.toLocal(x - is.cx, z - is.cz);
			if (is.pathDist(loc[0], loc[1]) <= 1.6) return null;
			int[] w = is.waterfall;
			if (falls && w != null && Math.abs(x - w[0]) + Math.abs(z - w[1]) <= 1) return null;
			if (info.nbt() != null && info.nbt().contains("LootTableSeed")) { // exported chests share one seed; 0 = roll fresh
				CompoundTag n = info.nbt().copy();
				n.remove("LootTableSeed");
				return new StructureTemplate.StructureBlockInfo(info.pos(), info.state(), n);
			}
			return info;
		}

		@Override
		public MapCodec<? extends StructureProcessor> codec() {
			return MapCodec.unit(this); // never serialized: settings are rebuilt from the piece tag
		}
	}
}
