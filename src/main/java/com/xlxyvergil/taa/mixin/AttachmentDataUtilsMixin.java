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
 * 弹匣容量：在 TaCZ {@code getAmmoCountWithAttachment} 的原生取值点应用一次 TAA 玩家属性，
 * 不给 getter 的返回值再挂 {@code @ModifyReturnValue}。
 * <p>
 * Forge 1.2.0 实际字节码中，该方法在 {@code getExtendedMagAmmoAmount() == null} 和扩容等级为 0
 * 两处调用 {@code GunData.getAmmoAmount()}，否则读取扩容数组的 {@code level - 1} 项。
 * 这里分别包裹这两处基础值调用与扩容数组，使 TAA 的结构位置固定在 TaCZ 方法体内部；
 * GunsmithLib、KuvaLich、附魔等外部对 getter 返回值的修饰无论 Mixin priority 如何，
 * 都只能包在 TAA 结果之外，得到 {@code EXTERNAL(TAA(native))}，不会重复叠乘或漏算。
 * 三个注入均为必需（require = 1）：它们只在未检测到 Arcana 时由配置插件启用；
 * 若未知模组替换了同一调用点导致漂移，Mixin 会明确报注入失败，而不是静默漏掉 TAA 上限。
 * Arcana 环境由插件互斥关闭本类并启用无标记的返回值降级路径。
 * 原生 formula 求值期间不读面板展示缓存，扩容表返回缩放后的副本不改共享数据。
 */
@Mixin(value = AttachmentDataUtils.class, remap = false)
public class AttachmentDataUtilsMixin {

    @WrapOperation(
            method = "getAmmoCountWithAttachment",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/resource/pojo/data/gun/GunData;getAmmoAmount()I",
                    ordinal = 0
            ),
            remap = false,
            require = 1
    )
    private static int taa$scaleBaseAmmoFirst(GunData targetGunData, Operation<Integer> original,
                                              ItemStack gunItem, GunData gunData) {
        return taa$scaleBaseAmmo(targetGunData, original, gunItem);
    }

    @WrapOperation(
            method = "getAmmoCountWithAttachment",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/resource/pojo/data/gun/GunData;getAmmoAmount()I",
                    ordinal = 1
            ),
            remap = false,
            require = 1
    )
    private static int taa$scaleBaseAmmoSecond(GunData targetGunData, Operation<Integer> original,
                                               ItemStack gunItem, GunData gunData) {
        return taa$scaleBaseAmmo(targetGunData, original, gunItem);
    }

    @WrapOperation(
            method = "getAmmoCountWithAttachment",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/resource/pojo/data/gun/GunData;getExtendedMagAmmoAmount()[I"
            ),
            remap = false,
            require = 1
    )
    private static int[] taa$scaleExtendedMagTable(GunData targetGunData, Operation<int[]> original,
                                                    ItemStack gunItem, GunData gunData) {
        int[] nativeTable = original.call(targetGunData);
        return AmmoCapacityHelper.applyNativeCapacityTable(nativeTable, gunItem, ShooterContext.getShooter());
    }

    private static int taa$scaleBaseAmmo(GunData targetGunData, Operation<Integer> original, ItemStack gunItem) {
        int nativeCapacity;
        // 读的是枪包原生数值而不是 Z 面板为显示临时替换的主数字。
        AmmoCapacityHelper.beginRawBaseRead();
        try {
            nativeCapacity = original.call(targetGunData);
        } finally {
            AmmoCapacityHelper.endRawBaseRead();
        }
        return AmmoCapacityHelper.applyNativeCapacity(nativeCapacity, gunItem, ShooterContext.getShooter());
    }
}
