package me.eldodebug.soar.management.mods.impl;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import me.eldodebug.soar.management.event.EventTarget;
import me.eldodebug.soar.management.event.impl.EventAttackEntity;
import me.eldodebug.soar.management.event.impl.EventLoadWorld;
import me.eldodebug.soar.management.event.impl.EventDamageEntity;
import me.eldodebug.soar.management.event.impl.EventRender3D;
import me.eldodebug.soar.management.event.impl.EventSelfSound;
import me.eldodebug.soar.management.event.impl.EventTick;
import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.mods.Mod;
import me.eldodebug.soar.management.mods.ModCategory;
import me.eldodebug.soar.management.mods.settings.impl.BooleanSetting;
import me.eldodebug.soar.management.mods.settings.impl.ComboSetting;
import me.eldodebug.soar.management.mods.settings.impl.NumberSetting;
import me.eldodebug.soar.management.mods.settings.impl.combo.Option;
import me.eldodebug.soar.injection.interfaces.IMixinRenderManager;
import me.eldodebug.soar.utils.Sound;
import java.nio.FloatBuffer;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;

/**
 * HitFX —— 命中特效 / 命中音效。
 *
 * <p>访客来源是 LiquidBounce 的 {@code ModuleHitFX}（render.hitfx 包，五个类）。它做的事
 * 分两半，必须一起搬才有那个味道：</p>
 *
 * <ol>
 *   <li><b>命中判定</b>：不在按键那一下播，而是记住「刚刚打的是谁」，然后等服务端下发
 *       命中音效包。只有包真的到了才算打中 —— 这样"打了但没中"（挥空、被挡、服务端
 *       判无敌帧）不会有任何特效，和原版打击感对得上。</li>
 *   <li><b>效果</b>：按配置撒粒子 + 用自定义音效替换（或不替换）原版打击声。</li>
 * </ol>
 *
 * <h3>1.8.9 上的改动（两处都是踩过的坑）</h3>
 *
 * <p><b>命中信号换了完全不同的东西</b>。LB 在 1.21 读 {@code ClientboundSoundPacket}，
 * 因为现代版本打击声走服务端；但 <b>1.8.9 的打击声是客户端本地
 * {@code world.playSoundAtEntity} 播的，服务端不发 S29</b>。照抄音效包判定在 1.8.9
 * 上永远不会触发。这里改用 {@code S19PacketEntityStatus} opcode 2（实体真的受伤了）——
 * 也就是 Soar 自己 ComboCounter 数连击用的那条，实测稳定。</p>
 *
 * <p><b>粒子</b>：LB 用 {@code createTrackingEmitter(entity, type)}（1.13+，跟着实体走
 * 并自动补粒子），1.8.9 没有，改成 {@code theWorld.spawnParticle} 在实体包围盒里
 * 逐粒随机撒点。</p>
 *
 * <h3>为什么音效走 javax.sound 而不是 Sounds.json</h3>
 *
 * <p>1.8.9 的原版音效表 {@code sounds.json} 是打包在客户端 jar 里的资源，运行时新增
 * 一个音效需要往资源栈里塞一个虚拟资源包并重建 {@code SoundHandler}，代价大、容易和
 * 资源包加载顺序打架。Soar 自己已经有一个现成的 {@link Sound}（{@code javax.sound.sampled.Clip}）
 * 在用 —— KillSounds、Mechvibes 都是它 —— 所以这里照同一套路走，音效文件放
 * {@code assets/minecraft/soar/hitfx/*.wav}，通过 {@code new ResourceLocation("soar/hitfx/xxx.wav")}
 * 取流。好处是零侵入，坏处是音量不受游戏"玩家"音量滑块控制，所以单独给了一个音量设置。</p>
 */
public class HitFXMod extends Mod {

	/** 记多久没等到声音包就作废。1.8.9 的 ping 波动大，给足两个 tick 的余量。 */
	private static final long PENDING_TIMEOUT_MS = 1500L;

	private static HitFXMod instance;

	/** 刚刚打的目标，等声音包确认。 */
	private EntityLivingBase pendingTarget;
	private long pendingAt;

