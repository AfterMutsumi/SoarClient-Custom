package me.eldodebug.soar.management.event.impl;

import me.eldodebug.soar.management.event.Event;

/**
 * 本地播放音效的拦截点。
 *
 * <p>和 {@link EventPlaySound} 的区别要说清楚，这两个很容易混：</p>
 *
 * <ul>
 *   <li>{@code EventPlaySound} 挂在 {@code WorldClient.playSound(double,double,...)}，
 *       那是<b>服务端下发</b>的音效（别人砍东西、箭矢落地那种）。</li>
 *   <li>本事件挂在 {@code EntityPlayer.playSound(String,float,float)}，那是
 *       <b>你自己</b>发起的音效 —— 1.8.9 的近战打击声
 *       （{@code entity.player.attack.strong} 这一族）就走这条路，全程在客户端，
 *       服务端一个包都不发。</li>
 * </ul>
 *
 * <p>所以「静音原版打击声」必须拦这个，拦 {@code EventPlaySound} 或者拦
 * 服务端音效包（S29）都不会有任何效果。</p>
 */
public class EventSelfSound extends Event {

	private final String soundName;

	public EventSelfSound(String soundName) {
		this.soundName = soundName;
	}

	public String getSoundName() {
		return soundName;
	}
}
