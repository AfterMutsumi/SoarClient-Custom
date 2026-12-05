/*
 * SoarClient-Custom — mp3agic 的改包名副本。
 *
 * Copyright (c) 2006-2017 Michael Patricios
 * 上游：https://github.com/mpatric/mp3agic
 * 许可：MIT（见仓库 licenses/MIT-mp3agic.txt）
 *
 * 原项目未在源文件内保留许可头，此处据上游 LICENSE 补记。
 */
package me.eldodebug.soar.mp3agic.utils;

import java.nio.ByteBuffer;

public final class ByteBufferUtils {

	private ByteBufferUtils() {}

	public static String extractNullTerminatedString(ByteBuffer bb) {
		int start = bb.position();

		byte[] buffer = new byte[bb.remaining()];

		bb.get(buffer);

		String s = new String(buffer);
		int nullPos = s.indexOf(0);

		s = s.substring(0, nullPos);

		bb.position(start + s.length() + 1);

		return s;
	}
}