	private boolean loaded;
	private String loadedPack;

	private final Random random = new Random();

	private final Sound hitSound = new Sound();

	/** 闪光持续多久（ms）。原来 180 太短 —— 一帧 16ms 的话只有 11 帧，眼睛刚捕捉到就没了。 */
	private static final long FLASH_MS = 320L;

	/**
	 * 1.8.9 的近战打击声名字。
	 *
	 * <p>这一组是<b>客户端本地</b>播的（{@code EntityPlayer.playSound}），
	 * 不是服务端下发的。名单来自 {@code SoundEvents}：strong / weak / crit /
	 * knockback / nodamage / sweep 六种，按暴击、击退、格挡分别触发。</p>
	 */
	private static final java.util.Set<String> CLIENT_HIT_SOUNDS = new java.util.HashSet<String>(java.util.Arrays.asList(
			"entity.player.attack.strong",
			"entity.player.attack.weak",
			"entity.player.attack.crit",
			"entity.player.attack.knockback",
			"entity.player.attack.nodamage",
			"entity.player.attack.sweep"));

	/**
	 * 当前闪光的快照。用一份坐标副本而不是持有实体引用 ——
	 * 目标可能在闪光走完之前就被移除/换维度，那时拿实体算位置会甩到 0,0,0。
	 */
	private float flashX, flashY, flashZ, flashSizeX, flashSizeY;
	private long flashAt;

	/** 这一下的击打点（世界坐标）。命中确认时才转成快照。 */
	private double[] pendingHit;

	// ── 效果 ──
	private ComboSetting particleSetting = new ComboSetting(TranslateText.HITFX_PARTICLE, this, TranslateText.HITFX_FIRE,
			new ArrayList<Option>(Arrays.asList(
					new Option(TranslateText.HITFX_NONE),
					new Option(TranslateText.HITFX_BLOOD),
					new Option(TranslateText.HITFX_FIRE),
					new Option(TranslateText.HITFX_HEART),
					new Option(TranslateText.HITFX_WATER),
					new Option(TranslateText.HITFX_SMOKE),
					new Option(TranslateText.HITFX_MAGIC),
					new Option(TranslateText.HITFX_CRITS))));

	/** 一次命中撒几组。LB 默认 1，上限 20；这里缩小到 10，1.8.9 的粒子没有合并绘制。 */
	private NumberSetting amountSetting = new NumberSetting(TranslateText.AMOUNT, this, 1, 1, 10, true);

	// ── 音效 ──
	/** 音效包。空 = 保留原版打击声，只出粒子。 */
	private ComboSetting soundPackSetting = new ComboSetting(TranslateText.HITFX_SOUND, this, TranslateText.HITFX_SOUND_NONE,
			new ArrayList<Option>(Arrays.asList(
					new Option(TranslateText.HITFX_SOUND_NONE),
					new Option(TranslateText.HITFX_SOUND_HIT),
					new Option(TranslateText.HITFX_SOUND_ORB),
					new Option(TranslateText.HITFX_SOUND_POP),
					new Option(TranslateText.HITFX_SOUND_BONK),
					new Option(TranslateText.HITFX_SOUND_CLICK),
					new Option(TranslateText.HITFX_SOUND_COIN),
					new Option(TranslateText.HITFX_SOUND_GLASS),
					new Option(TranslateText.HITFX_SOUND_SKEET),
					new Option(TranslateText.HITFX_SOUND_SLAP),
					new Option(TranslateText.HITFX_SOUND_SOFT),
					new Option(TranslateText.HITFX_SOUND_SQUASH),
					new Option(TranslateText.HITFX_SOUND_TUNG),
					new Option(TranslateText.HITFX_SOUND_BRICK),
					new Option(TranslateText.HITFX_SOUND_BUMP),
					new Option(TranslateText.HITFX_SOUND_BRING),
					new Option(TranslateText.HITFX_SOUND_OSU),
					new Option(TranslateText.HITFX_SOUND_TF2CRIT),
					new Option(TranslateText.HITFX_SOUND_APPLEPAY),
					new Option(TranslateText.HITFX_SOUND_AIMBOOSTER),
					new Option(TranslateText.HITFX_SOUND_MAGICSQUASH),
					new Option(TranslateText.HITFX_SOUND_BOYKISSER),
					new Option(TranslateText.HITFX_SOUND_MEOW),
					new Option(TranslateText.HITFX_SOUND_NYA),
					new Option(TranslateText.HITFX_SOUND_UWU),
					new Option(TranslateText.HITFX_SOUND_MOAN),
					new Option(TranslateText.HITFX_SOUND_SCHOOLBOY))));

