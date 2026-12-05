package me.eldodebug.soar.management.account.microsoft;

import java.awt.Desktop;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import me.eldodebug.soar.logger.SoarLogger;
import me.eldodebug.soar.utils.Multithreading;

/**
 * Microsoft sign-in through the system browser plus a loopback callback listener.
 *
 * <p>The old paths were an MCEF embedded browser (needs a whole Chromium download) and a
 * JavaFX popup window (no JavaFX runtime on a plain JDK 8). Both could crash on click.
 * Every machine that runs the game has a browser, so this drives that instead.</p>
 *
 * <p>Usage: call {@link #begin()} to get the authorisation link, hand it to the user, then
 * poll {@link #getState()} once a frame. On {@link State#DONE} take the tokens, on
 * {@link State#FAILED} show {@link #getMessage()}.</p>
 */
public class MicrosoftBrowserAuth {

	public static final String CLIENT_ID = "42a60a84-599d-44b2-a7c6-b00cdef1d6a2";

	private static final String SCOPE = "XboxLive.signin XboxLive.offline_access";
	private static final int[] CANDIDATE_PORTS = new int[] {25575, 25576, 25577, 25578, 25579, 25580};
	private static final long WAIT_MINUTES = 6L;

	public enum State {
		IDLE, WAITING, EXCHANGING, DONE, FAILED, CANCELLED
	}

	private volatile State phase = State.IDLE;
	private volatile String message = "";
	private volatile String authUrl;
	private volatile String redirectUri;
	private volatile String accessToken = "";
	private volatile String refreshToken = "";

	private volatile String authCode;
	private volatile String authError;
	private volatile boolean cancelled;

	private final Object lock = new Object();
	private HttpServer server;

	/**
	 * Starts the callback listener and returns the authorisation link. Calling it again while
	 * a sign-in is in flight just returns the same link instead of opening a second listener.
	 */
	public synchronized String begin() {

		if(phase == State.WAITING || phase == State.EXCHANGING) {
			return authUrl;
		}

		String stateToken = Long.toHexString(System.nanoTime() ^ (System.currentTimeMillis() << 7));

		HttpServer created = null;
		int boundPort = -1;

		for(int port : CANDIDATE_PORTS) {
			try {
				created = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
				boundPort = port;
				break;
			} catch (Throwable t) {
				created = null;
			}
		}

		if(created == null) {
			phase = State.FAILED;
			message = "No free local port for the sign-in callback";
			SoarLogger.error("Microsoft auth: " + message);
			return null;
		}

		server = created;
		redirectUri = "http://localhost:" + boundPort + "/callback";

		final String expectedState = stateToken;

		server.createContext("/callback", new HttpHandler() {
			@Override
			public void handle(HttpExchange exchange) {
				handleCallback(exchange, expectedState);
			}
		});

		server.setExecutor(null);
		server.start();

		authUrl = "https://login.live.com/oauth20_authorize.srf"
				+ "?client_id=" + CLIENT_ID
				+ "&response_type=code"
				+ "&redirect_uri=" + encode(redirectUri)
				+ "&scope=" + encode(SCOPE)
				+ "&state=" + encode(stateToken)
				+ "&prompt=select_account";

		phase = State.WAITING;

		Multithreading.runAsync(new Runnable() {
			@Override
			public void run() {
				waitAndExchange();
			}
		});

		return authUrl;
	}

	public String getAuthUrl() {
		return authUrl;
	}

	public String getRedirectUri() {
		return redirectUri;
	}

	public State getState() {
		return phase;
	}

	public String getMessage() {
		return message;
	}

	public String getAccessToken() {
		return accessToken;
	}

	public String getRefreshToken() {
		return refreshToken;
	}

	public boolean isFinished() {
		return phase == State.DONE || phase == State.FAILED || phase == State.CANCELLED;
	}

	/**
	 * The user backed out: stop waiting for the browser and release the port immediately.
	 */
	public void cancel() {

		if(isFinished()) {
			return;
		}

		cancelled = true;
		phase = State.CANCELLED;
		synchronized(lock) {
			lock.notifyAll();
		}
		stopServer();
	}

	/**
	 * Hands the link to the system default browser. Returns false when nothing could be
	 * launched; callers still have the clipboard path as a fallback.
	 */
	public static boolean openInBrowser(String url) {

		if(url == null || url.isEmpty()) {
			return false;
		}

		try {
			if(Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
				Desktop.getDesktop().browse(new URI(url));
				return true;
			}
		} catch (Throwable t) {
			// headless or the desktop API is disabled, fall through to the command line
		}

		try {
			String os = System.getProperty("os.name", "").toLowerCase();

			if(os.contains("win")) {
				Runtime.getRuntime().exec(new String[] {"rundll32", "url.dll,FileProtocolHandler", url});
			} else if(os.contains("mac")) {
				Runtime.getRuntime().exec(new String[] {"open", url});
			} else {
				Runtime.getRuntime().exec(new String[] {"xdg-open", url});
			}

			return true;
		} catch (Throwable t) {
			return false;
		}
	}

