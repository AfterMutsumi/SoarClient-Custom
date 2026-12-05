package me.eldodebug.soar.management.account;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.Iterator;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import me.eldodebug.soar.Soar;
import me.eldodebug.soar.injection.interfaces.IMixinMinecraft;
import me.eldodebug.soar.logger.SoarLogger;
import me.eldodebug.soar.management.account.microsoft.MicrosoftAuthentication;
import me.eldodebug.soar.management.file.FileManager;
import me.eldodebug.soar.utils.JsonUtils;
import me.eldodebug.soar.utils.Multithreading;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Session;

public class AccountManager {

	private Minecraft mc = Minecraft.getMinecraft();
	
	private ArrayList<Account> accounts = new ArrayList<Account>();
	private MicrosoftAuthentication authenticator = new MicrosoftAuthentication();
	private String currentAccount;
	
	public AccountManager() {
		
		FileManager fileManager = Soar.getInstance().getFileManager();
		File microsoftDir = new File(fileManager.getExternalDir(), "microsoft");
		File accountFile = new File(fileManager.getSoarDir(), "Account.json");
		File skinDir = new File(fileManager.getCacheDir(), "skin");
		
		if(!microsoftDir.exists()) {
			fileManager.createDir(microsoftDir);
		}
		
		if(!accountFile.exists()) {
			fileManager.createFile(accountFile);
		}
		
		if(!skinDir.exists()) {
			fileManager.createDir(skinDir);
		}
		
		if(accountFile.length() > 0) {
			load();
		}
		
		// 启动器传来的正版 session 优先，先登记成 LAUNCHER 账号再决定用哪个
		adoptLauncherSession();
		
		Account current = getAccountByName(currentAccount);
		
		if(current != null) {
			
			AccountType type = current.getType();
			
			if(type == null) {
				type = AccountType.OFFLINE;
			}
			
			if(type.equals(AccountType.MICROSOFT)) {
				Multithreading.runAsync(()-> {
					authenticator.loginWithRefreshToken(current.getRefreshToken());
				});
			}else if(type.equals(AccountType.TOKEN) || type.equals(AccountType.LAUNCHER)) {
				
				// TOKEN / LAUNCHER 账号：存档里的 token 本身就是可用的 session
				applyStoredSession(current);
			}else {
				
				// 启动器没有传入正版 session：使用上次选择的离线账号
				applyOfflineSession(current);
			}
		}
	}
	
	// 切换账号：微软账号用 refresh token 异步登录，离线账号直接应用离线 session
	public void switchAccount(Account account) {
		
		if(account == null) {
			return;
		}
		
		if(account.getType().equals(AccountType.MICROSOFT)) {
			
			String refreshToken = account.getRefreshToken();
			
			if(refreshToken == null || refreshToken.isEmpty() || refreshToken.equals("0")) {
				SoarLogger.error("This account has no valid refresh token, please login with Microsoft again.");
				return;
			}
			
			Multithreading.runAsync(()-> {
				authenticator.loginWithRefreshToken(refreshToken);
			});
		}else {
			applyOfflineSession(account);
			setCurrentAccount(account);
			save();
		}
	}
	
	// 应用离线账号：UUID/Token 使用占位值，皮肤使用本地缓存
	public void applyOfflineSession(Account acc) {
		
		if(acc == null) {
			return;
		}
		
		((IMixinMinecraft) mc).setSession(new Session(acc.getName(), "0", "0", "mojang"));
		
		File skinFile = new File(new File(Soar.getInstance().getFileManager().getCacheDir(), "skin"), acc.getName() + ".png");
		
		if(skinFile.exists()) {
			acc.setSkinFile(skinFile);
		}else {
			mc.getTextureManager().bindTexture(new ResourceLocation("textures/entity/steve.png"));
		}
	}
	
	// 把存档里的账号原样当 session 用（TOKEN / LAUNCHER 账号）
	public void applyStoredSession(Account acc) {
		
		if(acc == null) {
			return;
		}
		
		String token = acc.getRefreshToken();
		
		if(token == null || token.isEmpty() || token.equals("0")) {
			applyOfflineSession(acc);
			return;
		}
		
		((IMixinMinecraft) mc).setSession(new Session(acc.getName(), acc.getUuid(), token, "mojang"));
		
		File skinFile = new File(new File(Soar.getInstance().getFileManager().getCacheDir(), "skin"), acc.getName() + ".png");
		
		if(skinFile.exists()) {
			acc.setSkinFile(skinFile);
		}
	}
	
