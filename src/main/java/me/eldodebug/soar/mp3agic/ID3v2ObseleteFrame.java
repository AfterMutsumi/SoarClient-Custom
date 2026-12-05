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
import me.eldodebug.soar.mp3agic.exception.NotSupportedException;

public class ID3v2ObseleteFrame extends ID3v2Frame {

	private static final int HEADER_LENGTH = 6;
	private static final int ID_OFFSET = 0;
	private static final int ID_LENGTH = 3;
	protected static final int DATA_LENGTH_OFFSET = 3;

	public ID3v2ObseleteFrame(byte[] buffer, int offset) throws InvalidDataException {
		super(buffer, offset);
	}

	public ID3v2ObseleteFrame(String id, byte[] data) {
		super(id, data);
	}

	@Override
	protected int unpackHeader(byte[] buffer, int offset) {
		id = BufferTools.byteBufferToStringIgnoringEncodingIssues(buffer, offset + ID_OFFSET, ID_LENGTH);
		unpackDataLength(buffer, offset);
		return offset + HEADER_LENGTH;
	}

	@Override
	protected void unpackDataLength(byte[] buffer, int offset) {
		dataLength = BufferTools.unpackInteger((byte) 0, buffer[offset + DATA_LENGTH_OFFSET], buffer[offset + DATA_LENGTH_OFFSET + 1], buffer[offset + DATA_LENGTH_OFFSET + 2]);
	}

	@Override
	public void packFrame(byte[] bytes, int offset) throws NotSupportedException {
		throw (new NotSupportedException("Packing Obselete frames is not supported"));
	}

	@Override
	public int getLength() {
		return dataLength + HEADER_LENGTH;
	}
}
