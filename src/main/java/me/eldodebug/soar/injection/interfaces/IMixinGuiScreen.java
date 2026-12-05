package me.eldodebug.soar.injection.interfaces;

/**
 * GuiScreen 的键盘投递入口。
 *
 * <p>GuiScreen.keyTyped 是 protected，mixin 之外调不到。这里用 @Invoker 生成一个
 * public 的转发方法，供补投递字符事件时使用。</p>
 */
public interface IMixinGuiScreen {

	void callKeyTyped(char typedChar, int keyCode);
}
