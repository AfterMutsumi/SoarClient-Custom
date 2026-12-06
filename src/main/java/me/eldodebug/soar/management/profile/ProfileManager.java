package me.eldodebug.soar.management.profile;

import java.awt.Color;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.concurrent.CopyOnWriteArrayList;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import me.eldodebug.soar.Soar;
import me.eldodebug.soar.logger.SoarLogger;
import me.eldodebug.soar.management.color.ColorManager;
import me.eldodebug.soar.management.color.Theme;
import me.eldodebug.soar.management.file.FileManager;
import me.eldodebug.soar.management.language.Language;
import me.eldodebug.soar.management.mods.HUDMod;
import me.eldodebug.soar.management.mods.Mod;
import me.eldodebug.soar.management.mods.ModManager;
import me.eldodebug.soar.management.mods.settings.Setting;
import me.eldodebug.soar.management.mods.settings.impl.BooleanSetting;
import me.eldodebug.soar.management.mods.settings.impl.ColorSetting;
import me.eldodebug.soar.management.mods.settings.impl.ComboSetting;
import me.eldodebug.soar.management.mods.settings.impl.ImageSetting;
import me.eldodebug.soar.management.mods.settings.impl.KeybindSetting;
import me.eldodebug.soar.management.mods.settings.impl.NumberSetting;
import me.eldodebug.soar.management.mods.settings.impl.SoundSetting;
import me.eldodebug.soar.management.mods.settings.impl.TextSetting;
import me.eldodebug.soar.management.profile.mainmenu.BackgroundManager;
import me.eldodebug.soar.utils.ColorUtils;
import me.eldodebug.soar.utils.JsonUtils;
import me.eldodebug.soar.utils.file.FileUtils;

public class ProfileManager {

	private CopyOnWriteArrayList<Profile> profiles = new CopyOnWriteArrayList<Profile>();
	private BackgroundManager backgroundManager;
	
	public ProfileManager() {
		
		backgroundManager = new BackgroundManager();
		
		this.loadProfiles(true);
	}
	
	public void loadProfiles(boolean loadDefaultProfile) {
		
		File profileDir = Soar.getInstance().getFileManager().getProfileDir();
		int id = 0;
		
		profiles.clear();
		
		for(File f : profileDir.listFiles()) {
			
			if(FileUtils.getExtension(f).equals("json")) {
				
				if(f.getName().equals("Default.json")) {
					if(loadDefaultProfile) {
						load(f);
					}
				}else {
					try (FileReader reader = new FileReader(f)) {
						
						String serverIp = "";
						ProfileIcon icon = ProfileIcon.GRASS;
						ProfileType type = ProfileType.ALL;
						
						Gson gson = new Gson();
			            JsonObject jsonObject = gson.fromJson(reader, JsonObject.class);
			            JsonObject profileData = JsonUtils.getObjectProperty(jsonObject, "Profile Data");
			            
			            serverIp = JsonUtils.getStringProperty(profileData, "Server", "");
			            icon = ProfileIcon.getIconById(JsonUtils.getIntProperty(profileData, "Icon", ProfileIcon.GRASS.getId()));
			            type = ProfileType.getTypeById(JsonUtils.getIntProperty(profileData, "Type", ProfileType.ALL.getId()));
			            
			            Profile p = new Profile(id, serverIp, f, icon);
			            
			            p.setType(type);
			            
			            profiles.add(p);
			            
			            id++;
					} catch(Exception e) {
						SoarLogger.error("Failed to load profile", e);
					}
				}
			}
		}
		
		profiles.add(new Profile(999, "", null, null));
	}
	
