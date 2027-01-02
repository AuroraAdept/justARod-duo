package org.cneko.justarod.test;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import org.cneko.justarod.JRNbtBridge;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.maggot.LiveMaggotBowlItem;
import org.cneko.justarod.maggot.MaggotAccidents;
import org.cneko.justarod.maggot.MaggotBackpackContainer;
import org.cneko.justarod.maggot.MaggotCookingController;
import org.cneko.justarod.maggot.MaggotCookingPotBlockEntity;
import org.cneko.justarod.maggot.MaggotCulinaryGacha;
import org.cneko.justarod.maggot.MaggotDishItem;
import org.cneko.justarod.maggot.MaggotEcologyController;
import org.cneko.justarod.maggot.MaggotEntity;
import org.cneko.justarod.maggot.MaggotFeastPlatterBlock;
import org.cneko.justarod.maggot.MaggotIncubatorBlock;
import org.cneko.justarod.maggot.MaggotIncubatorBlockEntity;
import org.cneko.justarod.maggot.MaggotPoseState;
import org.cneko.justarod.maggot.MaggotSwarmJarItem;
import org.cneko.justarod.maggot.SpawnHistoryFixture;

import java.util.List;
import java.util.UUID;

import static org.cneko.justarod.test.MockPlayers.survivalPlayer;

/**
 * 人工粉白蛆娘 × 野生灰白蛆娘双形态实机回归测试：
 * <ul>
 *   <li>双形态动画解析、属性差异、野生免疫中毒与洗香香除飞虫 + 蝴蝶结换装；</li>
 *   <li>全身 4 槽位活体贴贴（头顶/背后/左大腿/右大腿）+ 联动身体拆卸无头替身高度偏移；</li>
 *   <li>无菌医用清创（舔掉中毒并回血）+ 背后自动消化背包腐肉产出营养凝胶/蛆娘丝；</li>
 *   <li>恒温生态培养箱放卵投喂加速孵化出已驯服人工粉白蛆娘；</li>
 *   <li>保龄球打滚击飞僵尸与野生护卫飞虫反击。</li>
 * </ul>
 */
@GameTestHolder("justarod")
@PrefixGameTestTemplate(false)
public class MaggotGameTests {

