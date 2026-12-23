package com.xlxyvergil.taa.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.gameplay.ClientAmmoCount;
import com.tacz.guns.client.gui.overlay.GunHudOverlay;
import com.tacz.guns.config.client.RenderConfig;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.xlxyvergil.taa.util.AmmoCapacityHelper;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.text.DecimalFormat;

/**
 * TaCZ HUD 弹匣显示适配。
 * <ul>
 *     <li>{@code handleCacheCount} 用 MixinExtras {@code @WrapMethod + try/finally} 提供本地玩家上下文，
 *     保证 HUD 上限走与服务端相同的统一有效容量链；</li>
 *     <li>{@code render} 开头只在原版会显示 HUD 时触发 TaCZ 自己的 50ms 节流刷新，
 *     并单独更新本帧有效容量上限，使原方法格式化文字时读取最新上限，同时不清空
 *     TaCZ 的备弹缓存；</li>
 *     <li>百分比模式统一“含膛内弹”的口径：TaCZ 数字 HUD 显示的是
 *     {@code 当前弹匣 + 膛内弹}，因此分母也用 {@code 有效弹匣容量 + 膛内弹}，与 tooltip 的
 *     总弹数/总容量一致。纯弹匣百分比会与旁边显示的总弹数口径冲突（例如满弹匣 10 + 膛内 1
 *     会显示 11/10=110%）；这里显示 {@code 11/(10+1)=100%}，真实超装仍会超过 100%。</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
@Mixin(value = GunHudOverlay.class, remap = false)
public class GunHudOverlayContextMixin {

    @Shadow
    private static int cacheMaxAmmoCount;

    @Shadow
    private static int cacheInventoryAmmoCount;

    @Shadow
    private static void handleCacheCount(LocalPlayer player, ItemStack stack, GunData gunData, IGun iGun) {
        throw new AssertionError("shadow");
    }

    @WrapMethod(method = "handleCacheCount")
    private static void taa$wrapHandleCacheCount(LocalPlayer player, ItemStack stack, GunData gunData,
                                                 IGun iGun, Operation<Void> original) {
        ShooterContext.pushShooter(player);
        try {
            original.call(player, stack, gunData, iGun);
        } finally {
            ShooterContext.popShooter();
        }
    }

    /**
     * TaCZ 原版在计算完显示文字后才调用 handleCacheCount，首帧/换枪时会用旧容量。
     * 在 render 最前面按原版可见条件提前调用 TaCZ 自己的 handleCacheCount：
     * 它仍按原生 50ms 时间戳节流，不清空/每帧重置备弹缓存。有效容量上限则每帧按同一
     * 统一口径单独更新，保证文字读取的是本帧上限；原方法稍后的调用因时间戳已刷新而成为无操作。
     */
    @Inject(method = "render", at = @At("HEAD"))
    private void taa$refreshAmmoCacheBeforeRender(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (!RenderConfig.GUN_HUD_ENABLE.get()) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (!(player instanceof IClientPlayerGunOperator) || player.isSpectator()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof IGun iGun)) {
            return;
        }
        GunData gunData = TimelessAPI.getClientGunIndex(iGun.getGunId(stack))
                .map(index -> index.getGunData())
                .orElse(null);
        if (gunData == null || TimelessAPI.getGunDisplay(stack).isEmpty()) {
            return;
        }
        ShooterContext.pushShooter(player);
        try {
            // 沿用 TaCZ 自己的 50ms 节流与备弹缓存，只把本应在渲染后发生的到期刷新提前到文字计算之前。
            handleCacheCount(player, stack, gunData, iGun);
            // 上限每帧按统一口径取最新值；不触碰 cacheInventoryAmmoCount，不重置 TaCZ 时间戳。
            cacheMaxAmmoCount = AmmoCapacityHelper.getEffectiveCapacity(stack, gunData, player);
        } finally {
            ShooterContext.popShooter();
        }
    }

    /**
     * render 中唯一的 {@code DecimalFormat.format(double)} 调用位于百分比分支
     * （普通模式使用 format(long)）。用 WrapOperation 保留 TaCZ 的格式器与舍入，只调整传入的比例：
     * 分母与显示出来的总弹数一样包含闭膛/手动枪在当前膛内有弹时的那一发。
     * 背包直读（INVENTORY）模式不属于“弹匣容量 + 膛内计数的百分比”语义，原样使用原版比例。
     */
    @WrapOperation(
            method = "render",
            at = @At(value = "INVOKE",
                    target = "Ljava/text/DecimalFormat;format(D)Ljava/lang/String;"),
            remap = false
    )
    private String taa$formatAmmoPercent(DecimalFormat formatter, double originalRatio,
                                         Operation<String> original) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return original.call(formatter, originalRatio);
        }
        ItemStack stack = player.getMainHandItem();
        IGun iGun = IGun.getIGunOrNull(stack);
        if (iGun == null) {
            return original.call(formatter, originalRatio);
        }
        GunData gunData = TimelessAPI.getClientGunIndex(iGun.getGunId(stack))
                .map(index -> index.getGunData())
                .orElse(null);
        if (gunData == null) {
            return original.call(formatter, originalRatio);
        }
        if (iGun.useInventoryAmmo(stack)) {
            return original.call(formatter, originalRatio);
        }
        int barrelBullet = iGun.hasBulletInBarrel(stack) && gunData.getBolt() != Bolt.OPEN_BOLT ? 1 : 0;
        int current = iGun.getCurrentAmmoCount(stack);
        int displayedTotal = Math.min(current + barrelBullet, ClientAmmoCount.MAX_DISPLAY_COUNT);
        int effectiveTotalCapacity = cacheMaxAmmoCount + barrelBullet;
        if (effectiveTotalCapacity <= 0) {
            effectiveTotalCapacity = 1;
        }
        return original.call(formatter, (float) displayedTotal / (float) effectiveTotalCapacity);
    }
}
