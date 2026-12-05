package me.eldodebug.soar.management.music.ytdlp;

import java.io.File;

import me.eldodebug.soar.Soar;
import me.eldodebug.soar.management.file.FileManager;

public class Ytdlp {

	public boolean download(String url) {
		
		try {
			
			FileManager fileManager = Soar.getInstance().getFileManager();
			File ytdlpFile = new File(fileManager.getExternalDir(), "ytdlp/ytdlp.exe");
			File ffmpegDir = new File(fileManager.getExternalDir(), "ffmpeg/bin");
			
			// 下载源已经没了，这个 exe 也早被杀软清掉。与其让玩家等一个注定失败的进度条，
			// 不如直接告诉他功能不可用。
			if(!ytdlpFile.isFile() || ytdlpFile.length() < 1024L) {
				return false;
			}
			
			Runtime rt = Runtime.getRuntime();
			Process p = rt.exec('"' + ytdlpFile.getAbsolutePath() + '"' + 
					" -x --embed-thumbnail --audio-format mp3" + 
					" --ffmpeg-location " + '"' + ffmpegDir.getAbsolutePath() + '"' + " " +
					" -f bestaudio -o " + 
					'"' + fileManager.getMusicDir().getAbsolutePath() + "/" + "%(title)s.%(ext)s" + '"' + " " + 
					url);
			
			int exitCode = p.waitFor();
			
			if(exitCode != 0) {
				return false;
			}
			
			p.destroy();
			
			return true;
		} catch(Exception e) {
			e.printStackTrace();
			return false;
		}
	}
}
