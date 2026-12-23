package com.xlxyvergil.taa.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.util.AttachmentDataUtils;
import com.xlxyvergil.taa.context.ShooterContext;
import com.xlxyvergil.taa.util.AmmoCapacityHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Arcana 环境的互斥降级路径，仅在 {@link TaaMixinPlugin} 检测到 {@code taczexpands} 时启用。
 * <p>
 * 此时原生 {@link AttachmentDataUtilsMixin} 不会应用，两条路径绝不同时生效，因此不需要任何
 * 线程级调用计数或返回值去重标记。这里在 getter 返回值外层只应用一次 TAA 玩家属性并输出告警：
 * 不因 {@code require = 0} 静默丢失上限，不钳制 setter，不重算 GunsmithLib/KuvaLich；
 * 但外部修饰顺序不能保证，不宣称与 Arcana 完全兼容。无 Arcana 时整份 mixin 被插件关闭。
 */
@Mixin(value = AttachmentDataUtils.class, remap = false, priority = Integer.MAX_VALUE)
public class AttachmentDataFallbackMixin {

    @ModifyReturnValue(method = "getAmmoCountWithAttachment", at = @At("RETURN"))
    private static int taa$fallbackCapacity(int original, ItemStack gunItem, GunData gunData) {
        LivingEntity shooter = ShooterContext.getShooter();
        return AmmoCapacityHelper.applyOuterFallbackCapacity(original, gunItem, shooter);
    }
}
