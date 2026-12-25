package com.meliguard;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class ServerEvents {
    @SubscribeEvent
    public void onCommands(RegisterCommandsEvent e) {
        CommandDispatcher<CommandSourceStack> d = e.getDispatcher();
        d.register(Commands.literal("meliguard")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("whitelist").requires(ModsCheck::canManage)
                        .then(Commands.literal("capture")
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> ModsCheck.capture(c.getSource(), EntityArgument.getPlayer(c, "target")))))
                        .then(Commands.literal("on").executes(c -> ModsCheck.setEnabled(c.getSource(), true)))
                        .then(Commands.literal("off").executes(c -> ModsCheck.setEnabled(c.getSource(), false)))
                        .then(Commands.literal("list").executes(c -> ModsCheck.listAllowed(c.getSource())))
                        .then(Commands.literal("show")
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(c -> ModsCheck.request(c.getSource(), EntityArgument.getPlayer(c, "target")))))));
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) {
            GuardMonitor.start(sp);
            ModsCheck.verify(sp);
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) {
            ModsCheck.tick(e.getServer());
            GuardMonitor.tick(e.getServer());
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) {
            ModsCheck.forget(sp.getUUID());
            GuardMonitor.forget(sp.getUUID());
        }
    }
}