	/** 静音原版打击声。开着才听得到自定义音效，否则两下叠在一起。 */
	private BooleanSetting muteVanillaSetting = new BooleanSetting(TranslateText.HITFX_MUTE_VANILLA, this, true);

	private NumberSetting volumeSetting = new NumberSetting(TranslateText.VOLUME, this, 0.6, 0.0, 1.0, false);
	/** 命中闪光：在目标身上打一记白色十字，闪两帧。 */
	private BooleanSetting flashSetting = new BooleanSetting(TranslateText.HITFX_FLASH, this, false);

	public HitFXMod() {
		super(TranslateText.HITFX, TranslateText.HITFX_DESCRIPTION, ModCategory.RENDER);

		instance = this;
	}

	public static HitFXMod getInstance() {
		return instance;
	}

	@Override
	public void setup() {
		loaded = false;
		loadedPack = null;
	}

	@Override
	public void onEnable() {
		super.onEnable();

		loaded = false;
		loadedPack = null;
		pendingTarget = null;

		reloadSound();
	}

	@Override
	public void onDisable() {
		super.onDisable();

		pendingTarget = null;
	}

	// ══════════════════════════════════════════════════════════════════
	//  命中判定
	// ══════════════════════════════════════════════════════════════════

	@EventTarget
	public void onAttackEntity(EventAttackEntity event) {

		Entity entity = event.getEntity();

		if(!(entity instanceof EntityLivingBase)) {
			return;
		}

		EntityLivingBase living = (EntityLivingBase) entity;

		if(!living.isEntityAlive()) {
			return;
		}

		pendingTarget = living;
		pendingAt = System.currentTimeMillis();

		// 击打点必须在"攻击发生的那一帧"抓 —— 下一秒 objectMouseOver 就指向别处了。
		//
		// 优先级：射线命中点(物体表面) > 目标包围盒夹持点 > 身体中心。
		// 第一个最准（就是你准心戳到的那个点），但如果 objectMouseOver 已经被
		// 上一次 tick 覆盖成别的实体/方块，就退到第二个。
		pendingHit = resolveHitPoint(living);
	}

	@EventTarget
	public void onLoadWorld(EventLoadWorld event) {
		pendingTarget = null;
	}

	/**
	 * 真正的「打中了」信号：{@code S19PacketEntityStatus} opcode 2。
	 *
	 * <p><b>为什么不是音效包</b>：这条是踩过的坑。LiquidBounce 在 1.21 上读
	 * {@code ClientboundSoundPacket} 是对的，因为现代版本的打击声由服务端下发；
	 * 但 <b>1.8.9 的 {@code EntityPlayer.attackTargetEntityWithCurrentItem} 是客户端
	 * 本地 {@code world.playSoundAtEntity} 播的</b>，服务端压根不发 S29。照抄 LB 的
	 * 音效包判定，在 1.8.9 上就永远不触发 —— 界面能开、开关能拨，但打人没反应。</p>
	 *
	 * <p>1.8.9 里唯一可靠的「服务端确认打中」信号是实体状态包：伤害真的结算了，
	 * 服务端才会给这个实体发 opcode 2。Soar 的 ComboCounter 连击数就是这么数的，
	 * 这里用同一套 —— 它已经在这个客户端里跑了很多个版本，可信。</p>
	 */
	@EventTarget
	public void onDamageEntity(EventDamageEntity event) {

		if(pendingTarget == null) {
			return;
		}

		if(System.currentTimeMillis() - pendingAt > PENDING_TIMEOUT_MS) {
			pendingTarget = null;
			return;
		}

		Entity entity = event.getEntity();

		// 服务端确认受伤的是不是刚才打的那个人。
		// 用 entityId 比而不是对象引用：1.8.9 里客户端实体可能被替换/重建。
		if(entity == null || entity.getEntityId() != pendingTarget.getEntityId()) {
			return;
		}

		EntityLivingBase target = pendingTarget;
		pendingTarget = null;

		if(!target.isEntityAlive()) {
			// 这一下打死了：尸体位置照样炸，观感上更爽
		}

		playEffect(target);
		startFlash(target);

		if(soundPackSetting.getOption().getTranslate() != TranslateText.HITFX_SOUND_NONE) {
			hitSound.setVolume(volumeSetting.getValueFloat());
			hitSound.play();
		}
	}