	public void save(File file, String serverIp, ProfileType type, ProfileIcon icon) {
		
		Soar instance = Soar.getInstance();
		ModManager modManager = instance.getModManager();
		ColorManager colorManager = instance.getColorManager();
		
		try(FileWriter writer = new FileWriter(file)) {
			
			Gson gson = new Gson();
			
			JsonObject jsonObject = new JsonObject();
			JsonObject appJsonObject = new JsonObject();
			JsonObject modJsonObject = new JsonObject();
			JsonObject profileData = new JsonObject();
			
			profileData.addProperty("Icon", icon.getId());
			profileData.addProperty("Type", type.getId());
			profileData.addProperty("Server", serverIp);
			
			jsonObject.add("Profile Data", profileData);
			
			appJsonObject.addProperty("Accent Color", colorManager.getCurrentColor().getName());
			appJsonObject.addProperty("Theme", colorManager.getTheme().getId());
			appJsonObject.addProperty("Background", backgroundManager.getCurrentBackground().getId());
			appJsonObject.addProperty("Language", instance.getLanguageManager().getCurrentLanguage().getId());
			
			jsonObject.add("Appearance", appJsonObject);
			
			for(Mod m : modManager.getMods()) {
				
				JsonObject mJsonObject = new JsonObject();
				
				mJsonObject.addProperty("Toggle", m.isToggled());
				
				if(m instanceof HUDMod) {
					
					HUDMod hMod = (HUDMod)m;
					
					mJsonObject.addProperty("Toggle", hMod.isToggled());
					mJsonObject.addProperty("X", hMod.getX());
					mJsonObject.addProperty("Y", hMod.getY());
					// Width/Height 保留原样是为了旧版本还能读；读的时候值已经乘过 scale，
					// 再喂给 setWidth 会被 setScale 乘第二次，所以真正的存储值换成 WidthRaw/HeightRaw。
					mJsonObject.addProperty("Width", hMod.getWidth());
					mJsonObject.addProperty("Height", hMod.getHeight());
					mJsonObject.addProperty("WidthRaw", hMod.getRawWidth());
					mJsonObject.addProperty("HeightRaw", hMod.getRawHeight());
					mJsonObject.addProperty("Scale", hMod.getScale());
					// 贴边锚点以前只活在内存里，重进游戏就是「没锚定」，窗口一小一大之后
					// 右/下贴边的 HUD 只会被夹紧、不会贴回边缘。落到 profile 才能跨会话保持。
					mJsonObject.addProperty("AnchorRight", hMod.isAnchorRight());
					mJsonObject.addProperty("AnchorBottom", hMod.isAnchorBottom());
					mJsonObject.addProperty("AnchorGapX", hMod.getAnchorGapX());
					mJsonObject.addProperty("AnchorGapY", hMod.getAnchorGapY());
				}
				
				modJsonObject.add(m.getNameKey(), mJsonObject);
				
				if(modManager.getSettingsByMod(m) != null) {
					
					JsonObject sJsonObject = new JsonObject();
					
					for(Setting s : modManager.getSettingsByMod(m)) {
						
						if(s instanceof ColorSetting) {
							
							ColorSetting cSetting = (ColorSetting) s;
							
							sJsonObject.addProperty(s.getNameKey(), cSetting.getColor().getRGB());
						}
						
						if(s instanceof BooleanSetting) {
							
							BooleanSetting bSetting = (BooleanSetting) s;
							
							sJsonObject.addProperty(s.getNameKey(), bSetting.isToggled());
						}
						
						if(s instanceof ComboSetting) {
							
							ComboSetting cSetting = (ComboSetting) s;
							
							sJsonObject.addProperty(s.getNameKey(), cSetting.getOption().getNameKey());
						}
						
						if(s instanceof NumberSetting) {
							
							NumberSetting nSetting = (NumberSetting) s;
							
							sJsonObject.addProperty(s.getNameKey(), nSetting.getValue());
						}
						
						if(s instanceof TextSetting) {
							
							TextSetting tSetting = (TextSetting) s;
							
							sJsonObject.addProperty(s.getNameKey(), tSetting.getText());
						}
						
						if(s instanceof KeybindSetting) {
							
							KeybindSetting kSetting = (KeybindSetting) s;
							
							sJsonObject.addProperty(s.getNameKey(), kSetting.getKeyCode());
						}
						
						if(s instanceof ImageSetting) {
							
							ImageSetting iSetting = (ImageSetting) s;
							
							sJsonObject.addProperty(s.getNameKey(), iSetting.getImage() == null ? "null" : iSetting.getImage().getName());
						}
						
						if(s instanceof SoundSetting) {
							
							SoundSetting sSetting = (SoundSetting) s;
							
							sJsonObject.addProperty(s.getNameKey(), sSetting.getSound() == null ? "null" : sSetting.getSound().getName());
						}
					}
					
					mJsonObject.add("Settings", sJsonObject);
				}
			}
			
			jsonObject.add("Mods", modJsonObject);
			
			gson.toJson(jsonObject, writer);
			
		} catch(Exception e) {
			SoarLogger.error("Failed to save profile", e);
		}
	}
	
