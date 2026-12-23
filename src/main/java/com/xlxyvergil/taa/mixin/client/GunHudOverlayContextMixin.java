package com.xlxyvergil.taa.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.gameplay.ClientAmmoCount;
import com.tacz.guns.client.gui.overlay.GunHudOverlay;
import com.tacz.guns.client.resource.index.ClientGunIndex;
import com.tacz.guns.config.client.RenderConfig;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.text.DecimalFormat;
import java.util.Objects;

/**
 * HUD 容量与百分比口径适配。
 * <ul>
 *     <li>TaCZ {@code handleCacheCount} 的容量 getter 调用用 WrapOperation 包裹：显式压入本地玩家后
 *     只调用原 getter 一次，原生取值点应用 TAA 属性，外部修饰也只执行一次；</li>
 *     <li>每帧格式化前刷新 TaCZ 自己的缓存，切换主手枪械/枪型时使时间戳失效，避免沿用旧上限；</li>
 *     <li>百分比改为「总显示弹数 / (有效弹匣容量 + 膛内那一发)」，与 TaCZ tooltip、Z 面板同时计入
 *     膛内弹的口径一致。正常闭膛满匣 = 100%，真实弹匣超装仍可超过 100%，不钳制实际弹量或 setter。</li>
 * </ul>
 * 百分比不再依赖生产 JAR 是否保留局部变量名：用公开 IGun 当前弹量与缓存容量重算原比例。
 */
@OnlyIn(Dist.CLIENT)
@Mixin(value = GunHudOverlay.class, remap = false)
public class GunHudOverlayContextMixin {

    @Shadow
    private static long checkAmmoTimestamp;

    @Shadow
    private static int cacheMaxAmmoCount;

    @Shadow
    private static int cacheInventoryAmmoCount;

    @Shadow
    private static void handleCacheCount(LocalPlayer player, ItemStack stack, GunData gunData, IGun iGun) {
        throw new AssertionError();
    }

    @Unique
    private static ItemStack taa$lastHudStack = ItemStack.EMPTY;

    @Unique
    private static ResourceLocation taa$lastHudGunId;

    /**
     * 在 TaCZ 格式化文字之前刷新它自己的容量/备弹缓存；切换主手枪械时强制失效。
     */
    @Inject(method = "render", at = @At("HEAD"))
    private static void taa$refreshHudCache(ForgeGui gui, GuiGraphics graphics, float partialTick,
                                            int width, int height, CallbackInfo ci) {
        if (!RenderConfig.GUN_HUD_ENABLE.get()) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        IGun iGun = IGun.getIGunOrNull(stack);
        if (iGun == null) {
            return;
        }
        ResourceLocation gunId = iGun.getGunId(stack);
        if (stack != taa$lastHudStack || !Objects.equals(gunId, taa$lastHudGunId)) {
            checkAmmoTimestamp = -1L;
            taa$lastHudStack = stack;
            taa$lastHudGunId = gunId;
        }
        GunData gunData = TimelessAPI.getClientGunIndex(gunId)
                .map(ClientGunIndex::getGunData)
                .orElse(null);
        if (gunData == null || TimelessAPI.getGunDisplay(stack).isEmpty()) {
            return;
        }
        // 调用合并后的原方法，保留节流及其它模组对缓存写入的注入。
        handleCacheCount(player, stack, gunData, iGun);
    }

    /**
     * 只包裹原生 HUD 缓存写入时的那一次容量查询。显式本地玩家作用域让真实 getter 在原生取值点
     * 应用 TAA 属性，外部 MRV 随后包在外层；只调用 original 一次，不重复触发外部修正。
     */
    @WrapOperation(
            method = "handleCacheCount",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/util/AttachmentDataUtils;getAmmoCountWithAttachment(Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/resource/pojo/data/gun/GunData;)I"
            ),
            remap = false
    )
    private static int taa$effectiveHudCapacity(ItemStack stack, GunData gunData, Operation<Integer> original,
                                                @Local(argsOnly = true, ordinal = 0) LocalPlayer player) {
        try (ShooterContext.Scope ignored = ShooterContext.open(player)) {
            return original.call(stack, gunData);
        }
    }

    /**
     * render 中唯一的 {@code DecimalFormat.format(double)} 调用位于百分比分支
     * （普通模式使用 format(long)）。保留 TaCZ 的格式器与舍入，只调整传入的比例：
     * 分母与显示的分子一样包含当前膛内那一发，和 tooltip/Z 面板口径一致。
     */
    @WrapOperation(
            method = "render",
            at = @At(value = "INVOKE", target = "Ljava/text/DecimalFormat;format(D)Ljava/lang/String;"),
            remap = false
    )
    private static String taa$formatAmmoPercent(DecimalFormat formatter, double originalRatio,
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
                .map(ClientGunIndex::getGunData)
                .orElse(null);
        if (gunData == null) {
            return original.call(formatter, originalRatio);
        }
        int barrel = iGun.hasBulletInBarrel(stack) && gunData.getBolt() != Bolt.OPEN_BOLT ? 1 : 0;
        int current = iGun.useInventoryAmmo(stack)
                ? cacheInventoryAmmoCount
                : iGun.getCurrentAmmoCount(stack);
        int displayedTotal = Math.min(current + barrel, ClientAmmoCount.MAX_DISPLAY_COUNT);
        int totalCapacity = cacheMaxAmmoCount + barrel;
        if (totalCapacity <= 0) {
            totalCapacity = 1;
        }
        return original.call(formatter, (float) displayedTotal / (float) totalCapacity);
    }
}