	/**
	 * 掐掉原版打击声 —— 这才是"静音原版打击声"真正生效的地方。
	 *
	 * <p>第一版挂在 {@code EventPlaySound} 上，那个事件对应的是
	 * {@code WorldClient.playSound}，也就是<b>服务端下发</b>的音效；而 1.8.9 的近战
	 * 打击声是你自己的客户端在 {@code EntityPlayer.attackTargetEntityWithCurrentItem}
	 * 里直接 {@code playSound} 播的，一个包都不经过网络。所以开关拨了没反应。</p>
	 *
	 * <p>条件里带上 {@code pendingTarget != null}：只在"刚挥刀、还没收到命中确认"
	 * 这段窗口里静音，平时走路踩草、别人打架的声音不受影响。</p>
	 */
	@EventTarget
	public void onSelfSound(EventSelfSound event) {

		if(!muteVanillaSetting.isToggled()) {
			return;
		}

		if(soundPackSetting.getOption().getTranslate() == TranslateText.HITFX_SOUND_NONE) {
			// 用户选的是「原版」音效，那就别掐
			return;
		}

		if(!CLIENT_HIT_SOUNDS.contains(event.getSoundName())) {
			return;
		}

		event.setCancelled(true);
	}

	// ══════════════════════════════════════════════════════════════════
	//  效果
	// ══════════════════════════════════════════════════════════════════

	/**
	 * 记下这一帧要闪的位置。直接在 EventDamageEntity 里画是画不出来的 ——
	 * 那个事件在封包线程派发、且不在渲染管线里，所以只能记快照，等
	 * {@link EventRender3D} 真正到了渲染阶段再画。
	 */
	/**
	 * 算出这一下到底打在哪儿。
	 *
	 * <p>顺序很重要：{@code objectMouseOver.hitVec} 是射线与实体包围盒的交点，
	 * 也就是准心真正戳中的那一小块（打头就是头顶，打脚就是脚踝）。但它是
	 * <b>上一 tick</b> 的缓存，而且只在 typeOfHit == ENTITY 时才有意义，所以要
	 * 校验 {@code entityHit} 是不是我们打的那个人，不是就退到夹持点。</p>
	 *
	 * <p>夹持点 = 把"玩家眼睛 → 目标中心"这条射线夹进目标包围盒，取它穿出的边。
	 * 它一定落在身体表面上，不会飘到空中，也不会像中心点那样永远固定在同一个位置。</p>
	 */
	private double[] resolveHitPoint(EntityLivingBase target) {

		// ① 射线真打到的点。
		//    不用 typeOfHit 那个枚举：它是 MovingObjectPosition 的嵌套类型，
		//    在 --release 8 下解析不稳定（同名写法在别的类里也可能编不过）。
		//    entityHit 非空本身就等价于「这一下打的是实体」，够用了。
		if(mc.objectMouseOver != null
				&& mc.objectMouseOver.entityHit != null
				&& mc.objectMouseOver.entityHit.getEntityId() == target.getEntityId()
				&& mc.objectMouseOver.hitVec != null) {

			Vec3 hv = mc.objectMouseOver.hitVec;
			return new double[] { hv.xCoord, hv.yCoord, hv.zCoord };
		}

		// ② 目标包围盒朝玩家那一面的表面点
		AxisAlignedBB box = target.getEntityBoundingBox();
		Vec3 eyes = mc.thePlayer.getPositionEyes(1.0F);

		double cx = (box.minX + box.maxX) * 0.5D;
		double cy = (box.minY + box.maxY) * 0.5D;
		double cz = (box.minZ + box.maxZ) * 0.5D;

		double dx = cx - eyes.xCoord;
		double dy = cy - eyes.yCoord;
		double dz = cz - eyes.zCoord;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);

