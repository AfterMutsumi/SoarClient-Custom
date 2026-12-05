/*
 * SoarClient-Custom — mp3agic 的改包名副本。
 *
 * Copyright (c) 2006-2017 Michael Patricios
 * 上游：https://github.com/mpatric/mp3agic
 * 许可：MIT（见仓库 licenses/MIT-mp3agic.txt）
 *
 * 原项目未在源文件内保留许可头，此处据上游 LICENSE 补记。
 */
package me.eldodebug.soar.mp3agic.interfaces;

import me.eldodebug.soar.mp3agic.exception.NotSupportedException;

public interface ID3v1 {

	String getVersion();

	String getTrack();

	void setTrack(String track);

	String getArtist();

	void setArtist(String artist);

	String getTitle();

	void setTitle(String title);

	String getAlbum();

	void setAlbum(String album);

	String getYear();

	void setYear(String year);

	int getGenre();

	void setGenre(int genre);

	String getGenreDescription();

	String getComment();

	void setComment(String comment);

	byte[] toBytes() throws NotSupportedException;
}
