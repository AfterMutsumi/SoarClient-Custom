package me.eldodebug.soar.management.mods;

import java.util.ArrayList;
import java.util.Arrays;

import me.eldodebug.soar.management.mods.impl.*;
import me.eldodebug.soar.management.mods.settings.Setting;

public class ModManager {

	private ArrayList<Mod> mods = new ArrayList<Mod>();
	private ArrayList<Setting> settings = new ArrayList<Setting>();
	
	public void init() {
		mods.add(new AppleSkinMod());
		mods.add(new ArmorStatusMod());
		mods.add(new ArrayListMod());
		mods.add(new AsyncScreenshotMod());

		mods.add(new AutoTextMod());
		mods.add(new BlockInfoMod());
		mods.add(new BlockOverlayMod());
		mods.add(new BloodParticlesMod());
		mods.add(new BorderlessFullscreenMod());
		mods.add(new BossHealthMod());
		mods.add(new BowZoomMod());
		mods.add(new BreadcrumbsMod());
		mods.add(new CalendarMod());
		mods.add(new ChatMod());
		mods.add(new ChatTranslateMod());

		mods.add(new ChunkAnimatorMod());
		mods.add(new ChunkBordersMod());
		mods.add(new ClearGlassMod());
		mods.add(new ClickGuiMod());
		mods.add(new ClearWaterMod());
		mods.add(new ClickEffectMod());
		mods.add(new ClientSpooferMod());
		mods.add(new ClockMod());
		mods.add(new ColorSaturationMod());
		mods.add(new ComboCounterMod());
		mods.add(new CompassMod());
		mods.add(new CoordsMod());
		mods.add(new CPSDisplayMod());
		mods.add(new CrosshairMod());
		mods.add(new CustomHeldItemsMod());
		mods.add(new CustomSkyMod());
		mods.add(new DamageParticlesMod());
		mods.add(new DamageTiltMod());
		mods.add(new DamageTintMod());
		mods.add(new DangoIslandMod());
		mods.add(new DangoSongCardMod());
		mods.add(new DayCounterMod());
		mods.add(new DiscordRPCMod());
		mods.add(new EntityCullingMod());
		mods.add(new FarCameraMod());
		mods.add(new FovModifierMod());
		mods.add(new FPSBoostMod());
		mods.add(new FPSDisplayMod());
		mods.add(new FPSLimiterMod());
		mods.add(new FPSSpooferMod());
		mods.add(new FreelookMod());
		mods.add(new FullbrightMod());
		mods.add(new GameModeDisplayMod());
		mods.add(new GlintColorMod());
		mods.add(new GlobalSettingsMod());
		mods.add(new GodbridgeAssistMod());

		mods.add(new HealthDisplayMod());
		mods.add(new HitFXMod());
		mods.add(new HitBoxMod());
		mods.add(new HitColorMod());
		mods.add(new HitDelayFixMod());
		mods.add(new HorseStatsMod());
		mods.add(new HypixelMod());
		mods.add(new HypixelQuickPlayMod());
		mods.add(new ImageDisplayMod());
		mods.add(new InventoryDisplayMod());
		mods.add(new InventoryMod());
		mods.add(new ItemInfoMod());
		mods.add(new ItemPhysicsMod());
		mods.add(new Items2DMod());
		mods.add(new JumpCircleMod());
		mods.add(new JumpResetIndicatorMod());
		mods.add(new KeystrokesMod());
		mods.add(new KillEffectsMod());
		mods.add(new KillSoundsMod());
		mods.add(new MechvibesMod());
		mods.add(new MemoryUsageMod());
		mods.add(new MenuBlurMod());
		mods.add(new MinemenMod());
		mods.add(new MinimalDamageShakeMod());
		mods.add(new MinimalViewBobbingMod());
		mods.add(new MinimapMod());
		mods.add(new MoBendsMod());
		mods.add(new ModernHotbarMod());
		mods.add(new MotionBlurMod());
		mods.add(new MouseStrokesMod());
		mods.add(new MusicInfoMod());
		mods.add(new NameDisplayMod());
		mods.add(new NameProtectMod());
		mods.add(new NametagMod());
		mods.add(new NametagsMod());
		mods.add(new NoJumpDelayMod());
		mods.add(new OldAnimationsMod());
		mods.add(new OverlayEditorMod());
		mods.add(new PackDisplayMod());
		mods.add(new ParticleCustomizerMod());
		mods.add(new PingDisplayMod());
		mods.add(new PitchDisplayMod());
		mods.add(new PlayerCounterMod());
		mods.add(new PlayerDisplayMod());
		mods.add(new PlayerListMod());
		mods.add(new PlayerPredicatorMod());
		mods.add(new PlayerTrailMod());
		mods.add(new PlayTimeDisplayMod());
		mods.add(new PotionCounterMod());
		mods.add(new PotionStatusMod());
		mods.add(new ProjectileTrailMod());
		mods.add(new QuickSwitchMod());
		mods.add(new RawInputMod());
		mods.add(new ReachCirclesMod());
		mods.add(new ReachDisplayMod());
		mods.add(new RearviewMod());
		mods.add(new ScoreboardMod());
		mods.add(new ScriptHudMod());
		mods.add(new ServerIPDisplayMod());
		mods.add(new SessionInfoMod());
		mods.add(new ShinyPotsMod());
		mods.add(new Skin3DMod());
		mods.add(new SkinProtectMod());
		mods.add(new SlowSwingMod());
		mods.add(new SnapTapMod());
		mods.add(new SoundModifierMod());
		mods.add(new SoundSubtitlesMod());
		mods.add(new SpeedometerMod());
		mods.add(new StopwatchMod());
		mods.add(new TabEditorMod());
		mods.add(new TaplookMod());
		mods.add(new TargetIndicatorMod());
		mods.add(new TargetInfoMod());
		mods.add(new TimeChangerMod());
		mods.add(new TNTTimerMod());
		mods.add(new ToggleSneakMod());
		mods.add(new ToggleSprintMod());
		mods.add(new UHCOverlayMod());
		mods.add(new ViaVersionMod());
		mods.add(new WaveyCapesMod());
		mods.add(new WaypointMod());
		mods.add(new WeatherChangerMod());
		mods.add(new WeatherDisplayMod());
		mods.add(new YawDisplayMod());
		mods.add(new ZoomMod());
	}
	
