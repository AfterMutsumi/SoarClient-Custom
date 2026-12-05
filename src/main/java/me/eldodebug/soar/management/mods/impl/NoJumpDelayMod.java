package me.eldodebug.soar.management.mods.impl;

import me.eldodebug.soar.injection.interfaces.IMixinEntityLivingBase;
import me.eldodebug.soar.management.event.EventTarget;
import me.eldodebug.soar.management.event.impl.EventLivingUpdate;
import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.mods.Mod;
import me.eldodebug.soar.management.mods.ModCategory;
import me.eldodebug.soar.management.mods.settings.impl.BooleanSetting;
import net.minecraft.entity.EntityLivingBase;

public class NoJumpDelayMod extends Mod {

	private BooleanSetting onGroundSetting = new BooleanSetting(TranslateText.NO_JUMP_DELAY_ON_GROUND, this, true);

	public NoJumpDelayMod() {
		super(TranslateText.NO_JUMP_DELAY, TranslateText.NO_JUMP_DELAY_DESCRIPTION, ModCategory.PLAYER);
	}

	@EventTarget
	public void onLivingUpdate(EventLivingUpdate event) {

		EntityLivingBase entity = event.getEntity();

		if (entity == null || entity != mc.thePlayer) {
			return;
		}

		if (onGroundSetting.isToggled() && !entity.onGround) {
			return;
		}

		((IMixinEntityLivingBase) entity).setJumpTicks(0);
	}
}
