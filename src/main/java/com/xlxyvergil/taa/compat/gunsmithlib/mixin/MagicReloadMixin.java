package com.xlxyvergil.taa.compat.gunsmithlib.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * GunsmithLib 6.4.2 普通 magicReload 的可选适配（仅目标方法字节码匹配时应用）。
 * <p>
 * 已查依赖 JAR：{@code magicReload(LivingEntity, ItemStack, int, boolean)} 在
 * {@code allowOverflow == false} 分支用
 * {@code min(count, AttachmentDataUtils.getAmmoCountWithAttachment(gun, data) - current)}
 * 截断需求后才提取备弹。这里仅用 try/finally 压入该次调用的显式 shooter：
 * <ul>
 *     <li>普通分支的容量 getter 因而返回 TAA 统一有效容量，扣弹前按 TAA 上限截断；</li>
 *     <li>{@code ALLOW_OVERFLOW == true} 以及 varargs 重载的 overflow 语义原样保留，不触碰分支；</li>
 *     <li>dummy ammo、背包/能力供弹、闭膛先补膛等逻辑全部由 GunsmithLib 原方法继续执行。</li>
 * </ul>
 * 不直接引用 GunsmithLib 类型；配置由 {@code GunsmithLibMixinPlugin} 按模组是否存在门控，
 * 且 {@code require = 0} 使未来版本方法签名变化时退化为不做本适配而不是硬崩。
 */
@Mixin(targets = "mod.chloeprime.gunsmithlib.common.internal.MagicReloadImpl", remap = false)
public class MagicReloadMixin {

    @WrapMethod(
            method = "magicReload(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;IZ)I",
            remap = false,
            require = 0
    )
    private static int taa$wrapMagicReload(LivingEntity shooter, ItemStack gunItem, int count,
                                           boolean allowOverflow, Operation<Integer> original) {
        ShooterContext.pushShooter(shooter);
        try {
            return original.call(shooter, gunItem, count, allowOverflow);
        } finally {
            ShooterContext.popShooter();
        }
    }
}