	public ArrayList<Mod> getMods() {
		return mods;
	}
	
	public Mod getModByTranslateKey(String key) {
		
		for(Mod m : mods) {
			if(m.getNameKey().equals(key)) {
				return m;
			}
		}
		
		return null;
	}
	
	public ArrayList<HUDMod> getHudMods(){
		
		ArrayList<HUDMod> result = new ArrayList<HUDMod>();
		
		for(Mod m : mods) {
			if(m instanceof HUDMod && ((HUDMod) m).isDraggable()) {
				result.add((HUDMod) m);
			}
		}
		
		return result;
	}

	public ArrayList<Setting> getSettings() {
		return settings;
	}
	
	public ArrayList<Setting> getSettingsByMod(Mod m){
		
		ArrayList<Setting> result = new ArrayList<Setting>();
		
		for(Setting s : settings) {
			if(s.getParent().equals(m)) {
				result.add(s);
			}
		}
		
		if(result.isEmpty()) {
			return null;
		}
		
		return result;
	}
	
	public String getWords(Mod mod) {
		
		String result = "";
		
		for(Mod m : mods) {
			if(m.equals(mod)) {
				// 名字的英文原文也要进搜索词表：中文界面下 m.getName() 返回的是
				// 中文译名，只拼译名就会出现「切成中文后搜 fps 搜不到 FPS 显示」。
				// getNameKey() 是 text.fpsdisplay.name 这种键，再从里面取出
				// fpsdisplay 当英文词，最后把 key 本身也加上兜底。
				result = result + m.getName() + " " + getNameSearchWords(m.getNameKey()) + " ";
			}
		}
		
		for(Setting s : settings) {
			if(s.getParent().equals(mod)) {
				result = result + s.getName() + " " + getNameSearchWords(s.getNameKey()) + " ";
			}
		}
		
		return result;
	}
	
	/**
	 * 把 text.fpsdisplay.name 这种翻译键拆成可搜索的英文词。
	 * 返回 "fpsdisplay" 与去掉后缀的 "fpsdisplay name" 两种形态，
	 * 这样中文界面下输 fps、display、fpsdisplay 都能命中。
	 */
	private String getNameSearchWords(String nameKey) {
		
		if(nameKey == null || nameKey.isEmpty()) {
			return "";
		}
		
		String base = nameKey;
		
		if(base.startsWith("text.")) {
			base = base.substring(5);
		}
		
		if(base.endsWith(".name")) {
			base = base.substring(0, base.length() - 5);
		}
		
		base = base.replace('.', ' ').replace('_', ' ').trim();
		
		return base.isEmpty() ? "" : base + " " + base.replace(" ", "");
	}
	
	public void addSettings(Setting... settingsList) {
		settings.addAll(Arrays.asList(settingsList));
	}
	
	public void disableAll() {
		for(Mod m : mods) {
			m.setToggled(false);
		}
		GlobalSettingsMod.getInstance().setToggled(true);
	}
}
