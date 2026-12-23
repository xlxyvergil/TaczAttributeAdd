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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 属性面板绘制入口：一次性算好弹匣行主数字展示值，并在整个绘制期间提供本地玩家上下文。
 * <p>
 * 弹匣上限不再从展示缓存替换容量 getter：TaCZ 面板调用真实 getter，经过
 * {@link AmmoCapacityHelper#getEffectiveCapacity} 同一条 TAA + 外部修正链，与 HUD、服务端一致。
 * 面板主数字由 {@code GunDataContextMixin} 替换；绘制期间的容量 getter 读取原生基础值时
 * 通过 raw-base 作用域避开这个展示替换。
 * 用 MixinExtras {@code @WrapMethod + try/finally} 保证异常时两个线程上下文都不残留。
 */
@OnlyIn(Dist.CLIENT)
@Mixin(value = GunPropertyDiagrams.class, remap = false)
public class GunPropertyDiagramsPanelScopeMixin {

    @WrapMethod(method = "draw")
    private static void taa$wrapPanelDraw(GuiGraphics graphics, Font font, int x, int y,
                                          Operation<Void> original) {
        LocalPlayer player = Minecraft.getInstance().player;
        PanelDrawScope.DisplayValues display = player == null ? null : AmmoCapacityHelper.computePanelDisplay(player);
        ShooterContext.pushShooter(player);
        PanelDrawScope.enter(display);
        try {
            original.call(graphics, font, x, y);
        } finally {
            PanelDrawScope.exit();
            ShooterContext.popShooter();
        }
    }
}
