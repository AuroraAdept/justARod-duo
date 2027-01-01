package org.cneko.justarod.test;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.ascaris.AscarisHost;
import org.cneko.justarod.ascaris.AscarisHostController;
import org.cneko.justarod.entity.JREntities;

import java.util.function.Consumer;

@GameTestHolder("justarod")
@PrefixGameTestTemplate(false)
public class AscarisFetchGameTests {
    @GameTest(template = "test_empty", timeoutTicks = 100)
    public void fetchedStackSurvivesEntityAndHostReload(GameTestHelper h) {
        var level = h.getLevel();
        var owner = MockPlayers.survivalPlayer(h, 1.5, 4.5);
        var pet = JREntities.ASCARIS.create(level);
        h.assertTrue(pet != null, "Created the fetcher");
        pet.tame(owner);
        pet.setPos(owner.position().add(5, 0, 0));
        h.assertTrue(level.addFreshEntity(pet), "Fetcher spawned outside the immediate handover range");

        var expected = new ItemStack(Items.COMPASS, 7);
        expected.setHoverName(Component.literal("回家的路"));
        expected.enchant(Enchantments.VANISHING_CURSE, 1);
        expected.getOrCreateTagElement("FetchTest").putUUID("Owner", owner.getUUID());
        var drop = new ItemEntity(level, pet.getX(), pet.getY(), pet.getZ(), expected.copy());
        h.assertTrue(level.addFreshEntity(drop) && pet.tryFetchNearbyItem(level, drop) && drop.isRemoved(),
                "The real pickup removed the dropped stack");
        h.assertTrue(ItemStack.matches(expected, pet.getCarriedFetchItem()) && !owner.getInventory().contains(expected),
                "The entire stack is still in transit");

        var savedPet = pet.saveWithoutId(new CompoundTag());
        pet.discard();
        var reloaded = JREntities.ASCARIS.create(level);
        h.assertTrue(reloaded != null, "Created a fresh entity for reload");
        reloaded.load(savedPet);
        h.assertTrue(level.addFreshEntity(reloaded) && ItemStack.matches(expected, reloaded.getCarriedFetchItem()),
                "Entity NBT preserved count, enchantment, custom name and nested tag");
        h.assertTrue(AscarisHostController.enterHostBody(reloaded, owner, "manual")
                        && reloaded.isRemoved() && reloaded.getCarriedFetchItem().isEmpty(),
                "Entering the host moved the stack off the old entity");
        var savedPlayer = owner.saveWithoutId(new CompoundTag());
        ((AscarisHost) (Object) owner).setHostedAscarisNbt(null);
        owner.load(savedPlayer);
        checkCancelledRelease(h, owner);

        var released = AscarisHostController.summonFromHostBody(owner, false, false);
        h.assertTrue(released != null && ItemStack.matches(expected, released.getCarriedFetchItem()),
                "Player NBT and a retried release preserved the complete stack");
        h.assertTrue(AscarisHostController.summonFromHostBody(owner, false, false) == null,
                "The same resident cannot be released twice");
        h.succeedWhen(() -> {
            h.assertTrue(released.getCarriedFetchItem().isEmpty()
                            && owner.getInventory().countItem(expected.getItem()) == expected.getCount()
                            && owner.getInventory().items.stream().anyMatch(stack -> ItemStack.matches(expected, stack)),
                    "The fetch goal delivered exactly one matching stack to the owner");
            h.assertTrue(!released.saveWithoutId(new CompoundTag()).contains("CarriedFetchItem"),
                    "Saving after delivery cannot bring back the stack");
            released.discard();
        });
    }

    private static void checkCancelledRelease(GameTestHelper h, ServerPlayer owner) {
        // 仅拦截本测试玩家的本次释放；模拟 Forge 监听器在生成回调中再次尝试召唤。
        int[] attempts = {0};
        Consumer<EntityJoinLevelEvent> cancel = event -> {
            if (event.getLevel() != h.getLevel() || !(event.getEntity() instanceof AscarisEntity pet)
                    || !owner.getUUID().equals(pet.getOwnerUUID())) return;
            event.setCanceled(true);
            if (++attempts[0] == 1) AscarisHostController.summonFromHostBody(owner, false, false);
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, EntityJoinLevelEvent.class, cancel);
        try {
            h.assertTrue(AscarisHostController.summonFromHostBody(owner, false, false) == null
                            && attempts[0] == 1 && AscarisHostController.hasHostedAscaris(owner),
                    "Cancelled spawning retained the resident and blocked a nested release");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(cancel);
        }
    }
}