    @GameTest(template = "test_empty", timeoutTicks = 210)
    public void danceSpawnsTwoTemporaryPerformers(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 2.5);
        player.setYRot(0);
        player.setXRot(90);
        var level = h.getLevel();
        var commands = level.getServer().getCommands();
        commands.performPrefixedCommand(player.createCommandSourceStack(), "maggot dance");
        var stage = player.getBoundingBox().inflate(4);
        List<MaggotEntity> pair = level.getEntitiesOfClass(MaggotEntity.class, stage, MaggotEntity::isDancing);
        h.assertTrue(pair.size() == 2 && pair.get(0).isWild() != pair.get(1).isWild(),
                "Dance summons one of each variant");
        Vec3 a = pair.get(0).position();
        Vec3 b = pair.get(1).position();
        h.assertTrue(Math.abs(a.z - b.z) < 0.01 && a.z > player.getZ() && Math.abs(a.x - b.x) > 1,
                "Dancers stand side by side in front even when looking straight down");
        commands.performPrefixedCommand(player.createCommandSourceStack(), "maggot dance");
        h.assertTrue(level.getEntitiesOfClass(MaggotEntity.class, stage, MaggotEntity::isDancing).size() == 2,
                "Repeated command cannot stack dancers");
        h.runAfterDelay(155, () -> {
            for (MaggotEntity dancer : pair) {
                h.assertTrue(dancer.isAlive() && !dancer.shouldBeSaved() && !dancer.isPushable(),
                        "Performers stay temporary and cannot be pushed");
                h.assertTrue(dancer.isSilent(), "Performers stay quiet for recording");
                h.assertTrue("animation.maggot.dance".equals(dancer.resolveActiveAnimationName(true)),
                        "Dance overrides locomotion for both models");
                h.assertTrue(dancer.getLookAngle().z < -0.99, "Both still face the camera");
            }
            h.assertTrue(a.distanceTo(pair.get(0).position()) < 0.01 && b.distanceTo(pair.get(1).position()) < 0.01,
                    "Neither performer wandered off");
        });
        h.runAfterDelay(185, () -> {
            h.assertTrue(pair.stream().allMatch(MaggotEntity::isRemoved), "Both performers leave after the final pose");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 80)
    public void wildTamingWashBeautyBowAndAnimationResolutionWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        MaggotEntity wild = JREntities.MAGGOT.create(h.getLevel());
        h.assertTrue(wild != null, "Maggot entity creates cleanly");
        wild.configureAsWild();
        wild.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(wild);

        h.assertTrue(wild.isWild(), "Configured as wild variant");
        h.assertTrue(wild.hasActiveFlies(), "Unwashed wild maggot has orbiting flies");
        h.assertTrue(wild.getMaxHealth() > 30.0f, "Wild maggot is tougher than artificial");
        h.assertTrue(wild.resolveActiveAnimationName(false).startsWith("animation.maggot_wild."),
                "Wild variant resolves maggot_wild animation namespace");

        // 潜行喂食建立信任直到驯服
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ROTTEN_FLESH, 5));
        wild.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(!wild.isTame() && wild.getTrust() > 0, "First treat builds trust gradually");
        wild.mobInteract(player, InteractionHand.MAIN_HAND);
        wild.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(wild.isTame() && wild.isOwnedBy(player), "Sneaky feeding tames wild maggot");

        // 海绵洗香香 -> 清洁度 100 且隐藏飞虫
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SPONGE, 1));
        wild.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(wild.getCleanliness() == 100 && !wild.hasActiveFlies(), "Washing clears dirt and hides flies");

        // 戴上粉红蝴蝶结铃铛 -> 换装为人工粉白蛆娘并切换动画命名空间
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.MAGGOT_BEAUTY_BOW, 1));
        wild.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(!wild.isWild(), "Beauty bow transforms washed wild maggot to artificial look");
        h.assertTrue(wild.resolveActiveAnimationName(false).startsWith("animation.maggot."),
                "Artificial variant resolves maggot animation namespace");
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 80)
    public void clingCapMedicalDebridementAndGarbageDigestWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);

        MaggotEntity[] maggots = new MaggotEntity[4];
        for (int i = 0; i < 4; i++) {
            MaggotEntity m = JREntities.MAGGOT.create(h.getLevel());
            h.assertTrue(m != null, "Maggot #" + i + " created");
            m.configureAsArtificial();
            m.tame(player);
            m.setTrust(100);
            m.setPos(player.getX() + 1.0, player.getY(), player.getZ());
            h.getLevel().addFreshEntity(m);
            m.cycleClingOnOwner(h.getLevel(), player);
            maggots[i] = m;
        }

        h.assertTrue(maggots[0].getClingSlot() == MaggotEntity.CLING_HEAD, "1st maggot clings to head");
        h.assertTrue(maggots[1].getClingSlot() == MaggotEntity.CLING_BACK, "2nd maggot clings to back");
        h.assertTrue(!maggots[2].isClinging() && !maggots[3].isClinging(), "The default cap blocks a third and fourth maggot");
        h.assertTrue(MaggotEntity.findFirstFreeClingSlot(h.getLevel(), player) == MaggotEntity.CLING_NONE,
                "No free slots above the player cap");
        h.assertTrue(!maggots[2].attachToHost(player, MaggotEntity.CLING_WOUND), "Wound attachments also respect the cap");
        h.assertTrue(maggots[0].attachToHost(player, MaggotEntity.CLING_LEFT_THIGH)
                && maggots[0].attachToHost(player, MaggotEntity.CLING_HEAD), "Already attached pets can change slots");
        maggots[0].detachFromHost(false);
        h.assertTrue(maggots[2].attachToHost(player, MaggotEntity.CLING_RIGHT_THIGH), "A freed slot can be reused");
        maggots[2].detachFromHost(false);
        maggots[0].attachToHost(player, MaggotEntity.CLING_HEAD);

        // 无菌医用清创疗法：舔掉中毒效果并恢复生命
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
        player.setHealth(10.0f);
        h.assertTrue(maggots[0].tryMedicalDebridement(h.getLevel(), player), "Medical debridement runs");
        h.assertTrue(!player.hasEffect(MobEffects.POISON), "Poison cleared by maggot therapy");
        h.assertTrue(player.getHealth() > 10.0f, "Health restored by maggot therapy");

        // 背后自动消化背包腐肉并产出凝胶或蛆娘丝（优先收进蛆娘自己的小背包，不再乱丢）
        player.getInventory().add(new ItemStack(Items.ROTTEN_FLESH, 4));
        maggots[1].tickAutoGarbageDigester(h.getLevel(), player);
        maggots[1].tickAutoGarbageDigester(h.getLevel(), player);
        maggots[1].tickAutoGarbageDigester(h.getLevel(), player);
        boolean produced = maggots[1].countBackpackItem(JRItems.MAGGOT_NUTRIENT_GEL) > 0
                || maggots[1].countBackpackItem(JRItems.MAGGOT_SILK) > 0;
        h.assertTrue(produced, "Back-clinging maggot digests rotten flesh into her small backpack");
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 80)
    public void incubatorHatchesTamedArtificialMaggotAndBowlingRollKnocksZombie(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 2.5, 4.5);
        BlockPos incPos = h.absolutePos(new BlockPos(4, 2, 4));
        h.getLevel().setBlockAndUpdate(incPos, JRBlocks.MAGGOT_INCUBATOR.defaultBlockState());
        var be = h.getLevel().getBlockEntity(incPos);
        h.assertTrue(be instanceof MaggotIncubatorBlockEntity, "Incubator block entity exists");
        MaggotIncubatorBlockEntity incubator = (MaggotIncubatorBlockEntity) be;

        h.assertTrue(incubator.insertEgg(player), "Egg inserted into incubator");
        h.assertTrue(h.getLevel().getBlockState(incPos).getValue(MaggotIncubatorBlock.INCUBATING),
                "BlockState reflects incubating=true");
        // Neighboring structures can have their own companions in the player's eight-block radius.
        var hatchArea = new net.minecraft.world.phys.AABB(incPos.above());
        var existing = h.getLevel().getEntitiesOfClass(MaggotEntity.class, hatchArea);
        incubator.boostIncubation(MaggotIncubatorBlockEntity.MAX_PROGRESS, player);

        List<MaggotEntity> hatched = h.getLevel().getEntitiesOfClass(MaggotEntity.class, hatchArea,
                entity -> entity.isAlive() && !existing.contains(entity));
        h.assertTrue(hatched.size() == 1, "Incubator should hatch exactly one living Maggot-chan");
        MaggotEntity baby = hatched.get(0);
        h.assertTrue(!baby.isWild() && baby.isTame() && baby.isOwnedBy(player),
                "Hatched artificial maggot is clean and pre-tamed to incubator owner");

        // 测试保龄球打滚击飞僵尸
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        h.assertTrue(zombie != null, "Zombie spawned");
        zombie.setPos(baby.getX() + 1.0, baby.getY(), baby.getZ());
        float hpBefore = zombie.getHealth();
        h.getLevel().addFreshEntity(zombie);
        baby.startBowlingRoll(new Vec3(0.6, 0, 0), 20);
        h.assertTrue(baby.getPoseState() == MaggotPoseState.ROLL, "Bowling roll enters ROLL pose");

        h.runAfterDelay(15, () -> {
            h.assertTrue(zombie.getHealth() < hpBefore, "Bowling roll damages undead zombie in its path");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 30)
    public void incubatorKeepsOfflineOwnerAfterReload(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(4, 2, 4));
        var breeder = h.makeMockPlayer();
        h.assertTrue(level.getPlayerByUUID(breeder.getUUID()) == null, "Breeder is not in the level");
        level.setBlockAndUpdate(pos, JRBlocks.MAGGOT_INCUBATOR.defaultBlockState());
        var original = (MaggotIncubatorBlockEntity) level.getBlockEntity(pos);
        h.assertTrue(original != null && original.insertEgg(breeder), "Stored the breeder's egg");
        original.boostIncubation(MaggotIncubatorBlockEntity.MAX_PROGRESS - 1, null);
        var state = original.getBlockState();
        var saved = original.saveWithoutMetadata();
        level.removeBlock(pos, false);
        level.setBlockAndUpdate(pos, state);
        var restored = (MaggotIncubatorBlockEntity) level.getBlockEntity(pos);
        h.assertTrue(restored != null && restored != original, "Created a fresh incubator");
        restored.load(saved);
        h.assertTrue(restored.hasEgg() && restored.getProgress() == MaggotIncubatorBlockEntity.MAX_PROGRESS - 1,
                "Reload retained the egg and its last tick of incubation");
        MaggotIncubatorBlockEntity.serverTick(level, pos, state, restored);
        var babies = level.getEntitiesOfClass(MaggotEntity.class, new net.minecraft.world.phys.AABB(pos.above()));
        h.assertTrue(babies.size() == 1 && !restored.hasEgg(), "One egg hatches exactly once");
        var baby = babies.get(0);
        h.assertTrue(baby.isTame() && breeder.getUUID().equals(baby.getOwnerUUID()) && baby.getTrust() == 100,
                "A reloaded egg hatches fully bonded to its offline breeder");
        baby.discard();
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 80)
    public void bowlingRollClimbsOneBlockStepToHitHigherZombie(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 2.5, 4.5);
        // 保持 x=4 的一格台阶和僵尸位置不变。1.20.1 下整段翻滚能前进约 8 格，
        // 平台要覆盖第 24 tick 的落点，避免越过僵尸后滚出测试场。
        for (int dx = 4; dx <= 13; dx++) {
            for (int dz = 3; dz <= 5; dz++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(dx, 2, dz)), Blocks.STONE.defaultBlockState());
            }
        }
        MaggotEntity wild = JREntities.MAGGOT.create(h.getLevel());
        h.assertTrue(wild != null, "Wild maggot created");
        wild.configureAsWild();
        wild.tame(player);
        wild.setTrust(100);
        Vec3 startPos = h.absoluteVec(new Vec3(3.1, 2.0, 4.5));
        wild.setPos(startPos.x, startPos.y, startPos.z);
        h.getLevel().addFreshEntity(wild);

        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        h.assertTrue(zombie != null, "Zombie spawned on ledge");
        Vec3 ledgePos = h.absoluteVec(new Vec3(5.2, 3.0, 4.5));
        zombie.setPos(ledgePos.x, ledgePos.y, ledgePos.z);
        zombie.setNoAi(true);
        float hpBefore = zombie.getHealth();
        h.getLevel().addFreshEntity(zombie);

        // 向台阶方向发射保龄球翻滚，验证能顺利爬上 1 格台阶并撞到高处僵尸
        wild.startBowlingRoll(new Vec3(0.55, 0, 0), 26);

        h.runAfterDelay(24, () -> {
            h.assertTrue(wild.getY() >= startPos.y + 0.85,
                    "Maggot climbed up the 1-block step during attack roll (y=" + wild.getY() + ", start=" + startPos.y + ")");
            h.assertTrue(zombie.getHealth() < hpBefore && zombie.getLastHurtByMob() == wild,
                    "Maggot hit the zombie on the 1-block ledge without getting stuck");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 160)
    public void zombieKillConversionAndPseudoPupationContrastWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 2.5, 4.5);
        MaggotEntity wild = JREntities.MAGGOT.create(h.getLevel());
        h.assertTrue(wild != null, "Wild maggot created");
        wild.configureAsWild();
        wild.tame(player);
        wild.setTrust(100);
        wild.setHunger(30);
        Vec3 mPos = h.absoluteVec(new Vec3(3.0, 2.0, 4.5));
        wild.setPos(mPos.x, mPos.y, mPos.z);
        h.getLevel().addFreshEntity(wild);

        // 放一只残血僵尸，保龄球啃死后应直接转化为骷髅且蛆娘饱食度拉满
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        h.assertTrue(zombie != null, "Zombie created");
        zombie.setNoAi(true);
        zombie.setHealth(3.0f);
        zombie.setPos(mPos.x + 1.2, mPos.y, mPos.z);
        h.getLevel().addFreshEntity(zombie);

        wild.startBowlingRoll(new Vec3(0.6, 0, 0), 18);

        h.runAfterDelay(15, () -> {
            List<Skeleton> skels = h.getLevel().getEntitiesOfClass(Skeleton.class, wild.getBoundingBox().inflate(5.0));
            h.assertTrue(!skels.isEmpty(), "Lethal maggot roll strips zombie meat into a trembling skeleton");
            h.assertTrue(wild.getHunger() == 100, "Devouring zombie fills maggot hunger to 100");

            // 验证假结茧 -> 破茧扑腾翅膀 -> 摔倒收尾三段演出
            wild.startPseudoPupation(h.getLevel());
            h.assertTrue(wild.getMoodState() == MaggotEntity.MOOD_PUPATING, "Pupation starts in MOOD_PUPATING");
        });

        h.runAfterDelay(75, () -> {
            h.assertTrue(wild.getMoodState() == MaggotEntity.MOOD_WING_FAIL,
                    "Mid-pupation switches to MOOD_WING_FAIL wing delusion");
        });

        h.runAfterDelay(138, () -> {
            h.assertTrue(wild.getMoodState() == MaggotEntity.MOOD_NORMAL,
                    "Pupation finishes cleanly back to MOOD_NORMAL");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 120)
    public void wildMaggotLatchesOntoZombieBackInvulnerablyAndStripsItToSkeleton(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 2.0, 4.5);
        // 围一圈 2 格高护栏防止转化后的骷髅掉出空岛平台
        for (int i = 0; i <= 8; i++) {
            for (int y = 2; y <= 3; y++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(0, y, i)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(8, y, i)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(i, y, 0)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(i, y, 8)), Blocks.STONE.defaultBlockState());
            }
        }
        MaggotEntity wild = JREntities.MAGGOT.create(h.getLevel());
        h.assertTrue(wild != null, "Wild maggot created");
        wild.configureAsWild();
        wild.tame(player);
        wild.setTrust(100);
        wild.setHunger(25);
        Vec3 mPos = h.absoluteVec(new Vec3(3.5, 2.0, 4.5));
        wild.setPos(mPos.x, mPos.y, mPos.z);
        h.getLevel().addFreshEntity(wild);

        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        h.assertTrue(zombie != null, "Zombie created");
        zombie.setNoAi(true);
        zombie.setHealth(9.0f); // 留出飞虫+第一口后到 tick 20 仍存活，第二/三口啃光转化为骷髅
        zombie.setPos(mPos.x + 1.4, mPos.y, mPos.z);
        h.getLevel().addFreshEntity(zombie);

        h.runAfterDelay(20, () -> {
            h.assertTrue(wild.isClinging()
                            && wild.getClingHostId() == zombie.getId()
                            && wild.getClingSlot() == MaggotEntity.CLING_BACK,
                    "Wild maggot latches onto the zombie's back automatically (clinging=" + wild.isClinging()
                            + ", host=" + wild.getClingHostId() + ", zAlive=" + zombie.isAlive()
                            + ", zHp=" + zombie.getHealth() + ", dist=" + wild.distanceTo(zombie) + ")");
            h.assertTrue(!wild.canBeSeenAsEnemy(),
                    "Maggot clinging on zombie back cannot be targeted as enemy");
            float hpBefore = wild.getHealth();
            boolean damaged = wild.hurt(h.getLevel().damageSources().mobAttack(zombie), 6.0f);
            h.assertTrue(!damaged && wild.getHealth() == hpBefore,
                    "Zombie cannot hit the maggot clinging to its back");
        });

        h.runAfterDelay(65, () -> {
            List<Skeleton> skels = h.getLevel().getEntitiesOfClass(Skeleton.class, wild.getBoundingBox().inflate(12.0));
            h.assertTrue(!skels.isEmpty(), "Back-clinging maggot chews zombie into a skeleton (zombieAlive="
                    + zombie.isAlive() + ", zombieHp=" + zombie.getHealth()
                    + ", clinging=" + wild.isClinging() + ", hunger=" + wild.getHunger() + ")");
            h.assertTrue(!wild.isClinging(), "Maggot detaches cleanly after stripping zombie");
            h.assertTrue(wild.getHunger() == 100, "Maggot is full after eating zombie off its back");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 140)
    public void swarmPackAttackLatchesFourMaggotsAndExtrasRollToErodeZombie(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 1.8, 4.5);
        for (int i = 0; i <= 8; i++) {
            for (int y = 2; y <= 3; y++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(0, y, i)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(8, y, i)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(i, y, 0)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(i, y, 8)), Blocks.STONE.defaultBlockState());
            }
        }

        Vec3 center = h.absoluteVec(new Vec3(4.8, 2.0, 4.5));
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        h.assertTrue(zombie != null, "Full HP zombie created");
        zombie.setNoAi(true);
        zombie.setPos(center.x, center.y, center.z);
        h.getLevel().addFreshEntity(zombie);

        // 6 只蛆娘（4 野生 + 2 人工），其中 4 只会各自挂上僵尸全身 4 个槽位，另外 2 只会响应集火用保龄球围攻
        MaggotEntity[] pack = new MaggotEntity[6];
        for (int i = 0; i < 6; i++) {
            MaggotEntity m = JREntities.MAGGOT.create(h.getLevel());
            h.assertTrue(m != null, "Pack maggot #" + i + " created");
            if (i < 4) {
                m.configureAsWild();
            } else {
                m.configureAsArtificial();
            }
            m.tame(player);
            m.setTrust(100);
            m.setHunger(25);
            double ang = (Math.PI * 2.0 * i) / 6.0;
            m.setPos(center.x + Math.cos(ang) * 1.4, center.y, center.z + Math.sin(ang) * 1.4);
            h.getLevel().addFreshEntity(m);
            pack[i] = m;
        }
        pack[0].rallySwarmToTarget(h.getLevel(), zombie);

        h.runAfterDelay(10, () -> {
            int attached = MaggotEntity.getClingingMaggotsOn(h.getLevel(), zombie).size();
            h.assertTrue(attached >= 2 && attached <= 4,
                    "Multiple maggots simultaneously cling onto the zombie (attached=" + attached
                            + ", zAlive=" + zombie.isAlive() + ", zHp=" + zombie.getHealth() + ")");
        });

        h.runAfterDelay(55, () -> {
            List<Skeleton> skels = h.getLevel().getEntitiesOfClass(Skeleton.class, zombie.getBoundingBox().inflate(12.0));
            h.assertTrue(!skels.isEmpty(), "Pack swarm devours full-HP zombie into a trembling skeleton");
            for (MaggotEntity m : pack) {
                h.assertTrue(!m.isClinging(), "All pack maggots detach cleanly when zombie turns to skeleton");
            }
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 80)
    public void scientificContaminatedIncubatorMdtDiapauseAndMaggotMassThawWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos incPos = h.absolutePos(new BlockPos(2, 2, 4));
        h.getLevel().setBlockAndUpdate(incPos, JRBlocks.MAGGOT_INCUBATOR.defaultBlockState());
        MaggotIncubatorBlockEntity incubator = (MaggotIncubatorBlockEntity) h.getLevel().getBlockEntity(incPos);
        h.assertTrue(incubator != null, "Incubator exists");

        // 1. 培养箱被塞入腐肉污染 -> 孵出的粉白蛆娘携带杂菌（cleanliness < 60），MDT 清创仍有效但会附带轻微反胃
        h.assertTrue(incubator.insertEgg(player), "Egg inserted");
        incubator.markContaminated();
        incubator.boostIncubation(MaggotIncubatorBlockEntity.MAX_PROGRESS, player);

        List<MaggotEntity> list = h.getLevel().getEntitiesOfClass(MaggotEntity.class, player.getBoundingBox().inflate(8.0));
        h.assertTrue(!list.isEmpty(), "Contaminated incubator still hatches maggot");
        MaggotEntity dirtyBaby = list.get(0);
        h.assertTrue(dirtyBaby.getCleanliness() < 60, "Contaminated incubator hatches non-sterile maggot");

        player.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 0));
        h.assertTrue(dirtyBaby.tryMedicalDebridement(h.getLevel(), player), "MDT debridement executes");
        h.assertTrue(!player.hasEffect(MobEffects.POISON), "MDT clears poison");
        h.assertTrue(player.hasEffect(MobEffects.CONFUSION), "Non-sterile maggot causes mild nausea warning");

        // 2. 滞育激素稳态：假结茧期间喂糖可打断羽化，安全退回三龄期
        dirtyBaby.startPseudoPupation(h.getLevel());
        h.assertTrue(dirtyBaby.getMoodState() == MaggotEntity.MOOD_PUPATING, "Pupation active before sugar");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SUGAR, 1));
        dirtyBaby.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(dirtyBaby.getMoodState() == MaggotEntity.MOOD_NORMAL,
                "Sugar stabilizes juvenile hormone and interrupts pupation");

        // 3. 蛆团发热效应（3只挂满僵尸）可融化附近玩家的细雪冻伤
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        h.assertTrue(zombie != null, "Zombie created for Maggot Mass");
        zombie.setNoAi(true);
        zombie.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(zombie);
        for (int i = 0; i < 3; i++) {
            MaggotEntity m = JREntities.MAGGOT.create(h.getLevel());
            h.assertTrue(m != null, "Mass maggot #" + i + " created");
            m.configureAsWild();
            m.setPos(zombie.getX(), zombie.getY(), zombie.getZ());
            h.getLevel().addFreshEntity(m);
            h.assertTrue(m.attachToZombieBack(h.getLevel(), zombie), "Attached maggot #" + i + " to zombie");
        }
        player.setTicksFrozen(120);
        h.runAfterDelay(20, () -> {
            h.assertTrue(player.getTicksFrozen() == 0, "42C Maggot Mass heat thaws nearby frozen player");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 90)
    public void stereotypeGagsSquashStinkCloudBowlAndBloatedTailWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        MaggotEntity wild = JREntities.MAGGOT.create(h.getLevel());
        h.assertTrue(wild != null, "Wild maggot created");
        wild.configureAsWild();
        wild.tame(player);
        wild.setTrust(100);
        wild.setHunger(100);
        wild.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(wild);

        // 1. 平时饱食度 100 仍维持精致软萌比例（<= 1.25x），仅在触发撑爆消化期时膨胀至 >= 1.80x
        h.assertTrue(wild.getTailPlumpScale() <= 1.25f,
                "Normal full maggot keeps balanced tail scale (scale=" + wild.getTailPlumpScale() + ")");
        wild.triggerHyperBloat(h.getLevel(), 200);
        h.assertTrue(wild.isHyperBloated() && wild.getTailPlumpScale() >= 1.80f,
                "Hyper-bloat event swells exaggerated bloated tail (scale=" + wild.getTailPlumpScale() + ")");

        // 2. 老板加菜互动：拿蘑菇煲右键 -> 进入 HAPPY + MOOD_FEAST
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MUSHROOM_STEW, 1));
        wild.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(wild.getMoodState() == MaggotEntity.MOOD_FEAST, "Bowl gag triggers MOOD_FEAST");

        // 3. 应激腐胺臭气弹：让附近敌人获得反胃与失明
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        h.assertTrue(zombie != null, "Zombie created for stink test");
        zombie.setNoAi(true);
        zombie.setPos(wild.getX() + 1.5, wild.getY(), wild.getZ());
        h.getLevel().addFreshEntity(zombie);
        wild.releaseStinkCloud(h.getLevel());
        h.assertTrue(zombie.hasEffect(MobEffects.CONFUSION) && zombie.hasEffect(MobEffects.BLINDNESS),
                "Putrescine stink cloud afflicts nearby enemy with nausea and blindness");

        // 4. 假爆浆压扁成薄饼 -> 45 ticks 后啵地弹回 NORMAL
        wild.triggerPancakeSquash(h.getLevel());
        h.assertTrue(wild.getMoodState() == MaggotEntity.MOOD_SQUASHED, "Squash enters MOOD_SQUASHED");
        h.runAfterDelay(50, () -> {
            h.assertTrue(wild.getMoodState() == MaggotEntity.MOOD_NORMAL,
                    "Squashed pancake maggot bounces back cleanly to MOOD_NORMAL");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 120)
    public void regurgitationFeedOwnerNibbleAndPostBloatEggLayingWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        MaggotEntity maggot = JREntities.MAGGOT.create(h.getLevel());
        h.assertTrue(maggot != null, "Maggot created");
        maggot.configureAsArtificial();
        maggot.tame(player);
        maggot.setTrust(100);
        maggot.setHunger(80);
        maggot.setPos(player.getX() + 1.2, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(maggot);

        // 1. 强制反刍喂食：饿肚子的主人恢复饱食并短暂反胃
        player.getFoodData().setFoodLevel(4);
        h.assertTrue(maggot.tryRegurgitationFeed(h.getLevel(), player, false), "Regurgitation feed triggers");
        h.assertTrue(player.getFoodData().getFoodLevel() == 10, "Player food restored by +6");
        h.assertTrue(player.hasEffect(MobEffects.CONFUSION), "Regurgitation causes brief nausea");

        // 等待新手出生无敌期（60 ticks）过后再试吃与排卵
        h.runAfterDelay(62, () -> {
            // 2. 越界试吃死皮：先扣 1.0f 微伤并进入诡异歪头凝视，8 ticks 后奶回 2.0f
            player.setHealth(12.0f);
            h.assertTrue(maggot.tryTasteOwner(h.getLevel(), player), "Owner taste nibble runs");
            h.assertTrue(player.getHealth() < 12.0f, "Nibble deals tiny 1.0f bite damage");
            h.assertTrue(maggot.getMoodState() == MaggotEntity.MOOD_CREEPY_STARE, "Nibble enters creepy stare");

            // 3. 巨型肥尾消化结束 -> 啵叽排出一颗无菌粉白蛆卵
            maggot.triggerHyperBloat(h.getLevel(), 6);
        });

        h.runAfterDelay(78, () -> {
            h.assertTrue(player.getHealth() > 12.0f, "Delayed heal restores owner health above initial");
            h.assertTrue(!maggot.isHyperBloated(), "Hyper-bloat finishes");
            h.assertTrue(maggot.countBackpackItem(JRItems.MAGGOT_EGG) > 0,
                    "Post-bloat digestion stores laid maggot egg into small backpack");
            var groundEggs = h.getLevel().getEntitiesOfClass(ItemEntity.class,
                    maggot.getBoundingBox().inflate(4.0),
                    it -> it.getItem().is(JRItems.MAGGOT_EGG));
            h.assertTrue(groundEggs.isEmpty(), "Laid maggot egg does not litter ground when backpack has space");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 120)
    public void liquefactionCrisisHandRescueWoundSessionStomachAndDeathVigilWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        MaggotEntity maggot = JREntities.MAGGOT.create(h.getLevel());
        h.assertTrue(maggot != null, "Maggot created");
        maggot.configureAsArtificial();
        maggot.tame(player);
        maggot.setTrust(70);
        maggot.setPos(player.getX() + 1.2, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(maggot);

        // 1. 真·液化围蛹危机 -> 空手右键亲手破茧掏出营救（恢复 NORMAL、提升信任、掉落蛆娘丝）
        maggot.startLiquefactionCrisis(h.getLevel());
        h.assertTrue(maggot.isLiquefying() && maggot.getMoodState() == MaggotEntity.MOOD_LIQUEFYING,
                "Liquefaction crisis enters MOOD_LIQUEFYING");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        maggot.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(!maggot.isLiquefying() && maggot.getMoodState() == MaggotEntity.MOOD_NORMAL,
                "Empty-hand interaction peels open pupal shell and rescues maggot");
        h.assertTrue(maggot.getTrust() >= 90, "Rescuing from liquefaction deepens trust");
        h.assertTrue(maggot.countBackpackItem(JRItems.MAGGOT_SILK) >= 2,
                "Peeling pupal shell stores maggot silk cleanly in small backpack");

        // 2. 创口寄居清创会话 + 胃内容物可视化状态
        player.setHealth(10.0f);
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 0));
        h.assertTrue(maggot.tryMedicalDebridement(h.getLevel(), player), "Medical debridement starts wound session");
        h.assertTrue(maggot.isWoundDebriding(), "Wound debridement session remains active for HUD live health bar");
        h.assertTrue(maggot.getStomachContent() == MaggotEntity.STOMACH_FLESH_RED,
                "Debridement sets translucent tail stomach content to STOMACH_FLESH_RED");
        float hpAfterInitial = player.getHealth();

        // 3. 主人返回死亡点后结束守候
        maggot.beginOwnerDeathVigil(player.blockPosition());
        h.assertTrue(maggot.isOnDeathVigil(), "Owner death activates quiet vigil");

        h.runAfterDelay(36, () -> {
            h.assertTrue(player.getHealth() > hpAfterInitial,
                    "Sustained wound debridement session heals additional health during nibbling pulses");
            h.assertTrue(!maggot.isOnDeathVigil(), "Returning to death spot triggers vigil reunion cleanly");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 130)
    public void perchOnCakeAndLatchOnPlayerChestDuringWoundDebridementWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 2.5, 4.5);

        // 1. 地面蛆娘触发伤口清创 -> 主动扑上玩家胸口（CLING_WOUND + FEED_WOUND），结束后自动跳回地面
        MaggotEntity medic = JREntities.MAGGOT.create(h.getLevel());
        h.assertTrue(medic != null, "Medic maggot created");
        medic.configureAsArtificial();
        medic.tame(player);
        medic.setTrust(100);
        medic.setPos(player.getX() + 1.0, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(medic);

        player.setHealth(10.0f);
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 0));
        h.assertTrue(medic.tryMedicalDebridement(h.getLevel(), player), "Debridement triggers");
        h.assertTrue(medic.isClinging() && medic.getClingSlot() == MaggotEntity.CLING_WOUND
                        && medic.getFeedingSurface() == MaggotEntity.FEED_WOUND,
                "Ground maggot latches onto player chest in CLING_WOUND during debridement");

        // 2. 饥饿蛆娘靠近地面蛋糕 -> 直接爬上蛋糕表面伏趴埋头啃食（isPerchedOnCake + FEED_CAKE）
        BlockPos cakePos = h.absolutePos(new BlockPos(6, 2, 4));
        h.getLevel().setBlockAndUpdate(cakePos, Blocks.CAKE.defaultBlockState());
        MaggotEntity eater = JREntities.MAGGOT.create(h.getLevel());
        h.assertTrue(eater != null, "Cake eater maggot created");
        eater.configureAsArtificial();
        eater.setHunger(40);
        eater.setPos(cakePos.getX() + 0.5, cakePos.getY(), cakePos.getZ() - 1.1);
        h.getLevel().addFreshEntity(eater);

        h.runAfterDelay(55, () -> {
            h.assertTrue(eater.isPerchedOnCake()
                            && eater.getFeedingSurface() == MaggotEntity.FEED_CAKE
                            && eater.getY() >= cakePos.getY() + 0.35,
                    "Maggot perches on top of the cake surface to eat (y=" + eater.getY()
                            + ", cakeY=" + cakePos.getY() + ", feed=" + eater.getFeedingSurface() + ")");
        });

        h.runAfterDelay(96, () -> {
            h.assertTrue(!medic.isClinging() && medic.getFeedingSurface() == MaggotEntity.FEED_NONE,
                    "Medic maggot detaches cleanly back to ground after wound debridement completes");
            int bites = h.getLevel().getBlockState(cakePos).is(Blocks.CAKE)
                    ? h.getLevel().getBlockState(cakePos).getValue(net.minecraft.world.level.block.CakeBlock.BITES)
                    : 7;
            h.assertTrue(bites > 0, "Perched maggot bites into the cake while lying on top of it");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 80)
    public void maggotSmallBackpackStoresOutputsOpensAndDropsOnDeath(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        MaggotEntity maggot = JREntities.MAGGOT.create(h.getLevel());
        h.assertTrue(maggot != null, "Maggot created");
        maggot.configureAsArtificial();
        maggot.tame(player);
        maggot.setTrust(100);
        maggot.setPos(player.getX() + 1.2, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(maggot);

        // Ignore pre-existing items from adjacent structures; every interaction below is synchronous.
        var floor = maggot.getBoundingBox().inflate(4.0);
        var previousDrops = h.getLevel().getEntitiesOfClass(ItemEntity.class, floor);
        // 1. 连续喂腐肉产出凝胶/蛆娘丝：应直接收进小背包，地上不留杂物
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ROTTEN_FLESH, 2));
        maggot.mobInteract(player, InteractionHand.MAIN_HAND);
        maggot.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(player.getMainHandItem().isEmpty() && maggot.getStomachContent() == MaggotEntity.STOMACH_ROT_GREEN,
                "The last rotten food in a stack is recognized before it is consumed");
        int storedRewards = maggot.countBackpackItem(JRItems.MAGGOT_NUTRIENT_GEL)
                + maggot.countBackpackItem(JRItems.MAGGOT_SILK);
        h.assertTrue(storedRewards >= 1, "Feeding garbage stores digestion output in maggot backpack");
        var groundBefore = h.getLevel().getEntitiesOfClass(ItemEntity.class, floor, item -> !previousDrops.contains(item));
        h.assertTrue(groundBefore.isEmpty(), "No loose output items dropped on the ground");

        // 2. 手持箱子右键打开小背包（2×9 = 18 格）
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHEST, 1));
        maggot.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(player.containerMenu instanceof ChestMenu cm && cm.getRowCount() == MaggotBackpackContainer.ROWS,
                "Right-clicking with chest opens 2-row small backpack menu");
        player.closeContainer();

        // 3. 潜行手持普通工具（如铁镐）右键也可打开小背包
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE, 1));
        maggot.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(player.containerMenu instanceof ChestMenu,
                "Sneak-right-clicking with ordinary tool opens small backpack menu");
        player.closeContainer();

        // 4. 背包满时不往地上乱丢拾荒杂物（dropOverflow=false）
        maggot.getBackpack().clearContent();
        for (int i = 0; i < MaggotBackpackContainer.SIZE; i++) {
            maggot.getBackpack().setItem(i, new ItemStack(Items.DIAMOND, 1));
        }
        ItemStack leftover = maggot.storeInBackpack(h.getLevel(), new ItemStack(Items.OAK_LEAVES, 1), false);
        h.assertTrue(!leftover.isEmpty(), "Full backpack returns leftover item");
        var groundWhenFull = h.getLevel().getEntitiesOfClass(ItemEntity.class, floor, item -> !previousDrops.contains(item));
        h.assertTrue(groundWhenFull.isEmpty(), "Non-overflow store does not litter ground when backpack is full");

        // 5. 蛆娘死亡时小背包物品安全掉落
        maggot.hurt(h.getLevel().damageSources().genericKill(), 1000.0f);
        var droppedDiamonds = h.getLevel().getEntitiesOfClass(ItemEntity.class, floor,
                it -> !previousDrops.contains(it) && it.getItem().is(Items.DIAMOND));
        h.assertTrue(droppedDiamonds.stream().mapToInt(it -> it.getItem().getCount()).sum() == MaggotBackpackContainer.SIZE,
                "All backpack contents must drop exactly once when the maggot dies");
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 80)
    public void maggotSkipsUnreachableTargetsBehindWallAndHighShelf(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 1.5, 4.5);
        // 在 x = 4 砌一堵 3 格高的石墙把平台完全隔成左右两半（x=0..3 与 x=5..8）
        for (int dz = 0; dz <= 8; dz++) {
            for (int dy = 2; dy <= 4; dy++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(4, dy, dz)), Blocks.STONE.defaultBlockState());
            }
        }
        // 在左侧造一个 2 格高架放箱子（高度差超限）
        h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(2, 2, 2)), Blocks.STONE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(2, 3, 2)), Blocks.STONE.defaultBlockState());
        BlockPos highChest = h.absolutePos(new BlockPos(2, 4, 2));
        h.getLevel().setBlockAndUpdate(highChest, Blocks.CHEST.defaultBlockState());

        // 在墙后放蛋糕、掉落腐肉和僵尸
        BlockPos walledCake = h.absolutePos(new BlockPos(6, 2, 4));
        h.getLevel().setBlockAndUpdate(walledCake, Blocks.CAKE.defaultBlockState());

        Vec3 walledItemPos = h.absoluteVec(new Vec3(6.5, 2.2, 5.5));
        ItemEntity walledFood = new ItemEntity(h.getLevel(), walledItemPos.x, walledItemPos.y, walledItemPos.z,
                new ItemStack(Items.ROTTEN_FLESH, 1));
        h.getLevel().addFreshEntity(walledFood);

        Zombie walledZombie = EntityType.ZOMBIE.create(h.getLevel());
        h.assertTrue(walledZombie != null, "Walled zombie created");
        walledZombie.setNoAi(true);
        Vec3 walledZombiePos = h.absoluteVec(new Vec3(6.5, 2.0, 3.0));
        walledZombie.setPos(walledZombiePos.x, walledZombiePos.y, walledZombiePos.z);
        h.getLevel().addFreshEntity(walledZombie);

        // 在同一侧空地放一个可达的甜浆果掉落物
        Vec3 reachableFoodPos = h.absoluteVec(new Vec3(2.2, 2.2, 6.5));
        ItemEntity reachableFood = new ItemEntity(h.getLevel(), reachableFoodPos.x, reachableFoodPos.y, reachableFoodPos.z,
                new ItemStack(Items.SWEET_BERRIES, 1));
        h.getLevel().addFreshEntity(reachableFood);

        MaggotEntity wild = JREntities.MAGGOT.create(h.getLevel());
        h.assertTrue(wild != null, "Wild maggot created");
        wild.configureAsWild();
        wild.tame(player);
        wild.setTrust(100);
        wild.setHunger(40);
        Vec3 startPos = h.absoluteVec(new Vec3(2.2, 2.0, 4.5));
        wild.setPos(startPos.x, startPos.y, startPos.z);
        h.getLevel().addFreshEntity(wild);

        // 等待 2 tick 落地稳定后校验可达性判定：墙后蛋糕/腐肉/僵尸与 2 格高架箱子全部判定不可达；同侧甜浆果判定可达
        h.runAfterDelay(2, () -> {
            h.assertTrue(!wild.isBlockReachable(walledCake, 1.75, 1.25),
                    "Cake behind solid wall is detected as unreachable");
            h.assertTrue(!wild.isBlockReachable(highChest, 1.65, 0.8),
                    "Chest on 2-block high shelf is detected as unreachable");
            h.assertTrue(!wild.isEntityReachable(walledFood, 1.8, 1.35),
                    "Dropped food behind solid wall is detected as unreachable");
            h.assertTrue(!wild.isEntityReachable(walledZombie, 2.35, 1.6),
                    "Zombie behind solid wall is detected as unreachable");
            h.assertTrue(wild.isEntityReachable(reachableFood, 1.8, 1.35),
                    "Dropped food on same open floor is detected as reachable");
        });

        // 放开跑 55 ticks：应吃掉同侧甜浆果，同时没有卡在墙后僵尸/腐肉上
        h.runAfterDelay(55, () -> {
            h.assertTrue(!reachableFood.isAlive(), "Maggot eats the reachable food instead of getting stuck on walled targets");
            h.assertTrue(walledFood.isAlive(), "Walled-off food remains untouched");
            h.assertTrue(!wild.isClinging(), "Maggot never clips through wall to latch onto walled zombie");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 100)
    public void liveCookingStruggleRescueDishAndOnsenWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos firePos = h.absolutePos(new BlockPos(4, 2, 2));
        BlockPos potPos = firePos.above();
        h.getLevel().setBlockAndUpdate(firePos, Blocks.CAMPFIRE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(potPos, JRBlocks.MAGGOT_COOKING_POT.defaultBlockState());

        // 1. 直接把活体蛆娘丢进热炖锅 -> 进入发抖挣扎状态
        MaggotEntity m1 = JREntities.MAGGOT.create(h.getLevel());
        h.assertTrue(m1 != null, "Maggot #1 created");
        m1.configureAsArtificial();
        m1.setCustomName(Component.literal("小粉"));
        m1.setFlavorType(MaggotEntity.FLAVOR_HONEY);
        m1.setPos(potPos.getX() + 0.5, potPos.getY() + 0.4, potPos.getZ() + 0.5);
        h.getLevel().addFreshEntity(m1);

        MaggotCookingPotBlockEntity potBe = (MaggotCookingPotBlockEntity) h.getLevel().getBlockEntity(potPos);
        if (JRConfig.isMaggotCookingEnabled()) {
            h.assertTrue(MaggotCookingController.tryStartCooking(h.getLevel(), m1, potPos, player),
                    "Live maggot enters heated cooking pot");
            h.assertTrue(m1.isBeingCooked() && m1.getMoodState() == MaggotEntity.MOOD_COOKING_STRUGGLE,
                    "Live maggot enters shivering & struggling cooking mood");

            // 2. 空手右键可紧急捞出营救
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            m1.mobInteract(player, InteractionHand.MAIN_HAND);
            h.assertTrue(!m1.isBeingCooked() && m1.isAlive(), "Empty-hand interact rescues live maggot from pot");

            // 3. 重新下锅并加速煮到 100% -> 锅内产出保留宠名与高星级的定制浓汤
            m1.setCookingEscapeCooldown(0);
            h.assertTrue(MaggotCookingController.tryStartCooking(h.getLevel(), m1, potPos, player),
                    "Maggot re-enters pot");
            m1.setCookingTicks(m1.getCookingDuration() - 1);
            MaggotCookingController.tickCookingMaggot(h.getLevel(), m1);
            h.assertTrue(m1.isRemoved(), "Finished cooking consumes live entity into dish");
            h.assertTrue(potBe != null && !potBe.getFinishedDish().isEmpty(), "Pot stores finished dish");
            ItemStack dish = potBe.takeFinishedDish();
            h.assertTrue(dish.is(JRItems.MAGGOT_SIMMER_SOUP), "Produces simmered maggot soup");
            h.assertTrue(dish.getHoverName().getString().contains("小粉"), "Dish preserves pet custom name");
            h.assertTrue(MaggotDishItem.getStarRating(dish) >= 4, "Clean honey-flavored artificial maggot earns high stars");
        } else {
            h.assertTrue(!MaggotCookingController.tryCaptureNearbyHotCookware(h.getLevel(), m1), "No automatic capture");
            h.assertTrue(!MaggotCookingController.tryStartCooking(h.getLevel(), m1, firePos, player), "Campfire blocked");
            h.assertTrue(!MaggotCookingController.tryStartCooking(h.getLevel(), m1, potPos, player), "Empty pot blocked");
            h.assertTrue(!m1.isBeingCooked() && m1.isAlive() && !potBe.isCookingActive(), "Nothing was consumed");
        }

        // 4. 牛奶 + 蜂蜜 + 已驯服粉白蛆娘 -> 触发无伤温泉泡澡反转彩蛋
        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(potPos), net.minecraft.core.Direction.UP, potPos, false);
        for (var ingredient : List.of(Items.MILK_BUCKET, Items.HONEY_BOTTLE)) {
            ItemStack dose = new ItemStack(ingredient);
            player.setItemInHand(InteractionHand.MAIN_HAND, dose);
            h.getLevel().getBlockState(potPos).use(h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(dose.isEmpty(), "A bath consumes one " + ingredient);
        }
        h.assertTrue(potBe.getSeasonings().equals(List.of("milk", "honey")), "Both ingredients reached the pot");
        if (!JRConfig.isMaggotCookingEnabled()) {
            for (var extra : List.of(Items.SUGAR, Items.ROTTEN_FLESH, Items.MILK_BUCKET)) {
                ItemStack dose = new ItemStack(extra);
                player.setItemInHand(InteractionHand.MAIN_HAND, dose);
                h.getLevel().getBlockState(potPos).use(h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
                h.assertTrue(dose.getCount() == 1, "Redundant or incompatible ingredients remain in hand");
            }
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (!JRConfig.isMaggotCookingEnabled()) {
            h.assertTrue(!MaggotCookingController.tryStartCooking(h.getLevel(), m1, potPos, player),
                    "An untamed maggot cannot enter even a prepared bath");
        }
        MaggotEntity m2 = JREntities.MAGGOT.create(h.getLevel());
        h.assertTrue(m2 != null, "Maggot #2 created");
        m2.configureAsArtificial();
        m2.tame(player);
        m2.setPos(potPos.getX() + 0.5, potPos.getY() + 0.4, potPos.getZ() + 0.5);
        h.getLevel().addFreshEntity(m2);
        h.assertTrue(m2.attachToHost(player, MaggotEntity.CLING_HEAD), "Bath guest clings to owner");
        h.getLevel().getBlockState(potPos).use(h.getLevel(), player, InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(potPos), net.minecraft.core.Direction.UP, potPos, false));
        h.assertTrue(m2.getCookMode() == MaggotEntity.COOK_MODE_ONSEN && !m2.isClinging(), "Milk+honey activates a bath");
        h.assertTrue(m2.getMoodState() == MaggotEntity.MOOD_COOKING_ONSEN, "Guest relaxes from the start");
        if (!JRConfig.isMaggotCookingEnabled()) {
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            m2.mobInteract(player, InteractionHand.MAIN_HAND);
            h.assertTrue(m2.isAlive() && potBe.getFinishedDish().isEmpty(), "A blade cannot harm a bath guest");
            player.setShiftKeyDown(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            h.assertTrue(m2.getCookMode() == MaggotEntity.COOK_MODE_ONSEN, "A blade cannot end or change the bath");
        }
        m2.setCookingTicks(m2.getCookingDuration() - 1);
        MaggotCookingController.tickCookingMaggot(h.getLevel(), m2);
        h.assertTrue(m2.isAlive() && !m2.isBeingCooked(), "Onsen maggot survives happily and hops out");
        h.assertTrue(potBe.getFinishedDish().is(JRItems.MAGGOT_ONSEN_PUDDING), "Onsen bath yields onsen milk pudding");
        h.getLevel().getBlockState(potPos).use(h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(potBe.getFinishedDish().isEmpty() && player.getInventory().countItem(JRItems.MAGGOT_ONSEN_PUDDING) == 1,
                "Empty-hand interaction collects one pudding");
        h.assertTrue(m2.getHealth() == m2.getMaxHealth() && m2.getHunger() == 100 && m2.getCleanliness() == 100,
                "The bath restores the guest");

        // 5. 潜行 + 空碗活捉 -> LiveMaggotBowlItem 保留属性并可重新放回
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOWL, 1));
        m2.mobInteract(player, InteractionHand.MAIN_HAND);
        if (JRConfig.allowLiveBowl()) {
            h.assertTrue(m2.isRemoved(), "Live bowl capture stores entity");
            ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
            h.assertTrue(held.is(JRItems.LIVE_MAGGOT_BOWL), "Player receives live maggot bowl");
            MaggotEntity spawned = LiveMaggotBowlItem.spawnFromBowl(h.getLevel(), held, player.getX(), player.getY(), player.getZ(), player);
            h.assertTrue(spawned != null && spawned.isAlive() && spawned.isTame(), "Live bowl spawns back tamed maggot");
        } else {
            h.assertTrue(m2.isAlive() && player.getMainHandItem().is(Items.BOWL), "Live bowl capture disabled");
        }
        player.setShiftKeyDown(false);

        // 6. 抽卡品质、附魔流光、长效 Buff（>=3 分钟起）与盲盒词条验证
        MaggotEntity m3 = JREntities.MAGGOT.create(h.getLevel());
        h.assertTrue(m3 != null, "Maggot #3 created");
        m3.configureAsArtificial();
        m3.setFlavorType(MaggotEntity.FLAVOR_HONEY);
        m3.setCookingChefUuid(player.getUUID());
        ItemStack urDish = MaggotDishItem.createDish(JRItems.MAGGOT_SIMMER_SOUP, m3,
                MaggotDishItem.METHOD_SIMMER, MaggotCulinaryGacha.Rarity.UR);
        h.assertTrue(MaggotCulinaryGacha.readRarity(urDish) == MaggotCulinaryGacha.Rarity.UR, "UR rarity persisted");
        h.assertTrue(urDish.hasFoil(), "UR dish has glint");
        h.assertTrue(MaggotCulinaryGacha.readTraits(urDish).size() == 3, "UR dish rolls 3 distinct gacha traits");

        urDish.finishUsingItem(h.getLevel(), player);
        MobEffectInstance warm = player.getEffect(JREffects.WARM_BELLY_EFFECT);
        h.assertTrue(warm != null && warm.getDuration() >= 10000, "UR soup grants very long warm belly duration");
        MobEffectInstance abs = player.getEffect(MobEffects.ABSORPTION);
        h.assertTrue(abs != null && abs.getDuration() >= 20000, "UR soup grants 20-min mega absorption");

        // 7. 隐性保底验证：连续 8 抽内必定至少出一次 SSR 或 UR
        UUID pityChef = UUID.randomUUID();
        boolean hitGold = false;
        for (int i = 0; i < 8; i++) {
            MaggotCulinaryGacha.Rarity rolled = MaggotCulinaryGacha.rollRarity(h.getLevel().getRandom(), pityChef,
                    false, 100, MaggotEntity.FLAVOR_NONE, MaggotEntity.STOMACH_EMPTY, List.of(), MaggotDishItem.METHOD_SIMMER);
            if (rolled == MaggotCulinaryGacha.Rarity.SSR || rolled == MaggotCulinaryGacha.Rarity.UR) {
                hitGold = true;
                break;
            }
        }
        h.assertTrue(hitGold, "Soft pity guarantees SSR or UR within 8 pulls");

        // 8. 餐桌盛宴 4 连抽方块验证
        BlockPos platterPos = h.absolutePos(new BlockPos(2, 2, 2));
        h.getLevel().setBlockAndUpdate(platterPos, JRBlocks.MAGGOT_FEAST_PLATTER.defaultBlockState());
        h.getLevel().getBlockState(platterPos).use(h.getLevel(), player, InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(platterPos), net.minecraft.core.Direction.UP, platterPos, false));
        h.assertTrue(h.getLevel().getBlockState(platterPos).getValue(MaggotFeastPlatterBlock.SERVINGS) == 3,
                "Feast platter scoop reduces servings to 3 and runs tabletop gacha pull");
        h.succeed();
    }

    private static int countDrops(GameTestHelper h, net.minecraft.world.phys.AABB area, net.minecraft.world.item.Item item) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, area, e -> e.isAlive() && e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    @GameTest(template = "test_empty", timeoutTicks = 60)
    public void swarmJarReleasesOneOrAllAndPreservesTamedMaggots(GameTestHelper h) {
        ServerPlayer owner = survivalPlayer(h, 2.5, 2.5);
        var level = h.getLevel();
        Vec3 center = h.absoluteVec(new Vec3(2.5, 2.1, 2.5));
        for (int i = 0; i < 4; i++) {
            var maggot = JREntities.MAGGOT.create(level);
            h.assertTrue(maggot != null, "Maggot created");
            if (i == 0) {
                maggot.configureAsArtificial();
                maggot.tame(owner);
                maggot.setCustomName(Component.literal("Pearl"));
                maggot.getBackpack().setItem(0, new ItemStack(Items.AMETHYST_SHARD, 3));
                maggot.setFlavorType(MaggotEntity.FLAVOR_GLOW);
            } else {
                maggot.configureAsWild();
            }
            maggot.setPos(center.x + i * 0.3, center.y, center.z);
            level.addFreshEntity(maggot);
        }
        ItemStack jar = new ItemStack(JRItems.MAGGOT_SWARM_JAR);
        h.assertTrue(MaggotSwarmJarItem.scoopNearby(level, jar, center, owner) == 4, "Collected the group");
        h.assertTrue(MaggotSwarmJarItem.releaseFromJar(level, jar, center.x, center.y, center.z, owner, false) == 1
                && MaggotSwarmJarItem.getCount(jar) == 3, "Sneaking releases one");
        h.assertTrue(MaggotSwarmJarItem.releaseFromJar(level, jar, center.x, center.y, center.z, owner, true) == 3
                && MaggotSwarmJarItem.getCount(jar) == 0, "Regular use releases the rest");
        var area = new net.minecraft.world.phys.AABB(center.x - 2, center.y - 2, center.z - 2,
                center.x + 2, center.y + 2, center.z + 2);
        var released = level.getEntitiesOfClass(MaggotEntity.class, area, MaggotEntity::isAlive);
        var pearl = released.stream().filter(m -> m.isOwnedBy(owner) && m.hasCustomName()
                && "Pearl".equals(m.getCustomName().getString()) && m.getFlavorType() == MaggotEntity.FLAVOR_GLOW)
                .findFirst().orElse(null);
        h.assertTrue(pearl != null, "Jar preserved the name, owner and glow flavor");
        h.assertTrue(released.size() == 4 && released.stream().allMatch(m -> m.getBackpack().isEmpty())
                && countDrops(h, area, Items.AMETHYST_SHARD) == 3,
                "Bulk capture drops backpack contents once and releases empty backpacks");

        pearl.getBackpack().setItem(0, new ItemStack(Items.EMERALD, 5));
        MaggotSwarmJarItem.captureSingle(level, jar, pearl, owner);
        h.assertTrue(pearl.isRemoved() && MaggotSwarmJarItem.getCount(jar) == 1,
                "Single capture stores the selected pet");
        h.assertTrue(MaggotSwarmJarItem.releaseFromJar(level, jar, center.x, center.y, center.z, owner, false) == 1,
                "Single capture releases exactly one pet");
        var pets = level.getEntitiesOfClass(MaggotEntity.class, area, m -> m.isAlive() && m.isOwnedBy(owner));
        h.assertTrue(pets.size() == 1 && pets.get(0).getBackpack().isEmpty()
                && countDrops(h, area, Items.EMERALD) == 5 && countDrops(h, area, Items.AMETHYST_SHARD) == 3,
                "Single capture drops the new stack once and cannot duplicate previous contents");
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 40)
    public void wildMaggotsShareAreaLimitAndCooldown(GameTestHelper h) {
        ServerPlayer owner = survivalPlayer(h, 4.5, 4.5);
        SpawnHistoryFixture.runIsolated(h.getLevel(), () -> checkWildPopulation(h, owner));
        h.succeed();
    }

    private static void checkWildPopulation(GameTestHelper h, ServerPlayer owner) {
        var level = h.getLevel();
        h.assertTrue(SpawnPlacements.getPlacementType(JREntities.MAGGOT) == SpawnPlacements.Type.ON_GROUND,
                "Natural spawning requires solid ground");
        h.assertTrue(JRConfig.maggotSpawnRadius() == 64 && JRConfig.maggotSpawnLimit() == 2
                && JRConfig.maggotSpawnCooldownTicks() == 24_000, "Wild defaults: 64 blocks, two, 20 minutes");
        Vec3 origin = h.absoluteVec(new Vec3(4.5, 150, 4.5));
        h.assertTrue(MaggotEcologyController.canSpawnWild(level, origin), "Fresh isolated area allows an initial spawn");
        MaggotEntity first = JREntities.MAGGOT.create(level);
        MaggotEntity second = JREntities.MAGGOT.create(level);
        MaggotEntity third = JREntities.MAGGOT.create(level);
        for (MaggotEntity m : List.of(first, second, third)) {
            m.configureAsWild();
            m.setPos(origin);
            level.addFreshEntity(m);
        }
        third.configureAsArtificial();
        ItemEntity rotten = new ItemEntity(level, origin.x, origin.y, origin.z, new ItemStack(Items.ROTTEN_FLESH, 4));
        level.addFreshEntity(rotten);
        h.assertTrue(!MaggotEcologyController.canSpawnWild(level, origin), "Two wild maggots reach the local limit");
        h.assertTrue(MaggotEcologyController.spawnWildFromRotten(level, rotten) == null && rotten.getItem().getCount() == 4,
                "Blocked spawns leave the rotten flesh intact");
        first.tame(owner);
        second.setCustomName(Component.literal("Named"));
        h.assertTrue(MaggotEcologyController.canSpawnWild(level, origin), "Named, tamed and artificial pets are exempt");
        MaggotEntity wild = MaggotEcologyController.spawnWildFromRotten(level, rotten);
        h.assertTrue(wild != null && wild.isWild() && rotten.getItem().getCount() == 2, "One successful spawn costs two flesh");
        wild.discard();
        h.assertTrue(!MaggotEcologyController.canSpawnWild(level, origin.add(63, 0, 0))
                && MaggotEcologyController.canSpawnWild(level, origin.add(65, 0, 0)), "Cooldown covers the local radius only");
        h.assertTrue(MaggotEcologyController.spawnWildFromRotten(level, rotten) == null && rotten.getItem().getCount() == 2,
                "A new drop cannot bypass the local cooldown");
        h.assertTrue(!third.checkSpawnRules(level, MobSpawnType.NATURAL), "Biome spawns share the cooldown");
        h.assertTrue(third.getMaxSpawnClusterSize() == 1, "Wild spawns are solitary");
        for (MaggotEntity m : List.of(first, second, third)) m.discard();
        rotten.discard();
    }

    @GameTest(template = "test_empty", timeoutTicks = 40)
    public void bathPuddingExcludesHatchlingsAndOldTrait(GameTestHelper h) {
        var level = h.getLevel();
        var random = net.minecraft.util.RandomSource.create(7082L);
        for (int i = 0; i < 128; i++) {
            var traits = MaggotCulinaryGacha.rollTraits(random, MaggotCulinaryGacha.Rarity.UR,
                    MaggotEntity.FLAVOR_NONE, MaggotDishItem.METHOD_ONSEN, false);
            h.assertTrue(traits.size() == 3 && !traits.contains(MaggotCulinaryGacha.Trait.EGG_GIFT),
                    "The pudding has its full trait count and no hatching bonus");
        }
        ItemStack old = new ItemStack(JRItems.MAGGOT_ONSEN_PUDDING);
        MaggotCulinaryGacha.applyGachaToDish(old, MaggotCulinaryGacha.Rarity.SR,
                List.of(MaggotCulinaryGacha.Trait.EGG_GIFT, MaggotCulinaryGacha.Trait.COMPOUND_RADAR));
        h.assertTrue(MaggotCulinaryGacha.readTraits(old).equals(List.of(MaggotCulinaryGacha.Trait.COMPOUND_RADAR)),
                "Legacy pudding ignores the old trait but keeps other bonuses");
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        MaggotCulinaryGacha.applyTraitsOnConsume(level, player, List.of(MaggotCulinaryGacha.Trait.EGG_GIFT));
        h.assertTrue(player.getInventory().countItem(JRItems.MAGGOT_EGG) == 1, "Other dishes give a manual egg only");
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 40)
    public void cookingConfigAppliesToCreativeSearchAndRecipeBook(GameTestHelper h) {
        var level = h.getLevel();
        boolean enabled = JRConfig.isMaggotCookingEnabled();
        boolean hasRecipe = level.getServer().getRecipeManager().byKey(
                ResourceLocation.fromNamespaceAndPath("justarod", "maggot_feast_platter")).isPresent();
        h.assertTrue(enabled == hasRecipe, "Only full cooking loads the feast recipe");
        CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), false, level.registryAccess());
        var search = CreativeModeTabs.searchTab();
        h.assertTrue(search.contains(new ItemStack(JRItems.LIVE_MAGGOT_BOWL)) == JRConfig.allowLiveBowl(),
                "The live bowl has its own visibility setting");
        for (var item : List.of(JRItems.MAGGOT_SIMMER_SOUP, JRItems.MAGGOT_SKILLET_ROAST, JRItems.MAGGOT_LIVE_SASHIMI,
                JRBlocks.MAGGOT_FEAST_PLATTER.asItem())) {
            h.assertTrue(search.contains(new ItemStack(item)) == enabled, "Cooking-only item visibility: " + item);
        }
        h.assertTrue(search.contains(new ItemStack(JRBlocks.MAGGOT_COOKING_POT))
                && search.contains(new ItemStack(JRItems.MAGGOT_ONSEN_PUDDING))
                && search.contains(new ItemStack(JRItems.MAGGOT_SWARM_JAR)), "Bath and storage remain visible");
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 40)
    public void legacyBowlStillReleasesTheStoredPet(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        var level = h.getLevel();
        MaggotEntity guest = JREntities.MAGGOT.create(level);
        guest.configureAsArtificial();
        guest.tame(player);
        guest.setCustomName(Component.literal("泡泡"));
        guest.setSoot(MaggotAccidents.SOUL);
        guest.setCookingEscapeCooldown(123);
        ItemStack bowl = LiveMaggotBowlItem.captureFrom(guest);
        player.setItemInHand(InteractionHand.MAIN_HAND, bowl);
        BlockPos pos = h.absolutePos(new BlockPos(3, 1, 3));
        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
        bowl.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        var pets = level.getEntitiesOfClass(MaggotEntity.class, player.getBoundingBox().inflate(4),
                m -> m.isAlive() && m.isOwnedBy(player) && m.hasCustomName() && "泡泡".equals(m.getCustomName().getString()));
        h.assertTrue(pets.size() == 1 && !pets.get(0).isBeingCooked(), "A legacy bowl releases its named pet safely");
        h.assertTrue(pets.get(0).getSoot() == MaggotAccidents.SOUL && pets.get(0).getCookingEscapeCooldown() == 123,
                "The bowl preserves soot and cooldown");
        h.assertTrue(bowl.isEmpty() && player.getInventory().countItem(Items.BOWL) == 1, "Returns an empty bowl");
        h.succeed();
    }

    private static MaggotEntity guestAt(GameTestHelper h, BlockPos pos, double height, ServerPlayer owner) {
        var guest = JREntities.MAGGOT.create(h.getLevel());
        if (owner == null) guest.configureAsWild();
        else {
            guest.configureAsArtificial();
            guest.tame(owner);
        }
        guest.setPos(pos.getX() + 0.5, pos.getY() + height, pos.getZ() + 0.5);
        h.assertTrue(h.getLevel().addFreshEntity(guest), "Spawn test guest");
        return guest;
    }

    private static ItemStack emptyBowlAt(ServerPlayer player, MaggotEntity guest, BlockPos pos) {
        ItemStack bowl = LiveMaggotBowlItem.captureFrom(guest);
        guest.discard();
        player.setItemInHand(InteractionHand.MAIN_HAND, bowl);
        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
        bowl.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        return bowl;
    }

    @GameTest(template = "test_empty", timeoutTicks = 40)
    public void cauldronEscapeUsesCumulativeOddsAndSurvivesReload(GameTestHelper h) {
        h.assertTrue(MaggotAccidents.escapeTick(false, 0.5) == 44 && MaggotAccidents.escapeTick(false, 1) == 88,
                "Wild escapes reach 50% at 20% progress and 100% at 40%");
        h.assertTrue(MaggotAccidents.escapeTick(true, 0.25) == 88 && MaggotAccidents.escapeTick(true, 1) == 176,
                "Tamed escapes reach 25% at 40% progress and 100% at 80%");
        var level = h.getLevel();
        var owner = survivalPlayer(h, 1.5, 2.5);
        BlockPos pos = h.absolutePos(new BlockPos(4, 3, 4));
        level.setBlockAndUpdate(pos.below(), Blocks.CAMPFIRE.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState());
        for (boolean tame : new boolean[]{false, true}) {
            var guest = guestAt(h, pos, 0.45, tame ? owner : null);
            if (tame) guest.configureAsWild(); // Taming, not skin, sets the odds.
            boolean started = MaggotCookingController.tryCaptureNearbyHotCookware(level, guest);
            h.assertTrue(started == JRConfig.allowCookwareAccidents(), "Accident setting governs hot water");
            if (!started) {
                guest.discard();
                continue;
            }
            h.assertTrue(guest.getCookMode() == MaggotEntity.COOK_MODE_ESCAPE, "No dish mode on accidental entry");
            CompoundTag tag = guest.saveWithoutId(new CompoundTag());
            int target = JRNbtBridge.getIntOr(tag, "MaggotEscapeAt", -1);
            h.assertTrue(target > 0 && target <= (tame ? 176 : 88), "Escape time bounded");
            var reloaded = JREntities.MAGGOT.create(level);
            reloaded.load(tag);
            h.assertTrue(reloaded.getMoodState() == MaggotEntity.MOOD_COOKING_STRUGGLE, "Reload preserves the reaction");
            for (int tick = 1; tick <= target; ++tick) {
                h.assertTrue(reloaded.isBeingCooked(), "Reload did not reroll the time");
                MaggotCookingController.tickCookingMaggot(level, reloaded);
            }
            h.assertTrue(!reloaded.isBeingCooked() && reloaded.isAlive() && !reloaded.noPhysics && !reloaded.isNoGravity()
                    && reloaded.getDeltaMovement().y > 0 && reloaded.getDeltaMovement().horizontalDistanceSqr() > 0,
                    "Jumps clear at the saved time, even without a chef");
            h.assertTrue(reloaded.getCookingEscapeCooldown() == 600, "No immediate second accident");
            guest.discard();
        }
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 40)
    public void hotWaterRescueRequiresAnActivePlayer(GameTestHelper h) {
        var player = survivalPlayer(h, 2.5, 4.5);
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(4, 3, 4));
        level.setBlockAndUpdate(pos.below(), Blocks.CAMPFIRE.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState());
        var pet = guestAt(h, pos, 0.45, player);
        if (!MaggotCookingController.tryCaptureNearbyHotCookware(level, pet)) {
            h.assertTrue(!JRConfig.allowCookwareAccidents(), "Expected hot water accident");
            h.succeed();
            return;
        }
        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        h.assertTrue(!MaggotCookingController.onUseBlock(player, level, InteractionHand.MAIN_HAND, hit).consumesAction()
                && pet.isBeingCooked(), "Spectator cannot interact with the cauldron");
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        h.assertTrue(MaggotCookingController.onUseBlock(player, level, InteractionHand.MAIN_HAND, hit).consumesAction()
                && !pet.isBeingCooked() && pet.getCookingPotPos() == null && pet.isAlive(), "Empty hand rescues once");
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 40)
    public void bowlHotWaterRescueAndColdWash(GameTestHelper h) {
        var player = survivalPlayer(h, 2.5, 4.5);
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(4, 3, 4));
        level.setBlockAndUpdate(pos.below(), Blocks.CAMPFIRE.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState());
        var hot = emptyBowlAt(player, guestAt(h, pos, 1, player), pos);
        var pet = MaggotCookingController.findCookingMaggotAt(level, pos);
        if (JRConfig.allowCookwareAccidents()) {
            h.assertTrue(hot.isEmpty() && pet != null && pet.getCookMode() == MaggotEntity.COOK_MODE_ESCAPE, "Bowl starts safe escape");
            int trust = pet.getTrust();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SUGAR));
            pet.mobInteract(player, InteractionHand.MAIN_HAND);
            h.assertTrue(pet.isBeingCooked() && pet.getCookingSeasonings().isEmpty(), "Cannot turn accident into a recipe");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            pet.mobInteract(player, InteractionHand.MAIN_HAND);
            h.assertTrue(pet.isAlive() && !pet.isBeingCooked() && pet.getTrust() == trust + 3
                    && pet.getCookingEscapeCooldown() == 600, "Rescuing her grants trust and cooldown");
            pet.discard();
        } else {
            h.assertTrue(!hot.isEmpty() && pet == null, "Disabled accident keeps the bowl");
        }
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        var dirty = guestAt(h, pos, 1, player);
        dirty.setSoot(MaggotAccidents.SOUL);
        dirty.setCleanliness(80);
        dirty.setCookingEscapeCooldown(500);
        var cold = emptyBowlAt(player, dirty, pos);
        var washed = level.getEntitiesOfClass(MaggotEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(2),
                m -> m.isAlive() && m.isOwnedBy(player));
        h.assertTrue(cold.isEmpty() && washed.size() == 1 && washed.get(0).getSoot() == MaggotAccidents.CLEAN
                && washed.get(0).getCleanliness() == 100 && level.getBlockState(pos).is(Blocks.CAULDRON),
                "Cold water cleans soot during cooldown and consumes one layer");
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 130)
    public void campfireBouncesRollsAndWashesOff(GameTestHelper h) {
        var level = h.getLevel();
        var player = survivalPlayer(h, 1.5, 4.5);
        var fire = h.absolutePos(new BlockPos(4, 2, 4));
        var unlit = Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false);
        level.setBlockAndUpdate(fire, unlit);
        var guest = guestAt(h, fire, 0.45, player);
        float health = guest.getHealth();
        h.assertTrue(!MaggotCookingController.tryCaptureNearbyHotCookware(level, guest), "Cold campfire ignored");
        level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        if (!JRConfig.allowCookwareAccidents()) {
            h.assertTrue(!MaggotCookingController.tryCaptureNearbyHotCookware(level, guest), "Automatic fire reaction disabled");
            h.succeed();
            return;
        }
        var start = guest.position();
        h.runAfterDelay(7, () -> {
            h.assertTrue(guest.getSoot() == MaggotAccidents.CHARCOAL && guest.getCleanliness() == 80,
                    "A lit fire automatically produces soot and costs 20 cleanliness");
            h.assertTrue(guest.getY() - start.y > 1.2 && guest.getY() - start.y < 3.2, "Bounced upwards about two blocks");
        });
        h.runAfterDelay(23, () -> {
            double length = guest.position().subtract(start).horizontalDistance();
            h.assertTrue(length >= 2.9 && length <= 5.1 && guest.getPoseState() == MaggotPoseState.ROLL,
                    "Safe landing and tumble, distance " + length + ", pose " + guest.getPoseState());
        });
        h.runAfterDelay(55, () -> {
            h.assertTrue(guest.getPoseState() == MaggotPoseState.SIT && guest.sootReactionTime(0) >= 0,
                    "Dazed sit, blink and shake window");
            h.assertTrue(guest.getHealth() == health && !guest.isOnFire() && !guest.isBeingCooked(), "No burns or fall damage");
        });
        h.runAfterDelay(103, () -> {
            h.assertTrue(guest.isClinging() && guest.getClingHostId() == player.getId(), "Back to the owner");
            h.assertTrue(guest.getSoot() == MaggotAccidents.CHARCOAL, "Soot remains until washed");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SPONGE));
            guest.mobInteract(player, InteractionHand.MAIN_HAND);
            h.assertTrue(guest.getSoot() == MaggotAccidents.CLEAN && guest.getCleanliness() == 100, "Sponge washes soot");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 125)
    public void soulCampfireFromBowlRespectsClingCap(GameTestHelper h) {
        var level = h.getLevel();
        var player = survivalPlayer(h, 1.5, 4.5);
        var pos = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(pos, Blocks.SOUL_CAMPFIRE.defaultBlockState());
        for (int i = 0; i < JRConfig.maggotClingLimit(); i++) {
            var rider = guestAt(h, player.blockPosition(), 0, player);
            h.assertTrue(rider.attachToHost(player, MaggotEntity.findFirstFreeClingSlot(level, player)), "Occupy slot");
        }
        var bowl = emptyBowlAt(player, guestAt(h, pos, 1, player), pos);
        if (!JRConfig.allowCookwareAccidents()) {
            h.assertTrue(!bowl.isEmpty(), "Disabled soul fire returns the live bowl");
            h.succeed();
            return;
        }
        var pets = level.getEntitiesOfClass(MaggotEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(1.5),
                m -> m.isAlive() && m.getSoot() == MaggotAccidents.SOUL);
        h.assertTrue(bowl.isEmpty() && pets.size() == 1, "Soul campfire uses blue soot");
        var guest = pets.get(0);
        h.runAfterDelay(104, () -> {
            h.assertTrue(guest.isAlive() && !guest.isClinging() && !guest.isBeingCooked()
                    && MaggotEntity.getClingingMaggotsOn(level, player).size() <= JRConfig.maggotClingLimit(),
                    "Return cannot displace another rider or exceed the limit");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            guest.mobInteract(player, InteractionHand.MAIN_HAND);
            h.assertTrue(guest.getSoot() == MaggotAccidents.CLEAN, "Water bucket cleans soul soot");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 40)
    public void preparedPotSafelyBathesAccidentalAndBowlGuests(GameTestHelper h) {
        var player = survivalPlayer(h, 2.5, 4.5);
        var level = h.getLevel();
        var pot = h.absolutePos(new BlockPos(4, 3, 4));
        level.setBlockAndUpdate(pot.below(), Blocks.CAMPFIRE.defaultBlockState());
        level.setBlockAndUpdate(pot, JRBlocks.MAGGOT_COOKING_POT.defaultBlockState());
        var bath = (MaggotCookingPotBlockEntity) level.getBlockEntity(pot);
        var pet = guestAt(h, pot, 0.625, player);
        h.assertTrue(!MaggotCookingController.tryCaptureNearbyHotCookware(level, pet), "No automatic cooking in an empty pot");
        bath.addSeasoningSilent("milk");
        bath.addSeasoningSilent("honey");
        h.assertTrue(MaggotCookingController.tryCaptureNearbyHotCookware(level, pet) == JRConfig.allowCookwareAccidents(),
                "Automatic bath requires the accidents setting");
        if (pet.isBeingCooked()) {
            h.assertTrue(pet.getCookMode() == MaggotEntity.COOK_MODE_ONSEN, "Only onsen can start automatically");
            MaggotCookingController.rescueMaggot(level, pet, player, true);
            bath.clearSeasonings();
            bath.addSeasoningSilent("milk");
            bath.addSeasoningSilent("honey");
        }
        pet.setSoot(MaggotAccidents.CHARCOAL);
        var bowl = emptyBowlAt(player, pet, pot);
        var guest = MaggotCookingController.findCookingMaggotAt(level, pot);
        h.assertTrue(bowl.isEmpty() && guest != null && guest.getCookMode() == MaggotEntity.COOK_MODE_ONSEN, "Bowl bath");
        guest.setCookingTicks(guest.getCookingDuration() - 1);
        MaggotCookingController.tickCookingMaggot(level, guest);
        h.assertTrue(guest.isAlive() && guest.getSoot() == 0 && bath.getFinishedDish().is(JRItems.MAGGOT_ONSEN_PUDDING),
                "Bath cleans soot and still gives pudding");
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 50)
    public void realFallIntoCauldronEndsWhenHeatIsRemoved(GameTestHelper h) {
        var owner = survivalPlayer(h, 2.5, 4.5);
        var level = h.getLevel();
        var pot = h.absolutePos(new BlockPos(4, 3, 4));
        level.setBlockAndUpdate(pot.below(), Blocks.CAMPFIRE.defaultBlockState());
        level.setBlockAndUpdate(pot, Blocks.WATER_CAULDRON.defaultBlockState());
        var pet = guestAt(h, pot, 1.9, owner);
        pet.setDeltaMovement(0, -0.25, 0);
        float health = pet.getHealth();
        h.runAfterDelay(7, () -> {
            boolean entered = pet.getCookMode() == MaggotEntity.COOK_MODE_ESCAPE || pet.getCookingEscapeCooldown() > 0;
            h.assertTrue(entered == JRConfig.allowCookwareAccidents(), "Falling vertically triggers only enabled accidents");
            level.setBlockAndUpdate(pot.below(), Blocks.STONE.defaultBlockState());
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(!pet.isBeingCooked() && !pet.noPhysics && !pet.isNoGravity(), "Removing the heat releases the guest");
            h.assertTrue(pet.getHealth() == health && pet.isAlive() && pet.getSoot() == MaggotAccidents.CLEAN,
                    "The heat source below the pot must not burn or blacken a guest");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 30)
    public void carryingPreservesOriginalOwnerHealthAndCooldown(GameTestHelper h) {
        var helper = survivalPlayer(h, 1.5, 1.5);
        var pos = h.absolutePos(new BlockPos(4, 2, 4));
        var guest = guestAt(h, pos, 0, helper);
        var offline = UUID.randomUUID();
        guest.setOwnerUUID(offline);
        guest.setHealth(8);
        guest.setSoot(MaggotAccidents.CHARCOAL);
        guest.setCookingEscapeCooldown(429);
        var bowl = LiveMaggotBowlItem.captureFrom(guest);
        guest.discard();
        var pet = LiveMaggotBowlItem.spawnFromBowl(h.getLevel(), bowl, pos.getX(), pos.getY(), pos.getZ(), helper);
        h.assertTrue(pet != null && pet.getHealth() == 8 && pet.getSoot() == MaggotAccidents.CHARCOAL
                && pet.getCookingEscapeCooldown() == 429, "Storage preserves health, soot and cooldown");
        h.assertTrue(pet.isTame() && offline.equals(pet.getOwnerUUID()), "Owner UUID survives an offline release");
        var fire = pos.east();
        h.getLevel().setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        var retry = emptyBowlAt(helper, pet, fire);
        h.assertTrue(!retry.isEmpty() && h.getLevel().getEntitiesOfClass(MaggotEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(2), m -> m.isAlive() && m.isTame()
                        && m.getOwnerUUID().equals(offline)).isEmpty(),
                "A blocked release cannot duplicate the stored guest");
        h.succeed();
    }
}
