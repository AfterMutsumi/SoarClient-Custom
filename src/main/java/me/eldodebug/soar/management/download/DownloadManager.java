package me.eldodebug.soar.management.download;

public class DownloadManager {

	// 原来这里会下载 CEF（内置浏览器的运行库）和音乐用的 ytdlp/ffmpeg。
	// 内置浏览器已经整个删掉，音乐那两个 exe 也早就不在源站了，
	// 现在没有需要下载的东西，保留这个类只是为了让启动流程的问询保持原样。
	public DownloadManager() {
	}

	public boolean isDownloaded() {
		return true;
	}
}