	private void handleCallback(HttpExchange exchange, String expectedState) {

		String problem = null;

		try {
			Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());
			String state = params.get("state");
			String code = params.get("code");
			String error = params.get("error_description");

			if(error == null) {
				error = params.get("error");
			}

			if(state != null && !state.equals(expectedState)) {
				problem = "Sign-in state did not match";
			} else if(error != null) {
				problem = error;
			} else if(code == null || code.isEmpty()) {
				problem = "The sign-in page did not return a code";
			} else {
				authCode = code;
			}

			authError = problem;
			writePage(exchange, problem == null);
		} catch (Throwable t) {
			authError = t.getClass().getSimpleName();
			try {
				writePage(exchange, false);
			} catch (Throwable ignored) {
				// the response is best effort only
			}
		} finally {
			synchronized(lock) {
				lock.notifyAll();
			}
		}
	}

	private void writePage(HttpExchange exchange, boolean ok) throws Exception {

		String title = ok ? "Microsoft sign-in complete" : "Microsoft sign-in failed";
		String hint = ok ? "You can close this tab and go back to the game."
				: "Go back to the game and try again.";

		String html = "<!DOCTYPE html><html><head><meta charset='utf-8'><title>" + title + "</title>"
				+ "<style>body{background:#1b1b1f;color:#eeeeee;font-family:Segoe UI,Arial,sans-serif;"
				+ "display:flex;align-items:center;justify-content:center;height:100vh;margin:0}"
				+ "div{text-align:center}h1{font-size:22px;font-weight:600}p{color:#9aa0a6}</style>"
				+ "</head><body><div><h1>" + title + "</h1><p>" + hint + "</p></div></body></html>";

		byte[] bytes = html.getBytes(StandardCharsets.UTF_8);

		exchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
		exchange.sendResponseHeaders(200, bytes.length);

		OutputStream out = exchange.getResponseBody();
		out.write(bytes);
		out.close();
	}

	private void waitAndExchange() {

		try {
			long deadline = System.currentTimeMillis() + WAIT_MINUTES * 60L * 1000L;

			synchronized(lock) {
				while(authCode == null && authError == null && !cancelled) {
					long left = deadline - System.currentTimeMillis();

					if(left <= 0L) {
						break;
					}

					lock.wait(Math.min(left, 500L));
				}
			}

			if(cancelled) {
				return;
			}

			if(authError != null) {
				phase = State.FAILED;
				message = authError;
				return;
			}

			if(authCode == null) {
				phase = State.FAILED;
				message = "Sign-in timed out";
				return;
			}

			phase = State.EXCHANGING;
			exchangeCode(authCode);
			phase = State.DONE;
		} catch (Throwable t) {
			SoarLogger.error("Microsoft auth failed", t instanceof Exception ? (Exception) t : new Exception(t));
			phase = State.FAILED;
			message = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
		} finally {
			stopServer();
		}
	}

	private void exchangeCode(String code) throws Exception {

		if(code == null || code.isEmpty()) {
			throw new IllegalStateException("No authorisation code");
		}

		String form = "client_id=" + encode(CLIENT_ID)
				+ "&grant_type=authorization_code"
				+ "&code=" + encode(code)
				+ "&redirect_uri=" + encode(redirectUri);

		JsonObject response = postForm("https://login.live.com/oauth20_token.srf", form);

		if(response == null || !response.has("access_token")) {
			throw new IllegalStateException("The token endpoint rejected the code" + describe(response));
		}

		accessToken = response.get("access_token").getAsString();
		refreshToken = response.has("refresh_token") ? response.get("refresh_token").getAsString() : "";
	}

	private String describe(JsonObject response) {

		if(response == null) {
			return "";
		}

		if(response.has("error_description")) {
			return ": " + response.get("error_description").getAsString();
		}

		if(response.has("error")) {
			return ": " + response.get("error").getAsString();
		}

		return "";
	}

	private JsonObject postForm(String address, String form) throws Exception {

		HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();

		connection.setRequestMethod("POST");
		connection.setDoOutput(true);
		connection.setConnectTimeout(20000);
		connection.setReadTimeout(20000);
		connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
		connection.setRequestProperty("Accept", "application/json");

		OutputStream out = connection.getOutputStream();
		out.write(form.getBytes(StandardCharsets.UTF_8));
		out.close();

		InputStream in = connection.getResponseCode() >= 400 ? connection.getErrorStream() : connection.getInputStream();

		if(in == null) {
			return null;
		}

		ByteArrayOutputStream buffer = new ByteArrayOutputStream();
		byte[] chunk = new byte[4096];
		int read;

		while((read = in.read(chunk)) != -1) {
			buffer.write(chunk, 0, read);
		}

		in.close();

		String text = new String(buffer.toByteArray(), StandardCharsets.UTF_8);

		if(text.isEmpty()) {
			return null;
		}

		return new JsonParser().parse(text).getAsJsonObject();
	}

	private void stopServer() {

		HttpServer current = server;

		if(current == null) {
			return;
		}

		server = null;

		try {
			current.stop(1);
		} catch (Throwable t) {
			// already released
		}
	}

	private Map<String, String> parseQuery(String query) {

		Map<String, String> params = new HashMap<String, String>();

		if(query == null || query.isEmpty()) {
			return params;
		}

		for(String pair : query.split("&")) {

			int split = pair.indexOf('=');

			if(split < 0) {
				continue;
			}

			params.put(decode(pair.substring(0, split)), decode(pair.substring(split + 1)));
		}

		return params;
	}

	private static String encode(String text) {

		try {
			return URLEncoder.encode(text, "UTF-8");
		} catch (Exception e) {
			return "";
		}
	}

	private static String decode(String text) {

		try {
			return URLDecoder.decode(text, "UTF-8");
		} catch (Exception e) {
			return text;
		}
	}
}
