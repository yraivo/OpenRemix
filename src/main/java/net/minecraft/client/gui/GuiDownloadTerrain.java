package net.minecraft.client.gui;

import net.minecraft.client.network.ClientPlayHandler;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.play.client.C00PacketKeepAlive;

import java.io.IOException;

public class GuiDownloadTerrain extends GuiScreen {

    private int progress;

    private ClientPlayHandler netHandlerPlayClient;

    public boolean doesGuiPauseGame() {
        return false;
    }


    protected void keyTyped(char c0, int i) throws IOException {}

    public void drawScreen(int i, int j, float f) {
        this.drawBackground(0);
        this.drawCenteredString(
                this.fontRendererObj,
                I18n.format("multiplayer.downloadingTerrain", new Object[0]),
                this.width / 2,
                this.height / 2 - 50,
                16777215);
        super.drawScreen(i, j, f);
    }

    public GuiDownloadTerrain(ClientPlayHandler networkHandler) {
        this.netHandlerPlayClient = networkHandler;
    }

    public void initGui() {
        this.buttonList.clear();
    }

    public void updateScreen() {
        this.progress++;
        if (this.progress % 20 == 0) {
            this.netHandlerPlayClient.addToSendQueue(new C00PacketKeepAlive());
        }
    }
}
