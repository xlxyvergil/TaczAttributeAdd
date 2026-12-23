package com.xlxyvergil.taa.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.util.AttachmentDataUtils;
import com.xlxyvergil.taa.context.ShooterContext;
import com.xlxyvergil.taa.util.AmmoCapacityHelper;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 弹匣容量：在 TaCZ {@code getAmmoCountWithAttachment} 的原生取值点应用一次 TAA 玩家属性。
 * <p>
 * 注入点选择原生 {@code GunData.getAmmoAmount()}（两个返回分支）与
 * {@code GunData.getExtendedMagAmmoAmount()}，而不是给本方法的返回值再加一个
 * {@code @ModifyReturnValue}。因此 TAA 的结构位置固定在 TaCZ 方法体内部，
 * GunsmithLib、附魔扩容等外部 {@code @ModifyReturnValue} 无论如何排序都只会包在
 * TAA 结果之外，得到 {@code EXTERNAL(TAA(native))}，不会因 Mixin priority 变化而重复或漏算。
 * <p>
 * 原生 getAmmoAmount 的两处调用分别由 ordinal 0/1 覆盖，数组表返回副本逐项缩放；
 * 面板绘制期读取原生基础值时由 {@link AmmoCapacityHelper#isReadingRawBaseCapacity()}
 * 阻止 GunDataContextMixin 把展示值混入原生公式。
 */
@Mixin(value = AttachmentDataUtils.class, remap = false)
public class AttachmentDataUtilsMixin {

    @WrapOperation(
            method = "getAmmoCountWithAttachment",
            at = @At(value = "INVOKE",
                    target = "Lcom/tacz/guns/resource/pojo/data/gun/GunData;getAmmoAmount()I",
                    ordinal = 0),
            remap = false
    )
    private static int taa$scaleBaseAmmoFirst(GunData targetGunData, Operation<Integer> original,
                                              ItemStack gunItem, GunData gunData) {
        return taa$scaleBaseAmmo(targetGunData, original, gunItem);
    }

    @WrapOperation(
            method = "getAmmoCountWithAttachment",
            at = @At(value = "INVOKE",
                    target = "Lcom/tacz/guns/resource/pojo/data/gun/GunData;getAmmoAmount()I",
                    ordinal = 1),
            remap = false
    )
    private static int taa$scaleBaseAmmoSecond(GunData targetGunData, Operation<Integer> original,
                                               ItemStack gunItem, GunData gunData) {
        return taa$scaleBaseAmmo(targetGunData, original, gunItem);
    }

    @WrapOperation(
            method = "getAmmoCountWithAttachment",
            at = @At(value = "INVOKE",
                    target = "Lcom/tacz/guns/resource/pojo/data/gun/GunData;getExtendedMagAmmoAmount()[I"),
            remap = false
    )
    private static int[] taa$scaleExtendedMagTable(GunData targetGunData, Operation<int[]> original,
                                                    ItemStack gunItem, GunData gunData) {
        int[] nativeTable = original.call(targetGunData);
        return AmmoCapacityHelper.applyNativeCapacityTable(nativeTable, gunItem, ShooterContext.getShooter());
    }

    private static int taa$scaleBaseAmmo(GunData targetGunData, Operation<Integer> original, ItemStack gunItem) {
        int nativeCapacity;
        AmmoCapacityHelper.beginRawBaseRead();
        try {
            nativeCapacity = original.call(targetGunData);
        } finally {
            AmmoCapacityHelper.endRawBaseRead();
        }
        return AmmoCapacityHelper.applyNativeCapacity(nativeCapacity, gunItem, ShooterContext.getShooter());
    }
}
