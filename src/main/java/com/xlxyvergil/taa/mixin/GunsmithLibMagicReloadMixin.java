package com.xlxyvergil.taa.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 可选 GunsmithLib 适配（compileOnly，不捆绑、不硬依赖）。
 * <p>
 * 已核对编译依赖 GunsmithLib 6.0.3 的生产字节码：
 * {@code magicReload(LivingEntity, ItemStack, int, boolean)} 仅在 {@code !allowOverflow} 分支调用
 * {@code AttachmentDataUtils.getAmmoCountWithAttachment(gun, gunData)} 计算剩余装填量，
 * 随后用这个量抽取库存/虚拟备弹，最后写弹匣。本 mixin 用 WrapOperation 包裹该 getter 调用：
 * 建立显式 shooter 作用域后仅调用 {@code original.call(gun, gunData)} 一次，让原生取值点把
 * TAA 属性算入 GunsmithLib 自己读取的容量；不再额外算一遍，也不替换整个补弹方法。
 * 因此仍由 GunsmithLib 原逻辑在扣弹前限额，dummy/背包/闭膛供弹和显式 overflow 分支均不触碰。
 * <p>
 * {@link Pseudo} 让 GunsmithLib 缺席时跳过；{@code require = 0} 允许未知版本调用点变化时退化为
 * GunsmithLib 原行为，不硬崩，也不产生 TAA 自己半截补弹。仅声明对已核对字节码的版本适配。
 */
@Pseudo
@Mixin(targets = "mod.chloeprime.gunsmithlib.common.internal.MagicReloadImpl", remap = false)
public class GunsmithLibMagicReloadMixin {

    @WrapOperation(
            method = "magicReload(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;IZ)I",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/util/AttachmentDataUtils;getAmmoCountWithAttachment(Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/resource/pojo/data/gun/GunData;)I"
            ),
            remap = false,
            require = 0
    )
    private static int taa$useEffectiveCapacityForNormalReload(ItemStack gun, GunData gunData,
                                                                Operation<Integer> original,
                                                                @Local(argsOnly = true, ordinal = 0) LivingEntity shooter) {
        try (ShooterContext.Scope ignored = ShooterContext.open(shooter)) {
            return original.call(gun, gunData);
        }
    }
}
