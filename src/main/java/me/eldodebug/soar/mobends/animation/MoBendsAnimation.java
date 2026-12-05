/*
 * SoarClient-Custom — MoBends 的改包名副本。
 *
 * Copyright (c) 2017 Iwo Plaza
 * 上游：https://github.com/mobends/MoBends
 * 许可：MIT（见仓库 licenses/MIT-MoBends.txt）
 *
 * 原项目未在源文件内保留许可头，此处据上游 LICENSE 补记。
 */
package me.eldodebug.soar.mobends.animation;

import me.eldodebug.soar.mobends.data.MoBends_EntityData;
import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.EntityLivingBase;

public abstract class MoBendsAnimation {
	public abstract void animate(EntityLivingBase argEntity, ModelBase argModel, MoBends_EntityData argData);
	public abstract String getName();
}
