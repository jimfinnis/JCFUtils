package org.pale.jcfutils;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.Comparator;

public class InventorySort {

    static class ItemComparator implements Comparator<ItemStack> {
        public int compare(ItemStack item1, ItemStack item2) {
            if (item1 == null && item2 != null) {
                return 1;
            } else if (item1 != null && item2 == null) {
                return -1;
            } else if (item1 == null && item2 == null) {
                return 0;
            } else if (item1.getType().ordinal() > item2.getType().ordinal()) {
                return 1;
            } else if (item1.getType().ordinal() < item2.getType().ordinal()) {
                return -1;
            } else if (item1.getType().ordinal() == item2.getType().ordinal()) {
                if (item1.getDurability() > item2.getDurability()) {
                    return 1;
                } else if (item1.getDurability() < item2.getDurability()) {
                    return -1;
                } else if (item1.getDurability() == item2.getDurability()) {
                    return 0;
                }

                if (item1.getAmount() > item2.getAmount()) {
                    return 1;
                } else if (item1.getAmount() < item2.getAmount()) {
                    return -1;
                }
            }
            return 0;
        }
    }

    static void sort(Inventory inv){
        ItemStack[] items = inv.getContents();
        int startIndex = 0, endIndex = inv.getSize();

        // step 1 - stack everything.
        for(int i=startIndex;i<endIndex;i++) {
            ItemStack item1 = items[i];

            if (item1 == null) continue;

            int maxStackSize = item1.getMaxStackSize();
            if (item1.getAmount() <= 0 || maxStackSize == 1) continue;

            if (item1.getAmount() < maxStackSize) {
                // scan forward to stack with another item
                int needed = maxStackSize - item1.getAmount();
                for (int j = i + 1; j < endIndex; j++) {
                    ItemStack item2 = items[j];
                    if (item2 == null || item2.getAmount() <= 0)
                        continue;
                    boolean metaEqual = isMetaEqual(item1, item2);

                    if (item1.getType() == item2.getType() &&
                            item1.getDurability() == item2.getDurability() &&
                            item1.getEnchantments().equals(item2.getEnchantments()) &&
                            metaEqual) {
                        if (item2.getAmount() > needed) {
                            Plugin.log("Collating across 2 stacks "+item1);
                            item1.setAmount(maxStackSize);
                            item2.setAmount(item2.getAmount() - needed);
                            break;
                        } else {
                            items[j] = null;
                            item1.setAmount(item1.getAmount() + item2.getAmount());
                            needed = maxStackSize - item1.getAmount();
                        }
                    } else {
                        if(item1.getType()==item2.getType())
                    }
                }
            }
        }
        
        // having stacked, sort.
        Arrays.sort(items,startIndex,endIndex,new ItemComparator());
        inv.setContents(items);
    }

    private static boolean isMetaEqual(ItemStack item1, ItemStack item2) {
        boolean i1null = item1.getItemMeta()==null;
        boolean i2null = item2.getItemMeta()==null;
        boolean metaEqual;
        if(!i1null && !i2null)
            // both have metadata, compare it.
            metaEqual = item1.getItemMeta().equals(item2.getItemMeta());
        else
            // otherwise if neither has metadata, then metadata is equal,
            // or if only one has metadata, then metadata is inequal.
            metaEqual = !(i1null && i2null);
        return metaEqual;
    }
}
