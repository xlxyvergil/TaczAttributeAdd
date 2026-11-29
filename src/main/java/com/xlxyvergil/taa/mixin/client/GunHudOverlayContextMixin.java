package com.xlxyvergil.taa.mixin.client;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.gui.overlay.GunHudOverlay;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 枪械 HUD 读取弹匣容量时压入本地玩家。
 * <p>
 * TACZ 的 HUD 只显示本地玩家的枪，被包装的 {@code getAmmoCountWithAttachment} 拿不到射击者，
 * 这里在 {@code handleCacheCount} 首尾压入/弹出本地玩家，供公共拦截点按属性计算容量。
 */
@OnlyIn(Dist.CLIENT)
@Mixin(value = GunHudOverlay.class, remap = false)
public class GunHudOverlayContextMixin {

    @Inject(method = "handleCacheCount", at = @At("HEAD"))
    private static void taa$pushHudShooter(LocalPlayer player, ItemStack stack, GunData gunData, IGun iGun, CallbackInfo ci) {
        ShooterContext.pushShooter(player);
    }

    @Inject(method = "handleCacheCount", at = @At("RETURN"))
    private static void taa$popHudShooter(LocalPlayer player, ItemStack stack, GunData gunData, IGun iGun, CallbackInfo ci) {
        ShooterContext.popShooter();
    }
}
