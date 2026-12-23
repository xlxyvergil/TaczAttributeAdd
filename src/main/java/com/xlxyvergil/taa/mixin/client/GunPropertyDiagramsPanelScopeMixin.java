package com.xlxyvergil.taa.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.client.gui.components.refit.GunPropertyDiagrams;
import com.xlxyvergil.taa.context.PanelDrawScope;
import com.xlxyvergil.taa.context.ShooterContext;
import com.xlxyvergil.taa.util.AmmoCapacityHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Z 面板（TaCZ 改装属性图）绘制作用域。
 * 在绘制前用显式本地玩家 + 主手枪栈计算一次与 HUD/服务端同源的有效容量和展示值；
 * 整个 TaCZ 原绘制用 try/finally 包住，绘制抛异常时也一定撤销缓存，不会污染后续游戏逻辑。
 */
@OnlyIn(Dist.CLIENT)
@Mixin(value = GunPropertyDiagrams.class, remap = false)
public class GunPropertyDiagramsPanelScopeMixin {

    @WrapMethod(method = "draw")
    private static void taa$drawWithPanelDisplay(GuiGraphics graphics, Font font, int x, int y,
                                                 Operation<Void> original) {
        LocalPlayer player = Minecraft.getInstance().player;
        PanelDrawScope.enter(player == null ? null : AmmoCapacityHelper.computePanelDisplay(player));
        try {
            // TaCZ 绘制过程中会再次调用真实容量 getter，作用域让原生取值点应用同一玩家属性。
            try (ShooterContext.Scope ignored = ShooterContext.open(player)) {
                original.call(graphics, font, x, y);
            }
        } finally {
            PanelDrawScope.exit();
        }
    }
}
