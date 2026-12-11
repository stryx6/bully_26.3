package net.kraftattacke.bully.item;

import java.util.function.Function;

import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.ScytheStats;
import net.kraftattacke.bully.ScytheStatsConfig;
import net.kraftattacke.bully.material.AetheraldToolMaterial;
import net.kraftattacke.bully.material.AurelithToolMaterial;
import net.kraftattacke.bully.material.AmbrionToolMaterial;
import net.kraftattacke.bully.material.PulsythToolMaterial;
import net.kraftattacke.bully.material.MystraliteToolMaterial;
import net.kraftattacke.bully.material.AzurithToolMaterial;
import net.kraftattacke.bully.material.NoctystToolMaterial;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.item.ToolMaterial;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ModTools {
	public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> SCYTHES_TAG = net.minecraft.tags.TagKey.create(
			net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.Identifier.fromNamespaceAndPath("bully", "scythes"));

	public static final Logger LOGGER = LoggerFactory.getLogger(ModTools.class);

	private static final ScytheStats SCYTHE_STATS = ScytheStatsConfig.load();

	public record MaterialToolSet(Item sword, Item pickaxe, Item axe, Item shovel, Item hoe, Item scythe, Item spear) {
	}

	public static final MaterialToolSet AETHERALD = registerMaterialSet(
			"aetherald",
			ModItems.AETHERALD_SWORD,
			AetheraldToolMaterial.INSTANCE,
			AetheraldToolMaterial.REPAIRS_AETHERALD_TOOLS
	);

	public static final MaterialToolSet AURELITH = registerMaterialSet(
			"aurelith",
			ModItems.AURELITH_SWORD,
			AurelithToolMaterial.INSTANCE,
			AurelithToolMaterial.REPAIRS_AURELITH_TOOLS
	);

	public static final MaterialToolSet AMBRION = registerMaterialSet(
			"ambrion",
			ModItems.AMBRION_SWORD,
			AmbrionToolMaterial.INSTANCE,
			AmbrionToolMaterial.REPAIRS_AMBRION_TOOLS
	);

	public static final MaterialToolSet PULSYTH = registerMaterialSet(
			"pulsyth",
			ModItems.PULSYTH_SWORD,
			PulsythToolMaterial.INSTANCE,
			PulsythToolMaterial.REPAIRS_PULSYTH_TOOLS
	);

	public static final MaterialToolSet MYSTRALITE = registerMaterialSet(
			"mystralite",
			ModItems.MYSTRALITE_SWORD,
			MystraliteToolMaterial.INSTANCE,
			MystraliteToolMaterial.REPAIRS_MYSTRALITE_TOOLS
	);

	public static final MaterialToolSet AZURITH = registerMaterialSet(
			"azurith",
			ModItems.AZURITH_SWORD,
			AzurithToolMaterial.INSTANCE,
			AzurithToolMaterial.REPAIRS_AZURITH_TOOLS
	);

	public static final MaterialToolSet NOCTYST = registerMaterialSet(
			"noctyst",
			ModItems.NOCTYST_SWORD,
			NoctystToolMaterial.INSTANCE,
			NoctystToolMaterial.REPAIRS_NOCTYST_TOOLS
	);

	private ModTools() {
	}

	public static void register() {
		LOGGER.info("Registering weapon and tool variants for {}", Bully.MOD_ID);
	}

	private static MaterialToolSet registerMaterialSet(String name, Item sword, ToolMaterial material, TagKey<Item> repairTag) {
		return new MaterialToolSet(
				sword,
				register(name + "_pickaxe", Item::new, ExplosionResistantItems.protect(new Item.Properties()
						.pickaxe(material, 1.0F, -2.8F)
						.rarity(Rarity.EPIC)
						.fireResistant())),
				register(name + "_axe", Item::new, ExplosionResistantItems.protect(new Item.Properties()
						.axe(material, 6.0F, -3.0F)
						.rarity(Rarity.EPIC)
						.fireResistant())),
				register(name + "_shovel", Item::new, ExplosionResistantItems.protect(new Item.Properties()
						.shovel(material, 1.5F, -3.0F)
						.rarity(Rarity.EPIC)
						.fireResistant())),
				register(name + "_hoe", Item::new, ExplosionResistantItems.protect(new Item.Properties()
						.hoe(material, -4.0F, 0.0F)
						.rarity(Rarity.EPIC)
						.fireResistant())),
				register(name + "_scythe", ScytheItem::new, ExplosionResistantItems.protect(new Item.Properties()
						.rarity(Rarity.EPIC)
						.durability(SCYTHE_STATS.durability())
						.component(DataComponents.TOOL, MaceItem.createToolProperties())
						.component(DataComponents.WEAPON, new Weapon(1))
						.attributes(createScytheAttributes(SCYTHE_STATS.attackDamage(), -2.8))
						.repairable(repairTag)
						.fireResistant())),
				register(name + "_spear", Item::new, ExplosionResistantItems.protect(new Item.Properties()
						.spear(material, 1.15F, 1.25F, 0.40F, 2.50F, 7.00F, 5.50F, 5.10F, 8.75F, 4.60F)
						.attributes(createScytheAttributes(6.0, 1.0 / 1.15 - 4.0))
						.rarity(Rarity.EPIC)
						.fireResistant()))


		);
	}

	private static <T extends Item> T register(String name, Function<Item.Properties, T> factory, Item.Properties properties) {
		Identifier id = Identifier.fromNamespaceAndPath(Bully.MOD_ID, name);
		Item.Properties propertiesWithId = properties.setId(ResourceKey.create(Registries.ITEM, id));
		T item = factory.apply(propertiesWithId);
		return Registry.register(BuiltInRegistries.ITEM, id, item);
	}

	private static ItemAttributeModifiers createScytheAttributes(double attackDamage, double attackSpeed) {
		return ItemAttributeModifiers.builder()
				.add(
						Attributes.ATTACK_DAMAGE,
						new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, attackDamage, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND
				)
				.add(
						Attributes.ATTACK_SPEED,
						new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, attackSpeed, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND
				)
				.build();
	}
}
