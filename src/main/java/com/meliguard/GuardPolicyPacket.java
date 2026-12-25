package com.meliguard;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Servidor -> cliente: politica del guard (que revisar, cada cuanto y que hacer). */
public class GuardPolicyPacket {
    private final String action;
    private final int intervalSeconds;
    private final boolean requireNoAttach;
    private final List<String> keywords;
    private final List<String> allowedAgents;
    private final List<String> ignoredChecks;

    public GuardPolicyPacket(String action, int intervalSeconds, boolean requireNoAttach,
                             List<String> keywords, List<String> allowedAgents, List<String> ignoredChecks) {
        this.action = action;
        this.intervalSeconds = intervalSeconds;
        this.requireNoAttach = requireNoAttach;
        this.keywords = keywords;
        this.allowedAgents = allowedAgents;
        this.ignoredChecks = ignoredChecks;
    }

    public static void encode(GuardPolicyPacket p, FriendlyByteBuf b) {
        b.writeUtf(p.action, 16);
        b.writeVarInt(p.intervalSeconds);
        b.writeBoolean(p.requireNoAttach);
        b.writeCollection(p.keywords, (buf, s) -> buf.writeUtf(s, 64));
        b.writeCollection(p.allowedAgents, (buf, s) -> buf.writeUtf(s, 64));
        b.writeCollection(p.ignoredChecks, (buf, s) -> buf.writeUtf(s, 32));
    }

    public static GuardPolicyPacket decode(FriendlyByteBuf b) {
        String action = b.readUtf(16);
        int interval = b.readVarInt();
        boolean noAttach = b.readBoolean();
        List<String> kws = b.readCollection(ArrayList::new, buf -> buf.readUtf(64));
        List<String> agents = b.readCollection(ArrayList::new, buf -> buf.readUtf(64));
        List<String> ignored = b.readCollection(ArrayList::new, buf -> buf.readUtf(32));
        return new GuardPolicyPacket(action, interval, noAttach, kws, agents, ignored);
    }

    public static void handle(GuardPolicyPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientGuard.start(p.keywords, p.action, p.intervalSeconds, p.allowedAgents, p.ignoredChecks, p.requireNoAttach)));
        ctx.get().setPacketHandled(true);
    }
}
