/*
 * SoarClient-Custom — mp3agic 的改包名副本。
 *
 * Copyright (c) 2006-2017 Michael Patricios
 * 上游：https://github.com/mpatric/mp3agic
 * 许可：MIT（见仓库 licenses/MIT-mp3agic.txt）
 *
 * 原项目未在源文件内保留许可头，此处据上游 LICENSE 补记。
 */
package me.eldodebug.soar.mp3agic.exception;

import me.eldodebug.soar.mp3agic.BaseException;

public class UnsupportedTagException extends BaseException {

	private static final long serialVersionUID = 1L;

	public UnsupportedTagException() {
		super();
	}

	public UnsupportedTagException(String message) {
		super(message);
	}

	public UnsupportedTagException(String message, Throwable cause) {
		super(message, cause);
	}
}
