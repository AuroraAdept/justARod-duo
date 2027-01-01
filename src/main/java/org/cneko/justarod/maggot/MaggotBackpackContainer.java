package org.cneko.justarod.maggot;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 蛆娘的专属随身小背包（2×9 = 18 格）：
 * <ul>
 *   <li>自动收纳野生蛆娘拾荒捡到的宝物、喂食消化产出的营养凝胶/蛆娘丝、围蛹退壳丝与产出的无菌蛆卵；</li>
 *   <li>避免产出物不断掉落在地上造成满地杂物与拾取干扰；</li>
 *   <li>支持主人随时打开存取，存档通过物品 NBT 与槽位编号保留各格内容。</li>
 * </ul>
 */
public class MaggotBackpackContainer extends SimpleContainer {

    public static final int ROWS = 2;
    public static final int SIZE = ROWS * 9;
    private static final String SAVE_KEY = "MaggotBackpack";

    private final MaggotEntity maggot;

    public MaggotBackpackContainer(MaggotEntity maggot) {
        super(SIZE);
        this.maggot = maggot;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        this.maggot.syncBackpackUsedSlots();
    }

    @Override
    public boolean stillValid(Player player) {
        if (!this.maggot.isAlive() || !this.maggot.isTame() || !this.maggot.isOwnedBy(player)) {
            return false;
        }
        if (this.maggot.isClinging() && this.maggot.getClingHostId() == player.getId()) {
            return true;
        }
        return this.maggot.distanceToSqr(player) <= 64.0;
    }

    /** 统计当前已占用（非空）的背包格数。 */
    public int countOccupiedSlots() {
        int used = 0;
        for (int i = 0; i < getContainerSize(); i++) {
            if (!getItem(i).isEmpty()) {
                used++;
            }
        }
        return used;
    }

    /** 统计背包中指定物品的总数量。 */
    public int countItem(Item item) {
        int total = 0;
        for (int i = 0; i < getContainerSize(); i++) {
            ItemStack st = getItem(i);
            if (!st.isEmpty() && st.is(item)) {
                total += st.getCount();
            }
        }
        return total;
    }

    /** 检查背包是否至少还能放入一部分该物品（有空槽或可堆叠槽）。 */
    public boolean hasSpaceFor(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return canAddItem(stack);
    }

    public void save(CompoundTag out) {
        var list = new ListTag();
        for (int i = 0; i < getContainerSize(); i++) {
            ItemStack stack = getItem(i);
            if (stack.isEmpty()) continue;
            var tag = stack.save(new CompoundTag());
            tag.putInt("Slot", i);
            list.add(tag);
        }
        out.put(SAVE_KEY, list);
    }

    public void load(CompoundTag in) {
        clearContent();
        var list = in.getList(SAVE_KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            var tag = list.getCompound(i);
            int slot = tag.getInt("Slot");
            if (slot >= 0 && slot < getContainerSize()) setItem(slot, ItemStack.of(tag));
        }
    }
}
