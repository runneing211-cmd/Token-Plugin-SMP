package me.tokensmp;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class TokenMenu implements InventoryHolder {
    private static final int[] SLOTS = buildSlots();

    private static int[] buildSlots() {
        int[] slots = new int[21];
        int i = 0;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 7; col++) {
                slots[i++] = 10 + row * 9 + col;
            }
        }
        return slots;
    }

    private final Inventory inventory;

    public TokenMenu(TokenSMP plugin, TokenService tokens, Player viewer) {
        this.inventory = Bukkit.createInventory(this, 54, Component.text("TokenSMP - Token Menu"));
        boolean admin = viewer.hasPermission("tokensmp.admin");
        TokenType[] types = TokenType.values();
        for (int i = 0; i < types.length && i < SLOTS.length; i++) {
            TokenType t = types[i];
            ItemStack item = tokens.create(t);
            ItemMeta meta = item.getItemMeta();
            List<Component> lore = new ArrayList<>(meta.lore() == null ? List.of() : meta.lore());
            lore.add(TokenService.line(""));
            lore.add(TokenService.line("<aqua>Recipe: <white>" + tokens.recipeText(t)));
            if (admin) lore.add(TokenService.line("<yellow>Click to take one"));
            meta.lore(lore);
            item.setItemMeta(meta);
            inventory.setItem(SLOTS[i], item);
        }
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public void open(Player p) {
        p.openInventory(inventory);
    }

    public static final class MenuListener implements Listener {
        private final TokenSMP plugin;
        private final TokenService tokens;

        public MenuListener(TokenSMP plugin, TokenService tokens) {
            this.plugin = plugin;
            this.tokens = tokens;
        }

        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getView().getTopInventory().getHolder() instanceof TokenMenu)) return;
            e.setCancelled(true);
            if (e.getClickedInventory() != e.getView().getTopInventory()) return;
            if (!(e.getWhoClicked() instanceof Player p) || !p.hasPermission("tokensmp.admin")) return;

            TokenType[] types = TokenType.values();
            for (int i = 0; i < types.length && i < SLOTS.length; i++) {
                if (SLOTS[i] == e.getSlot()) {
                    tokens.give(p, types[i], 1);
                    plugin.message(p, "given", "amount", "1", "token", tokens.name(types[i]), "player", p.getName());
                    return;
                }
            }
        }

        @EventHandler
        public void onDrag(InventoryDragEvent e) {
            if (e.getView().getTopInventory().getHolder() instanceof TokenMenu) e.setCancelled(true);
        }
    }
}
