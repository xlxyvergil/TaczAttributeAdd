package com.xlxyvergil.taa.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * ScriptAPI 的入口方法自带宽限的射击者，用 {@code @WrapMethod + try/finally} 建立上下文，
 * 使其内部对 GunData 的读取（热量、弹匣容量）自动带上玩家属性。
 * 即使下方其它模组取消、
 * 提前返回或抛异常，也一定弹出本次压入的射击者，不污染外层或后续调用。
 */
@Mixin(value = ModernKineticGunScriptAPI.class, remap = false)
public class ModernKineticGunScriptAPIContextMixin {

    @Shadow
    private LivingEntity shooter;

    // ========== 射击与蓄热 ==========

    @WrapMethod(method = "shootOnce")
    private void taa$wrapShootOnce(boolean consumeAmmo, Operation<Void> original) {
        ShooterContext.pushShooter(this.shooter);
        try {
            original.call(consumeAmmo);
        } finally {
            ShooterContext.popShooter();
        }
    }

    @WrapMethod(method = "handleShootHeat")
    private void taa$wrapHandleShootHeat(Operation<Void> original) {
        ShooterContext.pushShooter(this.shooter);
        try {
            original.call();
        } finally {
            ShooterContext.popShooter();
        }
    }

    // ========== 供 Lua 读取的热量相关 getter ==========

    @WrapMethod(method = "getHeatMax")
    private float taa$wrapGetHeatMax(Operation<Float> original) {
        ShooterContext.pushShooter(this.shooter);
        try {
            return original.call();
        } finally {
            ShooterContext.popShooter();
        }
    }

    @WrapMethod(method = "getOverheatTime")
    private long taa$wrapGetOverheatTime(Operation<Long> original) {
        ShooterContext.pushShooter(this.shooter);
        try {
            return original.call();
        } finally {
            ShooterContext.popShooter();
        }
    }

    @WrapMethod(method = "getCoolingDelay")
    private long taa$wrapGetCoolingDelay(Operation<Long> original) {
        ShooterContext.pushShooter(this.shooter);
        try {
            return original.call();
        } finally {
            ShooterContext.popShooter();
        }
    }

    @WrapMethod(method = "calcHeatReduction")
    private float taa$wrapCalcHeatReduction(long heatTimestamp, Operation<Float> original) {
        ShooterContext.pushShooter(this.shooter);
        try {
            return original.call(heatTimestamp);
        } finally {
            ShooterContext.popShooter();
        }
    }

    // ========== 弹匣容量相关入口 ==========

    @WrapMethod(method = "getNeededAmmoAmount")
    private int taa$wrapGetNeededAmmoAmount(Operation<Integer> original) {
        ShooterContext.pushShooter(this.shooter);
        try {
            return original.call();
        } finally {
            ShooterContext.popShooter();
        }
    }

    @WrapMethod(method = "getMaxAmmoCount")
    private int taa$wrapGetMaxAmmoCount(Operation<Integer> original) {
        ShooterContext.pushShooter(this.shooter);
        try {
            return original.call();
        } finally {
            ShooterContext.popShooter();
        }
    }

    @WrapMethod(method = "putAmmoInMagazine")
    private int taa$wrapPutAmmoInMagazine(int amount, Operation<Integer> original) {
        ShooterContext.pushShooter(this.shooter);
        try {
            return original.call(amount);
        } finally {
            ShooterContext.popShooter();
        }
    }
}
