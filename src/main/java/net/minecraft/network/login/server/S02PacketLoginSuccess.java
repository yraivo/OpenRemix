package net.minecraft.network.login.server;

import com.mojang.authlib.GameProfile;

import net.minecraft.entity.Entity;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.PacketHandler;
import net.minecraft.network.login.INetHandlerLoginClient;

import java.io.IOException;
import java.util.UUID;

public class S02PacketLoginSuccess implements Packet {
    private GameProfile profile;

    public void readPacketData(PacketBuffer packetBuffer) throws IOException {
        Entity[] entityArrayValue = S03PacketEnableCompression.method_da2ac5c94686ee11e9e6();
        String text = packetBuffer.readStringFromBuffer(36);
        String textValue = packetBuffer.readStringFromBuffer(16);
        UUID uuid = UUID.fromString(text);
        this.profile = new GameProfile(uuid, textValue);
        if (entityArrayValue != null) {
            Entity.setLegacyGlobalFlowMarker(new String[5]);
        }
    }

    public GameProfile getProfile() {
        return this.profile;
    }

    public void writePacketData(PacketBuffer packetBuffer) throws IOException {
        UUID uuid = this.profile.getId();
        packetBuffer.writeString(uuid == null ? "" : uuid.toString());
        packetBuffer.writeString(this.profile.getName());
    }

    public S02PacketLoginSuccess() {}

    public void processPacket(PacketHandler packetHandler) {
        this.func_180771_a((INetHandlerLoginClient) packetHandler);
    }

    public void func_180771_a(INetHandlerLoginClient iNetHandlerLoginClient) {
        iNetHandlerLoginClient.handleLoginSuccess(this);
    }

    public S02PacketLoginSuccess(GameProfile gameprofile) {
        this.profile = gameprofile;
    }
}
