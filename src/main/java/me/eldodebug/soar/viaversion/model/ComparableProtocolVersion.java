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
package me.eldodebug.soar.viaversion.model;

import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;

import me.eldodebug.soar.viaversion.ViaLoadingBase;

public class ComparableProtocolVersion extends ProtocolVersion {
	
    private final int index;

    public ComparableProtocolVersion(final int version, final String name, final int index) {
        super(version, name);
        this.index = index;
    }

    public boolean isOlderThan(final ProtocolVersion other) {
        return this.getIndex() > ViaLoadingBase.fromProtocolVersion(other).getIndex();
    }

    public boolean isOlderThanOrEqualTo(final ProtocolVersion other) {
        return this.getIndex() >= ViaLoadingBase.fromProtocolVersion(other).getIndex();
    }

    public boolean isNewerThan(final ProtocolVersion other) {
        return this.getIndex() < ViaLoadingBase.fromProtocolVersion(other).getIndex();
    }

    public boolean isNewerThanOrEqualTo(final ProtocolVersion other) {
        return this.getIndex() <= ViaLoadingBase.fromProtocolVersion(other).getIndex();
    }

    public boolean isEqualTo(final ProtocolVersion other) {
        return this.getIndex() == ViaLoadingBase.fromProtocolVersion(other).getIndex();
    }

    public int getIndex() {
        return index;
    }
}
