/*
 * SoarClient-Custom — MoBends 的改包名副本。
 *
 * Copyright (c) 2017 Iwo Plaza
 * 上游：https://github.com/mobends/MoBends
 * 许可：MIT（见仓库 licenses/MIT-MoBends.txt）
 *
 * 原项目未在源文件内保留许可头，此处据上游 LICENSE 补记。
 */
package me.eldodebug.soar.mobends.pack;

import me.eldodebug.soar.mobends.data.MoBends_EntityData;

public class BendsVar {
	public static MoBends_EntityData tempData;
	
	public static float getGlobalVar(String name){
		if(name.equalsIgnoreCase("ticks")){
			if(tempData == null)
				return 0;
			return tempData.ticks;
		}else if(name.equalsIgnoreCase("ticksAfterPunch")){
			if(tempData == null)
				return 0;
			return tempData.ticksAfterPunch;
		}
		return Float.POSITIVE_INFINITY;
	}
}
