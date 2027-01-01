package org.cneko.justarod.ascaris;

import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

/** 玩家身上的感染进度和寄宿个体。只有服务端保存完整的实体数据。 */
public interface AscarisHost {
    int getAscaris();
    void setAscaris(int ticks);
    @Nullable CompoundTag getHostedAscarisNbt();
    void setHostedAscarisNbt(@Nullable CompoundTag data);
    boolean hasHostedAscaris();
}
