package com.xlxyvergil.taa.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.xlxyvergil.taa.context.PanelDrawScope;
import com.xlxyvergil.taa.context.ShooterContext;
import com.xlxyvergil.taa.util.AmmoCapacityHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * getShootInterval 自身携带射击者：用 try/finally 作用域使其内部读取的射速/热量带上玩家属性。
 * <p>
 * getAmmoAmount 是面板弹匣行的主数字来源（枪包基础弹匣）：属性面板绘制期间只读取
 * {@link PanelDrawScope} 里由绘制入口一次算好的展示值，做纯值替换。
 * 这里是数据 getter，不再请求 GunsmithLib / 触发属性事件——那会与神化的 BOLT_ACTION
 * 分类（其 isBoltAction 会反过来读 getAmmoAmount）形成同步递归。
 */
@Mixin(value = GunData.class, remap = false)
public class GunDataContextMixin {

    @WrapMethod(method = "getShootInterval")
    private long taa$getShootInterval(LivingEntity shooter, FireMode fireMode, ItemStack gunStack,
                                      Operation<Long> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(shooter)) {
            return original.call(shooter, fireMode, gunStack);
        }
    }

    @ModifyReturnValue(method = "getAmmoAmount", at = @At("RETURN"))
    private int taa$panelDisplayAmmoAmount(int original) {
        if (AmmoCapacityHelper.isReadingRawBaseCapacity()) {
            return original;
        }
        Integer display = PanelDrawScope.getDisplayAmmo((GunData) (Object) this);
        return display != null ? display : original;
    }
}
