package com.meliguard;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import com.mojang.logging.LogUtils;
import net.minecraft.CrashReport;
import net.minecraft.ReportedException;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * Vigilante del cliente. Corre mientras el jugador esta conectado y cada ~intervalSeconds
 * revisa señales tipicas de inyeccion de jars/agentes Java y avisa al servidor (latido).
 *
 * LIMITE IMPORTANTE: esto corre dentro del mismo proceso que el cheat. Sube la barrera
 * contra injectables Java basicos, pero un cheat que parchee este mod, o que se inyecte
 * por una DLL nativa, no deja estas señales. Por eso el servidor tambien exige el latido.
 */
@Mod.EventBusSubscriber(modid = MeliGuard.MODID, value = Dist.CLIENT)
public class ClientGuard {
    private static final Random RNG = new Random();
    private static final Set<String> MODS_BASELINE = snapshotMods(); // se toma al cargar la clase (arranque)

    private static volatile boolean blocked = false;
    private static boolean running = false;
    private static String action = "BLOCK";
    private static int intervalTicks = 600;
    private static int countdown = 0;
    private static List<String> keywords = List.of();
    private static List<String> allowedAgents = List.of();
    private static List<String> skip = List.of();
    private static String lastReason = "";
    private static boolean requireNoAttach = false;

    public static void start(List<String> kws, String act, int seconds, List<String> agents,
                             List<String> ignoredChecks, boolean needNoAttach) {
        requireNoAttach = needNoAttach;
        keywords = kws.stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();
        allowedAgents = agents.stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();
        skip = ignoredChecks.stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();
        action = act;
        intervalTicks = Math.max(5, seconds) * 20;
        countdown = 40; // primera revision a los ~2 s de entrar
        running = true;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (blocked) { // BLOCK: no se puede jugar online hasta reiniciar el cliente
            disconnect(mc, "MeliGuard: cliente bloqueado hasta reiniciar el juego. Motivo:" + lastReason);
            return;
        }
        if (!running || --countdown > 0) {
            return;
        }
        countdown = intervalTicks * (70 + RNG.nextInt(61)) / 100; // 70%-130% del intervalo

        List<String> findings = scan();
        Net.CH.sendToServer(new GuardReportPacket(findings)); // vacio = latido limpio
        if (findings.isEmpty()) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (String f : findings.subList(0, Math.min(findings.size(), 6))) {
            sb.append("\n- ").append(f);
        }
        lastReason = sb.toString();
        LogUtils.getLogger().warn("[MeliGuard] guard detecto: {}", findings);
        switch (action) {
            case "CRASH" -> throw new ReportedException(CrashReport.forThrowable(
                    new IllegalStateException("MeliGuard: " + findings.get(0)), "MeliGuard anticheat"));
            case "BLOCK" -> {
                blocked = true;
                disconnect(mc, "MeliGuard: cliente no permitido:" + lastReason);
            }
            default -> { /* KICK: lo expulsa el servidor al recibir el reporte */ }
        }
    }

    private static void disconnect(Minecraft mc, String msg) {
        if (mc.getConnection() != null) {
            mc.getConnection().getConnection().disconnect(Component.literal(msg));
        }
    }

    static List<String> scan() {
        List<String> out = new ArrayList<>();

        // 1) Agentes / depuradores cargados por argumentos de la JVM
        try {
            for (String a : ManagementFactory.getRuntimeMXBean().getInputArguments()) {
                String l = a.toLowerCase(Locale.ROOT);
                boolean agentArg = l.startsWith("-javaagent") || l.startsWith("-agentlib")
                        || l.startsWith("-agentpath") || l.startsWith("-xrunjdwp")
                        || l.startsWith("-xbootclasspath/a");
                if (agentArg && !skip.contains("jvm-arg") && allowedAgents.stream().noneMatch(l::contains)) {
                    out.add("jvm-arg:" + (a.length() > 100 ? a.substring(0, 100) : a));
                }
            }
        } catch (Throwable ignored) {
        }

        // 1b) Bloqueo preventivo: sin este argumento, un injectable .jar puede engancharse a la JVM en caliente
        try {
            if (requireNoAttach && !skip.contains("attach")) {
                boolean has = ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
                        .anyMatch(a -> a.equalsIgnoreCase("-XX:+DisableAttachMechanism"));
                if (!has) {
                    out.add("falta:-XX:+DisableAttachMechanism");
                }
            }
        } catch (Throwable ignored) {
        }

        // 2) Hilos: "Attach Listener" aparece cuando alguien se engancha a la JVM en caliente
        //    (tecnica comun de los injectables .jar). Tambien jcmd/VisualVM lo provocan.
        try {
            for (Map.Entry<Thread, StackTraceElement[]> en : Thread.getAllStackTraces().entrySet()) {
                Thread t = en.getKey();
                if (!skip.contains("pila")) {
                    pila:
                    for (StackTraceElement el : en.getValue()) {
                        String cl = el.getClassName().toLowerCase(Locale.ROOT);
                        for (String k : keywords) {
                            if (!k.isBlank() && cl.contains(k)) {
                                out.add("pila:" + cut(el.getClassName()) + " [" + k + "]");
                                break pila;
                            }
                        }
                    }
                }
                String n = t.getName();
                if (n.equals("Attach Listener")) {
                    if (skip.contains("attach")) {
                        continue;
                    }
                    out.add("attach:Attach Listener");
                    continue;
                }
                if (skip.contains("hilo")) {
                    continue;
                }
                String l = n.toLowerCase(Locale.ROOT);
                for (String k : keywords) {
                    if (!k.isBlank() && l.contains(k)) {
                        out.add("hilo:" + cut(n) + " [" + k + "]");
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        // 3) La carpeta mods cambio despues de arrancar el juego
        try {
            if (!skip.contains("mods") && !snapshotMods().equals(MODS_BASELINE)) {
                out.add("mods:la carpeta mods cambio tras arrancar");
            }
        } catch (Throwable ignored) {
        }

        return out.stream().distinct().limit(10).toList();
    }

    private static Set<String> snapshotMods() {
        Set<String> s = new TreeSet<>();
        try (Stream<Path> st = Files.list(FMLPaths.MODSDIR.get())) {
            st.filter(f -> f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")).forEach(f -> {
                try {
                    s.add(f.getFileName() + ":" + Files.size(f));
                } catch (Throwable ignored) {
                }
            });
        } catch (Throwable ignored) {
        }
        return s;
    }

    private static String cut(String s) {
        return s.length() > 60 ? s.substring(0, 60) : s;
    }
}
