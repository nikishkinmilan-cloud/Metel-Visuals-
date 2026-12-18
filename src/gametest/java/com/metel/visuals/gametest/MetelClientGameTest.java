package com.metel.visuals.gametest;

import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import com.metel.visuals.ui.AltManagerScreen;
import com.metel.visuals.ui.ClickGuiScreen;
import com.metel.visuals.ui.MetelTitleScreen;
import com.metel.visuals.ui.WorldVisualsRenderer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * Automated Fabric Client GameTest that captures screenshots of Metel Visuals UI & effects.
 */
@SuppressWarnings("UnstableApiUsage")
public class MetelClientGameTest implements FabricClientGameTest {

    @Override
    public void runTest(ClientGameTestContext ctx) {
        // Ensure crisp 1280x720 resolution for screenshots
        ctx.runOnClient(mc -> mc.getWindow().setWindowed(1280, 720));
        ctx.waitTicks(4);

        // 1. Custom Main Menu
        ctx.runOnClient(mc -> mc.setScreen(new MetelTitleScreen()));
        ctx.waitFor(mc -> mc.screen instanceof MetelTitleScreen);
        ctx.waitTicks(12);
        ctx.takeScreenshot("01_main_menu");

        // 2. Alt Manager screen
        ctx.runOnClient(mc -> mc.setScreen(new AltManagerScreen(new MetelTitleScreen())));
        ctx.waitFor(mc -> mc.screen instanceof AltManagerScreen);
        ctx.waitTicks(8);
        ctx.takeScreenshot("02_alt_manager");

        // 3. Enter singleplayer flat world for in-game visuals & ClickGUI
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            ctx.waitFor(mc -> mc.level != null && mc.player != null);
            ctx.waitTicks(30);

            // 3. ClickGUI (Visuals tab)
            ctx.runOnClient(mc -> mc.setScreen(new ClickGuiScreen()));
            ctx.waitFor(mc -> mc.screen instanceof ClickGuiScreen);
            ctx.waitTicks(10);
            ctx.takeScreenshot("03_clickgui");

            // Close GUI for in-world screenshots
            ctx.runOnClient(mc -> mc.setScreen(null));
            ctx.waitFor(mc -> mc.screen == null);
            ctx.waitTicks(6);
            ctx.takeScreenshot("04_in_world_hud");

            // 5. KillEffects: Колени (body kneeling & starting to sink into ground)
            ctx.runOnClient(mc -> {
                WorldVisualsRenderer.clearKillBursts();
                VisualModules.KillEffect ke = ModuleManager.get().getModule(VisualModules.KillEffect.class);
                if (ke != null) {
                    ke.setEnabled(true);
                    ke.style.setValue("Колени");
                }
                WorldVisualsRenderer.triggerShahedDemo();
            });
            ctx.waitTicks(12);
            ctx.takeScreenshot("05_kill_effect_koleni");

            // 6. KillEffects: Сгорание (frozen charring body disintegrating into ash)
            ctx.runOnClient(mc -> {
                WorldVisualsRenderer.clearKillBursts();
                VisualModules.KillEffect ke = ModuleManager.get().getModule(VisualModules.KillEffect.class);
                if (ke != null) {
                    ke.setEnabled(true);
                    ke.style.setValue("Сгорание");
                }
                WorldVisualsRenderer.triggerShahedDemo();
            });
            ctx.waitTicks(11);
            ctx.takeScreenshot("06_kill_effect_sgoranie");

            // 7. KillEffects: Шахед
            ctx.runOnClient(mc -> {
                WorldVisualsRenderer.clearKillBursts();
                VisualModules.KillEffect ke = ModuleManager.get().getModule(VisualModules.KillEffect.class);
                if (ke != null) {
                    ke.setEnabled(true);
                    ke.style.setValue("Шахед");
                }
                WorldVisualsRenderer.triggerShahedDemo();
            });
            ctx.waitTicks(12);
            ctx.takeScreenshot("07_kill_effect_shahed");

            // 8. 3rd-person Wings (Ледяные 3D) + ChinaHat
            ctx.runOnClient(mc -> {
                VisualModules.AngelWings wings = ModuleManager.get().getModule(VisualModules.AngelWings.class);
                if (wings != null) {
                    wings.setEnabled(true);
                    wings.style.setValue("Ледяные 3D");
                }
                VisualModules.ChinaHat hat = ModuleManager.get().getModule(VisualModules.ChinaHat.class);
                if (hat != null) {
                    hat.setEnabled(true);
                }
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            });
            ctx.waitTicks(8);
            ctx.takeScreenshot("08_wings_chinahat");

            // Restore first-person camera
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        }

        // Return to title screen so Fabric Client GameTest exits cleanly
        ctx.runOnClient(mc -> {
            MetelTitleScreen.allowNextVanillaTitle();
            mc.setScreen(new TitleScreen());
        });
        ctx.waitFor(mc -> mc.screen instanceof TitleScreen);
    }
}
