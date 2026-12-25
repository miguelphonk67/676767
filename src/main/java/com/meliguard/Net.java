package com.meliguard;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class Net {
    private static final String V = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("meliguard", "main"), () -> V, V::equals, V::equals);

    public static void register() {
        CH.messageBuilder(GuardPolicyPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(GuardPolicyPacket::encode).decoder(GuardPolicyPacket::decode).consumerMainThread(GuardPolicyPacket::handle).add();
        CH.messageBuilder(GuardReportPacket.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(GuardReportPacket::encode).decoder(GuardReportPacket::decode).consumerMainThread(GuardReportPacket::handle).add();
        CH.messageBuilder(ModsRequestPacket.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ModsRequestPacket::encode).decoder(ModsRequestPacket::decode).consumerMainThread(ModsRequestPacket::handle).add();
        CH.messageBuilder(ModsReportPacket.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ModsReportPacket::encode).decoder(ModsReportPacket::decode).consumerMainThread(ModsReportPacket::handle).add();
    }
}
