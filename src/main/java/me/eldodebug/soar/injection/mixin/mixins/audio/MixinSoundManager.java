package me.eldodebug.soar.injection.mixin.mixins.audio;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import me.eldodebug.soar.management.mods.impl.SoundSubtitlesMod;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundManager;

@Mixin(SoundManager.class)
public abstract class MixinSoundManager {

    @Shadow 
    public abstract boolean isSoundPlaying(ISound sound);

    @Shadow 
    @Final 
    private Map<String, ISound> playingSounds;

    @Shadow
    private boolean loaded;
    
    private final List<String> pausedSounds = new ArrayList<>();

    @Redirect(method = "pauseAllSounds", at = @At(value = "INVOKE", target = "Ljava/util/Map;keySet()Ljava/util/Set;", remap = false))
    private Set<String> onlyPausePlayingSounds(Map<String, ISound> sounds) {
        Set<String> playing = new HashSet<>();

        for (Map.Entry<String, ISound> entry : sounds.entrySet()) {
            if (isSoundPlaying(entry.getValue())) {
                playing.add(entry.getKey());
            }
        }

        pausedSounds.addAll(playing);

        return playing;
    }

    @Redirect(method = "resumeAllSounds", at = @At(value = "INVOKE", target = "Ljava/util/Set;iterator()Ljava/util/Iterator;", remap = false))
    private Iterator<String> iterateOverPausedSounds(Set<String> keySet) {
        return pausedSounds.iterator();
    }
    
    @Inject(method = "playSound", at = @At("HEAD"))
    public void prePlaySound(ISound p_sound, CallbackInfo ci) {
    	if(loaded) {
    		SoundSubtitlesMod.getInstance().soundPlay(p_sound);
    	}
    }

    @Inject(method = "resumeAllSounds", at = @At("TAIL"))
    private void clearPausedSounds(CallbackInfo ci) {
        pausedSounds.clear();
    }
}
