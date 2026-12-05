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
package me.eldodebug.soar.viaversion.platform.providers;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.type.Type;
import com.viaversion.viaversion.protocols.protocol1_8.ServerboundPackets1_8;
import com.viaversion.viaversion.protocols.protocol1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.protocols.protocol1_9to1_8.providers.MovementTransmitterProvider;
import com.viaversion.viaversion.protocols.protocol1_9to1_8.storage.MovementTracker;

public class VLBMovementTransmitterProvider extends MovementTransmitterProvider {
	
    @Override
    public Object getFlyingPacket() {
        return null;
    }

    @Override
    public Object getGroundPacket() {
        return null;
    }

    @Override
    public void sendPlayer(UserConnection userConnection) {
        if (userConnection.getProtocolInfo().getState() != State.PLAY) return;
        if (userConnection.getEntityTracker(Protocol1_9To1_8.class).clientEntityId() == -1) return;

        final MovementTracker movementTracker = userConnection.get(MovementTracker.class);
        movementTracker.incrementIdlePacket();

        try {
            final PacketWrapper c03 = PacketWrapper.create(ServerboundPackets1_8.PLAYER_MOVEMENT, userConnection);
            c03.write(Type.BOOLEAN, movementTracker.isGround());
            c03.scheduleSendToServer(Protocol1_9To1_8.class);
        } catch (Throwable e) {
            e.printStackTrace();
        }
    }
}
