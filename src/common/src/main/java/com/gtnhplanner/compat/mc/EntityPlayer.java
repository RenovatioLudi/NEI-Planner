package com.gtnhplanner.compat.mc;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;

/** The player as 1.7.10 kept it: position, dimension number and the server's list of players. */
public final class EntityPlayer {

    public double posX, posY, posZ;
    public float rotationYaw;
    public int dimension;
    public Box boundingBox;
    public SendQueue sendQueue;
    private String name;

    public static final class Box {

        public final double minY;

        Box(final double minY) {
            this.minY = minY;
        }
    }

    public static final class SendQueue {

        public final List<GuiPlayerInfo> playerInfoList = new ArrayList<>();
    }

    static EntityPlayer of(final LocalPlayer player) {
        final EntityPlayer p = new EntityPlayer();
        p.posX = player.getX();
        p.posY = player.getY();
        p.posZ = player.getZ();
        p.rotationYaw = player.getYRot();
        p.boundingBox = new Box(player.getBoundingBox().minY);
        p.dimension = World.Provider.dimensionId(player.level());
        p.name = player.getScoreboardName();
        p.sendQueue = new SendQueue();
        for (final PlayerInfo info : player.connection.getOnlinePlayers()) {
            //#if >=26.1.2
            p.sendQueue.playerInfoList.add(new GuiPlayerInfo(info.getProfile()
                .name()));
            //#else
            p.sendQueue.playerInfoList.add(new GuiPlayerInfo(info.getProfile()
                .getName()));
            //#endif
        }
        return p;
    }

    public String getCommandSenderName() {
        return name;
    }
}
