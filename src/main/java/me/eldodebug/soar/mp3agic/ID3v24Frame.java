/*
 * SoarClient-Custom — mp3agic 的改包名副本。
 *
 * Copyright (c) 2006-2017 Michael Patricios
 * 上游：https://github.com/mpatric/mp3agic
 * 许可：MIT（见仓库 licenses/MIT-mp3agic.txt）
 *
 * 原项目未在源文件内保留许可头，此处据上游 LICENSE 补记。
 */
package me.eldodebug.soar.mp3agic;

import me.eldodebug.soar.mp3agic.exception.InvalidDataException;

public class ID3v24Frame extends ID3v2Frame {

	public ID3v24Frame(byte[] buffer, int offset) throws InvalidDataException {
		super(buffer, offset);
	}

	public ID3v24Frame(String id, byte[] data) {
		super(id, data);
	}

	@Override
	protected void unpackDataLength(byte[] buffer, int offset) {
		dataLength = BufferTools.unpackSynchsafeInteger(buffer[offset + DATA_LENGTH_OFFSET], buffer[offset + DATA_LENGTH_OFFSET + 1], buffer[offset + DATA_LENGTH_OFFSET + 2], buffer[offset + DATA_LENGTH_OFFSET + 3]);
	}

	@Override
	protected byte[] packDataLength() {
		return BufferTools.packSynchsafeInteger(dataLength);
	}

	@Override
	public boolean equals(Object obj) {
		if (!(obj instanceof ID3v24Frame)) return false;
		return super.equals(obj);
	}
}