	// 启动器是否传入了正版 session（离线 session 的 token 是 "0"）
	public boolean hasPremiumLauncherSession() {
		
		Session session = mc.getSession();
		
		if(session == null || session.getToken() == null) {
			return false;
		}
		
		return session.getToken().length() > 32;
	}
	
	// 正版启动时，把启动器传入的 session 登记成 LAUNCHER 账号并设为当前
	public void adoptLauncherSession() {
		
		Session session = mc.getSession();
		
		if(session == null) {
			return;
		}
		
		String token = session.getToken();
		String name = session.getUsername();
		
		// 离线 session 的 token 很短（"0" 之类的占位），只有正版 token 才够长
		if(token == null || token.length() < 100) {
			return;
		}
		
		if(name == null || name.trim().isEmpty()) {
			return;
		}
		
		Account old = getAccountByName(name);
		
		if(old != null) {
			accounts.remove(old);
		}
		
		accounts.add(new Account(name, session.getPlayerID(), token, AccountType.LAUNCHER));
		
		currentAccount = name;
		
		save();
	}
	
	public void save() {
		
		FileManager fileManager = Soar.getInstance().getFileManager();
		
		try (FileWriter writer = new FileWriter(new File(fileManager.getSoarDir(), "Account.json"))) {
			 
			Gson gson = new Gson();
			JsonObject jsonObject = new JsonObject();
			JsonArray jsonArray = new JsonArray();
			
			jsonObject.addProperty("Current Account", currentAccount);
			
			for(Account acc : accounts) {
				
				JsonObject accJsonObject = new JsonObject();
				
				accJsonObject.addProperty("Name", acc.getName());
				accJsonObject.addProperty("UUID", acc.getUuid());
				accJsonObject.addProperty("Refresh Token", acc.getRefreshToken());
				accJsonObject.addProperty("Account Type", acc.getType().getId());
				
				jsonArray.add(accJsonObject);
			}
			
			jsonObject.add("Accounts", jsonArray);
			
			gson.toJson(jsonObject, writer);
		} catch (Exception e) {
			SoarLogger.error("Failed to save account", e);
		}
	}
	
	public void load() {
		
		FileManager fileManager = Soar.getInstance().getFileManager();
		
		try (FileReader reader = new FileReader(new File(fileManager.getSoarDir(), "Account.json"))) {
			
			Gson gson = new Gson();
			JsonObject jsonObject = gson.fromJson(reader, JsonObject.class);
			
			if(jsonObject != null && jsonObject.isJsonObject()) {
				
				JsonArray jsonArray = JsonUtils.getArrayProperty(jsonObject, "Accounts");
				
				currentAccount = JsonUtils.getStringProperty(jsonObject, "Current Account", "null");
				
				if(jsonArray != null) {
					
					Iterator<JsonElement> iterator = jsonArray.iterator();
					
					while(iterator.hasNext()) {
						
						JsonElement jsonElement = (JsonElement) iterator.next();
						JsonObject accJsonObject = gson.fromJson(jsonElement, JsonObject.class);
						
						accounts.add(new Account(JsonUtils.getStringProperty(accJsonObject, "Name", "null"), JsonUtils.getStringProperty(accJsonObject, "UUID", "null"),
								JsonUtils.getStringProperty(accJsonObject, "Refresh Token", "0"), loadType(JsonUtils.getIntProperty(accJsonObject, "Account Type", 0))));
					}
				}
			}
		} catch (Exception e) {
			SoarLogger.error("Failed to load account", e);
		}
	}
	
	// 存档里的账号类型 id 认不出来时退回离线，避免拿到 null 直接崩
	private AccountType loadType(int id) {
		
		AccountType type = AccountType.getAccountTypeById(id);
		
		return type == null ? AccountType.OFFLINE : type;
	}
	
	public Account getCurrentAccount() {
		return getAccountByName(currentAccount);
	}
	
	public void setCurrentAccount(Account account) {
		this.currentAccount = account.getName();
	}
	
	public Account getAccountByName(String name) {
		
		for(Account acc : accounts) {
			if(acc.getName().equals(name)) {
				return acc;
			}
		}
		
		return null;
	}
	
	public ArrayList<Account> getAccounts() {
		return accounts;
	}

	public MicrosoftAuthentication getAuthenticator() {
		return authenticator;
	}
}
