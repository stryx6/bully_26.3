package net.kraftattacke.bully.item;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameType;

/** Crossbows take Flame, Infinity and Power from the anvil only (no Punch); mod spears keep taking Lunge. */
public final class CrossbowEnchantGameTest implements FabricClientGameTest {
    private static final String[] MATERIALS = {"antimatter", "aetherald", "auronyx", "feralyth", "fluxite", "mystralite", "nebulazul", "voidcrist"};

    private record Shot(int arrowsLeft, boolean intangible, boolean burning, float damage) {}

    @Override
    public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            world.getServer().runOnServer(server -> {
                var player = world.getConnection().getServerPlayer();
                // Creative anvils accept any book, so the check is only meaningful in survival.
                player.setGameMode(GameType.SURVIVAL);
                List<String> failures = new ArrayList<>();

                for (var key : List.of(Enchantments.FLAME, Enchantments.INFINITY, Enchantments.POWER, Enchantments.PUNCH)) {
                    boolean applied = anvilApplies(player, new ItemStack(Items.CROSSBOW), key);
                    System.out.println("[xbow] anvil crossbow " + key.identifier().getPath() + "=" + applied);
                    if (applied == key.equals(Enchantments.PUNCH)) failures.add("anvil crossbow: " + key.identifier().getPath());
                }
                // Enchanting table and mob gear only roll primary items: bows keep these, crossbows never get them.
                var bowOnly = List.of(Enchantments.FLAME, Enchantments.INFINITY, Enchantments.POWER, Enchantments.PUNCH);
                for (var key : bowOnly) {
                    if (tableOffers(player, Items.CROSSBOW, key)) failures.add("table crossbow: " + key.identifier().getPath());
                }
                if (!tableOffers(player, Items.BOW, Enchantments.POWER)) failures.add("table bow: power");
                for (String material : MATERIALS) {
                    var spear = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("bully", material + "_spear"));
                    if (spear == Items.AIR) throw new AssertionError("missing spear " + material);
                    boolean applied = anvilApplies(player, new ItemStack(spear), Enchantments.LUNGE);
                    System.out.println("[xbow] anvil " + material + "_spear lunge=" + applied);
                    if (!applied) failures.add("anvil " + material + "_spear: lunge");
                }

                // Enchantments are forced onto the stack here: this proves what the crossbow code does with them.
                Shot plain = shoot(player, null, 0);
                Shot flame = shoot(player, Enchantments.FLAME, 1);
                Shot infinity = shoot(player, Enchantments.INFINITY, 1);
                Shot power = shoot(player, Enchantments.POWER, 5);
                System.out.println("[xbow] plain " + plain + "\n[xbow] flame " + flame + "\n[xbow] infinity " + infinity
                        + "\n[xbow] power " + power);
                if (plain.burning || !flame.burning) failures.add("fired: flame");
                if (plain.arrowsLeft != 4 || infinity.arrowsLeft != 5 || !infinity.intangible) failures.add("fired: infinity");
                // Unenchanted crit bolts deal at most 12, Power V bolts at least 15.
                if (plain.damage > 12 || power.damage < 15) failures.add("fired: power");

                if (!failures.isEmpty()) throw new AssertionError(failures.size() + " failures: " + failures);
            });
        }
    }

    private static boolean anvilApplies(ServerPlayer player, ItemStack target, ResourceKey<Enchantment> key) {
        var enchantment = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        var book = new ItemStack(Items.ENCHANTED_BOOK);
        var stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        stored.set(enchantment, 1);
        book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        var menu = new AnvilMenu(1, player.getInventory());
        menu.getSlot(0).set(target);
        menu.getSlot(1).set(book);
        menu.createResult();
        return EnchantmentHelper.getItemEnchantmentLevel(enchantment, menu.getSlot(2).getItem()) == 1;
    }

    private static boolean tableOffers(ServerPlayer player, Item item, ResourceKey<Enchantment> key) {
        var registry = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        // Level 25 is inside the cost range of all four bow enchantments.
        return EnchantmentHelper.getAvailableEnchantmentResults(25, new ItemStack(item), registry.listElements().map(h -> h))
                .stream().anyMatch(instance -> instance.enchantment().is(key));
    }

    /** Loads a crossbow from five arrows, fires it at a golem and ticks the bolt once into it. */
    private static Shot shoot(ServerPlayer player, ResourceKey<Enchantment> key, int enchantmentLevel) {
        var level = player.level();
        player.getInventory().clearContent();
        player.setPos(0.5, 200, 0.5);
        player.setYRot(0);
        player.setXRot(0);
        var crossbow = new ItemStack(Items.CROSSBOW);
        if (key != null) {
            crossbow.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key), enchantmentLevel);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
        player.getInventory().add(new ItemStack(Items.ARROW, 5));
        crossbow.getItem().onUseTick(level, player, crossbow, 0);
        var loaded = crossbow.get(DataComponents.CHARGED_PROJECTILES);
        if (loaded == null || loaded.isEmpty()) throw new AssertionError("crossbow did not load");
        int arrowsLeft = player.getInventory().countItem(Items.ARROW);
        boolean intangible = loaded.itemCopies().anyMatch(stack -> stack.has(DataComponents.INTANGIBLE_PROJECTILE));

        var target = (Mob) BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("iron_golem"))
                .create(level, EntitySpawnReason.COMMAND);
        target.setNoAi(true);
        target.setNoGravity(true);
        target.setPos(0.5, 200, 3.5);
        if (!level.addFreshEntity(target)) throw new AssertionError("spawn target");
        try {
            crossbow.use(level, player, InteractionHand.MAIN_HAND);
            var bolts = level.getEntitiesOfClass(AbstractArrow.class, player.getBoundingBox().inflate(4));
            if (bolts.size() != 1) throw new AssertionError("expected one bolt, got " + bolts.size());
            var bolt = bolts.getFirst();
            boolean burning = bolt.isOnFire();
            bolt.tick();
            float damage = target.getMaxHealth() - target.getHealth();
            if (damage <= 0) throw new AssertionError("bolt missed the target");
            bolt.discard();
            return new Shot(arrowsLeft, intangible, burning, damage);
        } finally {
            target.discard();
        }
    }
}