	public void save() {
		save(new File(Soar.getInstance().getFileManager().getProfileDir(), "Default.json"), "", ProfileType.ALL, ProfileIcon.GRASS);
	}
	
	public void load(File file) {
		
		Soar instance = Soar.getInstance();
		ModManager modManager = instance.getModManager();
		ColorManager colorManager = instance.getColorManager();
		FileManager fileManager = instance.getFileManager();
		
		if(file == null) {
			return;
		}
		
		try (FileReader reader = new FileReader(file)) {
			
            Gson gson = new Gson();
            JsonObject jsonObject = gson.fromJson(reader, JsonObject.class);
            JsonObject appJsonObject = JsonUtils.getObjectProperty(jsonObject, "Appearance");
			JsonObject modJsonObject = JsonUtils.getObjectProperty(jsonObject, "Mods");
			
			colorManager.setCurrentColor(colorManager.getColorByName(JsonUtils.getStringProperty(appJsonObject, "Accent Color", "Teal Love")));
			colorManager.setTheme(Theme.getThemeById(JsonUtils.getIntProperty(appJsonObject, "Theme", Theme.LIGHT.getId())));
			backgroundManager.setCurrentBackground(backgroundManager.getBackgroundById(JsonUtils.getIntProperty(appJsonObject, "Background", 0)));
			instance.getLanguageManager().setCurrentLanguage(Language.getLanguageById(JsonUtils.getStringProperty(appJsonObject, "Language", Language.ENGLISH.getId())));
			
			for(Mod m : modManager.getMods()) {
				
				JsonObject mJsonObject = JsonUtils.getObjectProperty(modJsonObject, m.getNameKey());
				
				if(mJsonObject != null) {
					
					m.setToggled(JsonUtils.getBooleanProperty(mJsonObject, "Toggle", false));
					
					if(m instanceof HUDMod) {
						
						HUDMod hMod = (HUDMod) m;
						
						// 顺序有讲究：先定 scale（它决定 getWidth 的换算比），再定原始宽高，
						// 最后放坐标与锚点。反过来的话 setWidth 里的 reanchor 会拿旧 scale 算一遍。
						float hScale = JsonUtils.getFloatProperty(mJsonObject, "Scale", 1);
						
						hMod.setScale(hScale);
						
						// 旧 profile 里没有 WidthRaw：那份 Width 是已经乘过 scale 的值，
						// 除以 scale 还原成原始宽度，避免每重启一次就放大 scale 倍。
						int rawWidth = JsonUtils.getIntProperty(mJsonObject, "WidthRaw", -1);
						int rawHeight = JsonUtils.getIntProperty(mJsonObject, "HeightRaw", -1);
						
						if(rawWidth < 0) {
							rawWidth = Math.round(JsonUtils.getIntProperty(mJsonObject, "Width", 100) / Math.max(hScale, 0.2F));
						}
						
						if(rawHeight < 0) {
							rawHeight = Math.round(JsonUtils.getIntProperty(mJsonObject, "Height", 100) / Math.max(hScale, 0.2F));
						}
						
						hMod.setWidth(rawWidth);
						hMod.setHeight(rawHeight);
						
						hMod.setX(JsonUtils.getIntProperty(mJsonObject, "X", 100));
						hMod.setY(JsonUtils.getIntProperty(mJsonObject, "Y", 100));
						
						hMod.restoreAnchor(JsonUtils.getBooleanProperty(mJsonObject, "AnchorRight", false),
								JsonUtils.getBooleanProperty(mJsonObject, "AnchorBottom", false),
								JsonUtils.getIntProperty(mJsonObject, "AnchorGapX", 0),
								JsonUtils.getIntProperty(mJsonObject, "AnchorGapY", 0));
					}
					
					if(modManager.getSettingsByMod(m) != null) {
						
						JsonObject sJsonObject = JsonUtils.getObjectProperty(mJsonObject, "Settings");
						
						if(sJsonObject != null) {
							for(Setting s : modManager.getSettingsByMod(m)) {
								
								if(s instanceof ColorSetting) {
									
									ColorSetting cSetting = (ColorSetting) s;
									
									cSetting.setColor(ColorUtils.getColorByInt(JsonUtils.getIntProperty(sJsonObject, s.getNameKey(), Color.RED.getRGB())));
								}
								
								if(s instanceof BooleanSetting) {
									
									BooleanSetting bSetting = (BooleanSetting) s;
									
									// 缺省值必须用 setting 自己声明的默认值，不能硬编码 false。
									// 否则任何「旧配置里还没有这个键」的新开关都会被读成关，
									// 随后被保存写回，永久钉死在关闭状态。
									// 键存在时 getBooleanProperty 直接返回存档值，玩家手动关掉的 false 不受影响。
									bSetting.setToggled(JsonUtils.getBooleanProperty(sJsonObject, s.getNameKey(), bSetting.isDefaultValue()));
								}
								
								if(s instanceof ComboSetting) {
									
									ComboSetting cSetting = (ComboSetting) s;
									
									cSetting.setOption(cSetting.getOptionByNameKey(JsonUtils.getStringProperty(sJsonObject, s.getNameKey(), cSetting.getDefaultOption().getNameKey())));
								}
								
								if(s instanceof NumberSetting) {
									
									NumberSetting nSetting = (NumberSetting) s;
									
									nSetting.setValue(JsonUtils.getDoubleProperty(sJsonObject, s.getNameKey(), nSetting.getDefaultValue()));
								}
								
								if(s instanceof TextSetting) {
									
									TextSetting tSetting = (TextSetting) s;
									
									tSetting.setText(JsonUtils.getStringProperty(sJsonObject, s.getNameKey(), tSetting.getDefaultText()));
								}
								
								if(s instanceof KeybindSetting) {
									
									KeybindSetting kSetting = (KeybindSetting) s;
									
									kSetting.setKeyCode(JsonUtils.getIntProperty(sJsonObject, s.getNameKey(), kSetting.getDefaultKeyCode()));
								}
								
								if(s instanceof ImageSetting) {
									
									ImageSetting iSetting = (ImageSetting) s;
									
									File cacheDir = new File(fileManager.getCacheDir(), "custom-image");
									
									if(cacheDir.exists()) {
										
										File image = new File(cacheDir, JsonUtils.getStringProperty(sJsonObject, s.getNameKey(), null));
										
										if(image != null && image.exists()) {
											iSetting.setImage(image);
										}
									}
								}
								
								if(s instanceof SoundSetting) {
									
									SoundSetting sSetting = (SoundSetting) s;
									
									File cacheDir = new File(fileManager.getCacheDir(), "custom-sound");
									
									if(cacheDir.exists()) {
										
										File image = new File(cacheDir, JsonUtils.getStringProperty(sJsonObject, s.getNameKey(), null));
										
										if(image != null && image.exists()) {
											sSetting.setSound(image);
										}
									}
								}
							}
						}
					}
				}
			}
		} catch (Exception e) {
			SoarLogger.error("Failed to load profile", e);
		}
	}
	
	public void delete(Profile profile) {
		profiles.remove(profile);
		profile.getJsonFile().delete();
	}
	
	public BackgroundManager getBackgroundManager() {
		return backgroundManager;
	}

	public CopyOnWriteArrayList<Profile> getProfiles() {
		return profiles;
	}
}