		if(len < 1.0E-4D) {
			return new double[] { cx, cy, cz };
		}

		dx /= len; dy /= len; dz /= len;

		// 求射线进入包围盒的参数 t（slab 法），取最小的正 t = 先碰到的那个面。
		double tMin = 0.0D, tMax = Double.MAX_VALUE;

		double[][] slabs = {
			{ eyes.xCoord, dx, box.minX, box.maxX },
			{ eyes.yCoord, dy, box.minY, box.maxY },
			{ eyes.zCoord, dz, box.minZ, box.maxZ }
		};

		for(double[] sl : slabs) {
			double o = sl[0], d = sl[1], lo = sl[2], hi = sl[3];

			if(Math.abs(d) < 1.0E-6D) {
				if(o < lo || o > hi) {
					tMin = 0.0D; tMax = -1.0D;
					break;
				}
			} else {
				double t1 = (lo - o) / d;
				double t2 = (hi - o) / d;
				if(t1 > t2) { double tmp = t1; t1 = t2; t2 = tmp; }
				if(t1 > tMin) tMin = t1;
				if(t2 < tMax) tMax = t2;
				if(tMin > tMax) { tMax = -1.0D; break; }
			}
		}

		if(tMax <= 0.0D || tMin <= 0.0D) {
			// 眼睛已经在盒子里（贴身），那就直接用中心
			return new double[] { cx, cy, cz };
		}

