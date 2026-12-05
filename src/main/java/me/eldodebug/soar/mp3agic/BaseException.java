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

public class BaseException extends Exception {

	private static final long serialVersionUID = 1L;

	public BaseException() {
		super();
	}

	public BaseException(String message) {
		super(message);
	}

	public BaseException(String message, Throwable cause) {
		super(message, cause);
	}

	public String getDetailedMessage() {
		Throwable t = this;
		StringBuilder s = new StringBuilder();
		while (true) {
			s.append('[');
			s.append(t.getClass().getName());
			if (t.getMessage() != null && t.getMessage().length() > 0) {
				s.append(": ");
				s.append(t.getMessage());
			}
			s.append(']');
			t = t.getCause();
			if (t != null) {
				s.append(" caused by ");
			} else {
				break;
			}
		}
		return s.toString();
	}
}
