/*
 * SoarClient-Custom — 非官方衍生客户端，基于 Soar-Client/Legacy-SoarClient。
 *
 * 本包内的 ViaLoadingBase / ViaVersion 适配代码为第三方代码的改包名副本，
 * 上游为 ViaLoadingBase (https://github.com/ViaVersionMCP/ViaLoadingBase) 与
 * ViaVersion (https://github.com/ViaVersion/ViaVersion)，两者均以
 * GNU General Public License v3.0 授权（见仓库 licenses/GPL-3.0.txt）。
 *
 * 本文件按 GPL-3.0 分发。原项目未在源文件内保留许可头，此处据上游 LICENSE 补记。
 */
package me.eldodebug.soar.viaversion.command;

import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.command.ViaCommandSender;
import com.viaversion.viaversion.api.connection.UserConnection;

import java.util.UUID;

public class UserCommandSender implements ViaCommandSender {
    private final UserConnection user;

    public UserCommandSender(UserConnection user) {
        this.user = user;
    }

    @Override
    public boolean hasPermission(String s) {
        return false;
    }

    @Override
    public void sendMessage(String s) {
        Via.getPlatform().sendMessage(getUUID(), s);
    }

    @Override
    public UUID getUUID() {
        return user.getProtocolInfo().getUuid();
    }

    @Override
    public String getName() {
        return user.getProtocolInfo().getUsername();
    }
}
