package net.kraftattacke.bully.item;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameType;

/** Every scythe must accept Mending, Unbreaking and the sword damage/loot enchantments from a book in a survival anvil. */
public final class ScytheEnchantGameTest implements FabricClientGameTest {
    private static final String[] MATERIALS = {"antimatter", "aetherald", "auronyx", "feralyth", "fluxite", "mystralite", "nebulazul", "voidcrist"};

    @Override
    public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            world.getServer().runOnServer(server -> {
                var player = world.getConnection().getServerPlayer();
                // Creative anvils accept any book, so the check is only meaningful in survival.
                player.setGameMode(GameType.SURVIVAL);
                var enchantments = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                List<String> failures = new ArrayList<>();
                for (String material : MATERIALS) {
                    var id = Identifier.fromNamespaceAndPath("bully", material + "_scythe");
                    var item = BuiltInRegistries.ITEM.getValue(id);
                    if (item == Items.AIR) throw new AssertionError("missing item " + id);
                    for (var key : List.of(Enchantments.SHARPNESS, Enchantments.MENDING, Enchantments.UNBREAKING,
                            Enchantments.SMITE, Enchantments.BANE_OF_ARTHROPODS, Enchantments.KNOCKBACK, Enchantments.LOOTING)) {
                        var enchantment = enchantments.getOrThrow(key);
                        var book = new ItemStack(Items.ENCHANTED_BOOK);
                        var stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
                        stored.set(enchantment, 1);
                        book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
                        var menu = new AnvilMenu(1, player.getInventory());
                        menu.getSlot(0).set(new ItemStack(item));
                        menu.getSlot(1).set(book);
                        menu.createResult();
                        var result = menu.getSlot(2).getItem();
                        if (EnchantmentHelper.getItemEnchantmentLevel(enchantment, result) != 1) {
                            failures.add(material + "_scythe: " + key.identifier().getPath());
                        }
                    }
                }
                if (!failures.isEmpty()) throw new AssertionError(failures.size() + " anvil failures: " + failures);
            });
        }
    }
}
