package com.xlxyvergil.taa.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import com.xlxyvergil.taa.context.GunTypeContext;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * 属性重算上下文：在 {@code postChangeEvent} 同步回调期间提供射手与枪型，并用 try/finally
 * 保证事件处理器抛异常时两层上下文都会回收，不阻塞后续换弹或属性读取。
 */
@Mixin(value = AttachmentPropertyManager.class, remap = false)
public class AttachmentPropertyManagerMixin {

    @WrapMethod(method = "postChangeEvent")
    private static void taa$postChangeEvent(LivingEntity shooter, ItemStack gunItem, Operation<Void> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(shooter)) {
            GunTypeContext.pushGunType(getGunType(gunItem));
            try {
                original.call(shooter, gunItem);
            } finally {
                GunTypeContext.popGunType();
            }
        }
    }

    /**
     * 通过 TACZ API 获取枪械类型，失败返回 null。
     */
    @Unique
    private static String getGunType(ItemStack gunItem) {
        if (gunItem == null || gunItem.isEmpty()) {
            return null;
        }
        try {
            IGun iGun = IGun.getIGunOrNull(gunItem);
            if (iGun == null) {
                return null;
            }
            ResourceLocation gunId = iGun.getGunId(gunItem);
            return TimelessAPI.getCommonGunIndex(gunId)
                    .map(gunIndex -> gunIndex.getType())
                    .orElse(null);
        } catch (Exception e) {
            return null;
        }
    }
}
