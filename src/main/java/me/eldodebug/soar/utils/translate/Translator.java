package me.eldodebug.soar.utils.translate;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * 走 Bing 网页翻译接口（ttranslatev3）。
 * 微软官方那条 edge.microsoft.com/translate/auth 已经 404，拿不到 Bearer，所以改用网页版：
 * 先抓 bing.com/translator 页面里的 params_AbusePreventionHelper = [IG, "IID", 有效期]，
 * 再带着这两个值去 POST ttranslatev3。token 有效期一小时，缓存起来复用。
 */
public class Translator {

	private static final String PAGE = "https://www.bing.com/translator";
	// www.bing.com 会 302 到地区站（如 cn.bing.com），而 HttpURLConnection 跟随时会把 POST 降级成 GET、
	// 把请求体丢掉，服务端就回一个空 body。所以主机名必须用抓 token 那一跳最终落地的那个。
	private static final String ENDPOINT = "https://%s/ttranslatev3?isVertical=1&IG=%s&IID=%s";
	private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
	private static final Pattern TOKEN_PATTERN = Pattern.compile("params_AbusePreventionHelper\\s*=\\s*\\[(\\d+),\\s*\"([^\"]+)\"");

	// token 官方给一小时，留点余量，50 分钟就当过期。
	private static final long TOKEN_TTL_MS = 50L * 60L * 1000L;

	private static String tokenIG;
	private static String tokenIID;
	private static String tokenHost;
	private static long tokenStamp;

	public static final String AUTO_DETECT = "";
	public static final String ENGLISH = "en";
	public static final String JAPANESE = "ja";
	public static final String CHINESE_SIMPLIFIED = "zh-Hans";
	public static final String CHINESE_TRADITIONAL = "zh-Hant";
	public static final String POLISH = "pl";

	public static String translate(String text, String from, String to) throws Exception {

		if (text == null || text.trim().isEmpty()) {
			return text;
		}

		Exception lastFailure = null;

		// token 失效（401）时换一个重试一次。
		for (int attempt = 0; attempt < 2; attempt++) {

			String[] token = token();

			String body = "fromLang=" + encode(from == null || from.isEmpty() ? "auto-detect" : from)
					+ "&text=" + encode(text)
					+ "&to=" + encode(to)
					+ "&token=" + encode(token[1])
					+ "&key=" + token[0];

			String host = token[2];
			HttpURLConnection con = open(String.format(ENDPOINT, host, token[0], token[1]), "POST");
			con.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
			con.setRequestProperty("Accept", "*/*");
			con.setRequestProperty("Referer", "https://" + host + "/translator");
			con.setRequestProperty("Origin", "https://" + host);

			try {
				write(con, body);

				int code = con.getResponseCode();
				String response = read(con, code);

				if (code == 200) {
					return parse(response);
				}

				if (code == 401 || code == 403) {
					invalidateToken();
					lastFailure = new IOException("translate rejected token, http " + code);
					continue;
				}

				throw new IOException("translate failed, http " + code + ": " + response);
			} finally {
				con.disconnect();
			}
		}

		throw lastFailure != null ? lastFailure : new IOException("translate failed");
	}

	private static String parse(String response) throws IOException {

		if (response == null || response.trim().isEmpty()) {
			throw new IOException("translate returned empty body (endpoint redirected, POST body lost)");
		}

		JsonElement root;

		try {
			root = new JsonParser().parse(response);
		} catch (Exception e) {
			throw new IOException("translate returned non json: " + response, e);
		}

		if (!root.isJsonArray()) {
			JsonObject error = root.isJsonObject() ? root.getAsJsonObject() : null;
			throw new IOException("translate refused: " + (error != null ? error.toString() : response));
		}

		StringBuilder sb = new StringBuilder();

		for (JsonElement element : (JsonArray) root) {

			JsonObject item = element.getAsJsonObject();
			JsonArray translations = item.getAsJsonArray("translations");

			if (translations == null) {
				continue;
			}

			for (JsonElement translation : translations) {

				JsonElement text = translation.getAsJsonObject().get("text");

				if (text == null || text.isJsonNull()) {
					continue;
				}

				if (sb.length() > 0) {
					sb.append('\n');
				}

				sb.append(text.getAsString());
			}
		}

		if (sb.length() == 0) {
			throw new IOException("translate returned empty text: " + response);
		}

		return sb.toString();
	}

	private static synchronized String[] token() throws IOException {

		if (tokenIG == null || tokenIID == null || tokenHost == null || System.currentTimeMillis() - tokenStamp > TOKEN_TTL_MS) {

			HttpURLConnection con = open(PAGE, "GET");
			con.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
			con.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8");

			String html;

			try {
				html = read(con, con.getResponseCode());
			} finally {
				con.disconnect();
			}

			// 跟随 302 之后 con.getURL() 是最终地址，取它的主机名，后续请求直接打这台。
			String host = con.getURL().getHost();

			Matcher matcher = TOKEN_PATTERN.matcher(html);

			if (!matcher.find()) {
				tokenIG = null;
				tokenIID = null;
				tokenHost = null;
				throw new IOException("translate token not found in page, page length " + html.length());
			}

			tokenIG = matcher.group(1);
			tokenIID = matcher.group(2);
			tokenHost = host;
			tokenStamp = System.currentTimeMillis();
		}

		return new String[] { tokenIG, tokenIID, tokenHost };
	}

	private static synchronized void invalidateToken() {
		tokenIG = null;
		tokenIID = null;
		tokenHost = null;
		tokenStamp = 0L;
	}

	private static HttpURLConnection open(String url, String method) throws IOException {

		HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();

		con.setRequestMethod(method);
		con.setRequestProperty("User-Agent", USER_AGENT);
		con.setConnectTimeout(8000);
		con.setReadTimeout(8000);
		con.setUseCaches(false);
		con.setInstanceFollowRedirects(true);

		return con;
	}

	private static void write(HttpURLConnection con, String body) throws IOException {

		con.setDoOutput(true);

		byte[] bytes = body.getBytes("UTF-8");

		OutputStream out = con.getOutputStream();

		try {
			out.write(bytes);
		} finally {
			out.close();
		}
	}

	private static String read(HttpURLConnection con, int code) throws IOException {

		InputStream stream = code >= 400 ? con.getErrorStream() : con.getInputStream();

		if (stream == null) {
			return "";
		}

		BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
		StringBuilder sb = new StringBuilder();

		try {
			String line;
			while ((line = reader.readLine()) != null) {
				sb.append(line);
			}
		} finally {
			reader.close();
		}

		return sb.toString();
	}

	private static String encode(String value) {

		try {
			return URLEncoder.encode(value, "UTF-8");
		} catch (UnsupportedEncodingException e) {
			return value;
		}
	}
}
