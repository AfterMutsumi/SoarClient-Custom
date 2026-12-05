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
import me.eldodebug.soar.mp3agic.exception.NoSuchTagException;
import me.eldodebug.soar.mp3agic.exception.UnsupportedTagException;

public class ID3v22Tag extends AbstractID3v2Tag {

	public static final String VERSION = "2.0";

	public ID3v22Tag() {
		super();
		version = VERSION;
	}

	public ID3v22Tag(byte[] buffer) throws NoSuchTagException, UnsupportedTagException, InvalidDataException {
		super(buffer);
	}

	public ID3v22Tag(byte[] buffer, boolean obseleteFormat) throws NoSuchTagException, UnsupportedTagException, InvalidDataException {
		super(buffer, obseleteFormat);
	}

	@Override
	protected void unpackFlags(byte[] bytes) {
		unsynchronisation = BufferTools.checkBit(bytes[FLAGS_OFFSET], UNSYNCHRONISATION_BIT);
		compression = BufferTools.checkBit(bytes[FLAGS_OFFSET], COMPRESSION_BIT);
	}

	@Override
	protected void packFlags(byte[] bytes, int offset) {
		bytes[offset + FLAGS_OFFSET] = BufferTools.setBit(bytes[offset + FLAGS_OFFSET], UNSYNCHRONISATION_BIT, unsynchronisation);
		bytes[offset + FLAGS_OFFSET] = BufferTools.setBit(bytes[offset + FLAGS_OFFSET], COMPRESSION_BIT, compression);
	}
}
