package org.cneko.justarod.test;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.ascaris.AscarisHost;
import org.cneko.justarod.ascaris.AscarisHostController;
import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.ascaris.AscarisPoseState;
import org.cneko.justarod.body.BodyRegionData;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.packet.AscarisActionPayload;
import org.cneko.justarod.scale.CuteScaleController;

import java.util.List;

import static org.cneko.justarod.test.MockPlayers.survivalPlayer;

/**
 * 蛔虫感染、双药驱虫排出、甜食收服、1格爬行、驱虫药恐惧与双人尾巴缠绕的服务端回归测试。
 */
@GameTestHolder("justarod")
@PrefixGameTestTemplate(false)
public class AscarisGameTests {

    private static void assertProtection(GameTestHelper h, ServerPlayer player, int expectedTicks) {
        MobEffectInstance effect = player.getEffect(JREffects.ASCARIS_PROTECTION_EFFECT);
        h.assertTrue(effect != null && effect.getDuration() == expectedTicks && effect.showIcon(),
                "Expected visible Ascaris protection for " + expectedTicks + " ticks");
    }

    @GameTest(template = "test_empty", timeoutTicks = 40)
    public void stageTwoPagodaCuresWithoutExpulsion(GameTestHelper h) {
        ServerPlayer host = survivalPlayer(h, 4.5, 4.5);
        new ItemStack(JRItems.ASCARIS_EGG_CAPSULE).finishUsingItem(h.getLevel(), host);
        new ItemStack(JRItems.ASCARIS_EGG_CAPSULE).finishUsingItem(h.getLevel(), host);
        AscarisHost p = (AscarisHost) (Object) host;
        h.assertTrue(AscarisInfectionController.stageOf(p.getAscaris()) == 2, "Reached Stage 2");
        ItemStack candy = new ItemStack(JRItems.PAGODA_CANDY, 2);
        host.setItemInHand(InteractionHand.MAIN_HAND, candy);
        candy.use(h.getLevel(), host, InteractionHand.MAIN_HAND);
        h.assertTrue(candy.getCount() == 1, "One dose was used");
        h.assertTrue(p.getAscaris() == 0 && !host.hasEffect(JREffects.ASCARIS_INFECTION_EFFECT)
                && p.getAscarisExpulsion() == null, "Stage 2 clears immediately without scheduling an expulsion");
        assertProtection(h, host, 72_000);
        h.assertTrue(h.getLevel().getEntitiesOfClass(AscarisEntity.class, host.getBoundingBox().inflate(4)).isEmpty(),
                "Stage 2 Pagoda Candy must not spawn a mini or an adult");
        candy.use(h.getLevel(), host, InteractionHand.MAIN_HAND);
        h.assertTrue(candy.isEmpty() && p.getAscarisExpulsion() == null
                        && h.getLevel().getEntitiesOfClass(AscarisEntity.class, host.getBoundingBox().inflate(4)).isEmpty(),
                "An extra preventive dose also produces no entity");
        assertProtection(h, host, 72_000);
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 40)
    public void savedAdultDosesResumeButEarlyStagesNeverSpawn(GameTestHelper h) {
        CompoundTag pending = new CompoundTag();
        pending.putInt("Drug", AscarisInfectionController.DRUG_PAGODA);
        pending.putInt("TicksLeft", 17);
        for (int stage = 1; stage <= 4; stage++) {
            pending.putInt("Stage", stage);
            var task = AscarisInfectionController.ExpulsionTask.load(pending);
            if (stage < 3) {
                h.assertTrue(task == null, "Early infection cannot restore an adult expulsion");
            } else {
                h.assertTrue(task != null && task.needsSync() && pending.equals(task.save()),
                        "Existing saves keep the dose, stage and remaining time of an adult expulsion");
            }
        }
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 40)
    public void earlyTreatmentOnlyProtectsTheRecipient(GameTestHelper h) {
        ServerPlayer giver = survivalPlayer(h, 3.5, 4.5);
        ServerPlayer host = survivalPlayer(h, 5.5, 4.5);
        AscarisHost p = (AscarisHost) (Object) host;
        p.setAscaris(AscarisInfectionController.STAGE_3_TICKS - 1);
        ItemStack pills = new ItemStack(JRItems.ALBENDAZOLE);
        giver.setItemInHand(InteractionHand.MAIN_HAND, pills);
        pills.interactLivingEntity(giver, host, InteractionHand.MAIN_HAND);
        h.assertTrue(pills.isEmpty() && p.getAscaris() == 0, "Stage 2 albendazole cures the other player");
        assertProtection(h, host, 144_000);
        h.assertTrue(!giver.hasEffect(JREffects.ASCARIS_PROTECTION_EFFECT), "Giving away medicine does not protect the giver");
        AscarisHost early = (AscarisHost) (Object) giver;
        early.setAscaris(AscarisInfectionController.STAGE_2_TICKS - 1);
        giver.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.PAGODA_CANDY));
        JRItems.PAGODA_CANDY.use(h.getLevel(), giver, InteractionHand.MAIN_HAND);
        h.assertTrue(early.getAscaris() == 0, "Stage 1 candy still cures immediately");
        assertProtection(h, giver, 72_000);
        h.assertTrue(h.getLevel().getEntitiesOfClass(AscarisEntity.class, host.getBoundingBox().inflate(5)).isEmpty(),
                "Neither early treatment produces a mini or an adult");
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 40)
    public void pagodaRefreshesAndAlbendazoleExtendsProtection(GameTestHelper h) {
        ServerPlayer host = survivalPlayer(h, 4.5, 4.5);
        host.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.PAGODA_CANDY, 2));
        JRItems.PAGODA_CANDY.use(h.getLevel(), host, InteractionHand.MAIN_HAND);
        assertProtection(h, host, 72_000);
        host.doTick();
        assertProtection(h, host, 71_999);
        JRItems.PAGODA_CANDY.use(h.getLevel(), host, InteractionHand.MAIN_HAND);
        assertProtection(h, host, 72_000);
        host.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.ALBENDAZOLE));
        JRItems.ALBENDAZOLE.use(h.getLevel(), host, InteractionHand.MAIN_HAND);
        assertProtection(h, host, 144_000);
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 40)
    public void healthyDewormingBlocksInfectionRefreshesAndExpires(GameTestHelper h) {
        ServerPlayer host = survivalPlayer(h, 4.5, 4.5);
        AscarisHost p = (AscarisHost) (Object) host;
        host.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.ALBENDAZOLE));
        JRItems.ALBENDAZOLE.use(h.getLevel(), host, InteractionHand.MAIN_HAND);
        assertProtection(h, host, 144_000);
        ItemStack raw = new ItemStack(Items.ROTTEN_FLESH);
        for (int i = 0; i < 64; i++) {
            AscarisInfectionController.onFinishConsuming(host, raw);
        }
        h.assertTrue(p.getAscaris() == 0, "Protected raw food cannot cause infection");
        new ItemStack(JRItems.ASCARIS_EGG_CAPSULE).finishUsingItem(h.getLevel(), host);
        h.assertTrue(!AscarisInfectionController.infectPlayer(host, 1, null), "Tail infection is blocked");
        h.assertTrue(p.getAscaris() == 0 && !host.hasEffect(JREffects.ASCARIS_INFECTION_EFFECT),
                "Neither capsules nor direct exposure can infect a protected player");
        host.doTick();
        assertProtection(h, host, 143_999);
        host.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.PAGODA_CANDY));
        JRItems.PAGODA_CANDY.use(h.getLevel(), host, InteractionHand.MAIN_HAND);
        assertProtection(h, host, 143_999);
        host.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.ALBENDAZOLE));
        JRItems.ALBENDAZOLE.use(h.getLevel(), host, InteractionHand.MAIN_HAND);
        assertProtection(h, host, 144_000);
        host.removeEffect(JREffects.ASCARIS_PROTECTION_EFFECT);
        host.addEffect(new MobEffectInstance(JREffects.ASCARIS_PROTECTION_EFFECT, 1));
        host.doTick();
        h.assertTrue(!host.hasEffect(JREffects.ASCARIS_PROTECTION_EFFECT), "The last protection tick expires");
        new ItemStack(JRItems.ASCARIS_EGG_CAPSULE).finishUsingItem(h.getLevel(), host);
        h.assertTrue(AscarisInfectionController.stageOf(p.getAscaris()) == 1, "Infection is possible again after expiry");
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 120)
    public void pagodaCandyExpelsWeakAscarisAndTwoSweetsTameHer(GameTestHelper h) {
        ServerPlayer host = survivalPlayer(h, 4.5, 4.5);
        AscarisHost p = (AscarisHost) (Object) host;
        p.setAscaris(AscarisInfectionController.STAGE_3_TICKS);
        h.assertTrue(AscarisInfectionController.stageOf(p.getAscaris()) == 3, "Stage 3 infection set");

        boolean started = AscarisInfectionController.administerDewormer(host, AscarisInfectionController.DRUG_PAGODA, host);
        h.assertTrue(started, "Pagoda candy starts expulsion sequence at Stage 3");
        h.assertTrue(AscarisInfectionController.isExpelling(host), "Host is actively expelling");
        assertProtection(h, host, 72_000);
        ItemStack secondDose = new ItemStack(JRItems.ALBENDAZOLE);
        host.setItemInHand(InteractionHand.MAIN_HAND, secondDose);
        secondDose.use(h.getLevel(), host, InteractionHand.MAIN_HAND);
        h.assertTrue(secondDose.getCount() == 1, "An active expulsion rejects another dose without consuming it");
        assertProtection(h, host, 72_000);
        host.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        h.runAfterDelay(65, () -> {
            h.assertTrue(p.getAscaris() == 0, "Host infection cleared after expulsion");
            h.assertTrue(host.hasEffect(JREffects.ASCARIS_PROTECTION_EFFECT), "Protection survives adult expulsion");
            List<AscarisEntity> spawned = h.getLevel().getEntitiesOfClass(AscarisEntity.class, host.getBoundingBox().inflate(5.0));
            h.assertTrue(!spawned.isEmpty(), "Expulsion spawns a living Ascaris-chan entity");
            AscarisEntity ascaris = spawned.get(0);
            h.assertTrue(ascaris.getPoseState() == AscarisPoseState.COLLAPSE, "Expelled Ascaris enters collapse pose");
            h.assertTrue(ascaris.getExpelledStage() == AscarisEntity.EXPELLED_PAGODA_WEAK, "Pagoda candy produces gentle weak state");

            // 第一次喂甜食 -> 害羞蜷缩 (curl_up)
            host.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SWEET_BERRIES, 3));
            ascaris.mobInteract(host, InteractionHand.MAIN_HAND);
            h.assertTrue(!ascaris.isTame(), "First sweet comforts without instant taming");
            h.assertTrue(ascaris.getPoseState() == AscarisPoseState.CURL_UP, "First sweet transitions to cautious curl_up");

            // 第二次喂甜食 -> 开心摇摆 + 正式驯服！
            ascaris.mobInteract(host, InteractionHand.MAIN_HAND);
            h.assertTrue(ascaris.isTame() && ascaris.isOwnedBy(host), "Second sweet tames Ascaris-chan");
            h.assertTrue(ascaris.getPoseState() == AscarisPoseState.HAPPY, "Taming plays happy celebration animation");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 100)
    public void albendazoleStage3ExpelsCriticalAndStage1CuresDirectly(GameTestHelper h) {
        ServerPlayer early = survivalPlayer(h, 2.5, 4.5);
        ((AscarisHost) (Object) early).setAscaris(500);
        AscarisInfectionController.administerDewormer(early, AscarisInfectionController.DRUG_ALBENDAZOLE, early);
        h.assertTrue(((AscarisHost) (Object) early).getAscaris() == 0, "Stage 1 albendazole eradicates larvae immediately");

        ServerPlayer severe = survivalPlayer(h, 6.5, 4.5);
        ((AscarisHost) (Object) severe).setAscaris(AscarisInfectionController.STAGE_4_TICKS);
        AscarisInfectionController.administerDewormer(severe, AscarisInfectionController.DRUG_ALBENDAZOLE, severe);
        assertProtection(h, severe, 144_000);
        h.runAfterDelay(65, () -> {
            List<AscarisEntity> spawned = h.getLevel().getEntitiesOfClass(AscarisEntity.class, severe.getBoundingBox().inflate(5.0));
            h.assertTrue(!spawned.isEmpty(), "Albendazole expels adult Ascaris at Stage 4");
            AscarisEntity a = spawned.get(0);
            h.assertTrue(a.getExpelledStage() == AscarisEntity.EXPELLED_ALBENDAZOLE_CRITICAL, "Marked critical after albendazole");
            h.assertTrue(a.getHealth() <= 4.5f, "Albendazole expulsion leaves Ascaris critically weak");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 80)
    public void tailWrapModesCrawlHitboxAndDewormerPhobiaWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        AscarisEntity ascaris = JREntities.ASCARIS.create(h.getLevel());
        h.assertTrue(ascaris != null, "Ascaris entity creates cleanly");
        ascaris.setPos(player.getX() + 1.2, player.getY(), player.getZ());
        ascaris.setTame(true);
        ascaris.tame(player);
        h.getLevel().addFreshEntity(ascaris);

        // 1. 爬行动态缩小碰撞箱
        float standH = ascaris.getBbHeight();
        var standing = ascaris.getDimensions(net.minecraft.world.entity.Pose.STANDING);
        h.assertTrue(Math.abs(standing.height - 1.43f) < 0.01f && Math.abs(standing.width - 0.55f) < 0.01f
                && Math.abs(ascaris.getEyeHeight() - 1.12f) < 0.01f, "Standing size and eye height match the model");
        ascaris.setCrawling(true);
        h.assertTrue(ascaris.getBbHeight() < standH * 0.6f, "Crawling shrinks hitbox height to squeeze 1-block gaps");
        h.assertTrue(Math.abs(ascaris.getEyeHeight() - 0.42f) < 0.01f, "Crawling lowers the eye height");
        ascaris.setVisualScale(0.55f);
        h.assertTrue(Math.abs(ascaris.getBbHeight() - 0.65f * 0.55f) < 0.01f
                && Math.abs(ascaris.getEyeHeight() - 0.42f * 0.55f) < 0.01f,
                "A mini's crawling hitbox and eye height scale together");
        ascaris.setCrawling(false);
        h.assertTrue(Math.abs(ascaris.getBbHeight() - standH * 0.55f) < 0.01f
                && Math.abs(ascaris.getEyeHeight() - 1.12f * 0.55f) < 0.01f,
                "A mini's standing dimensions are restored when crawling ends");
        ascaris.setVisualScale(1.0f);

        player.setHealth(12f);
        h.assertTrue(ascaris.startTailWrap(player, AscarisEntity.WRAP_AFFECTIONATE), "Affectionate tail_wrap starts");
        h.assertTrue(ascaris.getPoseState() == AscarisPoseState.TAIL_WRAP, "Pose switches to TAIL_WRAP");

        h.runAfterDelay(35, () -> {
            h.assertTrue(player.getHealth() > 12f, "Affectionate tail wrap heals its host");
            ascaris.handleWrapActionFromPlayer(player, AscarisActionPayload.ACTION_RELEASE);
            h.assertTrue(ascaris.getPoseState() != AscarisPoseState.TAIL_WRAP, "Player can gently release affectionate wrap");

            // 3. 寄生缠绕连续挣扎可挣脱并让蛔虫娘蜷缩
            h.assertTrue(ascaris.startTailWrap(player, AscarisEntity.WRAP_PARASITIC), "Parasitic tail_wrap starts");
            for (int i = 0; i < 9; i++) {
                ascaris.handleWrapActionFromPlayer(player, AscarisActionPayload.ACTION_STRUGGLE);
            }
            h.assertTrue(ascaris.getPoseState() == AscarisPoseState.CURL_UP, "Struggling free curls Ascaris up");

            // 4. 举着宝塔糖触发驱虫药恐惧
            ascaris.setPoseState(AscarisPoseState.NORMAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.PAGODA_CANDY));
        });

        h.runAfterDelay(55, () -> {
            h.assertTrue(ascaris.getPoseState() == AscarisPoseState.CURL_UP, "Holding pagoda candy scares Ascaris into curl_up");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 130)
    public void yandereDewormerInterceptTightenAndSweetPacifyWork(GameTestHelper h) {
        ServerPlayer owner = survivalPlayer(h, 4.5, 4.5);
        AscarisEntity ascaris = JREntities.ASCARIS.create(h.getLevel());
        h.assertTrue(ascaris != null, "Ascaris created");
        ascaris.setPos(owner.getX() + 1.5, owner.getY(), owner.getZ());
        ascaris.setTame(true);
        ascaris.tame(owner);
        ascaris.setObsession(70);
        h.getLevel().addFreshEntity(ascaris);

        // 1. 高执念下举起宝塔糖：不再害怕缩团，而是黑化歪头死盯 (yandere_stare + 暗瞳)
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.PAGODA_CANDY));
        h.runAfterDelay(10, () -> {
            h.assertTrue(ascaris.getPoseState() == AscarisPoseState.YANDERE_STARE,
                    "High obsession turns dewormer phobia into yandere_stare");
            h.assertTrue(ascaris.getEyeVariant() == AscarisEntity.EYE_YANDERE
                    || ascaris.getEyeVariant() == AscarisEntity.EYE_YANDERE_HEART,
                    "Yandere stare activates dark/heart eye texture");

            // 2. 启动病娇缠绕 -> 进入爱心瞳 + 切入 idle -> 连按 3 次挣扎触发 yandere_tighten 反扑！
            owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            h.assertTrue(ascaris.startTailWrap(owner, AscarisEntity.WRAP_YANDERE), "Yandere wrap starts");
            h.assertTrue(ascaris.getEyeVariant() == AscarisEntity.EYE_YANDERE_HEART, "Yandere wrap switches to heart pupils");
            h.assertTrue(!ascaris.isPushable(), "Wrapping disables entity push-apart collision");
            ascaris.setPoseState(AscarisPoseState.YANDERE_WRAP_IDLE);
            for (int i = 0; i < 3; i++) {
                ascaris.handleWrapActionFromPlayer(owner, AscarisActionPayload.ACTION_STRUGGLE);
            }
            h.assertTrue(ascaris.getPoseState() == AscarisPoseState.YANDERE_TIGHTEN,
                    "3rd struggle triggers yandere_tighten counter-squeeze");

            // 3. 喂一颗甜食瞬间融化黑化 -> 恢复亮瞳 + happy 摇摆 + 执念大幅下降！
            int beforeObs = ascaris.getObsession();
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SWEET_BERRIES, 2));
            ascaris.mobInteract(owner, InteractionHand.MAIN_HAND);
            h.assertTrue(!ascaris.getPoseState().isWrapping(), "Sweet pacification releases yandere wrap");
            h.assertTrue(ascaris.getPoseState() == AscarisPoseState.HAPPY, "Sweet pacification plays happy animation");
            h.assertTrue(ascaris.getEyeVariant() == AscarisEntity.EYE_DEFAULT, "Sweet pacification restores bright starry eyes");
            h.assertTrue(ascaris.getObsession() < beforeObs, "Sweet pacification reduces obsession");

            // 4. 哈气威慑带击退验证 + 配置关闭病娇开关验证
            ascaris.forceShowcasePose(AscarisPoseState.THREATEN, false);
        });

        h.runAfterDelay(25, () -> {
            h.assertTrue(owner.getDeltaMovement().horizontalDistanceSqr() > 0.02 || owner.distanceToSqr(ascaris) > 2.25,
                    "Threaten hiss applies knockback impulse");
            boolean prevCfg = org.cneko.justarod.config.JRConfig.isAscarisYandereEnabled();
            try {
                org.cneko.justarod.config.JRConfig.CONFIG_BUILDER.setBoolean("ascaris.yandere", false);
                ascaris.setObsession(95);
                ascaris.forceShowcasePose(AscarisPoseState.NORMAL, false);
                h.assertTrue(ascaris.getEyeVariant() == AscarisEntity.EYE_DEFAULT,
                        "Disabling ascaris.yandere forces bright default eyes even at high obsession");
                ascaris.startTailWrap(owner, AscarisEntity.WRAP_YANDERE);
                h.assertTrue(ascaris.getWrapMode() != AscarisEntity.WRAP_YANDERE,
                        "Disabling ascaris.yandere blocks yandere wrap mode");
            } finally {
                org.cneko.justarod.config.JRConfig.CONFIG_BUILDER.setBoolean("ascaris.yandere", prevCfg);
            }
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 60)
    public void playerSaveRestoresInfectionScaleAndHostedResident(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        AscarisHost host = (AscarisHost) (Object) player;
        int infection = AscarisInfectionController.minTicksForStage(2) + 73;
        host.setAscaris(infection);
        CuteScaleController.setCuteScaleImmediate(player, 0.4);
        CompoundTag infected = player.saveWithoutId(new CompoundTag());

        host.setAscaris(0);
        CuteScaleController.setCuteScaleImmediate(player, 1);
        CuteScaleController.onPlayerRemoved(player.getUUID());
        player.load(infected);
        CuteScaleController.tickPlayer(player);
        h.assertTrue(host.getAscaris() == infection && !host.hasHostedAscaris(),
                "Saving a player preserves exact wild infection ticks and no resident");
        h.assertTrue(Math.abs(CuteScaleController.physicalScale(player) - 0.4f) < 0.01f,
                "A fresh login rebuilds physical size from the saved scale attribute");

        AscarisEntity resident = JREntities.ASCARIS.create(h.getLevel());
        h.assertTrue(resident != null, "Resident created");
        resident.tame(player);
        resident.setAffection(62);
        resident.setHealth(7.5f);
        CompoundTag injured = resident.saveWithoutId(new CompoundTag());
        var reloaded = JREntities.ASCARIS.create(h.getLevel());
        h.assertTrue(reloaded != null, "Reloaded resident created");
        reloaded.load(injured);
        h.assertTrue(reloaded.isOwnedBy(player) && Math.abs(reloaded.getHealth() - 7.5f) < 0.01f,
                "Reloading an injured tamed Ascaris preserves health");
        resident.setPos(player.position().add(1, 0, 0));
        h.getLevel().addFreshEntity(resident);
        h.assertTrue(AscarisHostController.enterHostBody(resident, player, "manual")
                && host.getAscaris() == 0, "Entering a host clears the existing wild infection");
        CompoundTag hosted = player.saveWithoutId(new CompoundTag());

        host.setHostedAscarisNbt(null);
        host.setAscaris(infection);
        player.load(hosted);
        h.assertTrue(host.getAscaris() == 0 && host.hasHostedAscaris(),
                "Loading a resident clears stale infection data");
        AscarisEntity restored = AscarisHostController.summonFromHostBody(player, false, false);
        h.assertTrue(restored != null && restored.getBodyRegionOwnerUuid().equals(resident.getBodyRegionOwnerUuid())
                        && restored.isOwnedBy(player) && restored.getAffection() == 62
                        && Math.abs(restored.getHealth() - 7.5f) < 0.01f,
                "The saved resident keeps her body region, owner and affection");
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 60)
    public void endReturnAndDeathRestoreTheCorrectPlayerState(GameTestHelper h) {
        ServerPlayer host = survivalPlayer(h, 2.5, 4.5);
        AscarisInfectionController.setStageForCommand(host, 3);
        host.addEffect(new MobEffectInstance(JREffects.ASCARIS_PROTECTION_EFFECT, 74_231));
        host.addEffect(new MobEffectInstance(JREffects.WARM_BELLY_EFFECT, 617, 1));
        h.assertTrue(AscarisInfectionController.administerDewormer(host, AscarisInfectionController.DRUG_PAGODA, host),
                "A pending expulsion can span a player instance replacement");
        var originalTask = ((AscarisHost) host).getAscarisExpulsion();
        int infection = ((AscarisHost) host).getAscaris();
        var returning = MockPlayers.restoredCopy(host, true);
        h.assertTrue(infection > 0 && ((AscarisHost) returning).getAscaris() == infection,
                "Returning from the End preserves the infection progress");
        for (var type : List.of(JREffects.ASCARIS_INFECTION_EFFECT, JREffects.ASCARIS_PROTECTION_EFFECT,
                JREffects.WARM_BELLY_EFFECT)) {
            var prior = host.getEffect(type);
            var copied = returning.getEffect(type);
            h.assertTrue(prior != null && copied != null && copied != prior
                            && copied.getDuration() == prior.getDuration() && copied.getAmplifier() == prior.getAmplifier(),
                    "End return copies the remaining effect duration and amplifier");
        }
        assertProtection(h, returning, 74_231);
        h.assertTrue(originalTask != null && originalTask.resume().equals(((AscarisHost) returning).getAscarisExpulsion()),
                "End return resumes the same dose and remaining duration");

        var respawned = MockPlayers.restoredCopy(host, false);
        h.assertTrue(((AscarisHost) respawned).getAscaris() == 0 && !AscarisInfectionController.isExpelling(respawned)
                        && !respawned.hasEffect(JREffects.ASCARIS_INFECTION_EFFECT)
                        && !respawned.hasEffect(JREffects.ASCARIS_PROTECTION_EFFECT)
                        && !respawned.hasEffect(JREffects.WARM_BELLY_EFFECT),
                "Death clears wild infection, pending dose, protection and temporary effects");
        AscarisInfectionController.cureCleanly(host);
        h.assertTrue(!AscarisInfectionController.isExpelling(host), "Explicit cure cancels the pending dose");

        // 维度不同，主人在主世界，蛔虫娘在下界。受致命伤时仍能根据 UUID 回到主人身边。
        ServerPlayer owner = survivalPlayer(h, 6.5, 4.5);
        CuteScaleController.setCuteScaleImmediate(owner, 0.4);
        var nether = owner.server.getLevel(net.minecraft.world.level.Level.NETHER);
        h.assertTrue(nether != null, "Nether is available for a cross-dimension emergency");
        var pet = JREntities.ASCARIS.create(nether);
        h.assertTrue(pet != null, "Pet created in the Nether");
        pet.setPos(0.5, 64.0, 0.5);
        pet.tame(owner);
        h.assertTrue(nether.addFreshEntity(pet), "The Nether accepted the pet");
        pet.hurt(pet.damageSources().generic(), 120f);
        CompoundTag resident = ((AscarisHost) owner).getHostedAscarisNbt();
        h.assertTrue(pet.isRemoved() && resident != null
                        && resident.getString("BodyRegionUuid").equals(pet.getBodyRegionOwnerUuid().toString()),
                "Emergency retreat across dimensions saves this exact pet");
        for (boolean alive : new boolean[]{true, false}) {
            var restored = MockPlayers.restoredCopy(owner, alive);
            var copy = ((AscarisHost) restored).getHostedAscarisNbt();
            h.assertTrue(copy != resident && resident.equals(copy)
                            && Math.abs(CuteScaleController.getCuteScale(restored) - 0.4f) < 0.01f,
                    "Both return paths preserve the chosen scale and an independent copy of the resident");
        }
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 440)
    public void asyncBodyVisitReturnsToHostAndReleasesTickets(GameTestHelper h) {
        var origin = h.getLevel();
        var server = origin.getServer();
        var body = server.getLevel(BodyWorld.DIMENSION);
        h.assertTrue(body != null, "The body dimension is available");
        var data = BodyRegionData.get(server);
        var tickets = body.getChunkSource().chunkMap.getDistanceManager();
        var player = survivalPlayer(h, 4.5, 4.5);
        CuteScaleController.setCuteScaleImmediate(player, 0.4);
        var host = JREntities.ASCARIS.create(origin);
        h.assertTrue(host != null, "Body host created");
        host.setPos(player.position().add(1.0, 0.0, 0.0));
        host.tame(player);
        host.setNoAi(true);
        host.setObsession(0);
        origin.addFreshEntity(host);

        h.assertTrue(BodyWorld.requestEnterAscaris(player, host, BodyWorld.ANYWHERE, true),
                "A first visit schedules the entry room");
        h.assertTrue(!BodyWorld.requestEnterAscaris(player, host, BodyWorld.ANYWHERE, true),
                "A repeated request cannot duplicate a pending visit");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(tickets.hasTickets(), "The first request issued chunk tickets"))
                .thenExecute(() -> {
                    h.assertTrue(player.serverLevel() == origin, "Preparing a new room does not teleport prematurely");
                    BodyWorld.onPlayerDisconnect(player);
                    h.assertTrue(data.visit(player.getUUID()) == null, "A cancelled request leaves no visit");
                })
                .thenWaitUntil(() -> h.assertTrue(!tickets.hasTickets(), "Cancellation released the preparation tickets"))
                .thenExecute(() -> h.assertTrue(BodyWorld.requestEnterAscaris(player, host, BodyWorld.ANYWHERE, true),
                        "The player can retry after a cancelled request"))
                .thenWaitUntil(() -> h.assertTrue(player.serverLevel() == body,
                        "Preparing the body chunks did not complete in time"))
                .thenExecute(() -> {
                    var visit = data.visit(player.getUUID());
                    h.assertTrue(visit != null && visit.isAscaris() && visit.host().equals(host.getBodyRegionOwnerUuid())
                                    && visit.hostEntityUuid().equals(host.getUUID()) && data.isInitialized(visit.slot()),
                            "The prepared chamber is bound to this player's host");
                    h.assertTrue(BodyWorld.isOwnedByVisitor(host, visit, player),
                            "The outside host recognizes her owner across dimensions");
                    h.assertTrue(Math.abs(CuteScaleController.physicalScale(player) - 1.0f) < 0.01f
                                    && Math.abs(CuteScaleController.getCuteScale(player) - 0.4f) < 0.01f,
                            "The chamber's minimum size keeps the player's selected scale intact");
                    BodyWorld.onPlayerDisconnect(player);
                    var visitors = data.save(new CompoundTag()).getList("visitors", Tag.TAG_COMPOUND);
                    h.assertTrue(data.visit(player.getUUID()) != null && visitors.stream()
                                    .map(CompoundTag.class::cast)
                                    .anyMatch(t -> t.getString("uuid").equals(player.getStringUUID())
                                            && t.getString("host_entity").equals(host.getStringUUID())),
                            "Disconnect cleanup keeps the visit in saved data");
                    h.assertTrue(BodyWorld.exit(player), "A low-obsession host permits exit");
                    h.assertTrue(player.serverLevel() == origin && player.distanceToSqr(host) < 16
                                    && data.visit(player.getUUID()) == null,
                            "Returning beside the host clears the visit");
                    h.assertTrue(Math.abs(CuteScaleController.physicalScale(player) - 0.4f) < 0.01f,
                            "Exiting restores the player's previous size");
                })
                // 只在专用测试世界执行。给原版临时传送票据留出自然过期的时间。
                .thenWaitUntil(() -> h.assertTrue(!tickets.hasTickets(),
                        "The empty body dimension still has live chunk tickets after exit"))
                .thenSucceed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 80)
    public void hostReentryTerritorialEvictionAndDewormerFlushWork(GameTestHelper h) {
        ServerPlayer host = survivalPlayer(h, 4.5, 4.5);
        AscarisEntity first = JREntities.ASCARIS.create(h.getLevel());
        h.assertTrue(first != null, "First Ascaris created");
        first.setPos(host.getX() + 1.2, host.getY(), host.getZ());
        first.setTame(true);
        first.tame(host);
        first.setCustomName(net.minecraft.network.chat.Component.literal("小粉"));
        first.setAffection(66);
        first.setHunger(55);
        h.getLevel().addFreshEntity(first);

        // 1. 主动收回体内寄宿
        h.assertTrue(AscarisHostController.enterHostBody(first, host, "manual"),
                "First tamed Ascaris enters host body");
        h.assertTrue(AscarisHostController.hasHostedAscaris(host), "Host now carries resident Ascaris");
        h.assertTrue(!first.isAlive(), "Entered Ascaris entity removed from world");

        // 2. 领地意识：吞下野生虫卵胶囊不再安静无视，而是把一条野生小虫直接抽飞弹出体外且不累计感染！
        var prior = h.getLevel().getEntitiesOfClass(AscarisEntity.class, host.getBoundingBox().inflate(6.0));
        AscarisInfectionController.onFinishConsuming(host, new ItemStack(JRItems.ASCARIS_EGG_CAPSULE));
        h.assertTrue(((AscarisHost) (Object) host).getAscaris() == 0, "Territorial resident prevents wild infection");
        var spawned = h.getLevel().getEntitiesOfClass(AscarisEntity.class, host.getBoundingBox().inflate(6.0),
                a -> !prior.contains(a));
        h.assertTrue(spawned.size() == 1, "Territorial eviction still ejects one wild mini-Ascaris");
        AscarisEntity mini = spawned.get(0);
        h.assertTrue(!mini.isTame() && mini.getVisualScale() == 0.55f
                && mini.getExpelledStage() == AscarisEntity.EXPELLED_CAUTIOUS_CURLED, "Mini starts wild and curled");
        host.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SUGAR));
        mini.mobInteract(host, InteractionHand.MAIN_HAND);
        h.assertTrue(mini.isTame() && mini.isOwnedBy(host), "One sweet still tames a wild mini");

        // 3. 领地意识：尝试收进第二只已驯服蛔虫娘时，被原住民强行顶飞并缩成一团！
        AscarisEntity second = JREntities.ASCARIS.create(h.getLevel());
        h.assertTrue(second != null, "Second Ascaris created");
        second.setPos(host.getX() + 1.2, host.getY(), host.getZ());
        second.setTame(true);
        second.tame(host);
        h.getLevel().addFreshEntity(second);
        h.assertTrue(!AscarisHostController.enterHostBody(second, host, "manual"),
                "Second Ascaris rejected by resident territorial instinct");
        h.assertTrue(second.getDeltaMovement().horizontalDistanceSqr() > 0.1,
                "Territorial eviction applies outward knockback to second Ascaris");
        h.assertTrue(second.getPoseState() == AscarisPoseState.CURL_UP,
                "Evicted newcomer curls up after being knocked out");

        // 4. 温柔唤出：完整恢复自定义名字、亲密度与饱食度
        AscarisEntity restored = AscarisHostController.summonFromHostBody(host, false, false);
        h.assertTrue(restored != null && !AscarisHostController.hasHostedAscaris(host),
                "Resident summoned back cleanly");
        h.assertTrue(restored.hasCustomName() && "小粉".equals(restored.getCustomName().getString()),
                "Custom name preserved through body hosting");
        h.assertTrue(restored.getAffection() == 66, "Affection preserved through body hosting");

        // 5. 再次收回并用宝塔糖误服：被驱虫药熏出且降亲密
        h.assertTrue(AscarisHostController.enterHostBody(restored, host, "manual"), "Re-enters cleanly");
        AscarisInfectionController.administerDewormer(host, AscarisInfectionController.DRUG_PAGODA, host);
        h.assertTrue(!AscarisHostController.hasHostedAscaris(host),
                "Dewormer flushes hosted resident out of body");
        assertProtection(h, host, 72_000);
        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 80)
    public void cuteScaleAttributeAndChestRidingWithBustBounceWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        AscarisEntity ascaris = JREntities.ASCARIS.create(h.getLevel());
        h.assertTrue(ascaris != null, "Ascaris created");
        ascaris.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        ascaris.setTame(true);
        ascaris.tame(player);
        h.getLevel().addFreshEntity(ascaris);

        CuteScaleController.setCuteScaleImmediate(player, 0.40);
        float actualCute = CuteScaleController.getCuteScale(player);
        var actualAttr = player.getAttribute(org.cneko.justarod.JRAttributes.PLAYER_CUTE_SCALE);
        h.assertTrue(Math.abs(actualCute - 0.40f) < 0.02f,
                "PLAYER_CUTE_SCALE updates to 0.40 (actual=" + actualCute + ", attr=" + actualAttr + ", scale=" + CuteScaleController.physicalScale(player) + ")");
        h.assertTrue(CuteScaleController.physicalScale(player) < 0.50f, "Derived SCALE modifier shrinks player smoothly");
        h.assertTrue(Math.abs(player.getBoundingBox().getXsize() - 0.6f * actualCute) < 0.01f
                && Math.abs(player.getBoundingBox().getYsize() - 1.8f * actualCute) < 0.01f
                && Math.abs(player.getEyeHeight() - 1.62f * actualCute) < 0.01f,
                "Scaled standing hitbox and eye height match the physical size");
        h.assertTrue(CuteScaleController.cameraDistanceScale(player) * 4.0f < 3.0,
                "Third-person camera distance pulls closer for tiny player");
        h.assertTrue(player.getStepHeight() >= 0.48,
                "Tiny player preserves smooth slab/stair step height");

        // 2. 缩小后空手右键把玩家安放到粉白蛔虫娘的胸口上！
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ascaris.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(player.getVehicle() == ascaris, "Shrunk player mounts onto Ascaris-chan's chest");
        double renderedButtRelY = (player.getY() + 0.587 * CuteScaleController.physicalScale(player)) - ascaris.getY();
        h.assertTrue(renderedButtRelY >= 0.80 && renderedButtRelY <= 0.96,
                "Sitting player's rendered seat lands on chest shelf (relY=" + renderedButtRelY + ")");

        // 3. 触发跳跃并验证胸部弹簧产生明显晃动、玩家 Y 同步随胸口起伏！
        double yBefore = player.getY();
        ascaris.handleChestHopFromPassenger(player);
        h.runAfterDelay(4, () -> {
            h.assertTrue(Math.abs(ascaris.getBustBounceY(1.0f)) > 0.02f,
                    "Jumping induces damped spring bust bounce");
            h.assertTrue(Math.abs(player.getY() - yBefore) > 0.05,
                    "Player riding on chest bounces together with Ascaris-chan");
            // 4. 恢复正常体型后自动从胸口放回地面
            h.getLevel().getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(), "ascaris chest reset");
        });
        h.runAfterDelay(10, () -> {
            h.assertTrue(player.getVehicle() == null, "Growing back to 1.0 auto-dismounts player cleanly from chest");
            h.assertTrue(Math.abs(CuteScaleController.physicalScale(player) - 1) < 0.01f
                    && Math.abs(player.getBoundingBox().getXsize() - 0.6f) < 0.01f
                    && Math.abs(player.getBoundingBox().getYsize() - 1.8f) < 0.01f
                    && Math.abs(player.getEyeHeight() - 1.62f) < 0.01f,
                    "Reset restores the standing hitbox and eye height");
            h.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 40)
    public void singleEggCapsuleAndLastFoodFinishUsingItemWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        AscarisHost p = (AscarisHost) (Object) player;
        h.assertTrue(p.getAscaris() == 0, "Player starts uninfected");

        // 1. 生存模式吃下唯一 1 粒蛔虫卵胶囊（count 1 -> 0）：必须正常触发 Ⅰ 期感染
        ItemStack firstCapsule = new ItemStack(JRItems.ASCARIS_EGG_CAPSULE, 1);
        firstCapsule.finishUsingItem(h.getLevel(), player);
        h.assertTrue(firstCapsule.isEmpty(), "Single capsule is consumed down to empty in survival");
        h.assertTrue(AscarisInfectionController.stageOf(p.getAscaris()) == 1,
                "Eating last egg capsule via finishUsingItem infects player to Stage 1");
        h.assertTrue(player.hasEffect(org.cneko.justarod.effect.JREffects.ASCARIS_INFECTION_EFFECT),
                "Ascaris infection effect is applied immediately");

        // 2. 再吃 1 粒单颗胶囊 -> 推进到 Ⅱ 期
        ItemStack secondCapsule = new ItemStack(JRItems.ASCARIS_EGG_CAPSULE, 1);
        secondCapsule.finishUsingItem(h.getLevel(), player);
        h.assertTrue(secondCapsule.isEmpty(), "Second single capsule is consumed");
        h.assertTrue(AscarisInfectionController.stageOf(p.getAscaris()) == 2,
                "Second single egg capsule advances infection to Stage 2");

        // 3. Ⅲ 期吃掉手里最后 1 块熟牛排（+8 饱食）：先恢复再偷吃 40%（3 点），10 + 8 - 3 = 15
        p.setAscaris(AscarisInfectionController.STAGE_3_TICKS);
        player.getFoodData().setFoodLevel(10);
        ItemStack lastBeef = new ItemStack(Items.COOKED_BEEF, 1);
        lastBeef.finishUsingItem(h.getLevel(), player);
        h.assertTrue(lastBeef.isEmpty(), "Last cooked beef is consumed");
        h.assertTrue(player.getFoodData().getFoodLevel() == 15,
                "Stage 3 steals nutrition after eating last food stack (actual=" + player.getFoodData().getFoodLevel() + ")");

        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 80)
    public void ecdysisMoltingMoltItemAndAnthelminticResistanceWork(GameTestHelper h) {
        ServerPlayer owner = survivalPlayer(h, 4.5, 4.5);
        AscarisEntity ascaris = JREntities.ASCARIS.create(h.getLevel());
        h.assertTrue(ascaris != null, "Ascaris created");
        ascaris.setPos(owner.getX() + 1.5, owner.getY(), owner.getZ());
        ascaris.setTame(true);
        ascaris.tame(owner);
        h.getLevel().addFreshEntity(ascaris);

        // 1. 饮食风味余韵 + 蜕皮成长周期（Ecdysis）
        int startStage = ascaris.getMoltStage();
        double startMaxHp = ascaris.getMaxHealth();
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLOW_BERRIES, 1));
        ascaris.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(ascaris.getFlavorBuff() == 1 && ascaris.getMoltProgress() > 0,
                "Glow berries activate glow night-light flavor buff and advance molt progress");

        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.HONEY_BOTTLE, 1));
        ascaris.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(ascaris.getFlavorBuff() == 2 && ascaris.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION),
                "Honey bottle activates honey-gold flavor buff and Absorption");

        ascaris.advanceMoltProgress(h.getLevel(), 100);
        h.assertTrue(ascaris.getMoltStage() == startStage + 1 && ascaris.getMaxHealth() > startMaxHp,
                "Ecdysis advances molt stage and increases max health");
        var droppedMolts = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                ascaris.getBoundingBox().inflate(4.0),
                it -> it.getItem().is(JRItems.ASCARIS_MOLT));
        h.assertTrue(!droppedMolts.isEmpty(), "Ecdysis sheds a fresh Ascaris Molt item");

        // 2. 「粉白虫蜕」右键涂覆耐酸角质护膜：清毒 + 暖腹余温 + 抗性 + 水下呼吸
        owner.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200, 0));
        owner.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.HUNGER, 200, 0));
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.ASCARIS_MOLT, 1));
        owner.getMainHandItem().use(h.getLevel(), owner, InteractionHand.MAIN_HAND);
        h.assertTrue(!owner.hasEffect(net.minecraft.world.effect.MobEffects.POISON)
                        && !owner.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER)
                        && owner.hasEffect(org.cneko.justarod.effect.JREffects.WARM_BELLY_EFFECT)
                        && owner.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE)
                        && owner.hasEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING),
                "Ascaris Molt item coats player in acid-resistant cuticle barrier");

        // 3. 宝塔糖（哌嗪）抗药性演化：第1次软倒 -> 第2次抗拒蜷缩 -> 第3次完全免疫；而阿苯达唑仍具强效！
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.PAGODA_CANDY, 3));
        ascaris.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(ascaris.getPoseState() == AscarisPoseState.COLLAPSE && ascaris.getPiperazineResistance() == 35,
                "1st Pagoda Candy collapses Ascaris and raises Piperazine resistance to 35%");

        ascaris.setPoseState(AscarisPoseState.NORMAL);
        ascaris.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(ascaris.getPoseState() == AscarisPoseState.CURL_UP && ascaris.getPiperazineResistance() == 70,
                "2nd Pagoda Candy is resisted with curl_up and raises resistance to 70%");

        int obsBeforeImmune = ascaris.getObsession();
        ascaris.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(ascaris.getPoseState() != AscarisPoseState.COLLAPSE && ascaris.getObsession() > obsBeforeImmune,
                "3rd Pagoda Candy triggers full Piperazine immunity and raises obsession");

        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.ALBENDAZOLE, 1));
        ascaris.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(owner.getMainHandItem().isEmpty() && !owner.hasEffect(JREffects.ASCARIS_PROTECTION_EFFECT),
                "Feeding the last tablet to an entity does not protect the player");
        h.assertTrue(ascaris.getPoseState() == AscarisPoseState.COLLAPSE
                        && ascaris.getExpelledStage() == AscarisEntity.EXPELLED_ALBENDAZOLE_CRITICAL,
                "Albendazole bypasses Piperazine resistance due to distinct drug mechanism");

        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 80)
    public void hostedAcidShieldCombatBindItemFetchWork(GameTestHelper h) {
        ServerPlayer owner = survivalPlayer(h, 4.5, 4.5);
        AscarisEntity ascaris = JREntities.ASCARIS.create(h.getLevel());
        h.assertTrue(ascaris != null, "Ascaris created");
        ascaris.setPos(owner.getX() + 1.5, owner.getY(), owner.getZ());
        ascaris.setTame(true);
        ascaris.tame(owner);
        ascaris.setAffection(50);
        ascaris.setHunger(40);
        h.getLevel().addFreshEntity(ascaris);

        // 1. 战术长尾控场：定身苦力怕并打断引爆！
        var creeper = net.minecraft.world.entity.EntityType.CREEPER.create(h.getLevel());
        h.assertTrue(creeper != null, "Creeper created");
        creeper.setPos(owner.getX() + 2.5, owner.getY(), owner.getZ());
        creeper.setSwellDir(1);
        h.getLevel().addFreshEntity(creeper);
        h.assertTrue(ascaris.performCombatTailBind(h.getLevel(), creeper), "Combat tail-bind executes cleanly");
        h.assertTrue(creeper.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)
                        && creeper.getSwellDir() < 0,
                "Combat tail-bind immobilizes Creeper and defuses swell");
        creeper.discard();

        // 2. “蛔虫喜钻孔”狭缝卷物小助手：拾取掉落物交回主人背包
        var diamondDrop = new net.minecraft.world.entity.item.ItemEntity(
                h.getLevel(), ascaris.getX() + 0.5, ascaris.getY(), ascaris.getZ(), new ItemStack(Items.DIAMOND, 2));
        h.getLevel().addFreshEntity(diamondDrop);
        h.assertTrue(ascaris.tryFetchNearbyItem(h.getLevel(), diamondDrop)
                        && owner.getInventory().countItem(Items.DIAMOND) >= 2,
                "Ascaris fetches dropped item and hands it to owner");

        // 3. 寄宿耐酸代消化盾：携带寄宿蛔虫娘吃腐肉/毒物自动中和毒素并滋养她
        h.assertTrue(AscarisHostController.enterHostBody(ascaris, owner, "manual"),
                "Ascaris enters owner body");
        owner.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.HUNGER, 200, 0));
        owner.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200, 0));
        AscarisHostController.onHostFinishedEating(owner, new ItemStack(Items.ROTTEN_FLESH));
        h.assertTrue(!owner.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER)
                        && !owner.hasEffect(net.minecraft.world.effect.MobEffects.POISON),
                "Hosted Ascaris acid-shield neutralizes Hunger & Poison from unclean food");

        AscarisEntity summoned = AscarisHostController.summonFromHostBody(owner, false, false);
        h.assertTrue(summoned != null && summoned.getHunger() > 40, "Hosted Ascaris gained hunger from neutralized food");

        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 80)
    public void v53ModelBonesAndNewAnimationsWork(GameTestHelper h) {
        // 1. 校验 v53 精简几何（83 骨含自定义 bust 物理 3 骨 / 1,177 方块）与 49 段动画资源
        try (var geoIn = AscarisEntity.class.getResourceAsStream("/assets/justarod/geo/entity/ascaris.geo.json");
             var animIn = AscarisEntity.class.getResourceAsStream("/assets/justarod/animations/entity/ascaris.animation.json")) {
            h.assertTrue(geoIn != null && animIn != null, "v53 geo and animation assets exist on classpath");
            var geoRoot = com.google.gson.JsonParser.parseReader(
                    new java.io.InputStreamReader(geoIn, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var bones = geoRoot.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
            int totalCubes = 0;
            String bustParent = null, bustLeftParent = null, bustRightParent = null;
            for (var el : bones) {
                var b = el.getAsJsonObject();
                String name = b.get("name").getAsString();
                if (b.has("cubes")) totalCubes += b.getAsJsonArray("cubes").size();
                if ("bust".equals(name)) bustParent = b.get("parent").getAsString();
                if ("bust_left".equals(name)) bustLeftParent = b.get("parent").getAsString();
                if ("bust_right".equals(name)) bustRightParent = b.get("parent").getAsString();
            }
            h.assertTrue(bones.size() == 83 && totalCubes == 1177,
                    "v53 geo keeps 83 bones (incl. 3 custom bust bones) and 1177 cubes (got bones="
                            + bones.size() + ", cubes=" + totalCubes + ")");
            h.assertTrue("body".equals(bustParent) && "bust".equals(bustLeftParent) && "bust".equals(bustRightParent),
                    "Custom bust bone hierarchy intact: body -> bust -> bust_left/bust_right");

            var animRoot = com.google.gson.JsonParser.parseReader(
                    new java.io.InputStreamReader(animIn, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var anims = animRoot.getAsJsonObject("animations");
            h.assertTrue(anims.size() == 49, "v53 animation bundle contains all 49 animations (got " + anims.size() + ")");
            for (String req : List.of("animation.ascaris.boat", "animation.ascaris.ride",
                    "animation.ascaris.swim", "animation.ascaris.swim_stand", "animation.ascaris.jump",
                    "animation.ascaris.ladder_up", "animation.ascaris.ladder_stillness", "animation.ascaris.ladder_down",
                    "animation.ascaris.sneak", "animation.ascaris.sneaking", "animation.ascaris.hurt")) {
                h.assertTrue(anims.has(req), "Missing expected v53 animation: " + req);
            }
        } catch (Exception e) {
            throw new AssertionError("Failed validating v53 Ascaris assets", e);
        }

        // 2. 验证船只鸭子坐、骑乘生物、跳跃、游泳与爬梯的自动动画解析与姿态命令映射
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        AscarisEntity ascaris = JREntities.ASCARIS.create(h.getLevel());
        h.assertTrue(ascaris != null, "Ascaris created");
        ascaris.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        ascaris.setNoAi(true);
        h.getLevel().addFreshEntity(ascaris);

        var boat = net.minecraft.world.entity.EntityType.BOAT.create(h.getLevel());
        h.assertTrue(boat != null, "Boat created");
        boat.setVariant(net.minecraft.world.entity.vehicle.Boat.Type.CHERRY);
        boat.setPos(ascaris.getX(), ascaris.getY(), ascaris.getZ());
        h.getLevel().addFreshEntity(boat);
        h.assertTrue(ascaris.startRiding(boat, true), "Ascaris boards boat cleanly");
        h.assertTrue("animation.ascaris.boat".equals(ascaris.resolveActiveAnimationName(false)),
                "Riding a boat selects v53 W-sit boat animation (got " + ascaris.resolveActiveAnimationName(false) + ")");
        h.assertTrue(Math.abs(ascaris.getVehicleAttachmentPoint(boat).y - 0.58) < 0.02
                && Math.abs(ascaris.getMyRidingOffset() + 0.58) < 0.02,
                "Boat vehicle attachment point calibrated for W-sit pose");
        ascaris.stopRiding();
        boat.discard();

        var pig = net.minecraft.world.entity.EntityType.PIG.create(h.getLevel());
        h.assertTrue(pig != null, "Pig mount created");
        pig.setPos(ascaris.getX(), ascaris.getY(), ascaris.getZ());
        h.getLevel().addFreshEntity(pig);
        h.assertTrue(ascaris.startRiding(pig, true), "Ascaris rides living mount cleanly");
        h.assertTrue("animation.ascaris.ride".equals(ascaris.resolveActiveAnimationName(false)),
                "Riding a living mount selects v53 ride animation (got " + ascaris.resolveActiveAnimationName(false) + ")");
        ascaris.stopRiding();
        pig.discard();

        // 跳跃滞空动画判定
        ascaris.setOnGround(false);
        ascaris.setDeltaMovement(0, 0.35, 0);
        h.assertTrue("animation.ascaris.jump".equals(ascaris.resolveActiveAnimationName(false)),
                "Airborne jump selects v53 jump animation");
        ascaris.setDeltaMovement(Vec3.ZERO);
        ascaris.setOnGround(true);

        // 水体游泳 / 踩水判定
        BlockPos waterPos = h.absolutePos(new BlockPos(2, 2, 2));
        h.getLevel().setBlockAndUpdate(waterPos, Blocks.WATER.defaultBlockState());
        ascaris.setPos(waterPos.getX() + 0.5, waterPos.getY(), waterPos.getZ() + 0.5);
        ascaris.tick();
        ascaris.setDeltaMovement(Vec3.ZERO);
        h.assertTrue("animation.ascaris.swim_stand".equals(ascaris.resolveActiveAnimationName(false)),
                "Stationary in water selects swim_stand (got " + ascaris.resolveActiveAnimationName(false) + ")");
        h.assertTrue("animation.ascaris.swim".equals(ascaris.resolveActiveAnimationName(true)),
                "Moving in water selects swim (got " + ascaris.resolveActiveAnimationName(true) + ")");

        // 爬梯判定
        BlockPos ladderWall = h.absolutePos(new BlockPos(6, 2, 2));
        BlockPos ladderPos = h.absolutePos(new BlockPos(6, 2, 3));
        h.getLevel().setBlockAndUpdate(ladderWall, Blocks.STONE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(ladderPos, Blocks.LADDER.defaultBlockState());
        ascaris.setPos(ladderPos.getX() + 0.5, ladderPos.getY(), ladderPos.getZ() + 0.5);
        ascaris.tick();
        ascaris.setDeltaMovement(0, 0.12, 0);
        h.assertTrue("animation.ascaris.ladder_up".equals(ascaris.resolveActiveAnimationName(false)),
                "Climbing up ladder selects ladder_up (got " + ascaris.resolveActiveAnimationName(false) + ")");
        ascaris.setDeltaMovement(0, -0.12, 0);
        h.assertTrue("animation.ascaris.ladder_down".equals(ascaris.resolveActiveAnimationName(false)),
                "Climbing down ladder selects ladder_down (got " + ascaris.resolveActiveAnimationName(false) + ")");
        ascaris.setDeltaMovement(Vec3.ZERO);
        h.assertTrue("animation.ascaris.ladder_stillness".equals(ascaris.resolveActiveAnimationName(false)),
                "Holding on ladder selects ladder_stillness (got " + ascaris.resolveActiveAnimationName(false) + ")");

        // 命令姿态解析
        for (String name : List.of("boat", "ride", "swim", "swim_stand", "jump", "sneak", "sneaking",
                "ladder_up", "ladder_stillness", "ladder_down", "hurt", "fly", "elytra")) {
            AscarisPoseState st = AscarisPoseState.byName(name);
            h.assertTrue(st != null, "Pose name resolves cleanly: " + name);
            ascaris.setPoseState(st);
            h.assertTrue(("animation.ascaris." + name).equals(ascaris.resolveActiveAnimationName(false)),
                    "Explicit pose " + name + " maps to animation.ascaris." + name);
        }

        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 100)
    public void tamedFatalProtectionCrossDistanceRetreatDormantAndExtremeKillsWork(GameTestHelper h) {
        ServerPlayer owner = survivalPlayer(h, 2.5, 4.5);
        var level = h.getLevel();
        var server = level.getServer();
        var regionData = org.cneko.justarod.body.BodyRegionData.get(server);

        // 1. 已驯服蛔虫娘在远距离（> 18 格）遭遇致命常规伤害 -> 跨距离紧急钻回主人体内避难，完整保留体内世界槽位！
        AscarisEntity farAscaris = JREntities.ASCARIS.create(level);
        h.assertTrue(farAscaris != null, "Far Ascaris created");
        farAscaris.setPos(owner.getX() + 20.0, owner.getY(), owner.getZ());
        farAscaris.setTame(true);
        farAscaris.tame(owner);
        level.addFreshEntity(farAscaris);

        java.util.UUID origRegionOwner = farAscaris.getBodyRegionOwnerUuid();
        long origSlot = regionData.regionFor(origRegionOwner);

        farAscaris.hurt(farAscaris.damageSources().generic(), 120.0f);
        h.assertTrue(AscarisHostController.hasHostedAscaris(owner),
                "Fatal normal damage at long distance retreats tamed Ascaris into owner's body");
        h.assertTrue(regionData.currentRegion(origRegionOwner) != null && regionData.currentRegion(origRegionOwner) == origSlot,
                "Emergency retreat preserves her inner body world slot");

        // 2. 唤出后（autoEnterCooldown > 0 阻止立刻钻回）遭遇致命常规伤害 -> 原地进入安全重伤休眠态，清火/清怪仇恨，连续 100 伤害打不死！
        AscarisEntity summoned = AscarisHostController.summonFromHostBody(owner, false, false);
        h.assertTrue(summoned != null && summoned.isAlive(), "Summoned Ascaris back out");
        var zombie = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        h.assertTrue(zombie != null, "Zombie created");
        zombie.setPos(summoned.getX() + 1.5, summoned.getY(), summoned.getZ());
        zombie.setTarget(summoned);
        level.addFreshEntity(zombie);

        summoned.setSecondsOnFire(5);
        summoned.hurt(summoned.damageSources().mobAttack(zombie), 100.0f);
        h.assertTrue(summoned.isAlive() && summoned.isDormantDowned() && summoned.getPoseState() == AscarisPoseState.COLLAPSE,
                "When retreat is unavailable, lethal normal hit puts tamed Ascaris into safe dormant collapse");
        h.assertTrue(!summoned.isOnFire() && zombie.getTarget() != summoned,
                "Entering safe dormant state clears fire and drops mob aggro");

        // 休眠期间再次吃高额常规伤害：完全免疫，体内世界丝毫不受影响！
        boolean hurtWhileDormant = summoned.hurt(summoned.damageSources().mobAttack(zombie), 100.0f);
        h.assertTrue(!hurtWhileDormant && summoned.isAlive() && summoned.isDormantDowned(),
                "Safe dormant Ascaris is immune to follow-up normal damage");
        h.assertTrue(regionData.currentRegion(origRegionOwner) != null && regionData.currentRegion(origRegionOwner) == origSlot,
                "Body world slot stays completely intact while dormant");
        zombie.discard();

        // 3. 多种唤醒方式：空手轻抚 2 次唤醒 -> 再次休眠 -> 喂甜食立刻唤醒 -> 再次休眠 -> 体内抢救唤醒
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        summoned.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(summoned.isDormantDowned() && summoned.getHealth() >= 5.5f,
                "First gentle headpat heals dormant Ascaris");
        summoned.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(!summoned.isDormantDowned() && summoned.getPoseState() != AscarisPoseState.COLLAPSE,
                "Second gentle headpat wakes dormant Ascaris");

        summoned.setAutoEnterCooldown(200);
        summoned.hurt(summoned.damageSources().generic(), 100.0f);
        h.assertTrue(summoned.isDormantDowned(), "Enters dormant again on lethal normal hit");
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SWEET_BERRIES, 1));
        summoned.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(!summoned.isDormantDowned() && summoned.getHealth() >= summoned.getMaxHealth() * 0.44f,
                "Sweet treat immediately wakes dormant Ascaris with healthy recovery");

        summoned.setAutoEnterCooldown(200);
        summoned.hurt(summoned.damageSources().generic(), 100.0f);
        h.assertTrue(summoned.isDormantDowned(), "Enters dormant before internal rescue test");
        h.assertTrue(summoned.recoverFromInternalRescue() && !summoned.isDormantDowned(),
                "Internal body rescue wakes dormant Ascaris");

        // 4. 极端死亡路径：阿苯达唑可击穿休眠保护进入危重毒发并致死；/kill (genericKill) 可直接击杀休眠个体
        summoned.setAutoEnterCooldown(200);
        summoned.hurt(summoned.damageSources().generic(), 100.0f);
        h.assertTrue(summoned.isDormantDowned(), "Dormant before Albendazole test");
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.ALBENDAZOLE, 1));
        summoned.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(!summoned.isDormantDowned()
                        && summoned.getExpelledStage() == AscarisEntity.EXPELLED_ALBENDAZOLE_CRITICAL,
                "Albendazole pierces dormant protection into critical toxicity");
        summoned.hurt(summoned.damageSources().magic(), 10.0f);
        h.assertTrue(!summoned.isAlive(), "Albendazole-critical tamed Ascaris can truly die");

        AscarisEntity killTarget = JREntities.ASCARIS.create(level);
        h.assertTrue(killTarget != null, "Second tamed Ascaris created");
        killTarget.setPos(owner.getX() + 1.5, owner.getY(), owner.getZ());
        killTarget.setTame(true);
        killTarget.tame(owner);
        killTarget.setAutoEnterCooldown(200);
        level.addFreshEntity(killTarget);
        killTarget.hurt(killTarget.damageSources().generic(), 100.0f);
        h.assertTrue(killTarget.isDormantDowned(), "Second Ascaris enters dormant");
        killTarget.hurt(killTarget.damageSources().genericKill(), Float.MAX_VALUE);
        h.assertTrue(!killTarget.isAlive(), "/kill (genericKill) cleanly kills dormant tamed Ascaris");

        // 5. 未驯服野生蛔虫娘仍会正常被常规致命伤击杀
        AscarisEntity wild = JREntities.ASCARIS.create(level);
        h.assertTrue(wild != null, "Wild Ascaris created");
        wild.setPos(owner.getX() + 2.5, owner.getY(), owner.getZ());
        level.addFreshEntity(wild);
        wild.hurt(wild.damageSources().generic(), 100.0f);
        h.assertTrue(!wild.isAlive(), "Untamed Ascaris still dies normally to regular lethal damage");

        h.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 60)
    public void companionRecipesAndEntityTypesAreAvailable(GameTestHelper h) {
        var recipes = h.getLevel().getServer().getRecipeManager();
        for (String path : java.util.List.of("abdomen_scanner", "albendazole", "pagoda_candy",
                "ascaris_bell", "ascaris_egg_capsule", "body_infiltrator", "maggot_beauty_bow",
                "maggot_cooking_pot", "maggot_incubator", "maggot_swarm_jar",
                "blue_white_slipper", "insecticide_spray", "roach_glue_trap")) {
            var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("justarod", path);
            h.assertTrue(recipes.byKey(id).isPresent(), "Missing recipe " + id);
        }
        var types = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.keySet().stream()
                .filter(id -> id.getNamespace().equals("justarod")).map(id -> id.getPath())
                .collect(java.util.stream.Collectors.toSet());
        h.assertTrue(types.equals(java.util.Set.of("ascaris", "ascaris_coelomocyte", "maggot",
                "cockroach", "thrown_slipper")),
                "Unexpected entity types " + types);
        h.succeed();
    }
}
