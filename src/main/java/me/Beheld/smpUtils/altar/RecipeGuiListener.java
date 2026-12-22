package me.Beheld.smpUtils.altar;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * The 27-slot "Altar Recipe" editor: drop ingredients in, close to save. Ported from the reference
 * Altar plugin. Identified by its own {@link RecipeHolder} so it never clashes with other GUIs.
 */
public final class RecipeGuiListener implements Listener {
    private final AltarManager altar;
    private final Set<AltarManager.AltarKey> openEditors = new HashSet<>();

    public RecipeGuiListener(AltarManager altar) {
        this.altar = altar;
    }

    public void openRecipeEditor(Player p, AltarManager.AltarKey key) {
        Objects.requireNonNull(p, "player");
        if (key == null) {
            p.sendMessage(ChatColor.RED + "Invalid altar.");
            return;
        }
        AltarManager.AltarState state = this.altar.getState(key);
        if (state == null) {
            p.sendMessage(ChatColor.RED + "That altar no longer exists.");
        } else if (state.ritual != null) {
            p.sendMessage(ChatColor.RED + "You cannot edit this altar while a ritual is active.");
        } else if (!this.openEditors.add(key)) {
            p.sendMessage(ChatColor.RED + "Someone is already editing this altar recipe.");
        } else {
            RecipeHolder holder = new RecipeHolder(key);
            Inventory inv = Bukkit.createInventory(holder, 27, ChatColor.DARK_RED + "Altar Recipe");
            holder.setInventory(inv);
            ItemStack[] stored = state.recipeContents;
            if (stored != null) {
                ItemStack[] copy = new ItemStack[inv.getSize()];

                for (int i = 0; i < copy.length; ++i) {
                    if (stored.length > i && stored[i] != null) {
                        copy[i] = stored[i].clone();
                    }
                }

                inv.setContents(copy);
            }

            p.openInventory(inv);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onClose(InventoryCloseEvent e) {
        Inventory inv = e.getInventory();
        InventoryHolder holder = inv.getHolder();
        if (holder instanceof RecipeHolder rh) {
            this.openEditors.remove(rh.key());
            AltarManager.AltarState state = this.altar.getState(rh.key());
            if (state == null) {
                if (e.getPlayer() instanceof Player p) {
                    p.sendMessage(ChatColor.RED + "That altar no longer exists.");
                }
            } else if (state.ritual != null) {
                if (e.getPlayer() instanceof Player p) {
                    p.sendMessage(ChatColor.RED + "Recipe was not saved because a ritual is active.");
                }
            } else {
                ItemStack[] contentsToSave = this.cloneContents(inv.getContents());
                boolean normalise = this.altar.isNormalisePlayerHeads();
                if (normalise) {
                    contentsToSave = this.normalisePlayerHeads(contentsToSave);
                }

                this.altar.setRecipe(rh.key(), contentsToSave);
                if (e.getPlayer() instanceof Player p) {
                    if (normalise) {
                        p.sendMessage(ChatColor.GREEN + "Recipe saved. Player heads were normalised.");
                    } else {
                        p.sendMessage(ChatColor.GREEN + "Recipe saved.");
                    }
                }
            }
        }
    }

    private ItemStack[] cloneContents(ItemStack[] contents) {
        ItemStack[] copy = new ItemStack[contents.length];

        for (int i = 0; i < contents.length; ++i) {
            if (contents[i] != null) {
                copy[i] = contents[i].clone();
            }
        }

        return copy;
    }

    private ItemStack[] normalisePlayerHeads(ItemStack[] contents) {
        ItemStack[] out = new ItemStack[contents.length];

        for (int i = 0; i < contents.length; ++i) {
            ItemStack item = contents[i];
            if (item == null) {
                out[i] = null;
            } else if (item.getType() == Material.PLAYER_HEAD) {
                out[i] = this.normalisePlayerHead(item);
            } else {
                out[i] = item.clone();
            }
        }

        return out;
    }

    private ItemStack normalisePlayerHead(ItemStack original) {
        return new ItemStack(Material.PLAYER_HEAD, original.getAmount());
    }

    public static final class RecipeHolder implements InventoryHolder {
        private final AltarManager.AltarKey key;
        private Inventory inventory;

        public RecipeHolder(AltarManager.AltarKey key) {
            this.key = key;
        }

        public AltarManager.AltarKey key() {
            return this.key;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        public Inventory getInventory() {
            return this.inventory;
        }
    }
}
