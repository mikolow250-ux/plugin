package pl.twojserwer.krysztal;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class KrysztalPlugin extends JavaPlugin implements Listener {

    private NamespacedKey crystalKey;
    private NamespacedKey upgradedKey;
    private final Map<UUID, Long> broadcastCooldown = new HashMap<>();

    @Override
    public void onEnable() {
        this.crystalKey = new NamespacedKey(this, "krysztal_przelamania");
        this.upgradedKey = new NamespacedKey(this, "przelamany_przedmiot");

        registerRecipe();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("Plugin KrysztalPrzelamania (Paper 26.2) zostal uruchomiony!");
    }

    public ItemStack createCrystal() {
        ItemStack item = new ItemStack(Material.AMETHYST_SHARD);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(Component.text("Kryształ Przełamania ", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false)
                .append(Component.text("(Katalizator Kowalski)", NamedTextColor.GRAY).decoration(TextDecoration.BOLD, false)));

        meta.lore(List.of(
                Component.text("Rozbija ograniczenia zwykłego kowalstwa.", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("Pozwala nasycić oręż zaklęciami o sile", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("niespotykanej w tym świecie.", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.empty(),
                Component.text("▪ Użycie: ", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false)
                        .append(Component.text("Tylko w kowadle na Spawnie (40 XP)", NamedTextColor.WHITE))
        ));

        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        meta.getPersistentDataContainer().set(crystalKey, PersistentDataType.BYTE, (byte) 1);

        item.setItemMeta(meta);
        return item;
    }

    private boolean isCrystal(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(crystalKey, PersistentDataType.BYTE);
    }

    private void registerRecipe() {
        ShapedRecipe recipe = new ShapedRecipe(crystalKey, createCrystal());
        recipe.shape("EAE", "ANA", "EAE");
        recipe.setIngredient('E', Material.ECHO_SHARD);
        recipe.setIngredient('A', Material.AMETHYST_SHARD);
        recipe.setIngredient('N', Material.NETHER_STAR);
        Bukkit.addRecipe(recipe);
    }

    private boolean isInSpawnRegion(Location loc) {
        RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
        ApplicableRegionSet regions = container.createQuery().getApplicableRegions(BukkitAdapter.adapt(loc));
        for (ProtectedRegion region : regions) {
            if (region.getId().equalsIgnoreCase("spawn")) {
                return true;
            }
        }
        return false;
    }

    @EventHandler
    public void onCraft(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!isCrystal(event.getRecipe().getResult())) return;

        if (!isInSpawnRegion(player.getLocation())) {
            event.setCancelled(true);
            player.sendMessage(Component.text("✖ Kryształ Przełamania możesz wykuć wyłącznie na Spawnie!", NamedTextColor.RED));
            return;
        }

        long now = System.currentTimeMillis();
        if (now - broadcastCooldown.getOrDefault(player.getUniqueId(), 0L) > 3000) {
            broadcastCooldown.put(player.getUniqueId(), now);

            Component msg = Component.text("[!] ", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD)
                    .append(Component.text("Gracz ", NamedTextColor.GRAY).decoration(TextDecoration.BOLD, false))
                    .append(Component.text(player.getName(), NamedTextColor.LIGHT_PURPLE, TextDecoration.BOLD))
                    .append(Component.text(" wykuł na Spawnie ", NamedTextColor.GRAY).decoration(TextDecoration.BOLD, false))
                    .append(Component.text("Kryształ Przełamania", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                    .append(Component.text("!", NamedTextColor.GRAY).decoration(TextDecoration.BOLD, false));

            Bukkit.broadcast(Component.empty());
            Bukkit.broadcast(msg);
            Bukkit.broadcast(Component.empty());

            for (Player online : Bukkit.getOnlinePlayers()) {
                online.playSound(online.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 0.5f, 1.2f);
            }
        }
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        AnvilInventory inv = event.getInventory();
        ItemStack first = inv.getItem(0);
        ItemStack second = inv.getItem(1);

        if (first == null || !isCrystal(second)) return;
        if (!(event.getView().getPlayer() instanceof Player player)) return;

        if (!isInSpawnRegion(player.getLocation())) return;

        if (first.hasItemMeta() && first.getItemMeta().getPersistentDataContainer().has(upgradedKey, PersistentDataType.BYTE)) {
            return;
        }

        Map<Enchantment, Integer> enchants = first.getEnchantments();
        if (enchants.isEmpty()) return;

        Enchantment targetEnchant = null;
        for (Map.Entry<Enchantment, Integer> entry : enchants.entrySet()) {
            if (entry.getValue() == entry.getKey().getMaxLevel()) {
                targetEnchant = entry.getKey();
                break;
            }
        }

        if (targetEnchant == null) return;

        ItemStack result = first.clone();
        result.addUnsafeEnchantment(targetEnchant, targetEnchant.getMaxLevel() + 1);

        ItemMeta resultMeta = result.getItemMeta();
        resultMeta.getPersistentDataContainer().set(upgradedKey, PersistentDataType.BYTE, (byte) 1);
        result.setItemMeta(resultMeta);

        inv.setMaximumRepairCost(45);
        inv.setRepairCost(40);
        event.setResult(result);
    }

    @EventHandler
    public void onAnvilClick(InventoryClickEvent event) {
        if (event.getInventory().getType() != InventoryType.ANVIL) return;
        if (event.getSlot() != 2) return;

        AnvilInventory inv = (AnvilInventory) event.getInventory();
        ItemStack second = inv.getItem(1);
        ItemStack result = inv.getItem(2);

        if (result == null || !isCrystal(second)) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        if (!isInSpawnRegion(player.getLocation())) {
            event.setCancelled(true);
            player.sendMessage(Component.text("✖ Użycie Kryształu w kowadle działa wyłącznie na Spawnie!", NamedTextColor.RED));
            return;
        }

        if (player.getLevel() < 40) {
            event.setCancelled(true);
            player.sendMessage(Component.text("✖ Potrzebujesz 40 poziomów doświadczenia!", NamedTextColor.RED));
            return;
        }

        if (second.getAmount() > 1) {
            second.setAmount(second.getAmount() - 1);
        } else {
            inv.setItem(1, null);
        }
    }
}
