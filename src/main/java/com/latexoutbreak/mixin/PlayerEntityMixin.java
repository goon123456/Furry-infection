package com.latexoutbreak.mixin;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import net.minecraft.block.BlockState;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Transformed players sound like their beast: goo footsteps and the strain's hurt and death voice. */
@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin {
    @Inject(method = "getHurtSound", at = @At("HEAD"), cancellable = true)
    private void latexoutbreak$hurtSound(DamageSource source, CallbackInfoReturnable<SoundEvent> cir) {
        Strain strain = Infection.beastStrain((PlayerEntity) (Object) this);
        if (strain != null) cir.setReturnValue(ModSounds.voice(strain).hurt());
    }

    @Inject(method = "getDeathSound", at = @At("HEAD"), cancellable = true)
    private void latexoutbreak$deathSound(CallbackInfoReturnable<SoundEvent> cir) {
        Strain strain = Infection.beastStrain((PlayerEntity) (Object) this);
        if (strain != null) cir.setReturnValue(ModSounds.voice(strain).death());
    }

    @Inject(method = "playStepSound", at = @At("HEAD"), cancellable = true)
    private void latexoutbreak$stepSound(BlockPos pos, BlockState state, CallbackInfo ci) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (Infection.beastStrain(self) != null && !self.isTouchingWater()) {
            self.playSound(ModSounds.GOO_STEP, 0.3f, 0.9f + self.getRandom().nextFloat() * 0.2f);
            ci.cancel();
        }
    }
}