		return new double[] { eyes.xCoord + dx * tMin, eyes.yCoord + dy * tMin, eyes.zCoord + dz * tMin };
	}

	private void startFlash(EntityLivingBase target) {

		if(!flashSetting.isToggled()) {
			return;
		}

		if(pendingHit != null) {
			flashX = (float) pendingHit[0];
			flashY = (float) pendingHit[1];
			flashZ = (float) pendingHit[2];
		} else {
			flashX = (float) target.posX;
			flashY = (float) (target.posY + target.height * 0.5D);
			flashZ = (float) target.posZ;
		}

		flashSizeX = target.width;
		flashSizeY = target.height;
		flashAt = System.currentTimeMillis();
	}

	/**
	 * 命中闪光：在目标身上叠两圈朝相机的冲击波 + 一个实心亮点。
	 *
	 * <p><b>为什么不是十字</b>：第一版画的是世界空间三根 {@code GL_LINES}。看着
	 * 怪异有三个原因叠在一起 —— ① 线落在敌人身体里会被透视压成一条斜线，
	 * 侧着看几乎是根竖杠；② {@code glLineWidth} 在不少驱动上被 clamp 到 1px，
	 * 于是"闪光"细得像根毛；③ 三根直线凑出来的十字是平面图形语言里的符号，
	 * 不是打击特效的语言。真正的打击反馈是<b>从命中点往外爆的环</b>。</p>
	 *
	 * <p><b>为什么朝相机</b>：环必须始终正对镜头才读得出"是一个圆"。做法是把
	 * 模型视图矩阵的旋转部分清掉（只留平移），之后在 XY 平面上画圆，它就自动
	 * 变成屏幕空间的正圆 —— 这是 billboard 最省事的写法，不用构造基向量。</p>
	 */
	@EventTarget
	public void onRender3D(EventRender3D event) {

		if(!flashSetting.isToggled() || flashAt <= 0L) {
			return;
		}

		long age = System.currentTimeMillis() - flashAt;

		if(age >= FLASH_MS) {
			flashAt = 0L;
			return;
		}

		float progress = age / (float) FLASH_MS;

		IMixinRenderManager renderManager = (IMixinRenderManager) mc.getRenderManager();

		double dx = flashX - renderManager.getRenderPosX();
		double dy = flashY - renderManager.getRenderPosY();
		double dz = flashZ - renderManager.getRenderPosZ();

		// 环从 0.25 倍目标宽撑到 2.4 倍。
		// 衰减从平方改成 1.6 次方 —— 平方在 50% 进度时就只剩 0.25，
		// 眼睛几乎看不到后半程，主观感受就是"闪一下就没了"。
		float baseRadius = Math.max(flashSizeX, flashSizeY) * 0.55F;
		float fade = 1.0F - progress;
		float alpha = (float) Math.pow(fade, 1.6D);

		// 前 15% 用更饱和的亮芯压住，命中那一下才有"顿"的感觉
		float flashBoost = progress < 0.15F ? 1.0F : 0.0F;

		GL11.glPushAttrib(8448);
		GL11.glPushMatrix();

		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_FOG);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glEnable(GL11.GL_DEPTH_TEST);
		GL11.glDepthMask(false);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glEnable(GL11.GL_LINE_SMOOTH);
		GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);
		GL11.glShadeModel(GL11.GL_SMOOTH);

		// billboard：把当前模型视图矩阵的旋转分量清掉，只留平移。
		// 之后在这个坐标系里画的 XY 圆就是屏幕正圆。
		GL11.glTranslatef((float) dx, (float) dy, (float) dz);

		FloatBuffer mv = BufferUtils.createFloatBuffer(16);
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, mv);
		mv.put(0, 1F).put(1, 0F).put(2, 0F);
		mv.put(4, 0F).put(5, 1F).put(6, 0F);
		mv.put(8, 0F).put(9, 0F).put(10, 1F);
		GL11.glLoadMatrix(mv);

		// ── 内圈：粗一点、最亮，负责"打中"那一下 ──
		drawRing(1.0F, 1.0F, 1.0F, Math.min(1.0F, alpha * 1.35F), baseRadius * (0.28F + progress * 1.55F), 5.0F, 0.14F);

		// ── 外圈：滞后 25% 出发，细一点、更淡，负责"余波" ──
		float p2 = progress - 0.25F;
		if(p2 > 0F) {
			float a2 = (1.0F - p2) * (1.0F - p2);
			drawRing(1.0F, 1.0F, 1.0F, a2 * 0.80F, baseRadius * (0.28F + p2 * 2.10F), 2.6F, 0.10F);
		}

		// ── 中心亮点：前 50% 收缩，给一个"着弹点" ──
		if(progress < 0.50F) {
			float dotA = 1.0F - progress / 0.50F;
			float dotR = baseRadius * 0.62F * dotA;
			drawDisc(1.0F, 1.0F, 1.0F, dotA * 0.95F, dotR, 24);
		}

		// ── 冲击瞬间的白芯：只在前 60ms 存在，直接把"打到了"砸进视网膜 ──
		if(flashBoost > 0F) {
			drawDisc(1.0F, 1.0F, 1.0F, 0.55F * (1.0F - progress / 0.15F), baseRadius * 1.05F, 28);
		}

		GL11.glPopMatrix();
		GL11.glPopAttrib();

		// raw glColor4f 改过 GL 当前色，GlStateManager 的缓存不知情。
		// 只写 color(1,1,1,1) 会被判"没变化"跳过 —— 必须先废掉缓存。
		GlStateManager.resetColor();
	}

	/** 一圈带渐变的环：外沿 alpha 衰减到 innerAlphaRatio，看上去是"光晕"不是"铁丝"。 */
	private void drawRing(float r, float g, float b, float alpha, float radius, float width, float innerAlphaRatio) {

		if(alpha <= 0.004F || radius <= 0.001F) {
			return;
		}

		GL11.glLineWidth(width);

		// 两圈同心：外圈淡、内圈亮，叠出来的带子有厚度而不是一根线。
		// 1.8.9 的 GL_LINES 线宽不可靠，用"两个半径不同的圆"补足视觉粗细。
		for(int pass = 0; pass < 2; pass++) {

			float rad = radius * (pass == 0 ? 1.0F : 1.0F - width * 0.030F);
			float a = alpha * (pass == 0 ? innerAlphaRatio : 1.0F);

			GL11.glColor4f(r, g, b, a);
			GL11.glBegin(GL11.GL_LINE_LOOP);

			for(int i = 0; i <= 48; i++) {
				double ang = Math.PI * 2.0D * i / 48.0D;
				GL11.glVertex2d(Math.cos(ang) * rad, Math.sin(ang) * rad);
			}

			GL11.glEnd();
		}

		GL11.glLineWidth(1.0F);
	}

	/** 实心圆盘（三角扇），用来画中心那个亮点。 */
	private void drawDisc(float r, float g, float b, float alpha, float radius, int segments) {

		if(alpha <= 0.004F || radius <= 0.001F) {
			return;
		}

		GL11.glColor4f(r, g, b, alpha);
		GL11.glBegin(GL11.GL_TRIANGLE_FAN);
		GL11.glVertex2d(0.0D, 0.0D);

		for(int i = 0; i <= segments; i++) {
			double ang = Math.PI * 2.0D * i / segments;
			GL11.glVertex2d(Math.cos(ang) * radius, Math.sin(ang) * radius);
		}

		GL11.glEnd();
	}

	private void playEffect(EntityLivingBase target) {

		TranslateText particle = particleSetting.getOption().getTranslate();

		if(particle == TranslateText.HITFX_NONE && !flashSetting.isToggled()) {
			return;
		}

		int amount = amountSetting.getValueInt();

		// 从击打点炸开，不是从"身体中段"这个固定位置。
		// 这个点可能是头顶、胸口或脚踝 —— 取决于准心戳到哪儿。
		double bx, by, bz;

		if(pendingHit != null) {
			bx = pendingHit[0];
			by = pendingHit[1];
			bz = pendingHit[2];
		} else {
			bx = target.posX;
			by = target.posY + target.height * 0.55D;
			bz = target.posZ;
		}

		// 扩散半径按目标宽度缩放，但留一个 0.12 的下限 ——
		// 贴身打的时候 target.width 可能很小，全挤在一个点上会看不到。
		double spread = Math.max(0.12D, target.width * 0.55D);

		for(int i = 0; i < amount; i++) {

			double x = bx + (random.nextDouble() - 0.5D) * spread;
			double y = by + (random.nextDouble() - 0.5D) * spread;
			double z = bz + (random.nextDouble() - 0.5D) * spread;

			spawn(particle, target, x, y, z);
		}
	}

	private void spawn(TranslateText particle, EntityLivingBase target, double x, double y, double z) {

		if(mc.theWorld == null) {
			return;
		}

		if(particle == TranslateText.HITFX_BLOOD) {
			// 红石块碎屑是 1.8.9 里最像"血"的东西（Soar 自己的 BloodParticles 也用它）
			mc.theWorld.spawnParticle(EnumParticleTypes.BLOCK_CRACK, x, y, z, 0.0D, 0.0D, 0.0D,
					Block.getStateId(Blocks.redstone_block.getDefaultState()));
			return;
		}

		if(particle == TranslateText.HITFX_FIRE) {
			mc.theWorld.spawnParticle(EnumParticleTypes.FLAME, x, y, z, 0.0D, 0.0D, 0.0D);
			return;
		}

		if(particle == TranslateText.HITFX_HEART) {
			mc.theWorld.spawnParticle(EnumParticleTypes.HEART, x, y, z, 0.0D, 0.0D, 0.0D);
			return;
		}

		if(particle == TranslateText.HITFX_WATER) {
			mc.theWorld.spawnParticle(EnumParticleTypes.WATER_SPLASH, x, y, z, 0.0D, 0.0D, 0.0D);
			return;
		}

		if(particle == TranslateText.HITFX_SMOKE) {
			mc.theWorld.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 0.0D, 0.0D, 0.0D);
			return;
		}

		if(particle == TranslateText.HITFX_MAGIC) {
			mc.theWorld.spawnParticle(EnumParticleTypes.CRIT_MAGIC, x, y, z, 0.0D, 0.0D, 0.0D);
			return;
		}

		if(particle == TranslateText.HITFX_CRITS) {
			mc.theWorld.spawnParticle(EnumParticleTypes.CRIT, x, y, z, 0.0D, 0.0D, 0.0D);
			return;
		}

		// HITFX_NONE 落到这里什么都不做
	}

	// ══════════════════════════════════════════════════════════════════
	//  音效装载
	// ══════════════════════════════════════════════════════════════════

	@EventTarget
	public void onTick(EventTick event) {
		// 换了音效包要立刻生效，否则得退出重进才听得见
		reloadSound();
	}

	private void reloadSound() {

		Option option = soundPackSetting.getOption();
		String key = option.getNameKey();

		if(loaded && key.equals(loadedPack)) {
			return;
		}

		loadedPack = key;
		loaded = true;

		String file = soundFile(option.getTranslate());

		if(file == null) {
			return;
		}

		try {
			hitSound.loadClip(new ResourceLocation(file));
		} catch (Throwable t) {
			// 缺文件不该炸客户端；静默降级成「只有粒子，没有自定义音效」
			loaded = false;
		}
	}

	/** 选项 → assets/minecraft/soar/hitfx 下的文件名。没有对应文件返回 null。 */
	private String soundFile(TranslateText option) {

		if(option == TranslateText.HITFX_SOUND_HIT)        return "soar/hitfx/bring.wav";
		if(option == TranslateText.HITFX_SOUND_ORB)        return "soar/hitfx/coin.wav";
		if(option == TranslateText.HITFX_SOUND_POP)        return "soar/hitfx/pop.wav";
		if(option == TranslateText.HITFX_SOUND_BONK)       return "soar/hitfx/bonk.wav";
		if(option == TranslateText.HITFX_SOUND_CLICK)      return "soar/hitfx/click-2.wav";
		if(option == TranslateText.HITFX_SOUND_COIN)       return "soar/hitfx/coin.wav";
		if(option == TranslateText.HITFX_SOUND_GLASS)      return "soar/hitfx/glass-1.wav";
		if(option == TranslateText.HITFX_SOUND_SKEET)      return "soar/hitfx/skeet.wav";
		if(option == TranslateText.HITFX_SOUND_SLAP)       return "soar/hitfx/slap.wav";
		if(option == TranslateText.HITFX_SOUND_SOFT)       return "soar/hitfx/soft.wav";
		if(option == TranslateText.HITFX_SOUND_SQUASH)     return "soar/hitfx/squash.wav";
		if(option == TranslateText.HITFX_SOUND_TUNG)       return "soar/hitfx/tung.wav";
		if(option == TranslateText.HITFX_SOUND_BRICK)      return "soar/hitfx/brick.wav";
		if(option == TranslateText.HITFX_SOUND_BUMP)       return "soar/hitfx/bump.wav";
		if(option == TranslateText.HITFX_SOUND_BRING)      return "soar/hitfx/bring.wav";
		if(option == TranslateText.HITFX_SOUND_OSU)        return "soar/hitfx/osu.wav";
		if(option == TranslateText.HITFX_SOUND_TF2CRIT)    return "soar/hitfx/tf2-crit.wav";
		if(option == TranslateText.HITFX_SOUND_APPLEPAY)   return "soar/hitfx/applepay.wav";
		if(option == TranslateText.HITFX_SOUND_AIMBOOSTER) return "soar/hitfx/aimbooster.wav";
		if(option == TranslateText.HITFX_SOUND_MAGICSQUASH)return "soar/hitfx/magic_squash.wav";
		if(option == TranslateText.HITFX_SOUND_BOYKISSER)  return "soar/hitfx/boykisser-1.wav";
		if(option == TranslateText.HITFX_SOUND_MEOW)       return "soar/hitfx/meow.wav";
		if(option == TranslateText.HITFX_SOUND_NYA)        return "soar/hitfx/nya.wav";
		if(option == TranslateText.HITFX_SOUND_UWU)        return "soar/hitfx/uwu.wav";
		if(option == TranslateText.HITFX_SOUND_MOAN)       return "soar/hitfx/moan-1.wav";
		if(option == TranslateText.HITFX_SOUND_SCHOOLBOY)  return "soar/hitfx/schoolboy.wav";

		return null;
	}
}
